package com.ndiimotion.floattextstudio

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val bg = 0xFF0D1020.toInt()
    private val card = 0xFF1B2033.toInt()
    private val accent = 0xFF8B5CF6.toInt()
    private lateinit var textField: EditText
    private lateinit var urlField: EditText
    private lateinit var sizeLabel: TextView
    private lateinit var sizeBar: SeekBar
    private lateinit var colorSpinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18)); setBackgroundColor(bg) }
        root.addView(TextView(this).apply {
            text = "D.A"; textSize = 48f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "TEXT & WEBSOURCE"; textSize = 12f; gravity = Gravity.CENTER; letterSpacing = .2f
            setTextColor(0xFFB9BCE0.toInt())
        })
        root.addView(label("FLOATING TEXT"))
        textField = EditText(this).apply {
            setText("WELCOME TO MY LIVE!"); hint = "Tulis teks yang ingin ditampilkan"
            setTextColor(Color.WHITE); setHintTextColor(0xFF9299B5.toInt()); minLines = 2
            setPadding(dp(12), dp(10), dp(12), dp(10)); setBackgroundColor(card)
        }
        root.addView(textField, full().apply { topMargin = dp(7) })
        root.addView(TextView(this).apply { text = "Ukuran teks"; setTextColor(Color.WHITE); setPadding(0, dp(14), 0, 0) })
        sizeLabel = TextView(this).apply { text = "32 sp"; setTextColor(0xFFB9BCE0.toInt()) }
        root.addView(sizeLabel)
        sizeBar = SeekBar(this).apply {
            max = 68; progress = 20
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { sizeLabel.text = "${p + 12} sp" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(sizeBar)
        root.addView(label("WARNA TEKS"))
        colorSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Putih", "Kuning", "Cyan", "Pink", "Hijau", "Merah"))
        }
        root.addView(colorSpinner, full())
        root.addView(label("WEBSOURCE / SOCIABUZZ"))
        urlField = EditText(this).apply {
            hint = "Tempel URL browser-source di sini"; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(0xFF9299B5.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10)); setBackgroundColor(card)
        }
        root.addView(urlField, full().apply { topMargin = dp(7) })
        root.addView(TextView(this).apply {
            text = "Teks memiliki background transparan. WebSource ditampilkan dalam jendela melayang yang bisa digeser."
            textSize = 11f; setTextColor(0xFF9299B5.toInt()); setPadding(0, dp(9), 0, dp(10))
        })
        button(root, "AKTIFKAN / PERBARUI OVERLAY") { startOverlay() }
        button(root, "IZIN TAMPIL DI ATAS APLIKASI") {
            if (!Settings.canDrawOverlays(this))
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else Toast.makeText(this, "Izin overlay sudah aktif", Toast.LENGTH_SHORT).show()
        }
        button(root, "HENTIKAN OVERLAY") { stopService(Intent(this, OverlayService::class.java)) }
        root.addView(TextView(this).apply {
            text = "Saat bermain, tekan tombol TEXT atau WEB pada bar D.A untuk mengedit tanpa keluar dari game."
            textSize = 11f; setTextColor(0xFF9299B5.toInt()); setPadding(0, dp(14), 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Izinkan tampil di atas aplikasi, lalu tekan aktifkan lagi.", Toast.LENGTH_LONG).show()
            return
        }
        val colors = intArrayOf(Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(), 0xFF7CFF6B.toInt(), Color.RED)
        val i = Intent(this, OverlayService::class.java).apply {
            putExtra("text", textField.text.toString())
            putExtra("size", sizeBar.progress + 12)
            putExtra("color", colors[colorSpinner.selectedItemPosition])
            putExtra("url", urlField.text.toString().trim())
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "D.A Overlay diaktifkan", Toast.LENGTH_SHORT).show()
    }

    private fun label(s: String) = TextView(this).apply {
        text = s; textSize = 11f; typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(0xFFB9BCE0.toInt()); setPadding(0, dp(18), 0, dp(5))
    }
    private fun button(parent: LinearLayout, title: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            text = title; isAllCaps = false; textSize = 13f; setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent))
            setOnClickListener { action() }
        }, full().apply { topMargin = dp(7) })
    }
    private fun full() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}