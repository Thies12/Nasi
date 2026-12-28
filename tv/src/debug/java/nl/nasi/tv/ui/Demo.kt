package nl.nasi.tv.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import nl.nasi.tv.Screen
import nl.nasi.tv.TvHub
import nl.nasi.tv.TvService
import nl.nasi.tv.TvUi

/**
 * Verzonnen inhoud voor schermafbeeldingen zonder telefoon (alleen testversie):
 * `--es demo idle|pair|music|paused|photo|nocover`.
 */
internal fun showDemo(context: Context, intent: Intent) {
    val kind = intent.getStringExtra("demo") ?: return
    val name = TvService.deviceName(context)
    val song = TvUi(
        screen = Screen.MUSIC, deviceName = name, title = "Zomeravond in de tuin", artist = "De Proefband",
        album = "Kleurenwaaier", cover = picture(), next = "Regen op zondag – De Proefband", playing = true,
        positionMs = 83_000, durationMs = 214_000, keepOn = true,
    )
    TvHub.ui.value = when (kind) {
        "music" -> song
        "paused" -> song.copy(playing = false, paused = true)
        "nocover" -> song.copy(cover = null)
        "photo" -> TvUi(screen = Screen.PHOTO, photo = picture(), keepOn = true)
        "pair" -> TvUi(screen = Screen.PAIR, code = "482915", deviceName = name)
        else -> TvUi(deviceName = name)
    }
}

private fun picture(): Bitmap {
    val bitmap = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(0xFFE8D3A2.toInt())
    for ((radius, color) in listOf(380f to 0xFFDF7216, 260f to 0xFFA34D1E, 135f to 0xFF452862)) {
        paint.color = color.toInt()
        canvas.drawCircle(450f, 560f, radius, paint)
    }
    paint.color = 0xFF143956.toInt()
    canvas.drawRect(0f, 560f, 900f, 900f, paint)
    return bitmap
}
