package com.kindafox.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kindafox.app.data.InstalledApp
import java.io.File

/**
 * Shows the application's original packaged icon. When the package ships no
 * usable icon, falls back to a Material letter tile derived from the app name.
 */
@Composable
fun AppIcon(app: InstalledApp, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val context = LocalContext.current
    val iconFile = remember(app.id, app.iconRelative) {
        app.iconRelative?.let { File(File(context.filesDir, "apps/${app.id}"), it) }
            ?.takeIf { it.isFile }
    }
    val bitmap = remember(iconFile?.absolutePath, iconFile?.lastModified()) {
        if (iconFile == null) null else decodeSampled(iconFile, 256)
    }
    val shape = RoundedCornerShape(size * 0.26f)
    val boxModifier = if (bitmap == null) {
        modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
    } else {
        modifier.size(size).clip(shape)
    }
    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = app.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initial = app.name.trim().firstOrNull()?.uppercase() ?: "?"
            Text(
                text = initial,
                fontSize = (size.value * 0.44f).sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun decodeSampled(file: File, maxDimension: Int) = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxDimension || bounds.outHeight / (sample * 2) >= maxDimension) {
        sample *= 2
        if (sample > 64) break
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(file.absolutePath, opts)
}.getOrNull()
