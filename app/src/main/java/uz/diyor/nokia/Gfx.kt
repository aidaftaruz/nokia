package uz.diyor.nokia

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** LCD ekraniga chizish uchun yordamchi: matn, to'rtburchak, piksel ikonka. */
class Gfx(
    val c: Canvas,
    val w: Float,
    val h: Float,
    val u: Float,          // asosiy o'lcham birligi (~ 1 qator matn balandligi)
    val ink: Int,
    val bg: Int,
    val mid: Int,
    private val tf: Typeface,
) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf }
    val pad = u * 0.45f

    fun tw(s: String, size: Float): Float {
        p.textSize = size
        return p.measureText(s)
    }

    /** Matn. y — matn o'rtasi (vertikal markaz). align: -1 chap, 0 markaz, 1 o'ng */
    fun text(s: String, x: Float, y: Float, size: Float, align: Int = 0, color: Int = ink, bold: Boolean = true) {
        p.textSize = size
        p.color = color
        p.style = Paint.Style.FILL
        p.textAlign = when (align) { -1 -> Paint.Align.LEFT; 1 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
        val base = y - (p.ascent() + p.descent()) / 2f
        // VT323 ingichka — biroz qalinlashtiramiz (haqiqiy Nokia shriftiga yaqin)
        if (bold) {
            p.style = Paint.Style.FILL_AND_STROKE
            p.strokeWidth = size * 0.035f
        }
        c.drawText(s, x, base, p)
        p.style = Paint.Style.FILL
        p.strokeWidth = 0f
    }

    fun fill(l: Float, t: Float, r: Float, b: Float, color: Int = ink) {
        p.color = color
        p.style = Paint.Style.FILL
        c.drawRect(l, t, r, b, p)
    }

    fun stroke(l: Float, t: Float, r: Float, b: Float, sw: Float, color: Int = ink) {
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = sw
        c.drawRect(l + sw / 2, t + sw / 2, r - sw / 2, b - sw / 2, p)
        p.style = Paint.Style.FILL
    }

    fun poly(color: Int, vararg pts: Float) {
        val path = Path()
        path.moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) { path.lineTo(pts[i], pts[i + 1]); i += 2 }
        path.close()
        p.color = color
        p.style = Paint.Style.FILL
        c.drawPath(path, p)
    }

    /** Piksel ikonka: '#' bo'yalgan katak. */
    fun icon(rows: Array<String>, x: Float, y: Float, size: Float, color: Int = ink) {
        val n = rows.size
        val cell = size / n
        p.color = color
        p.style = Paint.Style.FILL
        for (r in rows.indices) {
            val row = rows[r]
            for (col in row.indices) {
                if (row[col] == '#') {
                    c.drawRect(x + col * cell, y + r * cell, x + (col + 1) * cell + 0.5f, y + (r + 1) * cell + 0.5f, p)
                }
            }
        }
    }

    /** Sarlavha: markazda matn + ostida chiziq. Pastki y ni qaytaradi. */
    fun title(s: String, top: Float): Float {
        val size = u * 1.05f
        text(s, w / 2, top + size * 0.55f, size)
        val ly = top + size * 1.15f
        fill(pad, ly, w - pad, ly + u * 0.09f)
        return ly + u * 0.25f
    }

    /** Ro'yxat. Tanlangan qator teskari rangda. */
    fun list(items: List<String>, sel: Int, top: Float, bottom: Float, numbers: Boolean = true, letterBox: Boolean = false) {
        val rowH = u * 1.15f
        val vis = maxOf(1, ((bottom - top) / rowH).toInt())
        val start = maxOf(0, minOf(sel - vis / 2, items.size - vis))
        for (i in 0 until minOf(vis, items.size - start)) {
            val idx = start + i
            val y = top + i * rowH
            val on = idx == sel
            if (on) fill(pad, y, w - pad, y + rowH)
            val col = if (on) bg else ink
            var x = pad * 2
            val s = u * 0.95f
            if (letterBox) {
                val b = rowH * 0.72f
                val bt = y + (rowH - b) / 2
                stroke(x, bt, x + b, bt + b, u * 0.08f, col)
                text(items[idx].take(1).uppercase(), x + b / 2, y + rowH / 2, s * 0.8f, 0, col)
                x += b + u * 0.35f
            }
            text(ellipsize(items[idx], s, w - x - pad * 4), x, y + rowH / 2, s, -1, col)
            if (numbers) text("${idx + 1}", w - pad * 2, y + rowH / 2, s * 0.8f, 1, col)
            else if (on) text("›", w - pad * 2, y + rowH / 2, s, 1, col)
        }
    }

    fun ellipsize(s: String, size: Float, max: Float): String {
        if (tw(s, size) <= max) return s
        var t = s
        while (t.length > 1 && tw("$t…", size) > max) t = t.dropLast(1)
        return "$t…"
    }

    fun note(s: String, bottom: Float) {
        text(s, w / 2, bottom - u * 0.45f, u * 0.7f, 0, mid, bold = false)
    }

    fun roundRect(r: RectF, rad: Float, color: Int) {
        p.color = color
        p.style = Paint.Style.FILL
        c.drawRoundRect(r, rad, rad, p)
    }
}

/** 12x12 piksel ikonkalar */
object Icons {
    val APPS = arrayOf(
        "............",
        ".####..####.",
        ".####..####.",
        ".####..####.",
        ".####..####.",
        "............",
        "............",
        ".####..####.",
        ".####..####.",
        ".####..####.",
        ".####..####.",
        "............")
    val PHONE = arrayOf(
        "............",
        "..########..",
        ".##########.",
        "###......###",
        "###......###",
        "....####....",
        "...######...",
        "..###..###..",
        "..##....##..",
        "..###..###..",
        "..########..",
        "............")
    val MSG = arrayOf(
        "............",
        "############",
        "##........##",
        "#.#......#.#",
        "#..#....#..#",
        "#...#..#...#",
        "#....##....#",
        "#..........#",
        "#..........#",
        "############",
        "............",
        "............")
    val CAMERA = arrayOf(
        "............",
        "....####....",
        "############",
        "#....##....#",
        "#...#..#...#",
        "#..#....#..#",
        "#..#....#..#",
        "#...#..#...#",
        "#....##....#",
        "############",
        "............",
        "............")
    val SUN = arrayOf(
        ".....##.....",
        ".#...##...#.",
        "..#......#..",
        "....####....",
        "...######...",
        "##.######.##",
        "##.######.##",
        "...######...",
        "....####....",
        "..#......#..",
        ".#...##...#.",
        ".....##.....")
    val MOON = arrayOf(
        "....####....",
        "..####......",
        ".###........",
        ".###........",
        "###.........",
        "###.........",
        "###.........",
        "###.........",
        ".###.......#",
        ".####....###",
        "..########..",
        "....####....")
    val CLOUD = arrayOf(
        "............",
        "............",
        "....####....",
        "...######...",
        "..########..",
        ".##########.",
        "############",
        "############",
        ".##########.",
        "............",
        "............",
        "............")
    val PARTLY = arrayOf(
        "..#.........",
        "#.#.#.......",
        ".###........",
        "##.##.......",
        ".###.####...",
        "#.#.######..",
        "...########.",
        "..##########",
        "..##########",
        "...########.",
        "............",
        "............")
    val RAIN = arrayOf(
        "....####....",
        "...######...",
        "..########..",
        ".##########.",
        "############",
        ".##########.",
        "............",
        "..#...#...#.",
        ".#...#...#..",
        "............",
        "..#...#...#.",
        ".#...#...#..")
    val SNOW = arrayOf(
        "....####....",
        "...######...",
        "..########..",
        ".##########.",
        "############",
        ".##########.",
        "............",
        ".#...#...#..",
        "###.###.###.",
        ".#...#...#..",
        "............",
        "............")
    val STORM = arrayOf(
        "....####....",
        "...######...",
        "..########..",
        ".##########.",
        "############",
        ".####..####.",
        ".....##.....",
        "....##......",
        "...######...",
        "......##....",
        ".....##.....",
        "....#.......")
    val SNAKE = arrayOf(
        "............",
        "........###.",
        "........#.#.",
        "........###.",
        "........#...",
        ".#####..#...",
        ".#...#..#...",
        ".#...####...",
        ".#..........",
        ".#######....",
        "............",
        "............")
    val WATCH = arrayOf(
        "....####....",
        ".....##.....",
        "...######...",
        "..#......#..",
        ".#...#....#.",
        ".#...#....#.",
        ".#...###..#.",
        ".#........#.",
        "..#......#..",
        "...######...",
        "............",
        "............")
    val CALC = arrayOf(
        ".##########.",
        ".#........#.",
        ".#.######.#.",
        ".#........#.",
        ".#.##.##..#.",
        ".#.##.##..#.",
        ".#........#.",
        ".#.##.##..#.",
        ".#.##.##..#.",
        ".#........#.",
        ".##########.",
        "............")
    val SETTINGS = arrayOf(
        ".....##.....",
        "..#.####.#..",
        ".##########.",
        "..###..###..",
        ".###....###.",
        "####....####",
        "####....####",
        ".###....###.",
        "..###..###..",
        ".##########.",
        "..#.####.#..",
        ".....##.....")
    val ANTENNA = arrayOf(
        "#######",
        ".#####.",
        "..###..",
        "...#...",
        "...#...",
        "...#...",
        "...#...")
    val WIFI = arrayOf(
        "..######..",
        ".##....##.",
        "##..##..##",
        "..##..##..",
        ".#......#.",
        "....##....",
        "....##....",
        "..........",
        "..........",
        "..........")
}
