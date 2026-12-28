package nl.nasi.app.cast

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import nl.nasi.app.ui.rack.SKEW
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.Tint
import java.io.ByteArrayOutputStream

private const val SIZE = 1080
private const val QUALITY = 88

/** Dezelfde glans als de schijf in de app. */
private val SHINE_COLORS = intArrayOf(
    0xFFE6E6E2.toInt(), 0xFFCFD6DC.toInt(), 0xFFE9D3C0.toInt(), 0xFFD8DCDC.toInt(), 0xFFEFEFEC.toInt(),
    0xFFC9CED0.toInt(), 0xFFCBDBE2.toInt(), 0xFFDFCBD6.toInt(), 0xFFDCDEDA.toInt(), 0xFFF1F1EE.toInt(),
    0xFFE6E6E2.toInt(),
)
private val SHINE_STOPS = floatArrayOf(0f, 0.08f, 0.14f, 0.2f, 0.34f, 0.48f, 0.58f, 0.64f, 0.72f, 0.84f, 1f)

/** Wat op het doosje staat als het nummer geen hoes heeft. */
class CaseText(val big: String, val small: String, val bigFont: Typeface, val smallFont: Typeface)

/** Het cd-beeld van de app als JPEG, voor de standaardontvanger. [cover] wordt hier niet opgeruimd. */
fun tvArtJpeg(tint: Tint, cover: Bitmap?, text: CaseText): ByteArray {
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    try {
        drawScene(Canvas(bitmap), tint, cover, text)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }.toByteArray()
    } finally {
        bitmap.recycle()
    }
}

private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color }

private fun stroke(color: Int, width: Float) = fill(color).also {
    it.style = Paint.Style.STROKE
    it.strokeWidth = width
}

private fun alpha(color: Int, alpha: Float): Int = (color and 0xFFFFFF) or ((alpha * 255).toInt() shl 24)

private fun drawScene(canvas: Canvas, tint: Tint, cover: Bitmap?, text: CaseText) {
    val at = tvArtGeometry(SIZE)
    canvas.drawColor(tint.base.toArgb())
    canvas.translate(at.left, at.top)
    canvas.skew(0f, SKEW)
    drawShadow(canvas, at.width)
    drawDisc(canvas, at, tint.base.toArgb())
    drawSpine(canvas, at, tint.second.toArgb())
    drawFront(canvas, at, tint, cover, text)
    drawHinge(canvas, at)
    drawGloss(canvas, at.width)
}

/** Zachte schaduw uit doorzichtige lagen, zoals in de bak. */
private fun drawShadow(canvas: Canvas, width: Float) {
    val layers = 24
    val reach = width * 0.07f
    val paint = fill(alpha(0, 0.36f / layers))
    for (layer in 1..layers) {
        val grow = reach * layer / layers
        val down = reach * 0.4f
        canvas.drawRoundRect(RectF(-grow, down - grow, width + grow, width + down + grow), grow, grow, paint)
    }
}

private fun drawDisc(canvas: Canvas, at: TvArtGeometry, label: Int) {
    val x = at.discCenterX
    val y = at.width / 2
    val radius = at.discRadius
    val shine = fill(Retro.Ink.toArgb()).also { it.shader = SweepGradient(x, y, SHINE_COLORS, SHINE_STOPS) }
    canvas.save()
    canvas.rotate(90f, x, y)
    canvas.drawCircle(x, y, radius, shine)
    canvas.restore()
    canvas.drawCircle(x, y, radius, stroke(alpha(Retro.Ink.toArgb(), 0.25f), 3f))
    canvas.drawCircle(x, y, radius * 0.24f, fill(0xFFCFD0CC.toInt()))
    canvas.drawCircle(x, y, radius * 0.09f, fill(label))
    canvas.drawCircle(x, y, radius * 0.063f, fill(0xFFF0F0EC.toInt()))
}

private fun drawSpine(canvas: Canvas, at: TvArtGeometry, color: Int) {
    val depth = at.spine
    val path = Path().apply {
        moveTo(0f, 0f)
        lineTo(-depth, -depth * 0.5f)
        lineTo(-depth, at.width - depth * 0.5f)
        lineTo(0f, at.width)
        close()
    }
    canvas.drawPath(path, fill(color))
    canvas.drawPath(path, stroke(alpha(-1, 0.6f), 3f))
}

private fun drawFront(canvas: Canvas, at: TvArtGeometry, tint: Tint, cover: Bitmap?, text: CaseText) {
    val front = RectF(0f, 0f, at.width, at.width)
    canvas.drawRect(front, fill(tint.base.toArgb()))
    if (cover == null) return drawText(canvas, at, tint.on.toArgb(), text)
    // Midden uitsnijden tot een vierkant.
    val side = minOf(cover.width, cover.height)
    val x = (cover.width - side) / 2
    val y = (cover.height - side) / 2
    val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(cover, Rect(x, y, x + side, y + side), front, smooth)
}

/** Artiest groot, album eronder klein. */
private fun drawText(canvas: Canvas, at: TvArtGeometry, color: Int, text: CaseText) {
    val pad = at.width * 0.08f
    val room = (at.width - at.spine - pad * 2).toInt()
    val big = layout(text.big, text.bigFont, at.width * 0.11f, color, room, 3)
    val small = layout(text.small, text.smallFont, at.width * 0.065f, color, room, 2)
    canvas.save()
    canvas.translate(at.spine + pad, (at.width - big.height - small.height - pad / 2) / 2)
    big.draw(canvas)
    canvas.translate(0f, big.height + pad / 2)
    small.draw(canvas)
    canvas.restore()
}

private fun layout(text: String, font: Typeface, size: Float, color: Int, width: Int, lines: Int): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).also {
        it.typeface = font
        it.textSize = size
        it.color = color
    }
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(lines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
}

private fun drawHinge(canvas: Canvas, at: TvArtGeometry) {
    val width = at.spine
    canvas.drawRect(0f, 0f, width, at.width, fill(Retro.Ink.toArgb()))
    val rib = stroke(alpha(Retro.Cream.toArgb(), 0.45f), 4f)
    for (place in listOf(0.12f, 0.17f, 0.22f, 0.78f, 0.83f, 0.88f)) {
        val y = at.width * place
        canvas.drawLine(width * 0.2f, y, width * 0.8f, y, rib)
    }
}

private fun drawGloss(canvas: Canvas, width: Float) {
    val glow = fill(-1).also {
        it.shader = LinearGradient(0f, 0f, width * 0.45f, width * 0.45f, alpha(-1, 0.28f), alpha(-1, 0f), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, width, width, glow)
    canvas.drawRoundRect(RectF(0f, 0f, width, width), 8f, 8f, stroke(alpha(-1, 0.45f), 3f))
}
