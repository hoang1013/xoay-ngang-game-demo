package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.model.SpeciesId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Renders either the user's custom picked photo (cropped to a clean circle) or
 * their selected animal icon sprite.
 */
@Composable
fun ProfileAvatarView(
    species: SpeciesId,
    customAvatarPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val loadedBitmap = produceState<ImageBitmap?>(initialValue = null, key1 = customAvatarPath) {
        value = if (customAvatarPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val file = File(customAvatarPath)
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.clip(CircleShape),
    ) {
        val bmp = loadedBitmap.value
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            SpeciesSprite2D(
                species = species,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            )
        }
    }
}

/**
 * Copies and center-crops/downscales an image picked via the zero-permission Android Photo Picker
 * into app-private storage so it persists safely across app restarts without any storage permission.
 */
suspend fun savePickedAvatarPhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return@withContext null

        val targetMax = 320
        var sample = 1
        while (max(srcW / sample, srcH / sample) > targetMax * 2) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return@withContext null

        val side = min(decoded.width, decoded.height)
        val xOff = (decoded.width - side) / 2
        val yOff = (decoded.height - side) / 2
        val cropped = Bitmap.createBitmap(decoded, xOff, yOff, side, side)
        val scaled = if (side > targetMax) {
            Bitmap.createScaledBitmap(cropped, targetMax, targetMax, true)
        } else {
            cropped
        }

        // Remove older custom avatar copies so storage stays spotless
        context.filesDir.listFiles { f -> f.name.startsWith("custom_avatar_") }?.forEach { it.delete() }

        val outFile = File(context.filesDir, "custom_avatar_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }

        if (scaled !== cropped) scaled.recycle()
        if (cropped !== decoded) cropped.recycle()
        decoded.recycle()

        outFile.absolutePath
    } catch (_: Throwable) {
        null
    }
}
