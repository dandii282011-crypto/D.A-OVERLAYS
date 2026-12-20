package com.ndiimotion.floattextstudio

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val purple = Color.rgb(139, 92, 246)
    private val bg = Color.rgb(12, 14, 24)
    private val card = Color.rgb(25, 29, 45)
    private lateinit var content: LinearLayout
    private var currentPage = "Home"
    private var textInput: EditText? = null
    private var sizeBar: SeekBar? = null
    private var colorSpinner: Spinner? = null
    private var webInput: EditText? = null
    private var widthInput: EditText? = null
    private var heightInput: EditText? = null
    private var opacityBar: SeekBar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18)) }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(4), dp(8), dp(4), dp(8)); setBackgroundColor(Color.rgb(20,23,36)) }
        listOf("Home", "Text", "Web", "Tools", "Settings").forEach { name ->
            nav.addView(Button(this).apply {
                text = name
                textSize = 10f
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(if (name == currentPage) purple else Color.rgb(40,44,62)))
                setOnClickListener { currentPage = name; render() }
            }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
        }
        root.addView(nav)
        setContentView(root)
        render()
    }

    private fun render() {
        content.removeAllViews()
        when (currentPage) {
            "Home" -> homePage()
            "Text" -> textPage()
            "Web" -> webPage()
            "Tools" -> toolsPage()
            else -> settingsPage()
        }
    }

    private fun homePage() {
        content.addView(TextView(this).apply { text = "D.A"; textSize = 54f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.create("sans-serif-black", 1) })
        content.addView(TextView(this).apply { text = "OVERLAYS  /  GAMING TOOLKIT"; textSize = 12f; letterSpacing = .18f; gravity = Gravity.CENTER; setTextColor(0xFFB9BCE0.toInt()) })
        content.addView(space(20))
        card("QUICK START", "Kontrol overlay tanpa perlu keluar dari game.") 
        action("Aktifkan Floating Text", "TEXT") { currentPage = "Text"; render() }
        action("Buka WebSource / Sociabuzz", "WEB") { currentPage = "Web"; render() }
        action("Buka Floating Bubble", "LAUNCH") { launchOverlay() }
        content.addView(space(14))
        card("TOOLS", "Akses cepat ke alat bantu saat bermain atau live.")
        action("Catatan melayang", "NOTES") { launchTool("Catatan", "Tulis catatan di sini...") }
        action("Timer / Stopwatch", "TIMER") { launchTool("Timer", "00:00") }
        action("Tampilkan Clipboard", "CLIP") { showClipboard() }
        content.addView(space(14))
        content.addView(TextView(this).apply { text = "D.A OVERLAYS  •  Versi 0.3"; setTextColor(0xFF747B98.toInt()); textSize = 11f; gravity = Gravity.CENTER; setPadding(0,dp(16),0,dp(20)) })
    }

    private fun textPage() {
        heading("FLOATING TEXT", "Buat teks transparan yang selalu tampil di atas game.")
        section("ISI TEKS")
        textInput = EditText(this).apply { setText("WELCOME TO MY LIVE!"); hint = "Tulis teks..."; setTextColor(Color.WHITE); setHintTextColor(0xFF8188A5.toInt()); minLines=2; setPadding(dp(12),dp(12),dp(12),dp(12)); setBackgroundColor(card) }
        content.addView(textInput, match().apply { topMargin=dp(8) })
        section("UKURAN TEKS")
        val label = TextView(this).apply { text="32 sp"; setTextColor(Color.WHITE) }
        content.addView(label)
        sizeBar = SeekBar(this).apply { max=88; progress=24; setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s:SeekBar?, p:Int, u:Boolean) { label.text="${p+12} sp" }
            override fun onStartTrackingTouch(s:SeekBar?) {}
            override fun onStopTrackingTouch(s:SeekBar?) {}
        }) }
        content.addView(sizeBar)
        section("WARNA")
        colorSpinner = Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Putih","Kuning","Cyan","Pink","Hijau neon","Merah","Ungu")) }
        content.addView(colorSpinner)
        section("AKSI")
        action("Tampilkan / Perbarui Teks", "SHOW") { launchOverlay() }
        action("Tambah teks kedua", "ADD") { launchTool("Teks kedua", "Teks tambahan") }
        action("Sembunyikan overlay", "STOP") { stopService(Intent(this, OverlayService::class.java)) }
    }

    private fun webPage() {
        heading("WEBSOURCE", "Tampilkan alert Sociabuzz, browser source, atau halaman web di atas game.")
        section("URL BROWSER SOURCE")
        webInput = EditText(this).apply { hint="https://..."; setTextColor(Color.WHITE); setHintTextColor(0xFF8188A5.toInt()); setSingleLine(true); setPadding(dp(12),dp(12),dp(12),dp(12)); setBackgroundColor(card) }
        content.addView(webInput, match().apply { topMargin=dp(8) })
        section("UKURAN TAMPILAN (PX)")
        val row = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        widthInput = numberField("Lebar", "392")
        heightInput = numberField("Tinggi", "294")
        row.addView(widthInput, LinearLayout.LayoutParams(0,dp(52),1f).apply { marginEnd=dp(6) })
        row.addView(heightInput, LinearLayout.LayoutParams(0,dp(52),1f).apply { marginStart=dp(6) })
        content.addView(row)
        section("OPASITAS")
        val opacityLabel = TextView(this).apply { text="100%"; setTextColor(Color.WHITE) }
        content.addView(opacityLabel)
        opacityBar = SeekBar(this).apply { max=100; progress=100; setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s:SeekBar?,p:Int,u:Boolean) { opacityLabel.text="$p%" }
            override fun onStartTrackingTouch(s:SeekBar?) {}
            override fun onStopTrackingTouch(s:SeekBar?) {}
        }) }
        content.addView(opacityBar)
        action("Tampilkan WebSource", "WEB") { launchOverlay() }
        action("Catatan", "INFO") { toast("Pastikan URL adalah browser-source publik dari penyedia alert.") }
        content.addView(TextView(this).apply { text="Catatan: transparansi halaman mengikuti dukungan dari website sumber. Aplikasi tidak dapat menghapus background yang sudah tertanam di halaman tersebut."; textSize=11f; setTextColor(0xFF9AA1BC.toInt()); setPadding(0,dp(12),0,0) })
    }

    private fun toolsPage() {
        heading("TOOLS", "Alat bantu cepat yang dapat tampil di atas aplikasi lain.")
        action("Catatan melayang", "NOTES") { launchTool("Catatan", "Tulis catatan di sini...") }
        action("Timer / Stopwatch", "TIMER") { launchTool("Stopwatch", "00:00") }
        action("Tampilkan isi clipboard", "CLIP") { showClipboard() }
        action("Bersihkan overlay", "STOP") { stopService(Intent(this, OverlayService::class.java)); toast("Overlay dihentikan") }
        content.addView(TextView(this).apply { text="Fitur perekaman layar dan tangkapan layar memerlukan izin sistem Android tersendiri; belum diaktifkan pada versi ini."; textSize=11f; setTextColor(0xFF9AA1BC.toInt()); setPadding(0,dp(12),0,0) })
    }

    private fun settingsPage() {
        heading("SETTINGS", "Pengaturan dasar D.A OVERLAYS.")
        action("Izin tampil di atas aplikasi", "PERMISSION") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else toast("Izin overlay sudah aktif")
        }
        action("Pengaturan aplikasi", "APP") { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
        action("Hentikan semua overlay", "STOP") { stopService(Intent(this, OverlayService::class.java)); toast("Semua overlay dihentikan") }
        card("TENTANG", "D.A OVERLAYS\nFloating Text • WebSource • Gaming Tools\nDibuat untuk penggunaan overlay saat gaming dan live streaming.")
    }

    private fun launchOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            toast("Aktifkan izin tampil di atas aplikasi, lalu tekan tombol lagi.")
            return
        }
        val colors = intArrayOf(Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(), 0xFF7CFF6B.toInt(), Color.RED, 0xFFB69CFF.toInt())
        val url = webInput?.text?.toString()?.trim().orEmpty()
        val intent = Intent(this, OverlayService::class.java).apply {
            putExtra("text", textInput?.text?.toString() ?: "WELCOME TO MY LIVE!")
            putExtra("size", (sizeBar?.progress ?: 24) + 12)
            putExtra("color", colors[colorSpinner?.selectedItemPosition ?: 0])
            putExtra("url", url)
            putExtra("web_width", widthInput?.text?.toString()?.toIntOrNull() ?: 392)
            putExtra("web_height", heightInput?.text?.toString()?.toIntOrNull() ?: 294)
            putExtra("web_opacity", (opacityBar?.progress ?: 100) / 100f)
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        toast("Overlay D.A diaktifkan")
    }

    private fun launchTool(title:String, value:String) {
        if (!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); toast("Aktifkan izin overlay dulu"); return }
        val i=Intent(this,OverlayService::class.java).apply { putExtra("text",value); putExtra("size",22); putExtra("color",Color.WHITE); putExtra("tool_title",title); putExtra("url","") }
        if (android.os.Build.VERSION.SDK_INT>=26) startForegroundService(i) else startService(i)
        toast("$title ditampilkan")
    }

    private fun showClipboard() {
        val cm=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val value=if(cm.hasPrimaryClip()) cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty() else "Clipboard kosong"
        launchTool("Clipboard",value.ifBlank{"Clipboard kosong"})
    }

    private fun heading(title:String, desc:String) {
        content.addView(TextView(this).apply { text=title; textSize=27f; typeface=android.graphics.Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); setPadding(0,dp(8),0,dp(4)) })
        content.addView(TextView(this).apply { text=desc; textSize=12f; setTextColor(0xFF9AA1BC.toInt()) })
        content.addView(space(16))
    }
    private fun section(s:String) { content.addView(TextView(this).apply { text=s; textSize=11f; typeface=android.graphics.Typeface.DEFAULT_BOLD; setTextColor(0xFFB9BCE0.toInt()); setPadding(0,dp(16),0,dp(5)) }) }
    private fun card(title:String,desc:String) { content.addView(TextView(this).apply { text="$title\n$desc"; textSize=13f; setTextColor(Color.WHITE); setPadding(dp(15),dp(15),dp(15),dp(15)); setBackgroundColor(card) },match().apply { bottomMargin=dp(10) }) }
    private fun action(title:String, tag:String, click:()->Unit) {
        content.addView(Button(this).apply { text=title; isAllCaps=false; textSize=13f; gravity=Gravity.CENTER_VERTICAL; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(card)); setOnClickListener { click() } },match().apply { topMargin=dp(5); bottomMargin=dp(5) })
    }
    private fun numberField(h:String,v:String)=EditText(this).apply { hint=h; setText(v); inputType=2; setTextColor(Color.WHITE); setHintTextColor(0xFF8188A5.toInt()); setPadding(dp(12),0,dp(12),0); setBackgroundColor(card) }
    private fun space(v:Int)=View(this).apply { layoutParams=LinearLayout.LayoutParams(1,dp(v)) }
    private fun match()=LinearLayout.LayoutParams(-1,-2)
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
}