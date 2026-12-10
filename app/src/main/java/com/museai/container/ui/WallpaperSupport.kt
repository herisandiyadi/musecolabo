package com.museai.container.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

enum class AppThemeMode(val id: String, val label: String) {
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap"),
    SYSTEM("system", "Ikuti sistem");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class WallpaperPreset(val id: String, val label: String) {
    MEADOW("meadow", "Padang"),
    SUNSET("sunset", "Senja"),
    NIGHT("night", "Malam"),
    CLOUDS("clouds", "Awan"),
    LAVENDER("lavender", "Lavender");

    companion object {
        fun fromId(id: String?): WallpaperPreset? =
            entries.firstOrNull { it.id == id }
    }
}

data class WallpaperState(
    val mode: String = "none", // "none", "custom", or WallpaperPreset.id
    val revision: Long = 0L
)

object WallpaperStorage {
    private const val PREFS_NAME = "muse_ui_prefs"
    private const val KEY_WALLPAPER_MODE = "wallpaper_mode"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DARK_THEME_LEGACY = "dark_theme"
    private const val KEY_ACCOUNT_GRID = "account_layout_grid"
    private const val CUSTOM_FILE_NAME = "custom_wallpaper.jpg"

    fun loadThemeMode(context: Context): AppThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_THEME_MODE, null)
        if (saved != null) return AppThemeMode.fromId(saved)
        return if (prefs.getBoolean(KEY_DARK_THEME_LEGACY, true)) AppThemeMode.DARK else AppThemeMode.LIGHT
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_THEME_MODE, mode.id)
            .putBoolean(KEY_DARK_THEME_LEGACY, mode == AppThemeMode.DARK)
            .apply()
    }

    fun loadAccountGrid(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ACCOUNT_GRID, true)

    fun saveAccountGrid(context: Context, isGrid: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ACCOUNT_GRID, isGrid)
            .apply()
    }

    fun loadWallpaperState(context: Context): WallpaperState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString(KEY_WALLPAPER_MODE, "none") ?: "none"
        val file = File(context.filesDir, CUSTOM_FILE_NAME)
        val rev = if (mode == "custom" && file.exists()) file.lastModified() else 0L
        return WallpaperState(
            mode = if (mode == "custom" && !file.exists()) "none" else mode,
            revision = rev
        )
    }

    fun savePreset(context: Context, presetId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_WALLPAPER_MODE, presetId)
            .apply()
    }

    fun clearWallpaper(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_WALLPAPER_MODE, "none")
            .apply()
        runCatching { File(context.filesDir, CUSTOM_FILE_NAME).delete() }
    }

    fun saveCustomWallpaperFromUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1920) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return false

            val outFile = File(context.filesDir, CUSTOM_FILE_NAME)
            FileOutputStream(outFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            decoded.recycle()
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_WALLPAPER_MODE, "custom")
                .apply()
            true
        }.getOrDefault(false)
    }

    fun loadCustomBitmap(context: Context): ImageBitmap? {
        val file = File(context.filesDir, CUSTOM_FILE_NAME)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun WallpaperBackdropLayer(
    wallpaperState: WallpaperState,
    customBitmap: ImageBitmap?,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    if (wallpaperState.mode == "none") return

    Box(modifier = modifier.fillMaxSize()) {
        if (wallpaperState.mode == "custom" && customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val preset = WallpaperPreset.fromId(wallpaperState.mode)
            if (preset != null) {
                ScenicPresetCanvas(preset = preset, modifier = Modifier.fillMaxSize())
            }
        }
        val scrim = if (isDark) Color(0x9E0F1218) else Color(0x5CEFF3F8)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim)
        )
    }
}

@Composable
fun ScenicPresetCanvas(
    preset: WallpaperPreset,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        when (preset) {
            WallpaperPreset.MEADOW -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF7EC8E3), Color(0xFFC5E6F5), Color(0xFFE7F4EA))
                    )
                )
                drawCircle(
                    color = Color(0x55FFFFFF),
                    radius = min(w, h) * 0.22f,
                    center = Offset(w * 0.72f, h * 0.22f)
                )
                drawCircle(
                    color = Color(0x77FFFFFF),
                    radius = min(w, h) * 0.14f,
                    center = Offset(w * 0.28f, h * 0.20f)
                )
                val backHill = Path().apply {
                    moveTo(0f, h * 0.62f)
                    cubicTo(w * 0.35f, h * 0.48f, w * 0.68f, h * 0.54f, w, h * 0.44f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(backHill, color = Color(0xFF6AA86D))
                val frontHill = Path().apply {
                    moveTo(0f, h * 0.78f)
                    cubicTo(w * 0.3f, h * 0.66f, w * 0.65f, h * 0.60f, w, h * 0.56f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(frontHill, color = Color(0xFF4F8E54))
            }

            WallpaperPreset.SUNSET -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF6D537B), Color(0xFFD27664), Color(0xFFF3B375))
                    )
                )
                drawCircle(
                    color = Color(0xAAFFE29A),
                    radius = min(w, h) * 0.16f,
                    center = Offset(w * 0.55f, h * 0.48f)
                )
                val backRidge = Path().apply {
                    moveTo(0f, h * 0.60f)
                    cubicTo(w * 0.30f, h * 0.52f, w * 0.70f, h * 0.64f, w, h * 0.50f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(backRidge, color = Color(0xFF5D6A56))
                val frontSlope = Path().apply {
                    moveTo(0f, h * 0.72f)
                    cubicTo(w * 0.40f, h * 0.68f, w * 0.72f, h * 0.78f, w, h * 0.74f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(frontSlope, color = Color(0xFF4B6D4E))
            }

            WallpaperPreset.NIGHT -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1F1D5B), Color(0xFF362E82), Color(0xFF282064))
                    )
                )
                drawCircle(
                    color = Color(0x33F9DF8B),
                    radius = min(w, h) * 0.22f,
                    center = Offset(w * 0.52f, h * 0.24f)
                )
                drawCircle(
                    color = Color(0xFFFCE69B),
                    radius = min(w, h) * 0.12f,
                    center = Offset(w * 0.52f, h * 0.24f)
                )
                val stars = listOf(
                    0.18f to 0.16f, 0.80f to 0.18f, 0.26f to 0.38f,
                    0.72f to 0.42f, 0.42f to 0.52f, 0.86f to 0.58f,
                    0.15f to 0.62f, 0.60f to 0.68f, 0.34f to 0.74f
                )
                stars.forEach { (sx, sy) ->
                    drawCircle(
                        color = Color(0xCCFFFFFF),
                        radius = min(w, h) * 0.012f,
                        center = Offset(w * sx, h * sy)
                    )
                }
                val nightHill = Path().apply {
                    moveTo(0f, h * 0.88f)
                    cubicTo(w * 0.35f, h * 0.80f, w * 0.70f, h * 0.88f, w, h * 0.82f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(nightHill, color = Color(0xFF13112B))
            }

            WallpaperPreset.CLOUDS -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFCBB1E6), Color(0xFFF4BED2), Color(0xFFFDE2C4))
                    )
                )
                drawCircle(
                    color = Color(0x66FFF4D6),
                    radius = min(w, h) * 0.26f,
                    center = Offset(w * 0.50f, h * 0.88f)
                )
                drawCircle(
                    color = Color(0x55FFFFFF),
                    radius = min(w, h) * 0.22f,
                    center = Offset(w * 0.25f, h * 0.46f)
                )
                drawCircle(
                    color = Color(0x55FFFFFF),
                    radius = min(w, h) * 0.25f,
                    center = Offset(w * 0.72f, h * 0.56f)
                )
            }

            WallpaperPreset.LAVENDER -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFDAD2E9), Color(0xFFC5B9DF), Color(0xFF9F8EC9))
                    )
                )
                val mountains = Path().apply {
                    moveTo(0f, h * 0.38f)
                    lineTo(w * 0.28f, h * 0.24f)
                    lineTo(w * 0.58f, h * 0.34f)
                    lineTo(w * 0.86f, h * 0.22f)
                    lineTo(w, h * 0.32f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(mountains, color = Color(0xFF8C7FB2))
                val field = Path().apply {
                    moveTo(0f, h * 0.52f)
                    cubicTo(w * 0.35f, h * 0.46f, w * 0.65f, h * 0.56f, w, h * 0.48f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(field, color = Color(0xFF72629C))
            }
        }
    }
}
