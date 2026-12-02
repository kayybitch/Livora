package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.Color
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

object ArtworkColorExtractor {

    suspend fun extractAccentColor(
        context: Context,
        artworkUri: String?,
        trackUri: String? = null
    ): Color? = withContext(Dispatchers.IO) {
        try {
            val bitmap = loadSmallBitmap(context, artworkUri, trackUri) ?: return@withContext null
            computeDominantAccent(bitmap)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun loadSmallBitmap(
        context: Context,
        artworkUri: String?,
        trackUri: String?
    ): Bitmap? {
        if (!artworkUri.isNullOrBlank()) {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(artworkUri)
                .size(48)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                val drawable = result.drawable
                val bmp = Bitmap.createBitmap(
                    max(1, drawable.intrinsicWidth.coerceAtMost(48)),
                    max(1, drawable.intrinsicHeight.coerceAtMost(48)),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                return bmp
            }
        }
        if (!trackUri.isNullOrBlank()) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(trackUri))
                val art = retriever.embeddedPicture
                if (art != null) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    return BitmapFactory.decodeByteArray(art, 0, art.size, opts)
                }
            } catch (_: Exception) {
                // Ignore unsupported URI
            } finally {
                runCatching { retriever.release() }
            }
        }
        return null
    }

    private fun computeDominantAccent(bitmap: Bitmap): Color {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = max(1, bitmap.width / 12)
        val stepY = max(1, bitmap.height / 12)
        for (x in 0 until bitmap.width step stepX) {
            for (y in 0 until bitmap.height step stepY) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val saturation = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC
                val weight = if (saturation > 0.2f && maxC in 40..235) 3L else 1L
                rSum += r * weight
                gSum += g * weight
                bSum += b * weight
                count += weight
            }
        }
        if (count == 0L) return Color(0xFF9FB4CC)
        val rAvg = (rSum / count).toInt().coerceIn(60, 220)
        val gAvg = (gSum / count).toInt().coerceIn(60, 220)
        val bAvg = (bSum / count).toInt().coerceIn(60, 220)
        return Color(rAvg, gAvg, bAvg)
    }
}
