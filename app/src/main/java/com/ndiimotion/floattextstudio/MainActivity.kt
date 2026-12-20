package com.ndiimotion.floattextstudio

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val bg = Color.rgb(24, 24, 24)
    private val orange = Color.rgb(255, 128, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(24))
            setBackgroundColor(bg)
        }

        val logo = TextView(this).apply {
            text = "D.A"
            textSize = 38f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(orange)
                cornerRadius = dp(22).toFloat()
            }
        }
        root.addView(logo, LinearLayout.LayoutParams(dp(88), dp(88)).apply { bottomMargin = dp(18) })

        root.addView(TextView(this).apply {
            text = "D.A OVERLAYS"
            textSize = 23f
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(-1, -2))

        root.addView(TextView(this).apply {
            text = "Floating WebSource  •  Text Overlay"
            textSize = 12f
            gravity = Gravity.CENTER
            letterSpacing = .04f
            setTextColor(0xFFBDBDBD.toInt())
            setPadding(0, dp(6), 0, dp(28))
        }, LinearLayout.LayoutParams(-1, -2))

        root.addView(action("BUKA EDITOR OVERLAY", orange) { startOverlay() },
            LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(10) })

        root.addView(action("IZIN TAMPIL DI ATAS APLIKASI", 0xFF383838.toInt()) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else Toast.makeText(this, "Izin overlay sudah aktif", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(10) })

        root.addView(action("HENTIKAN OVERLAY", 0xFF383838.toInt()) {
            stopService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Overlay dihentikan", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(-1, dp(52)))

        root.addView(TextView(this).apply {
            text = "Tambah WebSource dan Text langsung dari panel editor saat aplikasi lain atau game sedang dibuka."
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFF9E9E9E.toInt())
            setPadding(dp(12), dp(28), dp(12), 0)
        }, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Aktifkan izin overlay, lalu buka editor lagi.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        Toast.makeText(this, "D.A Editor aktif", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun action(label: String, color: Int, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 13f
        gravity = Gravity.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(13).toFloat()
        }
        setOnClickListener { onClick() }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}