package com.depthclock.wallpaper.segmentation

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Wraps Google ML Kit Subject Segmentation (Play Services unbundled model).
 * Produces an ARGB_8888 alpha mask bitmap where alpha=255 means foreground subject
 * (covers the clock) and alpha=0 means background (clock is visible).
 */
object SubjectSegmenterHelper {

  suspend fun segmentForegroundMask(source: Bitmap): Bitmap {
    val options = SubjectSegmenterOptions.Builder()
      .enableForegroundConfidenceMask()
      .build()
    val segmenter = SubjectSegmentation.getClient(options)
    val image = InputImage.fromBitmap(source, 0)

    return try {
      suspendCancellableCoroutine { cont ->
        segmenter.process(image)
          .addOnSuccessListener { result ->
            val conf = result.foregroundConfidenceMask
            if (conf == null) {
              cont.resumeWithException(IllegalStateException("Không tạo được mặt nạ chủ thể từ ảnh này."))
              return@addOnSuccessListener
            }
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            conf.rewind()
            for (i in 0 until w * h) {
              val v = if (conf.hasRemaining()) conf.get().coerceIn(0f, 1f) else 0f
              // Soft-threshold around 0.45..0.68 for crisp yet anti-aliased edges
              val alpha = ((v - 0.35f) / 0.35f).coerceIn(0f, 1f)
              val aByte = (alpha * 255f).toInt()
              pixels[i] = Color.argb(aByte, 255, 255, 255)
            }
            val maskBitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
            cont.resume(maskBitmap)
          }
          .addOnFailureListener { e ->
            cont.resumeWithException(e)
          }
        cont.invokeOnCancellation {
          segmenter.close()
        }
      }
    } finally {
      segmenter.close()
    }
  }
}
