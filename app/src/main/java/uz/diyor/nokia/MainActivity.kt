package uz.diyor.nokia

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.widget.Toast
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private var phone: Phone? = null
    private lateinit var lcd: LcdView

    private val batteryRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0) phone?.battery = level * 100 / maxOf(1, scale)
            lcd.invalidate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        val tf = resources.getFont(R.font.vt323)

        lcd = LcdView(this, tf) { phone }
        phone = Phone(this) { lcd.invalidate() }
        val keypad = KeypadView(this) { k -> phone?.key(k) }

        val brand = TextView(this).apply {
            text = "NOKIA"
            setTextColor(Color.parseColor("#CFD1D6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            letterSpacing = 0.18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, (2 * dp).toInt(), 0, (10 * dp).toInt())
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#16181D"))
            fitsSystemWindows = true
            val p = (14 * dp).toInt()
            setPadding(p, (10 * dp).toInt(), p, (12 * dp).toInt())
            addView(brand, LinearLayout.LayoutParams(-1, -2))
            addView(lcd, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(keypad, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(batteryRx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        phone?.wifi = isWifi()
        phone?.loadApps() // yangi o'rnatilgan ilovalar ham chiqsin
        phone?.onResume()
        lcd.invalidate()
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(batteryRx) }
        phone?.onPause()
    }

    /** Home tugmasi bosilganda bosh ekranga qaytadi */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.ACTION_MAIN == intent.action) phone?.goHome()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Launcher yopilmaydi — orqaga = o'ng soft tugma
        phone?.key("rs")
    }

    /** Tashqi klaviatura / emulator uchun */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val k = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> "up"
            KeyEvent.KEYCODE_DPAD_DOWN -> "down"
            KeyEvent.KEYCODE_DPAD_LEFT -> "left"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "right"
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> "ok"
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> (keyCode - KeyEvent.KEYCODE_0).toString()
            KeyEvent.KEYCODE_STAR -> "*"
            KeyEvent.KEYCODE_POUND -> "#"
            else -> null
        }
        if (k != null) { phone?.key(k); return true }
        return super.onKeyDown(keyCode, event)
    }

    // ---- ruxsatlar va qo'ng'iroq ----
    private var pending: (() -> Unit)? = null

    fun has(perm: String) = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    fun withPerm(perm: String, f: () -> Unit) {
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) f()
        else { pending = f; requestPermissions(arrayOf(perm), 7) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val f = pending
        pending = null
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) f?.invoke()
        else Toast.makeText(this, "Ruxsat berilmadi", Toast.LENGTH_SHORT).show()
    }

    /** To'g'ridan-to'g'ri qo'ng'iroq — tizim raqam terish ekrani ochilmaydi */
    fun call(num: String) = withPerm(android.Manifest.permission.CALL_PHONE) {
        try {
            startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(num))))
        } catch (e: Exception) {
            Toast.makeText(this, "Qo'ng'iroq qilib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isWifi(): Boolean = try {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val nc = cm.getNetworkCapabilities(cm.activeNetwork)
        nc?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    } catch (e: Exception) { false }
}
