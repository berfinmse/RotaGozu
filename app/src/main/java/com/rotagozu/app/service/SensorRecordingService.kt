package com.rotagozu.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.rotagozu.app.MainActivity
import com.rotagozu.app.R
import com.rotagozu.app.RotaGozuApp
import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.domain.detection.Anomaly
import com.rotagozu.app.domain.detection.AnomalyDetector
import com.rotagozu.app.domain.detection.DistanceTracker
import com.rotagozu.app.domain.detection.DrivingEventDetector
import com.rotagozu.app.domain.detection.ModeResolver
import com.rotagozu.app.domain.model.DetectedAnomaly
import com.rotagozu.app.domain.model.GuestUser
import com.rotagozu.app.domain.model.LocationSample
import com.rotagozu.app.domain.model.ModeSelection
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.RideSession
import com.rotagozu.app.domain.model.Sensitivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Ekran kapalıyken de sensörleri okuyup zemin bozukluklarını algılayan ön plan servisi.
 *
 * Sensör ve konum geri çağrılarının hepsi tek bir arka plan iş parçacığında ([thread]) çalışır.
 * Bu sayede algoritma sınıfları kilit gerektirmez ve arayüz iş parçacığı yorulmaz.
 */
class SensorRecordingService : Service(), SensorEventListener {

    private val container by lazy { (application as RotaGozuApp).container }
    private val sensorManager by lazy { getSystemService(SensorManager::class.java) }
    private val locationSource by lazy { LocationSource(this) }

    private var thread: HandlerThread? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var startedAtMillis: Long? = null

    // Aşağıdakiler kayıt başlarken kurulur, sonra yalnızca [thread] üzerinde kullanılır.
    private lateinit var modeResolver: ModeResolver
    private lateinit var detector: AnomalyDetector
    private lateinit var distanceTracker: DistanceTracker
    private lateinit var drivingEvents: DrivingEventDetector
    private var drivenMeters = 0.0
    private var lastLocation: LocationSample? = null
    private var rotationRate = 0f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> if (thread == null) {
                val selection = ModeSelection.valueOf(
                    intent.getStringExtra(EXTRA_MODE) ?: ModeSelection.AUTO.name,
                )
                val sensitivity = Sensitivity.valueOf(
                    intent.getStringExtra(EXTRA_SENSITIVITY) ?: Sensitivity.NORMAL.name,
                )
                startRecording(selection, sensitivity)
            }
            else -> stopSelf()
        }
        // Sistem servisi kapatırsa kullanıcının haberi olmadan yeniden kayıt başlatılmaz.
        return START_NOT_STICKY
    }

    private fun startRecording(selection: ModeSelection, sensitivity: Sensitivity) {
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
        )

        modeResolver = ModeResolver(selection)
        detector = AnomalyDetector(modeResolver.mode, sensitivity)
        distanceTracker = DistanceTracker()
        drivingEvents = DrivingEventDetector()
        startedAtMillis = System.currentTimeMillis()
        container.recordingRepository.onStarted(modeResolver.mode, SystemClock.elapsedRealtime())

        // Ekran kapanınca işlemci uyursa ivmeölçer örnekleri gelmez.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RotaGozu:recording")
            .apply { acquire(MAX_WAKE_LOCK_MILLIS) }

        val newThread = HandlerThread("sensor-recording").apply { start() }
        thread = newThread
        val handler = Handler(newThread.looper)
        register(Sensor.TYPE_ACCELEROMETER, handler)
        register(Sensor.TYPE_GYROSCOPE, handler)
        if (canCountSteps()) register(Sensor.TYPE_STEP_DETECTOR, handler)
        locationSource.start(newThread.looper, ::onLocation)
    }

    /** Cihazda olmayan sensör sessizce atlanır; jiroskop ve adım algılayıcı isteğe bağlıdır. */
    private fun register(type: Int, handler: Handler) {
        sensorManager.getDefaultSensor(type)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, handler)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> onAccelerometer(event)
            Sensor.TYPE_GYROSCOPE -> {
                val (x, y, z) = event.values
                rotationRate = sqrt(x * x + y * y + z * z)
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                modeResolver.onStep()
                applyMode()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun onAccelerometer(event: SensorEvent) {
        val (x, y, z) = event.values
        val result = detector.process(event.timestamp / 1_000_000, x, y, z, rotationRate)
        container.recordingRepository.onSample(result)
        result.anomaly?.let(::saveAnomaly)
    }

    /** Yeterince yeni bir konum yoksa tespit haritaya konamayacağı için kaydedilmez. */
    private fun saveAnomaly(anomaly: Anomaly) {
        val location = lastLocation ?: return
        val age = SystemClock.elapsedRealtime() - location.elapsedMillis
        if (age > DetectionConfig.MAX_LOCATION_AGE_MILLIS) return

        val detected = DetectedAnomaly(System.currentTimeMillis(), detector.mode, anomaly.severity, location)
        container.applicationScope.launch {
            val user = container.authRepository.currentUser.first() ?: GuestUser
            container.obstacleRepository.addDetection(detected, user)
        }
    }

    /** Kaydın özetini saklar ve yürüyüşte algılanan noktalar için "Burada ne vardı?" diye sorar. */
    private fun finishSession() {
        val startedAt = startedAtMillis ?: return
        val state = container.recordingRepository.state.value
        val session = RideSession(
            startedAt = startedAt,
            durationMillis = state.finishedDurationMillis,
            walkedMeters = distanceTracker.totalMeters - drivenMeters,
            drivenMeters = drivenMeters,
            detectionCount = state.anomalyCount,
            harshBrakes = drivingEvents.harshBrakes,
            harshTurns = drivingEvents.harshTurns,
        )
        container.applicationScope.launch {
            val user = container.authRepository.currentUser.first()
            container.sessionRepository.save((user ?: GuestUser).uid, session)
            if (user != null && session.walkedMeters > 0) {
                container.profileRepository.addWalkedMeters(user.uid, session.walkedMeters)
            }
            container.followUpNotifier.ask(container.obstacleRepository.pointsToAskAbout(startedAt))
        }
    }

    private fun onLocation(sample: LocationSample) {
        if (sample.accuracyMeters > DetectionConfig.MAX_LOCATION_ACCURACY_M) return
        lastLocation = sample
        sample.speed?.let { modeResolver.onSpeed(it, sample.elapsedMillis) }
        applyMode()

        val metersBefore = distanceTracker.totalMeters
        distanceTracker.add(sample)
        if (modeResolver.mode == MovementMode.DRIVING) {
            drivenMeters += distanceTracker.totalMeters - metersBefore
            drivingEvents.add(sample)
        }
        container.recordingRepository.onLocation(modeResolver.mode, distanceTracker.totalMeters)
    }

    private fun applyMode() {
        if (detector.mode == modeResolver.mode) return
        detector.setMode(modeResolver.mode)
        container.recordingRepository.onModeChanged(modeResolver.mode)
    }

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        locationSource.stop()
        thread?.run {
            quitSafely()
            join() // Son ölçümler işlendikten sonra özet çıkarılır.
        }
        thread = null
        wakeLock?.takeIf { it.isHeld }?.release()
        container.recordingRepository.onStopped(SystemClock.elapsedRealtime())
        finishSession()
        super.onDestroy()
    }

    private fun canCountSteps() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            hasPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)

    private fun buildNotification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Yol kaydı", NotificationManager.IMPORTANCE_LOW),
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SensorRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_location)
            .setContentTitle("Yol kaydediliyor")
            .setContentText("Zemin bozuklukları algılanıyor")
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(R.drawable.ic_stop, "Durdur", stop)
            .build()
    }

    companion object {
        private const val ACTION_START = "com.rotagozu.app.action.START"
        private const val ACTION_STOP = "com.rotagozu.app.action.STOP"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_SENSITIVITY = "sensitivity"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1

        /** Unutulan bir kaydın pili bitirmemesi için üst sınır. */
        private const val MAX_WAKE_LOCK_MILLIS = 4 * 60 * 60 * 1000L

        /** Algılama noktaları birkaç metre doğruluk istediği için kesin konum izni zorunludur. */
        fun canStart(context: Context) = hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)

        /**
         * İzin yoksa hiçbir şey yapmaz: Android 14+, konum izni olmadan "location" türünde
         * ön plan servisi başlatan uygulamayı çökertir.
         */
        fun start(context: Context, selection: ModeSelection, sensitivity: Sensitivity) {
            if (!canStart(context)) return
            val intent = Intent(context, SensorRecordingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, selection.name)
                .putExtra(EXTRA_SENSITIVITY, sensitivity.name)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SensorRecordingService::class.java))
        }

        private fun hasPermission(context: Context, permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
