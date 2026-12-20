package com.ndiimotion.floattextstudio

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var bubble: TextView? = null
    private var web: WebView? = null
    private var textView: TextView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var savedText = "WELCOME!"
    private var savedSize = 24
    private var savedColor = Color.WHITE
    private var savedUrl = ""\n    private var webWidth = 392\n    private var webHeight = 294\n    private var webOpacity = 1f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        val text = intent?.getStringExtra("text") ?: "WELCOME!"
        val size = intent?.getIntExtra("size", 24) ?: 24
        val color = intent?.getIntExtra("color", Color.WHITE) ?: Color.WHITE
        val url = intent?.getStringExtra("url")?.trim().orEmpty()
        savedText = text; savedSize = size; savedColor = color; savedUrl = normalizeUrl(url)\n        webWidth = (intent?.getIntExtra("web_width", 392) ?: 392).coerceIn(160, 1200)\n        webHeight = (intent?.getIntExtra("web_height", 294) ?: 294).coerceIn(120, 1000)\n        webOpacity = (intent?.getFloatExtra("web_opacity", 1f) ?: 1f).coerceIn(0.1f, 1f)
        showOrUpdate(savedText, savedSize, savedColor, savedUrl)
        return START_STICKY
    }

    private fun startAsForeground() {
        val id = "da_overlay"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(id, "D.A Overlays", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, id).setContentTitle("D.A OVERLAYS aktif")
                .setContentText("Overlay berjalan di atas aplikasi").setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("D.A OVERLAYS aktif")
                .setContentText("Overlay berjalan di atas aplikasi").setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true).build()
        }
        startForeground(77, notification)
    }

    private fun showOrUpdate(text: String, size: Int, color: Int, url: String) {
        if (!::wm.isInitialized) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (panel != null) {
            textView?.text = text
            textView?.textSize = size.toFloat()
            textView?.setTextColor(color)
            web?.let { if (url.isBlank()) { try { wm.removeView(it) } catch (_: Exception) {}; it.destroy(); web = null } else it.loadUrl(url) }
            if (web == null && url.isNotBlank()) addWeb(url)
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            setBackgroundColor(0xE51A1D2B.toInt())
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(4), 0)
        }
        bar.addView(TextView(this).apply {
            setText("D.A OVERLAYS")
            textSize = 11f
            setTextColor(0xFFB8C5FF.toInt())
        }, LinearLayout.LayoutParams(0, dp(36), 1f))
        val minimize = TextView(this).apply {
            setText("—")
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(12), 0, dp(12), 0)
        }
        val close = TextView(this).apply {
            setText("×")
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(10), 0, dp(8), 0)
        }
        bar.addView(minimize)
        bar.addView(close)
        root.addView(bar)

        textView = TextView(this).apply {
            this.text = text
            textSize = size.toFloat()
            setTextColor(color)
            gravity = Gravity.CENTER
            setShadowLayer(5f, 1f, 1f, Color.BLACK)
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        root.addView(textView, LinearLayout.LayoutParams(-1, -2))
        panel = root
        val params = WindowManager.LayoutParams(
            dp(310), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(100) }
        panelParams = params
        wm.addView(root, params)
        makeDraggable(bar, root, params)
        minimize.setOnClickListener { minimizePanel() }
        close.setOnClickListener { stopOverlay() }
        if (url.isNotBlank()) addWeb(url)
        addBubble()
    }

    private fun normalizeUrl(value: String): String = if (value.isBlank() || value.startsWith("http://") || value.startsWith("https://")) value else "https://$value"

    private fun addWeb(url: String) {
        val view = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            alpha = webOpacity
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl(url)
        }
        web = view
        val params = WindowManager.LayoutParams(
            dp(webWidth), dp(webHeight), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(230) }
        try { wm.addView(view, params) } catch (_: Exception) { view.destroy(); web = null }
    }

    private fun addBubble() {
        if (bubble != null) return
        val b = TextView(this).apply {
            text = "D.A"
            textSize = 15f\n            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF7057E8.toInt())
            elevation = dp(8).toFloat()
        }
        bubble = b
        val p = WindowManager.LayoutParams(
            dp(52), dp(52), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(12); y = dp(360) }
        bubbleParams = p
        try { wm.addView(b, p) } catch (_: Exception) { bubble = null; return }
        var sx = 0; var sy = 0; var ox = 0; var oy = 0
        b.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx=e.rawX.toInt(); sy=e.rawY.toInt(); ox=p.x; oy=p.y; true }
                MotionEvent.ACTION_MOVE -> { p.x=ox+e.rawX.toInt()-sx; p.y=oy+e.rawY.toInt()-sy; try { wm.updateViewLayout(b,p) } catch (_: Exception) {}; true }
                MotionEvent.ACTION_UP -> { if (kotlin.math.abs(e.rawX.toInt()-sx) < dp(8) && kotlin.math.abs(e.rawY.toInt()-sy) < dp(8)) expandPanel(); true }
                else -> true
            }
        }
    }

    private fun minimizePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        web?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        web?.destroy(); web = null
    }

    private fun expandPanel() {
        if (panel == null) showOrUpdate(savedText, savedSize, savedColor, savedUrl)
    }

    private fun makeDraggable(handle: View, target: View, params: WindowManager.LayoutParams) {
        var sx=0; var sy=0; var ox=0; var oy=0
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx=e.rawX.toInt(); sy=e.rawY.toInt(); ox=params.x; oy=params.y; true }
                MotionEvent.ACTION_MOVE -> { params.x=ox+e.rawX.toInt()-sx; params.y=oy+e.rawY.toInt()-sy; try { wm.updateViewLayout(target,params) } catch (_: Exception) {}; true }
                else -> true
            }
        }
    }

    private fun stopOverlay() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        web?.let { try { wm.removeView(it) } catch (_: Exception) {}; it.destroy() }
        panel=null; bubble=null; web=null
        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        stopOverlay()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
