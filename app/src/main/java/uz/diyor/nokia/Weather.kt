package uz.diyor.nokia

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Open-Meteo'dan ob-havo (kalit kerak emas). Urganch uchun. Kesh — 30 daqiqa. */
class Weather(private val ctx: Context) {
    data class Day(val date: String, val max: Int, val min: Int, val code: Int, val rain: Int)

    var city = "Urganch"
    var nowTemp: Int? = null
    var nowCode = 0
    var isDay = true
    var days: List<Day> = emptyList()
    var updatedAt = 0L

    private val prefs = ctx.getSharedPreferences("weather", Context.MODE_PRIVATE)
    @Volatile private var loading = false

    init {
        prefs.getString("json", null)?.let { runCatching { parse(it) } }
        updatedAt = prefs.getLong("at", 0L)
    }

    fun refreshIfOld(onDone: () -> Unit) {
        if (loading) return
        if (System.currentTimeMillis() - updatedAt < 30 * 60 * 1000L && days.isNotEmpty()) return
        loading = true
        Thread {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=41.55&longitude=60.63" +
                        "&current=temperature_2m,weather_code,is_day" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                        "&timezone=auto&forecast_days=7"
                )
                val con = url.openConnection() as HttpURLConnection
                con.connectTimeout = 8000
                con.readTimeout = 8000
                val body = con.inputStream.bufferedReader().use { it.readText() }
                con.disconnect()
                parse(body)
                updatedAt = System.currentTimeMillis()
                prefs.edit().putString("json", body).putLong("at", updatedAt).apply()
                onDone()
            } catch (e: Exception) {
                // internet yo'q — eski kesh qoladi
            } finally {
                loading = false
            }
        }.start()
    }

    private fun parse(s: String) {
        val j = JSONObject(s)
        val cur = j.getJSONObject("current")
        nowTemp = cur.getDouble("temperature_2m").roundToInt()
        nowCode = cur.getInt("weather_code")
        isDay = cur.optInt("is_day", 1) == 1
        val d = j.getJSONObject("daily")
        val t = d.getJSONArray("time")
        val mx = d.getJSONArray("temperature_2m_max")
        val mn = d.getJSONArray("temperature_2m_min")
        val wc = d.getJSONArray("weather_code")
        val pr = d.optJSONArray("precipitation_probability_max")
        val list = ArrayList<Day>()
        for (i in 0 until t.length()) {
            list.add(
                Day(
                    t.getString(i),
                    mx.getDouble(i).roundToInt(),
                    mn.getDouble(i).roundToInt(),
                    wc.getInt(i),
                    if (pr != null && !pr.isNull(i)) pr.getInt(i) else 0
                )
            )
        }
        days = list
    }

    companion object {
        fun kind(code: Int): Int = when (code) {
            0 -> 0                         // ochiq
            1, 2 -> 1                      // qisman bulutli
            3, 45, 48 -> 2                 // bulutli / tuman
            in 51..67, in 80..82 -> 3      // yomg'ir
            in 71..77, 85, 86 -> 4         // qor
            in 95..99 -> 5                 // momaqaldiroq
            else -> 2
        }

        fun text(code: Int) = when (kind(code)) {
            0 -> "Ochiq"; 1 -> "Qisman bulutli"; 2 -> "Bulutli"
            3 -> "Yomg'ir"; 4 -> "Qor"; else -> "Momaqaldiroq"
        }

        fun icon(code: Int, day: Boolean = true): Array<String> = when (kind(code)) {
            0 -> if (day) Icons.SUN else Icons.MOON
            1 -> Icons.PARTLY; 2 -> Icons.CLOUD; 3 -> Icons.RAIN
            4 -> Icons.SNOW; else -> Icons.STORM
        }

        fun deg(t: Int) = (if (t > 0) "+" else "") + t + "°"
    }
}
