package com.ndiimotion.floattextstudio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private lateinit var url: EditText
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 32, 24, 24); setBackgroundColor(0xFFF7F7FB.toInt()) }
        root.addView(TextView(this).apply { text = "FloatText Studio"; textSize = 27f; setTextColor(0xFF17152A.toInt()); setPadding(0,0,0,10) })
        root.addView(TextView(this).apply { text = "WebSource Overlay • tampilkan alert Sociabuzz di atas game"; textSize = 14f; setTextColor(0xFF625F70.toInt()) })
        url = EditText(this).apply { hint = "Tempel URL WebSource / alert widget"; setSingleLine(true); textSize = 14f }
        root.addView(url, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        val launch = Button(this).apply { text = "TAMPILKAN WEBSOURCE DI LAYAR"; setOnClickListener { startOverlay() } }
        root.addView(launch, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        root.addView(TextView(this).apply { text = "Cara pakai:\\n1. Salin URL browser source/widget dari dashboard Sociabuzz.\\n2. Tempel URL di atas.\\n3. Izinkan tampil di atas aplikasi lain.\\n4. Tekan tombol tampilkan, lalu buka game.\\n\\nWebView dibuat 100% opacity dan latarnya transparan. Transparansi isi widget tetap mengikuti dukungan situs penyedia."; textSize = 13f; setTextColor(0xFF514E60.toInt()); setPadding(0,24,0,0) })
        setContentView(ScrollView(this).apply { addView(root) })
    }
    private fun startOverlay() {
        var link = url.text.toString().trim()
        if (link.isBlank()) { Toast.makeText(this, "Masukkan URL WebSource dulu", Toast.LENGTH_SHORT).show(); return }
        if (!link.startsWith("http://") && !link.startsWith("https://")) link = "https://$link"
        if (!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); Toast.makeText(this, "Aktifkan izin tampil di atas aplikasi lain, lalu tekan tombol lagi", Toast.LENGTH_LONG).show(); return }
        startService(Intent(this, OverlayService::class.java).putExtra("url", link))
        Toast.makeText(this, "WebSource ditampilkan. Kamu bisa kembali ke game.", Toast.LENGTH_LONG).show()
    }
}
