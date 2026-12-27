package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BrandConfig
import com.example.data.CardTemplate
import com.example.ui.theme.CoralPink
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MintFresh
import com.example.ui.theme.SunshineYellow
import com.example.ui.theme.SunsetOrange
import java.io.File
import java.io.FileOutputStream

private data class CardPalette(
    val bgStart: Color,
    val bgEnd: Color,
    val bubbleBg: Color,
    val bubbleText: Color,
    val responseText: Color,
    val mutedText: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val font: FontFamily,
    val androidBgStart: Int,
    val androidBgEnd: Int,
    val androidBubbleBg: Int,
    val androidBubbleText: Int,
    val androidResponseText: Int,
    val androidMuted: Int,
    val androidBadgeBg: Int,
    val androidBadgeText: Int,
)

private fun paletteFor(template: CardTemplate): CardPalette = when (template) {
    CardTemplate.PLAYFUL -> CardPalette(
        bgStart = ElectricPurple,
        bgEnd = CoralPink,
        bubbleBg = Color.White,
        bubbleText = DeepCharcoal,
        responseText = Color.White,
        mutedText = Color.White.copy(alpha = 0.85f),
        badgeBg = SunshineYellow,
        badgeText = DeepCharcoal,
        font = DisplayFontFamily,
        androidBgStart = 0xFF5B3FE0.toInt(),
        androidBgEnd = 0xFFFF5C8A.toInt(),
        androidBubbleBg = AndroidColor.WHITE,
        androidBubbleText = 0xFF1A1625.toInt(),
        androidResponseText = AndroidColor.WHITE,
        androidMuted = 0xDDFFFFFF.toInt(),
        androidBadgeBg = 0xFFFFD15C.toInt(),
        androidBadgeText = 0xFF1A1625.toInt(),
    )
    CardTemplate.GRADIENT -> CardPalette(
        bgStart = Color(0xFF4F46E5),
        bgEnd = Color(0xFF06B6D4),
        bubbleBg = Color.White.copy(alpha = 0.96f),
        bubbleText = DeepCharcoal,
        responseText = Color.White,
        mutedText = Color.White.copy(alpha = 0.85f),
        badgeBg = Color.White.copy(alpha = 0.2f),
        badgeText = Color.White,
        font = DisplayFontFamily,
        androidBgStart = 0xFF4F46E5.toInt(),
        androidBgEnd = 0xFF06B6D4.toInt(),
        androidBubbleBg = 0xF5FFFFFF.toInt(),
        androidBubbleText = 0xFF1A1625.toInt(),
        androidResponseText = AndroidColor.WHITE,
        androidMuted = 0xDDFFFFFF.toInt(),
        androidBadgeBg = 0x33FFFFFF,
        androidBadgeText = AndroidColor.WHITE,
    )
    CardTemplate.MINIMAL -> CardPalette(
        bgStart = Color(0xFFFAF7FF),
        bgEnd = Color(0xFFF0EAFD),
        bubbleBg = Color.White,
        bubbleText = DeepCharcoal,
        responseText = DeepCharcoal,
        mutedText = Color(0xFF665D7C),
        badgeBg = Color(0xFFEDE8FF),
        badgeText = ElectricPurple,
        font = DisplayFontFamily,
        androidBgStart = 0xFFFAF7FF.toInt(),
        androidBgEnd = 0xFFF0EAFD.toInt(),
        androidBubbleBg = AndroidColor.WHITE,
        androidBubbleText = 0xFF1A1625.toInt(),
        androidResponseText = 0xFF1A1625.toInt(),
        androidMuted = 0xFF665D7C.toInt(),
        androidBadgeBg = 0xFFEDE8FF.toInt(),
        androidBadgeText = 0xFF5B3FE0.toInt(),
    )
    CardTemplate.COLORFUL -> CardPalette(
        bgStart = SunsetOrange,
        bgEnd = Color(0xFFFF4D94),
        bubbleBg = Color(0xFFFFF8E8),
        bubbleText = DeepCharcoal,
        responseText = Color.White,
        mutedText = Color.White.copy(alpha = 0.88f),
        badgeBg = MintFresh,
        badgeText = DeepCharcoal,
        font = DisplayFontFamily,
        androidBgStart = 0xFFFF7A45.toInt(),
        androidBgEnd = 0xFFFF4D94.toInt(),
        androidBubbleBg = 0xFFFFF8E8.toInt(),
        androidBubbleText = 0xFF1A1625.toInt(),
        androidResponseText = AndroidColor.WHITE,
        androidMuted = 0xE0FFFFFF.toInt(),
        androidBadgeBg = 0xFF22C39A.toInt(),
        androidBadgeText = 0xFF1A1625.toInt(),
    )
    CardTemplate.DARK -> CardPalette(
        bgStart = Color(0xFF120E1D),
        bgEnd = Color(0xFF2A1D4D),
        bubbleBg = Color(0xFF241B3B),
        bubbleText = Color(0xFFF5F1FF),
        responseText = Color.White,
        mutedText = Color(0xFFB3A9CC),
        badgeBg = CoralPink,
        badgeText = Color.White,
        font = DisplayFontFamily,
        androidBgStart = 0xFF120E1D.toInt(),
        androidBgEnd = 0xFF2A1D4D.toInt(),
        androidBubbleBg = 0xFF241B3B.toInt(),
        androidBubbleText = 0xFFF5F1FF.toInt(),
        androidResponseText = AndroidColor.WHITE,
        androidMuted = 0xFFB3A9CC.toInt(),
        androidBadgeBg = 0xFFFF5C8A.toInt(),
        androidBadgeText = AndroidColor.WHITE,
    )
    CardTemplate.EDITORIAL -> CardPalette(
        bgStart = Color(0xFFFBF5EC),
        bgEnd = Color(0xFFF2E6D8),
        bubbleBg = Color(0xFF1F1A24),
        bubbleText = Color(0xFFFBF5EC),
        responseText = Color(0xFF1F1A24),
        mutedText = Color(0xFF6B5B53),
        badgeBg = Color(0xFFE7D6C3),
        badgeText = Color(0xFF1F1A24),
        font = EditorialFontFamily,
        androidBgStart = 0xFFFBF5EC.toInt(),
        androidBgEnd = 0xFFF2E6D8.toInt(),
        androidBubbleBg = 0xFF1F1A24.toInt(),
        androidBubbleText = 0xFFFBF5EC.toInt(),
        androidResponseText = 0xFF1F1A24.toInt(),
        androidMuted = 0xFF6B5B53.toInt(),
        androidBadgeBg = 0xFFE7D6C3.toInt(),
        androidBadgeText = 0xFF1F1A24.toInt(),
    )
}

@Composable
fun StoryCardPreview(
    questionText: String,
    responseText: String,
    template: CardTemplate,
    username: String,
    showIdentity: Boolean,
    showWatermark: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val p = paletteFor(template)
    val corner = if (compact) 22.dp else 28.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (!compact) Modifier.aspectRatio(9f / 14f) else Modifier)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(p.bgStart, p.bgEnd)))
            .border(
                width = if (template == CardTemplate.MINIMAL || template == CardTemplate.EDITORIAL) 1.dp else 0.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(corner),
            )
            .padding(if (compact) 16.dp else 24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = p.badgeBg,
            ) {
                Text(
                    text = if (showIdentity && username.isNotBlank()) "Q&A · @$username" else "ANONYMOUS DROP",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = p.badgeText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
                color = p.bubbleBg,
                shadowElevation = if (template == CardTemplate.DARK) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = questionText.ifBlank { "Your anonymous question appears here" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = p.font,
                        fontSize = if (compact) 15.sp else 18.sp,
                        lineHeight = if (compact) 20.sp else 25.sp,
                    ),
                    color = p.bubbleText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = if (compact) 16.dp else 22.dp),
                )
            }

            Text(
                text = responseText.ifBlank { "Write your reply to preview the story card!" },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = p.font,
                    fontSize = if (compact) 17.sp else 22.sp,
                    lineHeight = if (compact) 23.sp else 30.sp,
                ),
                color = p.responseText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            if (showWatermark) {
                Spacer(Modifier.height(if (compact) 2.dp else 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showIdentity && username.isNotBlank()) {
                            BrandConfig.buildWatermarkLabel(username)
                        } else {
                            "Send your own on ${BrandConfig.APP_NAME}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = p.mutedText,
                    )
                }
            }
        }
    }
}

/**
 * Renders a crisp 1080x1920 Instagram-Story-ready PNG Bitmap of the response card.
 * Never includes sender-identifying information.
 */
fun renderStoryCardBitmap(
    questionText: String,
    responseText: String,
    template: CardTemplate,
    username: String,
    showIdentity: Boolean,
    showWatermark: Boolean,
): Bitmap {
    val width = 1080
    val height = 1920
    val p = paletteFor(template)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Background gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            p.androidBgStart, p.androidBgEnd, Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    // Subtle decorative circles
    val decoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(24, 255, 255, 255)
    }
    canvas.drawCircle(width * 0.9f, height * 0.12f, 260f, decoPaint)
    canvas.drawCircle(width * 0.08f, height * 0.88f, 300f, decoPaint)

    val titleTypeface = if (template == CardTemplate.EDITORIAL) Typeface.SERIF else Typeface.create("sans-serif", Typeface.BOLD)
    val bodyTypeface = if (template == CardTemplate.EDITORIAL) Typeface.SERIF else Typeface.create("sans-serif-medium", Typeface.NORMAL)

    // Top badge
    val badgeLabel = if (showIdentity && username.isNotBlank()) "Q&A · @$username" else "ANONYMOUS DROP"
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.androidBadgeText
        textSize = 36f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val badgeW = badgeTextPaint.measureText(badgeLabel) + 96f
    val badgeH = 88f
    val badgeLeft = (width - badgeW) / 2f
    val badgeTop = 360f
    val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.androidBadgeBg }
    canvas.drawRoundRect(RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH), 44f, 44f, badgeBgPaint)
    canvas.drawText(badgeLabel, width / 2f, badgeTop + 57f, badgeTextPaint)

    // Question card bubble
    val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.androidBubbleText
        textSize = 54f
        typeface = titleTypeface
    }
    val qWidth = width - 220
    val qLayout = StaticLayout.Builder.obtain(questionText, 0, questionText.length, qPaint, qWidth)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(10f, 1.1f)
        .build()

    val cardTop = 510f
    val cardPadV = 78f
    val cardHeight = qLayout.height + cardPadV * 2f
    val cardRect = RectF(70f, cardTop, width - 70f, cardTop + cardHeight)
    val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.androidBubbleBg
        if (template != CardTemplate.DARK) {
            setShadowLayer(28f, 0f, 14f, AndroidColor.argb(40, 0, 0, 0))
        }
    }
    canvas.drawRoundRect(cardRect, 56f, 56f, cardBgPaint)

    canvas.save()
    canvas.translate((width - qWidth) / 2f, cardTop + cardPadV)
    qLayout.draw(canvas)
    canvas.restore()

    // Response text
    val rPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.androidResponseText
        textSize = 68f
        typeface = bodyTypeface
    }
    val rWidth = width - 180
    val rLayout = StaticLayout.Builder.obtain(responseText, 0, responseText.length, rPaint, rWidth)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(14f, 1.15f)
        .build()
    canvas.save()
    canvas.translate((width - rWidth) / 2f, cardTop + cardHeight + 110f)
    rLayout.draw(canvas)
    canvas.restore()

    // Footer watermark
    if (showWatermark) {
        val footerText = if (showIdentity && username.isNotBlank()) {
            BrandConfig.buildWatermarkLabel(username)
        } else {
            "Ask me anything on ${BrandConfig.APP_NAME}"
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.androidMuted
            textSize = 36f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(footerText, width / 2f, height - 180f, footerPaint)
    }

    return bitmap
}

fun shareBitmapViaSheet(context: Context, bitmap: Bitmap, fileNamePrefix: String = "blaboo_card"): Boolean {
    return try {
        val dir = File(context.cacheDir, "cards").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Story Card"))
        true
    } catch (_: Exception) {
        false
    }
}

fun saveBitmapToGallery(context: Context, bitmap: Bitmap, displayName: String = "Blaboo_${System.currentTimeMillis()}.png"): Boolean {
    return try {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Blaboo")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    } catch (_: Exception) {
        false
    }
}

fun shareJsonExport(context: Context, jsonText: String): Boolean {
    return try {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "blaboo_export_${System.currentTimeMillis()}.json")
        file.writeText(jsonText, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Blaboo Data"))
        true
    } catch (_: Exception) {
        false
    }
}
