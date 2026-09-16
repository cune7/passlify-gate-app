package com.passlify.gate.platform.camera

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * CameraX frame analyser that hands decoded QR strings to [onDecoded].
 *
 * Fires on **every frame** a code is visible — many times a second while a badge sits in
 * frame. Deduping and cooldown are deliberately not handled here; that is `ScanGate`'s job
 * in the domain module, where it is testable without a camera.
 *
 * ML Kit rather than ZXing: decode speed and angle tolerance in bad light is the difference
 * between a moving queue and a stalled one, and a door is always badly lit.
 */
class QrCodeAnalyzer(
    private val onDecoded: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val scanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build(),
    )

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        scanner.process(input)
            .addOnSuccessListener { barcodes ->
                barcodes.firstNotNullOfOrNull { it.rawValue }?.let(onDecoded)
            }
            // A frame that fails to decode is the normal case, not an error worth surfacing.
            .addOnCompleteListener {
                // The proxy MUST be closed on every path or the pipeline stalls after a few
                // frames and the camera silently freezes — one of the classic CameraX bugs.
                imageProxy.close()
            }
    }

    fun close() {
        runCatching { scanner.close() }
    }
}
