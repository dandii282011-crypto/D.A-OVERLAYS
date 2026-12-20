package com.ndiimotion.floattextstudio

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var web: WebView? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        val link = intent?.getStringExtra("url") ?: return START_NOT_STICKY
        show(link); return START_STICKY
    }
    private fun startAsForeground() {
        val channelId = "floattext_overlay"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) nm.createNotificationChannel(NotificationChannel(channelId, "FloatText overlay", NotificationManager.IMPORTANCE_LOW))
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, channelId).setContentTitle("FloatText Studio aktif").setContentText("WebSource sedang ditampilkan di atas aplikasi").setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build() else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("FloatText Studio aktif").setContentText("WebSource sedang ditampilkan di atas aplikasi").setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
        }
        startForeground(41, notification)
    }
    private fun show(link: String) {
        if (panel != null) { web?.loadUrl(link); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.TRANSPARENT) }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(0xEE17152A.toInt()); setPadding(10,4,6,4) }
        val title = TextView(this).apply { text = "WEB SOURCE  •  100%"; setTextColor(Color.WHITE); textSize = 12f }
        bar.addView(title, LinearLayout.LayoutParams(0, 42, 1f))
        val close = TextView(this).apply { text = "✕"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(12,0,12,0) }
        bar.addView(close)
        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT); alpha = 1f
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.javaScriptCanOpenWindowsAutomatically = true; settings.mediaPlaybackRequiresUserGesture = false
            CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = WebViewClient(); webChromeClient = WebChromeClient(); loadUrl(link)
        }
        box.addView(web, LinearLayout.LayoutParams(560, 300))
        val params = WindowManager.LayoutParams(560, 350, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 24; y = 120 }
        var sx = 0; var sy = 0; var ox = 0; var oy = 0
        bar.setOnTouchListener { _, e -> when(e.action) { MotionEvent.ACTION_DOWN -> { sx=e.rawX.toInt(); sy=e.rawY.toInt(); ox=params.x; oy=params.y; true }; MotionEvent.ACTION_MOVE -> { params.x=ox+e.rawX.toInt()-sx; params.y=oy+e.rawY.toInt()-sy; wm.updateViewLayout(box,params); true }; else -> true } }
        close.setOnClickListener { stopOverlay() }
        panel = box; wm.addView(box, params)
    }
    private fun stopOverlay() { try { panel?.let { wm.removeView(it) } } catch (_: Exception) {}; panel=null; web?.destroy(); web=null; stopSelf() }
    override fun onDestroy() { if (panel != null) stopOverlay(); super.onDestroy() }
}
