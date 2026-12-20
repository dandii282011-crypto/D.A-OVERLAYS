package com.ndiimotion.floattextstudio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var message: EditText
    private lateinit var url: EditText
    private lateinit var size: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var color: Spinner
    private val colorValues = intArrayOf(Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(), 0xFF7CFF6B.toInt(), Color.RED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
            setBackgroundColor(Color.rgb(14, 16, 28))
        }
        root.addView(TextView(this).apply {
            text = "D.A OVERLAYS"
            textSize = 27f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "Floating Text • WebSource • Gaming Overlay"
            textSize = 13f
            setTextColor(0xFFB9BED2.toInt())
        })
        root.addView(label("TEKS MELAYANG"))
        message = EditText(this).apply {
            hint = "Tulis teks yang ingin ditampilkan"
            setText("WELCOME TO MY LIVE!")
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF9299B0.toInt())
            setSingleLine(false)
            minLines = 2
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(0xFF24283B.toInt())
        }
        root.addView(message, matchWrap().apply { topMargin = dp(8) })

        root.addView(label("UKURAN TEKS"))
        sizeLabel = TextView(this).apply { setTextColor(Color.WHITE); text = "24 sp" }
        root.addView(sizeLabel)
        size = SeekBar(this).apply {
            max = 52
            progress = 16
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    sizeLabel.text = "${progress + 8} sp"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        root.addView(size)

        root.addView(label("WARNA TEKS"))
        color = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Putih", "Kuning", "Cyan", "Pink", "Hijau neon", "Merah"))
        }
        root.addView(color)

        root.addView(label("WEBSOURCE / SOCIABUZZ (OPSIONAL)"))
        url = EditText(this).apply {
            hint = "Tempel URL browser source / alert widget"
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF9299B0.toInt())
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(0xFF24283B.toInt())
        }
        root.addView(url, matchWrap().apply { topMargin = dp(8) })

        val launch = Button(this).apply {
            text = "TAMPILKAN OVERLAY"
            setOnClickListener { launchOverlay() }
        }
        root.addView(launch, matchWrap().apply { topMargin = dp(18) })
        val stop = Button(this).apply {
            text = "MATIKAN OVERLAY"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }
        root.addView(stop, matchWrap())

        root.addView(TextView(this).apply {
            text = "Cara pakai: atur teks, ukuran, dan warna. Isi URL jika ingin menampilkan alert. Tekan Tampilkan Overlay, izinkan akses tampil di atas aplikasi lain, lalu buka game. Gunakan tombol MINIMIZE untuk menyisakan bubble. Ketuk bubble untuk membuka panel lagi."
            textSize = 12f
            setTextColor(0xFFB9BED2.toInt())
            setPadding(0, dp(18), 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun launchOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Aktifkan izin tampil di atas aplikasi lain, lalu tekan Tampilkan Overlay lagi.", Toast.LENGTH_LONG).show()
            return
        }
        val link = url.text.toString().trim()
        val intent = Intent(this, OverlayService::class.java).apply {
            putExtra("text", message.text.toString())
            putExtra("size", size.progress + 8)
            putExtra("color", colorValues[color.selectedItemPosition])
            putExtra("url", link)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        Toast.makeText(this, "Overlay diaktifkan.", Toast.LENGTH_SHORT).show()
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 11f
        setTextColor(0xFF9FA8C7.toInt())
        setPadding(0, dp(18), 0, dp(3))
    }
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
