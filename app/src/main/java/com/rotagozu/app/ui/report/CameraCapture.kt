package com.rotagozu.app.ui.report

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rotagozu.app.ui.components.PrimaryButton
import java.io.File

/** Paylaşım ve depolama için yeterli, küçük boyutlu fotoğraf çözünürlüğü. */
private val PHOTO_SIZE = Size(1600, 1200)

/** Kamera önizlemesi ve çekim butonu. Kamera izni verilmiş olmalıdır. */
@Composable
fun CameraCapture(
    newPhotoName: () -> String,
    photoFile: (String) -> File,
    onPhotoTaken: (String) -> Unit,
    onError: () -> Unit,
    camera: CameraSelector = CameraSelector.DEFAULT_BACK_CAMERA,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isCapturing by remember { mutableStateOf(false) }
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            cameraSelector = camera
            imageCaptureResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(PHOTO_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
                )
                .build()
        }
    }
    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }

    fun capture() {
        isCapturing = true
        val name = newPhotoName()
        controller.takePicture(
            ImageCapture.OutputFileOptions.Builder(photoFile(name)).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    onPhotoTaken(name)
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    onError()
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AndroidView(
            factory = {
                PreviewView(it).apply {
                    // Kaydırılan bir ekranda köşeleri kırpılabilsin diye TextureView kullanılır.
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    this.controller = controller
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(MaterialTheme.shapes.medium)
                .semantics { contentDescription = "Kamera önizlemesi" },
        )
        PrimaryButton(if (isCapturing) "Çekiliyor…" else "Fotoğraf çek", ::capture, enabled = !isCapturing)
    }
}
