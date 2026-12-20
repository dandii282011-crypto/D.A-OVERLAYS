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
    private val bg = 0xFF0C0E18.toInt()
    private val card = 0xFF1B2030.toInt()
    private val accent = 0xFF8B5CF6.toInt()
    private lateinit var textInput: EditText
    private lateinit var sizeBar: SeekBar
    private lateinit var colorSpinner: Spinner
    private lateinit var sourcesBox: LinearLayout
    private val sourceFields = mutableListOf<EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(20))
            setBackgroundColor(bg)
        }
        root.addView(TextView(this).apply {
            text = "D.A"; textSize = 52f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-black", 1)
        })
        root.addView(TextView(this).apply {
            text = "OVERLAYS  •  TEXT & MULTI WEBSOURCE"
            textSize = 11f; gravity = Gravity.CENTER; letterSpacing = .12f
            setTextColor(0xFFB9BCE0.toInt())
        })
        root.addView(section("FLOATING TEXT"))
        textInput = EditText(this).apply {
            setText("WELCOME TO MY LIVE!")
            hint = "Tulis teks overlay..."
            setTextColor(Color.WHITE); setHintTextColor(0xFF8D94AD.toInt())
            minLines = 2; setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(card)
        }
        root.addView(textInput, full().apply { topMargin = dp(7) })
        root.addView(TextView(this).apply {
            text = "Latar teks: TRANSPARAN (tanpa kotak/background)"
            textSize = 11f; setTextColor(0xFF8EE6C2.toInt())
            setPadding(0, dp(8), 0, dp(4))
        })
        root.addView(TextView(this).apply { text = "Ukuran"; setTextColor(Color.WHITE) })
        val sizeText = TextView(this).apply { text = "32 sp"; setTextColor(0xFFB9BCE0.toInt()) }
        root.addView(sizeText)
        sizeBar = SeekBar(this).apply {
            max = 68; progress = 20
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { sizeText.text = "${p + 12} sp" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(sizeBar)
        root.addView(TextView(this).apply {
            text = "Warna huruf"; setTextColor(Color.WHITE); setPadding(0, dp(8), 0, dp(4))
        })
        colorSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Putih", "Kuning", "Cyan", "Pink", "Hijau neon", "Merah"))
        }
        root.addView(colorSpinner, full())

        root.addView(section("MULTI WEBSOURCE"))
        root.addView(TextView(this).apply {
            text = "Tambahkan beberapa URL sekaligus. Setiap WebSource tampil di jendela terpisah dan bisa digeser atau ditutup sendiri."
            textSize = 11f; setTextColor(0xFF9AA1BC.toInt()); setPadding(0, 0, 0, dp(8))
        })
        sourcesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(sourcesBox, full())
        addSourceField()
        val add = Button(this).apply {
            text = "+ TAMBAH WEBSOURCE"; isAllCaps = false; setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF34304D.toInt()))
            setOnClickListener { addSourceField() }
        }
        root.addView(add, full().apply { topMargin = dp(8) })

        root.addView(section("KONTROL"))
        action(root, "AKTIFKAN / PERBARUI OVERLAY") { startOverlay() }
        action(root, "IZIN TAMPIL DI ATAS APLIKASI") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else toast("Izin overlay sudah aktif")
        }
        action(root, "HENTIKAN SEMUA OVERLAY") { stopService(Intent(this, OverlayService::class.java)); toast("Overlay dihentikan") }
        root.addView(TextView(this).apply {
            text = "Edit teks dan tambah WebSource baru juga bisa dilakukan dari bar D.A saat game berjalan."
            textSize = 11f; setTextColor(0xFF8D94AD.toInt()); setPadding(0, dp(14), 0, 0)
        })
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun addSourceField() {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val field = EditText(this).apply {
            hint = "URL browser-source / Sociabuzz"
            setTextColor(Color.WHITE); setHintTextColor(0xFF8D94AD.toInt())
            setSingleLine(true); setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(card)
        }
        sourceFields.add(field)
        row.addView(field, LinearLayout.LayoutParams(0, dp(52), 1f))
        val remove = TextView(this).apply {
            text = "  ×  "; textSize = 24f; gravity = Gravity.CENTER
            setTextColor(0xFFFF8A9A.toInt())
            setOnClickListener {
                sourceFields.remove(field); sourcesBox.removeView(row)
                if (sourceFields.isEmpty()) addSourceField()
            }
        }
        row.addView(remove, LinearLayout.LayoutParams(dp(44), dp(52)))
        sourcesBox.addView(row, full().apply { bottomMargin = dp(6) })
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            toast("Izinkan tampil di atas aplikasi, lalu tekan aktifkan lagi.")
            return
        }
        val palette = intArrayOf(Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(), 0xFF7CFF6B.toInt(), Color.RED)
        val urls = ArrayList(sourceFields.map { it.text.toString().trim() }.filter { it.isNotBlank() })
        val i = Intent(this, OverlayService::class.java).apply {
            putExtra("text", textInput.text.toString())
            putExtra("size", sizeBar.progress + 12)
            putExtra("color", palette[colorSpinner.selectedItemPosition])
            putStringArrayListExtra("web_urls", urls)
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        toast("Overlay aktif • ${urls.size} WebSource")
    }

    private fun section(title: String) = TextView(this).apply {
        text = title; textSize = 12f; typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(0xFFC7B6FF.toInt()); setPadding(0, dp(20), 0, dp(7))
    }
    private fun action(root: LinearLayout, title: String, run: () -> Unit) {
        root.addView(Button(this).apply {
            text = title; isAllCaps = false; textSize = 13f; setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent))
            setOnClickListener { run() }
        }, full().apply { topMargin = dp(5) })
    }
    private fun full() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}