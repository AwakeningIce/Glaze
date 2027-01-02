package com.snuff.glaze.star.wallpaper

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 星空摄影导出与分享工具。
 * 可选在右下角绘制克制的 Glaze 星光水印，写入 MediaStore 相册或通过 FileProvider 调起系统分享。
 */
object StarryPhotoExporter {

    fun drawWatermarkCopy(source: Bitmap, caption: String): Bitmap {
        val copy = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(copy)
        val margin = copy.width * 0.055f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 240, 246, 255)
            textSize = (copy.width * 0.032f).coerceIn(24f, 44f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
            setShadowLayer(12f, 0f, 3f, Color.argb(120, 0, 8, 24))
        }
        val subPaint = Paint(textPaint).apply {
            color = Color.argb(165, 210, 224, 248)
            textSize = textPaint.textSize * 0.72f
        }
        val baseY = copy.height - margin
        canvas.drawText("Glaze · 专注星空", copy.width - margin, baseY, textPaint)
        canvas.drawText(caption, copy.width - margin, baseY - textPaint.textSize * 1.15f, subPaint)
        return copy
    }

    fun saveToGallery(context: Context, bitmap: Bitmap): Uri? {
        val name = "Glaze_Starry_${timestamp()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Glaze")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrElse {
            resolver.delete(uri, null, null)
            null
        }
    }

    fun shareBitmap(context: Context, bitmap: Bitmap, title: String = "分享星空摄影"): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "shared_stars").apply { mkdirs() }
            val file = File(dir, "glaze_starry_${timestamp()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
