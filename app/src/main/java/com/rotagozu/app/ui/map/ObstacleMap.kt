package com.rotagozu.app.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rotagozu.app.BuildConfig
import com.rotagozu.app.R
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.route.Coordinate
import com.rotagozu.app.ui.components.color
import com.rotagozu.app.ui.theme.LocalIsDarkTheme
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File

private const val PIN_SIZE_DP = 44
private const val MIN_PIN_ALPHA = 0.4f
private const val HEAT_RADIUS_DP = 48
private const val HEAT_COLOR = 0xD32F2F

private const val SELECTED_ROUTE_COLOR = 0xFF00897B.toInt()
private const val OTHER_ROUTE_COLOR = 0xFF78909C.toInt()
private const val ROUTE_PADDING_DP = 48

/** Haritada çizilecek seçili rota ve alternatifleri. */
data class RouteLines(val selected: List<Coordinate>, val others: List<List<Coordinate>>)

/** Açık renkli harita karolarının parlaklığını ters çevirir ama renk tonunu korur (deniz mavi kalır). */
private val DARK_TILES = ColorMatrixColorFilter(
    floatArrayOf(
        0.574f, -1.430f, -0.144f, 0f, 255f,
        -0.426f, -0.430f, -0.144f, 0f, 255f,
        -0.426f, -1.430f, 0.856f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

/**
 * OpenStreetMap haritası (osmdroid); API anahtarı gerektirmez.
 * Pinler türe göre renkli, güven skoruna göre opaktır.
 *
 * @param routeLines Doluysa rotalar çizilir ve harita seçili rotayı sığdıracak kadar yakınlaşır.
 */
@Composable
fun ObstacleMap(
    obstacles: List<Obstacle>,
    initialCamera: MapCamera,
    modifier: Modifier = Modifier,
    showHeatmap: Boolean = false,
    showUserLocation: Boolean = false,
    routeLines: RouteLines? = null,
    cameraTarget: MapCamera? = null,
    onTargetReached: () -> Unit = {},
    onCameraMoved: (MapCamera) -> Unit = {},
    onSelect: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnCameraMoved by rememberUpdatedState(onCameraMoved)
    val pins = remember { PinIcons(context) }
    val mapView = remember {
        createMapView(context, initialCamera).apply {
            addMapListener(CameraListener(this) { currentOnCameraMoved(it) })
        }
    }

    LifecycleResumeEffect(mapView) {
        mapView.onResume()
        onPauseOrDispose { mapView.onPause() }
    }
    DisposableEffect(mapView) {
        onDispose { mapView.onDetach() }
    }
    LaunchedEffect(isDark) {
        mapView.overlayManager.tilesOverlay.setColorFilter(if (isDark) DARK_TILES else null)
        mapView.overlays.filterIsInstance<CopyrightOverlay>()
            .forEach { it.setTextColor(if (isDark) Color.WHITE else Color.BLACK) }
        mapView.invalidate()
    }
    LaunchedEffect(cameraTarget) {
        if (cameraTarget != null) {
            mapView.controller.setZoom(cameraTarget.zoom)
            mapView.controller.setCenter(GeoPoint(cameraTarget.latitude, cameraTarget.longitude))
            onTargetReached()
        }
    }
    DisposableEffect(showUserLocation) {
        val overlay = if (showUserLocation) {
            MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).also {
                it.enableMyLocation()
                // En alta eklenir; konum oku engel pinlerini örtmez.
                mapView.overlays.add(0, it)
            }
        } else {
            null
        }
        onDispose {
            overlay?.disableMyLocation()
            mapView.overlays.remove(overlay)
        }
    }
    LaunchedEffect(routeLines?.selected) {
        if (routeLines != null) mapView.showWhole(routeLines.selected)
    }
    LaunchedEffect(obstacles, showHeatmap, routeLines) {
        mapView.overlays.removeAll { it is Marker || it is HeatmapOverlay || it is Polyline }
        routeLines?.run {
            // Seçili rota en son eklenir ki diğerlerinin üstünde kalsın.
            others.forEach { mapView.overlays.add(createLine(mapView, it, OTHER_ROUTE_COLOR, widthDp = 5)) }
            mapView.overlays.add(createLine(mapView, selected, SELECTED_ROUTE_COLOR, widthDp = 7))
        }
        if (showHeatmap) {
            mapView.overlays.add(HeatmapOverlay(obstacles, HEAT_RADIUS_DP * context.resources.displayMetrics.density))
        } else {
            obstacles.forEach { obstacle ->
                mapView.overlays.add(createMarker(mapView, obstacle, pins) { currentOnSelect(obstacle.id) })
            }
        }
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        // MapView kendi sınırlarının dışına da çizer; kırpılmazsa filtre çiplerini kapatır.
        modifier = modifier.clipToBounds().semantics {
            contentDescription =
                if (routeLines != null) "Rota haritası. Süre ve engeller aşağıdaki kartlarda yazar."
                else "Harita, ${obstacles.size} engel noktası. Engelleri okumak için liste görünümüne geç."
        },
    )
}

private fun createMapView(context: Context, camera: MapCamera): MapView {
    Configuration.getInstance().apply {
        // OpenStreetMap sunucuları uygulamanın kendini tanıtmasını şart koşar.
        userAgentValue = BuildConfig.APPLICATION_ID
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(osmdroidBasePath, "tiles")
    }
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        isTilesScaledToDpi = true
        minZoomLevel = 3.0
        overlays.add(CopyrightOverlay(context))
        controller.setZoom(camera.zoom)
        controller.setCenter(GeoPoint(camera.latitude, camera.longitude))
    }
}

private fun createLine(mapView: MapView, points: List<Coordinate>, lineColor: Int, widthDp: Int) =
    Polyline(mapView).apply {
        setPoints(points.map { GeoPoint(it.latitude, it.longitude) })
        outlinePaint.color = lineColor
        outlinePaint.strokeWidth = widthDp * mapView.resources.displayMetrics.density
        outlinePaint.strokeCap = Paint.Cap.ROUND
        outlinePaint.strokeJoin = Paint.Join.ROUND
        setInfoWindow(null)
    }

/** Bütün noktaları ekrana sığdırır; harita henüz ölçülmediyse ilk yerleşimi bekler. */
private fun MapView.showWhole(points: List<Coordinate>) {
    val box = BoundingBox.fromGeoPoints(points.map { GeoPoint(it.latitude, it.longitude) })
    val padding = (ROUTE_PADDING_DP * resources.displayMetrics.density).toInt()
    if (isLayoutOccurred) zoomToBoundingBox(box, false, padding)
    else addOnFirstLayoutListener { _, _, _, _, _ -> zoomToBoundingBox(box, false, padding) }
}

private class CameraListener(
    private val mapView: MapView,
    private val onMoved: (MapCamera) -> Unit,
) : MapListener {
    override fun onScroll(event: ScrollEvent?) = report()
    override fun onZoom(event: ZoomEvent?) = report()

    private fun report(): Boolean {
        val center = mapView.mapCenter
        onMoved(MapCamera(center.latitude, center.longitude, mapView.zoomLevelDouble))
        return false
    }
}

private fun createMarker(mapView: MapView, obstacle: Obstacle, pins: PinIcons, onClick: () -> Unit) =
    Marker(mapView).apply {
        position = GeoPoint(obstacle.latitude, obstacle.longitude)
        icon = pins[obstacle.category]
        alpha = MIN_PIN_ALPHA + (1 - MIN_PIN_ALPHA) * obstacle.confidence.toFloat()
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        setInfoWindow(null)
        setOnMarkerClickListener { _, _ ->
            onClick()
            true
        }
    }

/** Her tür için renkli pin görselini bir kez üretir. */
private class PinIcons(private val context: Context) {
    private val sizePx = (PIN_SIZE_DP * context.resources.displayMetrics.density).toInt()
    private val bitmaps = ObstacleCategory.entries.associateWith { category ->
        ContextCompat.getDrawable(context, R.drawable.ic_location)!!.mutate()
            .apply { setTint(category.color.toArgb()) }
            .toBitmap(sizePx, sizePx)
    }

    /** Opaklık her pinde farklı olduğundan drawable paylaşılmaz, yalnızca bitmap paylaşılır. */
    operator fun get(category: ObstacleCategory) =
        BitmapDrawable(context.resources, bitmaps.getValue(category))
}

/** Engellerin yoğunluğunu, güven skoruyla ağırlıklı yarı saydam lekelerle gösterir. */
private class HeatmapOverlay(
    private val obstacles: List<Obstacle>,
    private val radius: Float,
) : Overlay() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixel = Point()

    override fun draw(canvas: Canvas, projection: Projection) {
        obstacles.forEach { obstacle ->
            projection.toPixels(GeoPoint(obstacle.latitude, obstacle.longitude), pixel)
            val x = pixel.x.toFloat()
            val y = pixel.y.toFloat()
            // Lekeler üst üste bindikçe koyulaşır; tek bir engel haritayı kapatmaz.
            val alpha = (60 + 100 * obstacle.confidence).toInt()
            val center = (alpha shl 24) or HEAT_COLOR
            paint.shader = RadialGradient(x, y, radius, center, HEAT_COLOR, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, radius, paint)
        }
    }
}
