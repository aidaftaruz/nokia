package uz.diyor.nokia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View

/** Sariq LCD ekran. Ichidagini Phone chizadi. */
class LcdView(ctx: Context, private val tf: Typeface, private val phone: () -> Phone?) : View(ctx) {
    private val dp = resources.displayMetrics.density
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scan: Paint
    private val clip = android.graphics.Path()

    init {
        // LCD piksel to'ri effekti — juda yengil, takrorlanadigan kichik bitmap
        val s = maxOf(3, (dp * 1.2f).toInt())
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        for (i in 0 until s) { bmp.setPixel(i, s - 1, 0x0D000000); bmp.setPixel(s - 1, i, 0x0D000000) }
        scan = Paint().apply { shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }

    override fun onDraw(c: Canvas) {
        val ph = phone() ?: return
        val t = ph.theme()
        val W = width.toFloat()
        val H = height.toFloat()
        val rad = 10 * dp
        clip.reset()
        clip.addRoundRect(RectF(0f, 0f, W, H), rad, rad, android.graphics.Path.Direction.CW)
        c.save()
        c.clipPath(clip)
        bgPaint.color = t[0]
        c.drawRect(0f, 0f, W, H, bgPaint)
        val u = minOf(W / 15.5f, H / 15f)
        val g = Gfx(c, W, H, u, t[1], t[0], t[2], tf)
        ph.draw(g)
        c.drawRect(0f, 0f, W, H, scan)
        c.restore()
        // ichki soya ramkasi
        bgPaint.style = Paint.Style.STROKE
        bgPaint.strokeWidth = 3 * dp
        bgPaint.color = 0x66000000
        c.drawRoundRect(1.5f * dp, 1.5f * dp, W - 1.5f * dp, H - 1.5f * dp, rad, rad, bgPaint)
        bgPaint.style = Paint.Style.FILL
    }
}
