package uz.diyor.nokia

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import java.util.Calendar
import kotlin.math.ceil

/** Butun "telefon" mantig'i: ekranlar, tugmalar, holat. */
class Phone(private val act: MainActivity, private val redraw: () -> Unit) {

    private val prefs = act.getSharedPreferences("nokia", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    val weather = Weather(act)

    // ---- holat ----
    var battery = 70
    var wifi = false
    private var themeIdx = prefs.getInt("theme", 0)
    private var sound = prefs.getBoolean("sound", true)

    private val themes = arrayOf(
        intArrayOf(0xFFCDC842.toInt(), 0xFF111204.toInt(), 0xFF8F8B2C.toInt()), // sariq
        intArrayOf(0xFFBCC4BB.toInt(), 0xFF101310.toInt(), 0xFF7C847B.toInt()), // klassik
        intArrayOf(0xFF9BBC0F.toInt(), 0xFF0F380F.toInt(), 0xFF6F8C13.toInt()), // yashil
        intArrayOf(0xFF9CC3E4.toInt(), 0xFF0B2440.toInt(), 0xFF5F88AD.toInt()), // ko'k
        intArrayOf(0xFFF0B13C.toInt(), 0xFF2A1400.toInt(), 0xFFB97A1C.toInt()), // amber
    )
    private val themeNames = arrayOf("Sariq", "Klassik", "Yashil", "Ko'k", "Amber")
    fun theme(): IntArray = themes[themeIdx]

    private val version: String = runCatching { act.packageManager.getPackageInfo(act.packageName, 0).versionName ?: "?" }.getOrDefault("?")
    private var cur: Scr = Home()
    private val tone = runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_SYSTEM, 35) }.getOrNull()

    fun draw(g: Gfx) {
        val sh = g.u * 1.35f
        val top = g.pad * 0.6f
        val bottom = g.h - sh
        cur.draw(g, top, bottom)
        val s = cur.soft()
        val y = g.h - sh / 2
        val sz = g.u * 1.05f
        g.text(s[0], g.pad * 1.3f, y, sz, -1)
        if (s[1].isNotEmpty()) {
            g.text(s[1], g.w / 2, y, sz, 0)
            g.p.color = g.mid
            g.c.drawCircle(g.w / 2, y - g.u * 0.72f, g.u * 0.09f, g.p)
        }
        g.text(s[2], g.w - g.pad * 1.3f, y, sz, 1)
    }

    fun key(k: String) {
        if (sound) tone?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 35)
        if (k == "end") { go(Home()); return }
        cur.key(k)
        redraw()
    }

    fun go(s: Scr) {
        cur.leave()
        handler.removeCallbacksAndMessages(null)
        cur = s
        s.enter()
        redraw()
    }

    fun goHome() = go(Home())
    fun onResume() { cur.enter(); weather.refreshIfOld { handler.post { redraw() } } }
    fun onPause() { handler.removeCallbacksAndMessages(null); cur.leave() }

    private fun loop(ms: Long, f: () -> Unit) {
        val r = object : Runnable {
            override fun run() { f(); handler.postDelayed(this, ms) }
        }
        handler.postDelayed(r, ms)
    }

    private fun launch(i: Intent) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            act.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(act, "Ochib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pad2(n: Int) = if (n < 10) "0$n" else "$n"

    // =================== EKRANLAR ===================
    abstract inner class Scr {
        open fun soft() = arrayOf("", "", "Orqa")
        abstract fun draw(g: Gfx, top: Float, bottom: Float)
        abstract fun key(k: String)
        open fun enter() {}
        open fun leave() {}
    }

    /** Oddiy ro'yxat ekrani */
    open inner class ListScr(
        private val title: String,
        private val items: () -> List<String>,
        private val back: () -> Unit,
        private val pick: (Int) -> Unit,
    ) : Scr() {
        var idx = 0
        override fun soft() = arrayOf("Tanla", "", "Orqa")
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val y = g.title(title, top)
            g.list(items(), idx, y, bottom)
        }
        override fun key(k: String) {
            val n = items().size
            when {
                k == "down" -> idx = (idx + 1) % n
                k == "up" -> idx = (idx + n - 1) % n
                k == "ok" || k == "ls" -> pick(idx)
                k == "rs" -> back()
                k.length == 1 && k[0] in '1'..'9' && k[0] - '1' < n -> pick(k[0] - '1')
            }
        }
    }

    // ---------- Bosh ekran ----------
    inner class Home : Scr() {
        override fun soft() = arrayOf("Go to", "Menu", "Setting")
        override fun enter() {
            loop(10_000) { redraw() }
        }

        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val u = g.u
            val sy = top + u * 0.15f
            // antenna + 5 ustun
            g.icon(Icons.ANTENNA, g.pad, sy, u * 0.75f)
            var x = g.pad + u * 0.85f
            for (i in 0 until 5) {
                val bh = u * (0.2f + i * 0.14f)
                g.fill(x, sy + u * 0.78f - bh, x + u * 0.18f, sy + u * 0.78f)
                x += u * 0.26f
            }
            // batareya
            val bw = u * 1.25f
            val bh = u * 0.62f
            val br = g.w - g.pad
            val bl = br - bw
            val bt = sy + u * 0.12f
            g.stroke(bl, bt, br, bt + bh, u * 0.08f)
            g.fill(bl - u * 0.12f, bt + bh * 0.28f, bl, bt + bh * 0.72f)
            val segs = maxOf(1, minOf(4, ceil(battery / 25.0).toInt()))
            val sw = (bw - u * 0.2f - u * 0.05f * 3) / 4
            for (i in 0 until segs) {
                val r = br - u * 0.1f - i * (sw + u * 0.05f)
                g.fill(r - sw, bt + u * 0.14f, r, bt + bh - u * 0.14f)
            }
            if (wifi) g.icon(Icons.WIFI, bl - u * 0.12f - u * 0.16f - u * 0.8f, sy + u * 0.05f, u * 0.8f)

            // sana
            val cal = Calendar.getInstance()
            val days = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            val mons = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val date = "${days[cal.get(Calendar.DAY_OF_WEEK) - 1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${mons[cal.get(Calendar.MONTH)]}"
            val dy = top + (bottom - top) * 0.36f
            g.text(date, g.w / 2, dy, u * 1.05f)

            // ob-havo qatori
            val wt = weather.nowTemp
            if (wt != null) {
                val s = "${Weather.deg(wt)} ${weather.city}"
                val sz = u * 0.8f
                val iw = u * 0.75f
                val tw = g.tw(s, sz)
                val sx = g.w / 2 - (iw + u * 0.25f + tw) / 2
                val wy = dy + u * 1.15f
                g.icon(Weather.icon(weather.nowCode, weather.isDay), sx, wy - iw / 2, iw)
                g.text(s, sx + iw + u * 0.25f, wy, sz, -1)
            }

            // chiziq + qiya qora tasma + soat
            val bandH = u * 1.45f
            val bandB = bottom - u * 0.4f - (bottom - top) * 0.05f
            val bandT = bandB - bandH
            val time = "${pad2(cal.get(Calendar.HOUR_OF_DAY))}:${pad2(cal.get(Calendar.MINUTE))}"
            val ts = u * 1.3f
            val tw = g.tw(time, ts)
            val slant = bandH * 0.83f
            val padL = bandH * 1.22f
            val padR = u * 0.55f
            val left = g.w - (tw + padL + padR)
            g.fill(0f, bandT, left + slant, bandT + u * 0.12f)
            g.poly(g.ink, left, bandT, g.w, bandT, g.w, bandB, left + slant, bandB)
            g.text(time, left + padL, bandT + bandH / 2, ts, -1, g.bg)
        }

        private var num = ""
        override fun key(k: String) {
            when {
                k == "ok" -> go(Menu())
                k == "ls" -> go(GoTo())
                k == "rs" -> go(SettingsScr())
                k == "call" -> go(Contacts())
                k.length == 1 && (k[0].isDigit() || k == "*" || k == "#") -> go(Dial(k))
                k == "up" -> go(Apps())
                k == "down" -> go(WeatherScr())
            }
        }
    }

    // ---------- Menyu (3x3) ----------
    private data class Item(val name: String, val icon: Array<String>, val open: () -> Unit)

    private val menuItems: List<Item> by lazy {
        listOf(
            Item("Ilovalar", Icons.APPS) { go(Apps()) },
            Item("Kontaktlar", Icons.PHONE) { go(Contacts()) },
            Item("Xabarlar", Icons.MSG) { launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)) },
            Item("Kamera", Icons.CAMERA) { launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) },
            Item("Ob-havo", Icons.CLOUD) { go(WeatherScr()) },
            Item("Snake", Icons.SNAKE) { go(Snake()) },
            Item("Sekundomer", Icons.WATCH) { go(Watch()) },
            Item("Kalkulyator", Icons.CALC) { go(Calc()) },
            Item("Sozlama", Icons.SETTINGS) { go(SettingsScr()) },
        )
    }

    inner class Menu(private var idx: Int = 0) : Scr() {
        override fun soft() = arrayOf("Tanla", "", "Orqa")
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val y0 = g.title(menuItems[idx].name, top)
            val cw = (g.w - g.pad * 2) / 3
            val ch = (bottom - y0 - g.pad * 0.3f) / 3
            for (i in menuItems.indices) {
                val l = g.pad + (i % 3) * cw
                val t = y0 + (i / 3) * ch
                if (i == idx) g.stroke(l + 2, t + 2, l + cw - 2, t + ch - 2, g.u * 0.1f)
                val isz = minOf(cw, ch) * 0.5f
                g.icon(menuItems[i].icon, l + (cw - isz) / 2, t + ch * 0.1f, isz)
                g.text(g.ellipsize(menuItems[i].name, g.u * 0.72f, cw - 6), l + cw / 2, t + ch * 0.8f, g.u * 0.72f, 0, g.ink, false)
            }
        }
        override fun key(k: String) {
            val n = menuItems.size
            when {
                k == "right" -> idx = (idx + 1) % n
                k == "left" -> idx = (idx + n - 1) % n
                k == "down" -> idx = (idx + 3) % n
                k == "up" -> idx = (idx + n - 3) % n
                k == "ok" || k == "ls" -> menuItems[idx].open()
                k == "rs" -> goHome()
                k.length == 1 && k[0] in '1'..'9' -> menuItems[k[0] - '1'].open()
            }
        }
    }

    inner class GoTo : ListScr("Go to",
        { listOf("Ilovalar", "Ob-havo", "Snake", "Sekundomer", "Sozlama") },
        { goHome() },
        { i -> when (i) { 0 -> go(Apps()); 1 -> go(WeatherScr()); 2 -> go(Snake()); 3 -> go(Watch()); else -> go(SettingsScr()) } })

    // ---------- Ilovalar (haqiqiy, T9 qidiruv bilan) ----------
    data class App(val label: String, val pkg: String, val cls: String, val t9: String)

    @Volatile private var apps: List<App>? = null

    fun loadApps() {
        Thread {
            val pm = act.packageManager
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(i, 0)
                .filter { it.activityInfo.packageName != act.packageName }
                .map {
                    val l = it.loadLabel(pm).toString().trim()
                    App(l, it.activityInfo.packageName, it.activityInfo.name, t9(l))
                }
                .sortedBy { it.label.lowercase() }
            apps = list
            handler.post { redraw() }
        }.start()
    }

    private fun t9(s: String): String {
        val map = "22233344455566677778889999"
        val sb = StringBuilder()
        for (ch in s.lowercase()) {
            if (ch in 'a'..'z') sb.append(map[ch - 'a'])
            else if (ch.isDigit()) sb.append(ch)
        }
        return sb.toString()
    }

    inner class Apps : Scr() {
        private var q = ""
        private var idx = 0
        private fun list() = (apps ?: emptyList()).filter { it.t9.startsWith(q) }
        override fun soft() = arrayOf("Ochish", "", if (q.isEmpty()) "Orqa" else "Tozala")
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val a = apps
            val l = list()
            val y = g.title(if (q.isNotEmpty()) "Qidiruv: $q" else "Ilovalar (${a?.size ?: 0})", top)
            when {
                a == null -> g.text("Yuklanmoqda...", g.w / 2, (y + bottom) / 2, g.u)
                l.isEmpty() -> g.text("Topilmadi", g.w / 2, (y + bottom) / 2, g.u)
                else -> g.list(l.map { it.label }, minOf(idx, l.size - 1), y, bottom - g.u * 0.9f, numbers = false, letterBox = true)
            }
            if (q.isEmpty()) g.note("raqam bilan qidiring: 8-3-5 = Tel…", bottom)
        }
        override fun key(k: String) {
            val l = list()
            when {
                k == "down" && l.isNotEmpty() -> idx = (idx + 1) % l.size
                k == "up" && l.isNotEmpty() -> idx = (idx + l.size - 1) % l.size
                k.length == 1 && k[0] in '2'..'9' -> { q += k; idx = 0 }
                k == "rs" -> if (q.isNotEmpty()) { q = q.dropLast(1); idx = 0 } else go(Menu(0))
                (k == "ok" || k == "ls") && l.isNotEmpty() -> {
                    val app = l[minOf(idx, l.size - 1)]
                    launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(ComponentName(app.pkg, app.cls))
                        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                }
            }
        }
    }

    // ---------- Kontaktlar (telefondagi haqiqiy kontaktlar, to'g'ridan-to'g'ri qo'ng'iroq) ----------
    data class Contact(val name: String, val number: String, val t9: String, val digits: String)

    @Volatile private var contacts: List<Contact>? = null

    fun loadContacts() {
        Thread {
            val list = ArrayList<Contact>()
            val seen = HashSet<String>()
            try {
                val cr = act.contentResolver
                val ph = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                val cols = arrayOf(
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                )
                cr.query(ph, cols, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val name = (c.getString(0) ?: "").trim()
                        val num = (c.getString(1) ?: "").trim()
                        val digits = num.filter { it.isDigit() }
                        if (num.isEmpty() || !seen.add(name + "|" + digits.takeLast(9))) continue
                        list.add(Contact(name.ifEmpty { num }, num, t9(name), digits))
                    }
                }
            } catch (e: Exception) {
            }
            contacts = list.sortedBy { it.name.lowercase() }
            handler.post { redraw() }
        }.start()
    }

    inner class Contacts : Scr() {
        private var q = ""
        private var idx = 0
        private fun list() = (contacts ?: emptyList()).filter { q.isEmpty() || it.t9.startsWith(q) || it.digits.contains(q) }
        private var asked = false
        override fun enter() {
            // ruxsat oynasi yopilganda onResume yana enter() chaqiradi — qayta-qayta so'ramaslik uchun
            if (act.has(android.Manifest.permission.READ_CONTACTS)) loadContacts()
            else if (!asked) { asked = true; act.withPerm(android.Manifest.permission.READ_CONTACTS) { loadContacts() } }
        }
        override fun soft() = arrayOf("Chaqir", "", if (q.isEmpty()) "Orqa" else "Tozala")
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val all = contacts
            val l = list()
            val y = g.title(if (q.isNotEmpty()) "Qidiruv: $q" else "Kontaktlar (${all?.size ?: 0})", top)
            when {
                all == null -> g.text("Yuklanmoqda...", g.w / 2, (y + bottom) / 2, g.u)
                l.isEmpty() && q.isNotEmpty() -> {
                    g.text(q, g.w / 2, (y + bottom) / 2 - g.u * 0.6f, g.u * 1.6f)
                    g.text("Yashil tugma — qo'ng'iroq", g.w / 2, (y + bottom) / 2 + g.u * 0.9f, g.u * 0.8f, 0, g.ink, false)
                }
                l.isEmpty() -> g.text("Kontakt yo'q", g.w / 2, (y + bottom) / 2, g.u)
                else -> {
                    val i = minOf(idx, l.size - 1)
                    g.list(l.map { it.name }, i, y, bottom - g.u * 0.9f, numbers = false, letterBox = true)
                    g.note(l[i].number, bottom)
                }
            }
        }
        override fun key(k: String) {
            val l = list()
            when {
                k == "down" && l.isNotEmpty() -> idx = (idx + 1) % l.size
                k == "up" && l.isNotEmpty() -> idx = (idx + l.size - 1) % l.size
                k.length == 1 && (k[0].isDigit() || k == "*" || k == "#") -> { if (q.length < 16) q += k; idx = 0 }
                k == "rs" -> if (q.isNotEmpty()) { q = q.dropLast(1); idx = 0 } else goHome()
                k == "call" || k == "ok" || k == "ls" -> {
                    if (l.isNotEmpty()) act.call(l[minOf(idx, l.size - 1)].number)
                    else if (q.isNotEmpty()) act.call(q)
                }
            }
        }
    }

    // ---------- Ob-havo ----------
    inner class WeatherScr : Scr() {
        private var idx = 0
        override fun enter() { weather.refreshIfOld { handler.post { redraw() } } }
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val y = g.title(weather.city, top)
            val d = weather.days
            if (d.isEmpty()) {
                g.text("Ma'lumot yo'q", g.w / 2, (y + bottom) / 2 - g.u, g.u)
                g.text("Internetni yoqing", g.w / 2, (y + bottom) / 2 + g.u * 0.3f, g.u * 0.8f)
                return
            }
            if (idx >= d.size) idx = d.size - 1
            val f = d[idx]
            val today = idx == 0
            val temp = if (today && weather.nowTemp != null) weather.nowTemp!! else f.max
            val code = if (today) weather.nowCode else f.code
            val isz = g.u * 2.1f
            val ts = g.u * 2.2f
            val tws = g.tw(Weather.deg(temp), ts)
            val sx = g.w / 2 - (isz + g.u * 0.5f + tws) / 2
            val ry = y + g.u * 1.3f
            g.icon(Weather.icon(code, !today || weather.isDay), sx, ry - isz / 2, isz)
            g.text(Weather.deg(temp), sx + isz + g.u * 0.5f, ry, ts, -1)
            g.text("${Weather.text(f.code)} · ${Weather.deg(f.max)}/${Weather.deg(f.min)} · ${f.rain}%", g.w / 2, ry + g.u * 1.6f, g.u * 0.78f, 0, g.ink, false)
            val udays = arrayOf("Yak", "Dush", "Sesh", "Chor", "Pay", "Jum", "Shan")
            val rows = d.mapIndexed { i, x ->
                val c = Calendar.getInstance()
                val parts = x.date.split("-")
                c.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
                val name = if (i == 0) "Bugun" else "${udays[c.get(Calendar.DAY_OF_WEEK) - 1]} ${parts[2].toInt()}"
                "$name  ${Weather.deg(x.max)} ${Weather.deg(x.min)}"
            }
            g.list(rows, idx, ry + g.u * 2.4f, bottom - g.u * 0.9f, numbers = false)
            val cal = Calendar.getInstance().apply { timeInMillis = weather.updatedAt }
            g.note("Yangilandi: ${pad2(cal.get(Calendar.HOUR_OF_DAY))}:${pad2(cal.get(Calendar.MINUTE))}", bottom)
        }
        override fun key(k: String) {
            val n = weather.days.size
            when (k) {
                "down", "right" -> if (n > 0) idx = minOf(n - 1, idx + 1)
                "up", "left" -> idx = maxOf(0, idx - 1)
                "rs" -> go(Menu(4))
            }
        }
    }

    // ---------- Raqam terish ----------
    inner class Dial(private var num: String) : Scr() {
        override fun soft() = arrayOf("Chaqir", "", "Tozala")
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            var sz = g.u * 2f
            while (g.tw(num, sz) > g.w - g.pad * 4 && sz > g.u) sz *= 0.9f
            g.text(num, g.w - g.pad * 2, (top + bottom) / 2, sz, 1)
        }
        override fun key(k: String) {
            when {
                k.length == 1 && (k[0].isDigit() || k == "*" || k == "#") -> if (num.length < 16) num += k
                k == "rs" -> { num = num.dropLast(1); if (num.isEmpty()) goHome() }
                k == "call" || k == "ok" || k == "ls" -> if (num.isNotEmpty()) act.call(num)
            }
        }
    }

    // ---------- Sozlamalar ----------
    inner class SettingsScr : ListScr("Sozlama",
        {
            themeNames.mapIndexed { i, n -> "Mavzu: $n" + if (i == themeIdx) " *" else "" } +
                listOf("Tugma ovozi: " + (if (sound) "yoq" else "o'ch"), "Bosh ekran qilish", "Versiya: $version")
        },
        { goHome() },
        { i ->
            when {
                i < themes.size -> { themeIdx = i; prefs.edit().putInt("theme", i).apply() }
                i == themes.size -> { sound = !sound; prefs.edit().putBoolean("sound", sound).apply() }
                i == themes.size + 1 -> launch(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        })

    // ---------- Sekundomer ----------
    inner class Watch : Scr() {
        private var acc = 0L
        private var t0 = 0L
        private var run = false
        override fun soft() = arrayOf("Nol", if (run) "Stop" else "Start", "Orqa")
        override fun enter() { loop(50) { if (run) redraw() } }
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val y = g.title("Sekundomer", top)
            val t = acc + if (run) SystemClock.elapsedRealtime() - t0 else 0L
            val s = t / 1000
            val txt = "${pad2((s / 60).toInt())}:${pad2((s % 60).toInt())}.${pad2(((t / 10) % 100).toInt())}"
            g.text(txt, g.w / 2, (y + bottom) / 2, g.u * 2.2f)
        }
        override fun key(k: String) {
            when (k) {
                "ok" -> if (run) { acc += SystemClock.elapsedRealtime() - t0; run = false } else { t0 = SystemClock.elapsedRealtime(); run = true }
                "ls" -> { acc = 0; t0 = SystemClock.elapsedRealtime() }
                "rs" -> go(Menu(6))
            }
        }
    }

    // ---------- Kalkulyator ----------
    inner class Calc : Scr() {
        private val nums = ArrayList<Double>()
        private val ops = ArrayList<Char>()
        private var cur = ""
        private var done = false
        private val opList = charArrayOf('+', '−', '×', '÷')
        override fun soft() = arrayOf("Tozala", "=", "Orqa")
        private fun fmt(d: Double): String {
            if (d.isNaN() || d.isInfinite()) return "Xato"
            val l = d.toLong()
            return if (d == l.toDouble()) l.toString() else String.format("%.8f", d).trimEnd('0').trimEnd('.', ',')
        }
        override fun draw(g: Gfx, top: Float, bottom: Float) {
            val y = g.title("Kalkulyator", top)
            val sb = StringBuilder()
            for (i in nums.indices) { sb.append(fmt(nums[i])).append(' '); if (i < ops.size) sb.append(ops[i]).append(' ') }
            g.text(g.ellipsize(sb.toString(), g.u * 0.9f, g.w - g.pad * 4), g.w - g.pad * 2, y + g.u * 0.9f, g.u * 0.9f, 1, g.ink, false)
            var sz = g.u * 2.2f
            val c = cur.ifEmpty { "0" }
            while (g.tw(c, sz) > g.w - g.pad * 4 && sz > g.u) sz *= 0.9f
            g.text(c, g.w - g.pad * 2, y + g.u * 2.8f, sz, 1)
            g.note("* : + − × ÷   # : nuqta", bottom)
        }
        override fun key(k: String) {
            when {
                k.length == 1 && k[0].isDigit() -> { if (done) { cur = ""; done = false }; if (cur.length < 12) cur += k }
                k == "#" -> if (!cur.contains('.')) cur = cur.ifEmpty { "0" } + "."
                k == "*" -> {
                    if (cur.isNotEmpty()) { nums.add(cur.toDoubleOrNull() ?: 0.0); ops.add('+'); cur = ""; done = false }
                    else if (ops.size == nums.size && ops.isNotEmpty()) {
                        val o = ops.removeAt(ops.size - 1)
                        ops.add(opList[(opList.indexOf(o) + 1) % 4])
                    }
                }
                k == "ok" -> {
                    if (cur.isNotEmpty()) nums.add(cur.toDoubleOrNull() ?: 0.0) else if (ops.size == nums.size && ops.isNotEmpty()) ops.removeAt(ops.size - 1)
                    if (nums.isNotEmpty()) cur = fmt(calc())
                    nums.clear(); ops.clear(); done = true
                }
                k == "ls" -> { nums.clear(); ops.clear(); cur = "" }
                k == "rs" -> go(Menu(7))
            }
        }
        private fun calc(): Double {
            val n = ArrayList(nums)
            val o = ArrayList(ops.take(n.size - 1))
            var i = 0
            while (i < o.size) {
                if (o[i] == '×' || o[i] == '÷') {
                    n[i] = if (o[i] == '×') n[i] * n[i + 1] else n[i] / n[i + 1]
                    n.removeAt(i + 1); o.removeAt(i)
                } else i++
            }
            var r = n[0]
            for (j in o.indices) r = if (o[j] == '+') r + n[j + 1] else r - n[j + 1]
            return r
        }
    }

    // ---------- Snake ----------
    inner class Snake : Scr() {
        private val gw = 22
        private val gh = 15
        private var body = ArrayList<IntArray>()
        private var dir = intArrayOf(1, 0)
        private var next = intArrayOf(1, 0)
        private var food = intArrayOf(14, 7)
        private var score = 0
        private var over = false
        private var paused = false
        private var best = prefs.getInt("best", 0)
        private var blink = false

        init { reset() }
        private fun reset() {
            body = arrayListOf(intArrayOf(6, 7), intArrayOf(5, 7), intArrayOf(4, 7))
            dir = intArrayOf(1, 0); next = intArrayOf(1, 0); food = intArrayOf(14, 7)
            score = 0; over = false; paused = false
        }
        override fun soft() = arrayOf(if (paused) "Davom" else "Pauza", "", "Orqa")
        override fun enter() { loop(140) { step(); redraw() } }

        private fun step() {
            blink = !blink
            if (over || paused) return
            dir = next
            val h = body[0]
            val n = intArrayOf((h[0] + dir[0] + gw) % gw, (h[1] + dir[1] + gh) % gh)
            if (body.any { it[0] == n[0] && it[1] == n[1] }) {
                over = true
                if (score > best) { best = score; prefs.edit().putInt("best", best).apply() }
                return
            }
            body.add(0, n)
            if (n[0] == food[0] && n[1] == food[1]) {
                score += 5
                var f: IntArray
                do { f = intArrayOf((0 until gw).random(), (0 until gh).random()) } while (body.any { it[0] == f[0] && it[1] == f[1] })
                food = f
            } else body.removeAt(body.size - 1)
        }

        override fun draw(g: Gfx, top: Float, bottom: Float) {
            g.text("Ochko: $score", g.pad, top + g.u * 0.5f, g.u * 0.9f, -1)
            g.text("Rekord: $best", g.w - g.pad, top + g.u * 0.5f, g.u * 0.9f, 1)
            val avW = g.w - g.pad * 2
            val avH = bottom - top - g.u * 2.6f
            val cell = minOf(avW / gw, avH / gh)
            val l = (g.w - cell * gw) / 2
            val t = top + g.u * 1.1f
            g.stroke(l - 3, t - 3, l + cell * gw + 3, t + cell * gh + 3, g.u * 0.08f)
            for (b in body) g.fill(l + b[0] * cell, t + b[1] * cell, l + (b[0] + 1) * cell, t + (b[1] + 1) * cell)
            g.fill(l + food[0] * cell, t + food[1] * cell, l + (food[0] + 1) * cell, t + (food[1] + 1) * cell, if (blink) g.ink else g.mid)
            val msg = when { over -> "O'yin tugadi! OK — qayta"; paused -> "Pauza"; else -> "2/4/6/8 bilan boshqaring" }
            g.text(msg, g.w / 2, t + cell * gh + g.u * 0.75f, g.u * 0.8f, 0, g.ink, over || paused)
        }

        override fun key(k: String) {
            val d = when (k) {
                "up", "2" -> intArrayOf(0, -1); "down", "8" -> intArrayOf(0, 1)
                "left", "4" -> intArrayOf(-1, 0); "right", "6" -> intArrayOf(1, 0)
                else -> null
            }
            if (d != null) { if (d[0] != -dir[0] || d[1] != -dir[1]) next = d; return }
            when (k) {
                "ok" -> if (over) reset()
                "ls", "5" -> paused = !paused
                "rs" -> go(Menu(5))
            }
        }
    }
}
