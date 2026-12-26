package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.camera2.CaptureRequest
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AstroCameraFilter(
    val label: String,
    val badge: String,
    val recommendedEvFraction: Float, // -1f..1f bias applied as sensible starting preset
    val recommendedIso: IsoPreset,
    val recommendedShutter: ShutterPreset,
    val previewScrimColor: Color,
    val description: String
) {
    NATURAL(
        label = "Natural",
        badge = "NAT",
        recommendedEvFraction = 0f,
        recommendedIso = IsoPreset.AUTO,
        recommendedShutter = ShutterPreset.AUTO,
        previewScrimColor = Color.Transparent,
        description = "Fidelidade óptica sem alteração de cor."
    ),
    STARS(
        label = "Estrelas",
        badge = "EST",
        recommendedEvFraction = 0.25f,
        recommendedIso = IsoPreset.ISO_1600,
        recommendedShutter = ShutterPreset.S_4,
        previewScrimColor = Color(0x161E2C4F),
        description = "Realce de pontos estelares e céu profundo mais escuro."
    ),
    MOON(
        label = "Lua",
        badge = "LUA",
        recommendedEvFraction = -0.45f,
        recommendedIso = IsoPreset.ISO_100,
        recommendedShutter = ShutterPreset.S_1_250,
        previewScrimColor = Color(0x140E1014),
        description = "Contraste alto para crateras lunares sem estourar a luz."
    ),
    PLANETS(
        label = "Planetas",
        badge = "PLA",
        recommendedEvFraction = -0.35f,
        recommendedIso = IsoPreset.ISO_200,
        recommendedShutter = ShutterPreset.S_1_60,
        previewScrimColor = Color(0x121A140C),
        description = "Micro-contraste para discos planetários, anéis e faixas."
    ),
    NIGHT_RED(
        label = "Noturno",
        badge = "RED",
        recommendedEvFraction = 0.1f,
        recommendedIso = IsoPreset.ISO_800,
        recommendedShutter = ShutterPreset.S_1_4,
        previewScrimColor = Color(0x42330000),
        description = "Filtro vermelho de baixa luz para preservar a visão noturna."
    ),
    MONO_OPTICAL(
        label = "P&B Óptico",
        badge = "P&B",
        recommendedEvFraction = -0.1f,
        recommendedIso = IsoPreset.ISO_400,
        recommendedShutter = ShutterPreset.S_1_60,
        previewScrimColor = Color(0x18000000),
        description = "Astrofotografia monocromática de alto contraste Hadron."
    );

    fun toColorMatrix(): ColorMatrix = when (this) {
        NATURAL -> ColorMatrix()
        STARS -> ColorMatrix(
            floatArrayOf(
                1.28f, 0f, 0f, 0f, -18f,
                0f, 1.32f, 0f, 0f, -16f,
                0f, 0f, 1.44f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MOON -> {
            // High-contrast lunar crater relief (cool silver-gray monochrome lean)
            val sat = ColorMatrix().apply { setSaturation(0.22f) }
            val con = ColorMatrix(
                floatArrayOf(
                    1.38f, 0f, 0f, 0f, -26f,
                    0f, 1.38f, 0f, 0f, -26f,
                    0f, 0f, 1.42f, 0f, -22f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            sat.postConcat(con)
            sat
        }
        PLANETS -> {
            val sat = ColorMatrix().apply { setSaturation(1.18f) }
            val con = ColorMatrix(
                floatArrayOf(
                    1.28f, 0f, 0f, 0f, -20f,
                    0f, 1.24f, 0f, 0f, -18f,
                    0f, 0f, 1.18f, 0f, -16f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            sat.postConcat(con)
            sat
        }
        NIGHT_RED -> ColorMatrix(
            floatArrayOf(
                1.18f, 0.18f, 0f, 0f, -8f,
                0f, 0.16f, 0f, 0f, 0f,
                0f, 0f, 0.12f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MONO_OPTICAL -> {
            val sat = ColorMatrix().apply { setSaturation(0f) }
            val con = ColorMatrix(
                floatArrayOf(
                    1.42f, 0f, 0f, 0f, -28f,
                    0f, 1.42f, 0f, 0f, -28f,
                    0f, 0f, 1.42f, 0f, -28f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            sat.postConcat(con)
            sat
        }
    }
}

enum class IsoPreset(val label: String, val value: Int?) {
    AUTO("AUTO", null),
    ISO_100("100", 100),
    ISO_200("200", 200),
    ISO_400("400", 400),
    ISO_800("800", 800),
    ISO_1600("1600", 1600),
    ISO_3200("3200", 3200)
}

enum class ShutterPreset(val label: String, val exposureNanos: Long?) {
    AUTO("AUTO", null),
    S_1_1000("1/1000", 1_000_000L),
    S_1_250("1/250", 4_000_000L),
    S_1_60("1/60", 16_666_667L),
    S_1_15("1/15", 66_666_667L),
    S_1_4("1/4s", 250_000_000L),
    S_1("1s", 1_000_000_000L),
    S_4("4s", 4_000_000_000L),
    S_10("10s", 10_000_000_000L)
}

enum class WbPreset(val label: String, val camera2Mode: Int) {
    AUTO("AUTO", CaptureRequest.CONTROL_AWB_MODE_AUTO),
    DAYLIGHT("DIA", CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT),
    INCANDESCENT("INC.", CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT),
    FLUORESCENT("FRIO", CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT),
    CLOUDY("NUB.", CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT)
}

enum class TimerPreset(val label: String, val seconds: Int) {
    OFF("OFF", 0),
    SEC_3("3s", 3),
    SEC_10("10s", 10)
}

data class AstroCameraSettings(
    val filter: AstroCameraFilter = AstroCameraFilter.NATURAL,
    val iso: IsoPreset = IsoPreset.AUTO,
    val shutter: ShutterPreset = ShutterPreset.AUTO,
    val wb: WbPreset = WbPreset.AUTO,
    val manualFocusEnabled: Boolean = false,
    val focusProgress: Float = 1f, // 0f = Macro/Near, 1f = Infinity (∞)
    val evIndex: Int = 0,
    val timer: TimerPreset = TimerPreset.OFF,
    val showGrid: Boolean = true
)

data class CapturedAstroPhoto(
    val uri: Uri,
    val previewBitmap: Bitmap,
    val filter: AstroCameraFilter,
    val zoomRatio: Float,
    val isoLabel: String,
    val shutterLabel: String,
    val focusLabel: String,
    val timestampMillis: Long
)

object AstroPhotoStorage {
    fun processAndSaveCapture(
        context: Context,
        sourceFile: File,
        filter: AstroCameraFilter,
        rotationDegrees: Int,
        isFrontCamera: Boolean
    ): Pair<Uri, Bitmap>? {
        val exifRotation = try {
            val exif = ExifInterface(sourceFile.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
        val totalRotation = if (exifRotation != 0) exifRotation else rotationDegrees
        val raw = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return null
        val matrix = Matrix().apply {
            if (totalRotation != 0) postRotate(totalRotation.toFloat())
            if (isFrontCamera) postScale(-1f, 1f)
        }
        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw) raw.recycle()

        val finalBitmap = if (filter == AstroCameraFilter.NATURAL) {
            oriented
        } else {
            val out = Bitmap.createBitmap(oriented.width, oriented.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(filter.toColorMatrix())
            }
            canvas.drawBitmap(oriented, 0f, 0f, paint)
            oriented.recycle()
            out
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "HADRON_${filter.badge}_$timestamp.jpg"

        val savedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Hadron")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { stream ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Hadron")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { stream ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
            }
            Uri.fromFile(outFile)
        }

        sourceFile.delete()
        if (savedUri == null) return null

        // Return a compact thumbnail bitmap for instant UI preview
        val maxPreviewDim = 1080
        val scale = (maxPreviewDim.toFloat() / maxOf(finalBitmap.width, finalBitmap.height)).coerceAtMost(1f)
        val thumb = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                finalBitmap,
                (finalBitmap.width * scale).toInt().coerceAtLeast(1),
                (finalBitmap.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { finalBitmap.recycle() }
        } else {
            finalBitmap
        }

        return savedUri to thumb
    }
}
