package uz.diyor.nokia

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** Nokia klaviaturasi — bitta View, Canvas bilan chiziladi (yengil). */
class KeypadView(ctx: Context, private val onKey: (String) -> Unit) : View(ctx) {

    private data class Key(val id: String, val r: RectF, val kind: Int) // 0 oddiy, 1 soft, 2 call, 3 end, 4 dpad-ok, 5 dpad-yo'nalish

    private val keys = ArrayList<Key>()
    private var dpad = RectF()
    private var pressed: String? = null
    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private val white = 0xFFF2F2F3.toInt()
    private val letters = arrayOf("", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz")

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        keys.clear()
        val gap = 12 * dp
        val top = 16 * dp
        val W = w.toFloat()
        val H = h.toFloat()
        // yuqori qism: soft/call | dpad | soft/end
        val colW = (W - 2 * gap) / 3.1f
        val midW = colW * 1.1f
        val navH = minOf(midW, (H - top) * 0.34f)
        val sideKeyH = (navH - gap) / 2
        val lx = 0f
        val mx = colW + gap
        val rx = mx + midW + gap
        keys += Key("ls", RectF(lx, top, lx + colW, top + sideKeyH), 1)
        keys += Key("call", RectF(lx, top + sideKeyH + gap, lx + colW, top + navH), 2)
        keys += Key("rs", RectF(rx, top, rx + colW, top + sideKeyH), 1)
        keys += Key("end", RectF(rx, top + sideKeyH + gap, rx + colW, top + navH), 3)
        val ds = minOf(navH, midW, 112 * dp)
        val dl = mx + (midW - ds) / 2
        val dt = top + (navH - ds) / 2
        dpad = RectF(dl, dt, dl + ds, dt + ds)
        val q = ds / 4
        keys += Key("ok", RectF(dl + q, dt + q, dl + 3 * q, dt + 3 * q), 4)
        keys += Key("up", RectF(dl + q, dt, dl + 3 * q, dt + q), 5)
        keys += Key("down", RectF(dl + q, dt + 3 * q, dl + 3 * q, dt + ds), 5)
        keys += Key("left", RectF(dl, dt + q, dl + q, dt + 3 * q), 5)
        keys += Key("right", RectF(dl + 3 * q, dt + q, dl + ds, dt + 3 * q), 5)
        // raqamlar 4x3
        val gt = top + navH + gap
        val gx = 12 * dp
        val gy = 10 * dp
        val kw = (W - 2 * gx) / 3
        val kh = (H - gt - 3 * gy) / 4
        val ids = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
        for (i in ids.indices) {
            val c = i % 3
            val r = i / 3
            val l = c * (kw + gx)
            val t = gt + r * (kh + gy)
            keys += Key(ids[i], RectF(l, t, l + kw, t + kh), 0)
        }
    }

    private fun keyBg(c: Canvas, r: RectF, rad: Float, on: Boolean) {
        // pastki soya
        p.shader = null
        p.color = 0xFF000000.toInt()
        c.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, rad, rad, p)
        if (on) {
            p.color = 0xFF2C2F35.toInt()
        } else {
            p.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFF24262B.toInt(), 0xFF17181B.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(r, rad, rad, p)
        p.shader = null
        // yuqori yorug' chiziq
        p.color = 0x1CFFFFFF
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp
        c.drawRoundRect(r.left + dp, r.top + dp / 2, r.right - dp, r.bottom, rad, rad, p)
        p.style = Paint.Style.FILL
    }

    private fun handset(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        // trubka: qalin yoy + ikki uchida quloq/og'iz qismi
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.2f
        p.strokeCap = Paint.Cap.ROUND
        val arc = RectF(cx - s * 0.5f, cy - s * 0.25f, cx + s * 0.5f, cy + s * 0.55f)
        c.drawArc(arc, 200f, 140f, false, p)
        p.style = Paint.Style.FILL
        p.strokeCap = Paint.Cap.BUTT
        val e = s * 0.22f
        c.drawRoundRect(cx - s * 0.55f, cy - s * 0.02f, cx - s * 0.55f + e * 1.3f, cy + e, e / 3, e / 3, p)
        c.drawRoundRect(cx + s * 0.55f - e * 1.3f, cy - s * 0.02f, cx + s * 0.55f, cy + e, e / 3, e / 3, p)
    }

    override fun onDraw(c: Canvas) {
        // dpad asosi
        keyBg(c, dpad, dpad.width() * 0.23f, false)
        for (k in keys) {
            val on = pressed == k.id
            when (k.kind) {
                0 -> {
                    keyBg(c, k.r, 16 * dp, on)
                    drawNumber(c, k)
                }
                1 -> {
                    keyBg(c, k.r, 16 * dp, on)
                    p.color = white
                    val w = k.r.width() * 0.4f
                    c.drawRoundRect(k.r.centerX() - w / 2, k.r.centerY() - 1.5f * dp, k.r.centerX() + w / 2, k.r.centerY() + 1.5f * dp, dp, dp, p)
                }
                2 -> { keyBg(c, k.r, 16 * dp, on); handset(c, k.r.centerX(), k.r.centerY() - 3 * dp, 30 * dp, 0xFF33C759.toInt()) }
                3 -> { keyBg(c, k.r, 16 * dp, on); handset(c, k.r.centerX(), k.r.centerY() - 3 * dp, 30 * dp, 0xFFFF3B30.toInt()) }
                4 -> {
                    if (on) { p.color = 0x14FFFFFF; c.drawRoundRect(k.r, 16 * dp, 16 * dp, p) }
                    p.color = white
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 3 * dp
                    c.drawRoundRect(k.r, 16 * dp, 16 * dp, p)
                    p.style = Paint.Style.FILL
                }
                5 -> if (on) { p.color = 0x10FFFFFF; c.drawRoundRect(k.r, 10 * dp, 10 * dp, p) }
            }
        }
    }

    private fun drawNumber(c: Canvas, k: Key) {
        val big = minOf(26 * dp, k.r.height() * 0.5f)
        val small = big * 0.52f
        val idx = "123456789".indexOf(k.id)
        val lt = if (idx >= 0) letters[idx] else ""
        p.color = white
        p.textAlign = Paint.Align.LEFT
        p.textSize = big
        val dw = p.measureText(k.id)
        p.textSize = small
        val lw = if (lt.isNotEmpty()) p.measureText(lt) + 3 * dp else 0f
        val iconW = if (k.id == "*" || k.id == "0") small + 6 * dp else 0f
        val total = dw + lw + iconW
        var x = k.r.centerX() - total / 2
        p.textSize = big
        val base = k.r.centerY() - (p.ascent() + p.descent()) / 2
        val rightCol = idx % 3 == 2 && idx >= 0
        if (rightCol) {
            p.textSize = small; c.drawText(lt, x, base, p); x += lw
            p.textSize = big; c.drawText(k.id, x, base, p)
        } else {
            p.textSize = big; c.drawText(k.id, x, base, p); x += dw
            if (lt.isNotEmpty()) { p.textSize = small; c.drawText(lt, x + 3 * dp, base, p) }
            if (k.id == "*") lock(c, x + 6 * dp, k.r.centerY(), small)
            if (k.id == "0") torch(c, x + 6 * dp, k.r.centerY(), small)
        }
    }

    private fun lock(c: Canvas, x: Float, cy: Float, s: Float) {
        p.color = white
        c.drawRect(x, cy - s * 0.1f, x + s * 0.8f, cy + s * 0.5f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.14f
        c.drawArc(RectF(x + s * 0.15f, cy - s * 0.55f, x + s * 0.65f, cy + s * 0.05f), 180f, 180f, false, p)
        p.style = Paint.Style.FILL
    }

    private fun torch(c: Canvas, x: Float, cy: Float, s: Float) {
        p.color = white
        val path = Path()
        path.moveTo(x, cy - s * 0.5f)
        path.lineTo(x + s * 0.8f, cy - s * 0.5f)
        path.lineTo(x + s * 0.55f, cy)
        path.lineTo(x + s * 0.55f, cy + s * 0.5f)
        path.lineTo(x + s * 0.25f, cy + s * 0.5f)
        path.lineTo(x + s * 0.25f, cy)
        path.close()
        c.drawPath(path, p)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // dpad ichida yo'nalishlar avval tekshiriladi
                val k = keys.firstOrNull { it.r.contains(e.x, e.y) }
                if (k != null) {
                    pressed = k.id
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    invalidate()
                    onKey(k.id)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pressed != null) { pressed = null; invalidate() }
            }
        }
        return true
    }
}
