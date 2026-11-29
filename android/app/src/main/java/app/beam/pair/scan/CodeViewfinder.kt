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
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import zxingcpp.BarcodeReader

/**
 * The picture from back camera number [camera] (see [backCameras]), read for QR codes while
 * [reading]: each code's text goes to [onText]. Frames are read in memory and dropped;
 * nothing is saved. [onCamera] reports whether the camera started, and says when it shows no
 * picture, so another can be tried. [torch] turns its torch on. [patient] after a switch:
 * the camera before may take a while to let go.
 */
@Composable
fun CodeViewfinder(
    camera: Int,
    patient: Boolean,
    reading: Boolean,
    torch: Boolean,
    onText: (String) -> Unit,
    onCamera: (CameraStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var bound by remember { mutableStateOf<Camera?>(null) }
    val latestPatient by rememberUpdatedState(patient)
    val readingNow = remember { AtomicBoolean(reading) }
    SideEffect { readingNow.set(reading) }
    val latestOnText by rememberUpdatedState(onText)
    val latestOnCamera by rememberUpdatedState(onCamera)

    LaunchedEffect(owner, camera) {
        val provider = try {
            cameraProvider(context)
        } catch (e: ExecutionException) {
            Log.w(TAG, "the camera service didn't start", e)
            latestOnCamera(CameraStatus.Failed)
            return@LaunchedEffect
        }
        val cameras = backCameras(provider)
        val index = camera.coerceIn(0, maxOf(cameras.size - 1, 0))
        val selector = cameras.getOrNull(index) ?: run {
            Log.w(TAG, "this phone has no back camera Beam can use")
            latestOnCamera(CameraStatus.Failed)
            return@LaunchedEffect
        }
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider { request = it }
        val frames = Executors.newSingleThreadExecutor()
        val watch = FrameWatch()
        val analysis = codeAnalysis(context, frames, readingNow, watch) { latestOnText(it) }
        try {
            // A working camera shows a picture within a second or two. Right after a switch,
            // the camera before may still hold on (a broken one can for ten seconds or more),
            // and an attempt that started too early never streams: start it again.
            val tries = if (latestPatient) PATIENT_TRIES else 1
            var showing = false
            for (attempt in 1..tries) {
                val opened = bind(provider, owner, selector, preview, analysis) ?: break
                bound = opened
                latestOnCamera(CameraStatus.Ready(opened, index, cameras.size))
                showing = withTimeoutOrNull(PICTURE_WAIT_MS) { waitForPicture(watch) } != null
                if (showing || attempt == tries) break
                Log.i(TAG, "back camera $index showed no picture yet (try $attempt of $tries)")
                provider.unbind(preview, analysis)
                bound = null
            }
            if (bound == null) {
                latestOnCamera(CameraStatus.Blank(index, cameras.size))
                return@LaunchedEffect
            }
            if (!showing) {
                Log.i(TAG, "back camera $index showed no picture")
                latestOnCamera(CameraStatus.Blank(index, cameras.size))
                waitForPicture(watch) // the lens may just have been covered
            }
            CameraMemory.keep(context, index)
            latestOnCamera(CameraStatus.Showing(index))
            awaitCancellation()
        } finally {
            provider.unbind(preview, analysis)
            analysis.clearAnalyzer()
            frames.shutdown()
            bound = null
        }
    }
    LaunchedEffect(bound, torch) {
        bound?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(torch)
    }
    request?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier.fillMaxSize()) }
}

/** How the chosen camera is doing. [index] of [count] back cameras. */
sealed interface CameraStatus {
    /** Open; whether it shows a picture is known a few seconds later. */
    data class Ready(val camera: Camera, val index: Int, val count: Int) : CameraStatus {
        val hasTorch: Boolean get() = camera.cameraInfo.hasFlashUnit()
    }

    /** Frames show a picture: this camera works. */
    data class Showing(val index: Int) : CameraStatus

    /** It didn't open, or shows only black: worth trying another. */
    data class Blank(val index: Int, val count: Int) : CameraStatus

    /** No camera could be used at all. */
    data object Failed : CameraStatus
}

private fun bind(
    provider: ProcessCameraProvider,
    owner: LifecycleOwner,
    selector: CameraSelector,
    preview: Preview,
    analysis: ImageAnalysis
): Camera? = try {
    provider.bindToLifecycle(owner, selector, preview, analysis)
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
    watch: FrameWatch,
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
            if (!watch.sawPicture) {
                val luma = it.planes[0]
                watch.saw(showsPicture(luma.buffer, it.width, it.height, luma.rowStride))
            }
            if (!reading.get()) return@use
            val text = reader.read(it).firstNotNullOfOrNull { result -> result.text }
            if (text != null) main.execute { onText(text) }
        }
    }
    return analysis
}

/** Returns once [watch] has seen a picture. */
private suspend fun waitForPicture(watch: FrameWatch) {
    while (!watch.sawPicture) delay(POLL_MS)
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
private const val POLL_MS = 100L

/** After a switch: enough tries to outlast a broken camera that holds on for ten seconds. */
private const val PATIENT_TRIES = 4
