package com.passlify.gate.platform.camera

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Live camera feed with QR analysis bound to the composable's lifecycle.
 *
 * [paused] stops *decoding*, not the preview — during a cooldown the operator should still
 * see the camera, just not trigger another scan. Freezing the image instead makes the app
 * look crashed at exactly the moment someone is waiting to be let in.
 */
@Composable
fun CameraPreview(
    onQrDecoded: (String) -> Unit,
    paused: Boolean,
    torchOn: Boolean,
    useFrontCamera: Boolean,
    modifier: Modifier = Modifier,
    onTorchAvailability: (Boolean) -> Unit = {},
    /** False when the device has no usable camera (an emulator started with none, say). */
    onCameraAvailability: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDecoded by rememberUpdatedState(onQrDecoded)
    val currentPaused by rememberUpdatedState(paused)

    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    val binding = remember { CameraBinding() }

    // The camera is bound to the Activity's lifecycle, which outlives this composable: leaving the
    // scanner (roster, activity, access lost, the code-scan dialog closing) must switch it off and free
    // the ML Kit scanner, or it runs on — privacy indicator lit, battery draining (CR-72, CR-81).
    DisposableEffect(Unit) {
        onDispose {
            binding.release()
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(useFrontCamera) {
        val provider = try {
            ProcessCameraProvider.getInstance(context).await(ContextCompat.getMainExecutor(context))
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Our own coroutine cancelled (the preview left — a quick detour): not a missing camera, rethrown
            // here (RVF-F31). A cancelled *provider future* while we are still active is a failure: say so,
            // so the tap-to-retry hint appears instead of a black frame (LAST-F23).
            ensureActive()
            Log.e(TAG, "Camera provider cancelled", e)
            onCameraAvailability(false)
            return@LaunchedEffect
        } catch (e: Exception) {
            Log.e(TAG, "No camera provider", e)
            onCameraAvailability(false)
            return@LaunchedEffect
        }

        val preview = Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }

        val analyzer = QrCodeAnalyzer { raw ->
            // Cheap early-out: the pipeline is running, we just ignore results while the
            // verdict overlay is up. Cheaper than tearing the analyser down and back up.
            if (!currentPaused) currentOnDecoded(raw)
        }

        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .apply { setAnalyzer(analysisExecutor, analyzer) }

        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

        try {
            provider.unbindAll()
            binding.release() // the previous bind's analyzer (camera flip)
            camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            binding.bound(provider, analyzer, preview, analysis)
            onTorchAvailability(camera?.cameraInfo?.hasFlashUnit() == true)
            onCameraAvailability(true)
        } catch (e: Exception) {
            analyzer.close()
            Log.e(TAG, "Failed to bind camera use cases", e)
            onTorchAvailability(false)
            onCameraAvailability(false)
        }
    }

    LaunchedEffect(torchOn, camera) {
        runCatching { camera?.cameraControl?.enableTorch(torchOn) }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

/** What one [CameraPreview] bound, so it can unbind exactly that and release its analyzer. Main thread only. */
private class CameraBinding {
    private var provider: ProcessCameraProvider? = null
    private var analyzer: QrCodeAnalyzer? = null
    private var useCases: Array<UseCase> = emptyArray()

    fun bound(provider: ProcessCameraProvider, analyzer: QrCodeAnalyzer, vararg useCases: UseCase) {
        this.provider = provider
        this.analyzer = analyzer
        this.useCases = arrayOf(*useCases)
    }

    fun release() {
        if (useCases.isNotEmpty()) runCatching { provider?.unbind(*useCases) }.onFailure { Log.w(TAG, "unbind failed", it) }
        useCases = emptyArray()
        analyzer?.close()
        analyzer = null
    }
}

/**
 * `ProcessCameraProvider.getInstance` hands back a ListenableFuture. Bridging it here keeps
 * the `concurrent-futures-ktx` dependency out of the build for the sake of one call site.
 */
private suspend fun <T> ListenableFuture<T>.await(executor: Executor): T =
    suspendCancellableCoroutine { cont ->
        addListener(
            {
                try {
                    cont.resumeWith(Result.success(get()))
                } catch (e: Exception) {
                    cont.resumeWith(Result.failure(e))
                }
            },
            executor,
        )
        cont.invokeOnCancellation { cancel(false) }
    }

private const val TAG = "CameraPreview"
