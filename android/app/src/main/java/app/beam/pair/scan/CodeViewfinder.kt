package app.beam.pair.scan

import android.content.Context
import android.util.Log
import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine
import zxingcpp.BarcodeReader

/**
 * The back camera's picture, read for QR codes while [reading]: each code's text goes to
 * [onText]. Frames are read in memory and dropped; nothing is saved. [onCamera] reports
 * whether the camera started and has a torch; [torch] turns it on.
 */
@Composable
fun CodeViewfinder(
    reading: Boolean,
    torch: Boolean,
    onText: (String) -> Unit,
    onCamera: (CameraStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val readingNow = remember { AtomicBoolean(reading) }
    SideEffect { readingNow.set(reading) }
    val latestOnText by rememberUpdatedState(onText)
    val latestOnCamera by rememberUpdatedState(onCamera)

    LaunchedEffect(owner) {
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider { request = it }
        val frames = Executors.newSingleThreadExecutor()
        val analysis = codeAnalysis(context, frames, readingNow) { latestOnText(it) }
        val provider = try {
            cameraProvider(context)
        } catch (e: ExecutionException) {
            Log.w(TAG, "the camera service didn't start", e)
            frames.shutdown()
            latestOnCamera(CameraStatus.Failed)
            return@LaunchedEffect
        }
        try {
            val bound = bind(provider, owner, preview, analysis)
            camera = bound
            latestOnCamera(if (bound == null) CameraStatus.Failed else CameraStatus.Ready(bound))
            awaitCancellation()
        } finally {
            provider.unbind(preview, analysis)
            analysis.clearAnalyzer()
            frames.shutdown()
            camera = null
        }
    }
    LaunchedEffect(camera, torch) {
        camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(torch)
    }
    request?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier.fillMaxSize()) }
}

/** Whether the camera could start, and if so whether it has a torch. */
sealed interface CameraStatus {
    data class Ready(val camera: Camera) : CameraStatus {
        val hasTorch: Boolean get() = camera.cameraInfo.hasFlashUnit()
    }

    data object Failed : CameraStatus
}

private fun bind(
    provider: ProcessCameraProvider,
    owner: LifecycleOwner,
    preview: Preview,
    analysis: ImageAnalysis
): Camera? = try {
    provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
} catch (e: IllegalArgumentException) {
    Log.w(TAG, "this phone has no back camera Beam can use", e)
    null
} catch (e: IllegalStateException) {
    Log.w(TAG, "the camera couldn't be opened", e)
    null
}

/** Reads QR codes from 720p frames on a thread of its own, keeping only the newest frame. */
private fun codeAnalysis(
    context: Context,
    frames: Executor,
    reading: AtomicBoolean,
    onText: (String) -> Unit
): ImageAnalysis {
    val reader = BarcodeReader(
        BarcodeReader.Options().apply {
            formats = setOf(BarcodeReader.Format.QR_CODE)
            tryInvert = true // a code drawn light on dark, as in a dark theme
        }
    )
    val main = ContextCompat.getMainExecutor(context)
    val analysis = ImageAnalysis.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder().setResolutionStrategy(
                ResolutionStrategy(
                    Size(1280, 720),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            ).build()
        )
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
    analysis.setAnalyzer(frames) { image ->
        image.use {
            if (!reading.get()) return@use
            val text = reader.read(it).firstNotNullOfOrNull { result -> result.text }
            if (text != null) main.execute { onText(text) }
        }
    }
    return analysis
}

private suspend fun cameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                continuation.resume(future.get())
            } catch (e: ExecutionException) {
                continuation.resumeWithException(e)
            }
        }, ContextCompat.getMainExecutor(context))
        continuation.invokeOnCancellation { future.cancel(false) }
    }

private const val TAG = "CodeViewfinder"
