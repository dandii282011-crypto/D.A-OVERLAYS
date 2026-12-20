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
import android.text.InputType
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.view.ScaleGestureDetector
import android.view.OrientationEventListener
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var toolbar: View? = null
    private var bubble: TextView? = null
    private var floatingText: TextView? = null
    private var editor: View? = null
    private val webFrames = linkedMapOf<Int, View>()
    private val webViews = linkedMapOf<Int, WebView>()
    private var nextWebId = 1
    private var textValue = "WELCOME TO MY LIVE!"
    private var textSizeSp = 32f
    private var textColor = Color.WHITE
    private var textVisible = true
    private var orientationListener: OrientationEventListener? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        textValue = intent?.getStringExtra("text") ?: textValue
        textSizeSp = (intent?.getIntExtra("size", 32) ?: 32).toFloat()
        textColor = intent?.getIntExtra("color", Color.WHITE) ?: Color.WHITE
        if (!::wm.isInitialized) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (orientationListener == null) {
            orientationListener = object : OrientationEventListener(this) {
                override fun onOrientationChanged(orientation: Int) { clampAllWindows() }
            }.also { if (it.canDetectOrientation()) it.enable() }
        }
        if (toolbar == null) createToolbar()
        if (floatingText == null) createFloatingText() else updateFloatingText()
        val urls = intent?.getStringArrayListExtra("web_urls")
        if (urls != null) {
            clearWebSources()
            urls.filter { it.isNotBlank() }.forEach { addWebSource(it) }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val id = "da_overlay"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(id, "D.A Overlays", NotificationManager.IMPORTANCE_LOW))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, id) else Notification.Builder(this)
        startForeground(77, builder.setContentTitle("D.A OVERLAYS aktif")
            .setContentText("Floating Text & Multi WebSource berjalan")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build())
    }

    private fun lp(w: Int, h: Int, focus: Boolean = false) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (focus) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun createToolbar() {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(4), dp(7), dp(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xF01B1B2B.toInt()); cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0xFF8B5CF6.toInt())
            }
        }
        val brand = TextView(this).apply {
            text = "D.A"; textSize = 15f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(0xFFC9B8FF.toInt()); gravity = Gravity.CENTER; setPadding(dp(7), 0, dp(7), 0)
        }
        row.addView(brand)
        button(row, "TEXT") { openTextEditor() }
        button(row, "WEB +") { openWebEditor() }
        button(row, "HIDE") { textVisible = !textVisible; floatingText?.visibility = if (textVisible) View.VISIBLE else View.GONE }
        button(row, "−") { minimizeToolbar() }
        button(row, "×") { stopOverlay() }
        toolbar = row
        val p = lp(-2, dp(48)).apply { x = dp(10); y = dp(70) }
        wm.addView(row, p)
        drag(brand, row, p)
        createBubble()
    }

    private fun button(row: LinearLayout, title: String, action: () -> Unit) {
        row.addView(TextView(this).apply {
            text = title; textSize = 10f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(dp(8), dp(10), dp(8), dp(10))
            setOnClickListener { action() }
        })
    }

    private fun createFloatingText() {
        val tv = TextView(this).apply {
            text = textValue; textSize = textSizeSp; setTextColor(textColor)
            gravity = Gravity.CENTER; setPadding(dp(3), dp(2), dp(3), dp(2))
            // Teks tanpa panel: background benar-benar transparan.
            background = null
            setShadowLayer(4f, 1f, 1f, Color.BLACK)
        }
        floatingText = tv
        val p = lp(-2, -2).apply { x = dp(10); y = dp(180) }
        wm.addView(tv, p)
        val scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                textSizeSp = (textSizeSp * detector.scaleFactor).coerceIn(10f, 120f)
                tv.textSize = textSizeSp
                return true
            }
        })
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        tv.setOnTouchListener { v, event ->
            scaleDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX=event.rawX; downY=event.rawY; startX=p.x; startY=p.y; moved=false; true }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress) {
                        val dx=event.rawX-downX; val dy=event.rawY-downY
                        if (kotlin.math.abs(dx)>dp(3) || kotlin.math.abs(dy)>dp(3)) moved=true
                        p.x=startX+dx.toInt(); p.y=startY+dy.toInt()
                        clampParams(p); try { wm.updateViewLayout(v,p) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved && !scaleDetector.isInProgress) openTextEditor(); true }
                else -> true
            }
        }
    }

    private fun updateFloatingText() {
        floatingText?.apply {
            text = textValue; textSize = textSizeSp; setTextColor(textColor)
            background = null; visibility = if (textVisible) View.VISIBLE else View.GONE
        }
    }

    private fun createBubble() {
        val b = TextView(this).apply {
            text = "D.A"; textSize = 13f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF7955E8.toInt()); cornerRadius = dp(18).toFloat()
            }
        }
        bubble = b
        val p = lp(dp(48), dp(48)).apply { x = dp(10); y = dp(430) }
        wm.addView(b, p); drag(b, b, p)
        b.setOnClickListener { showToolbar() }
    }

    private fun minimizeToolbar() {
        toolbar?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        toolbar = null
    }
    private fun showToolbar() { if (toolbar == null) createToolbar() }

    private fun editorBox(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(11), dp(13), dp(10))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xF5222435.toInt()); cornerRadius = dp(15).toFloat()
            setStroke(dp(1), 0xFF8B5CF6.toInt())
        }
        addView(TextView(this@OverlayService).apply {
            text = title; textSize = 14f; setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
    }

    private fun openTextEditor() {
        closeEditor()
        val box = editorBox("EDIT FLOATING TEXT")
        val input = EditText(this).apply {
            setText(textValue); hint = "Tulis teks..."
            setTextColor(Color.WHITE); setHintTextColor(0xFFAAAAAA.toInt())
            setPadding(dp(9), dp(7), dp(9), dp(7)); minLines = 2
            setBackgroundColor(0xFF34364A.toInt())
        }
        box.addView(input, LinearLayout.LayoutParams(-1, dp(82)).apply { topMargin = dp(9) })
        val size = SeekBar(this).apply {
            max = 68; progress = (textSizeSp.toInt() - 12).coerceIn(0, 68)
        }
        box.addView(TextView(this).apply { text = "Ukuran teks"; setTextColor(0xFFD5C9FF.toInt()) })
        box.addView(size)
        size.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) {
                textSizeSp = (v + 12).toFloat(); floatingText?.textSize = textSizeSp
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        val colors = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(), 0xFF7CFF6B.toInt(), Color.RED).forEach { c ->
            colors.addView(TextView(this).apply {
                text = "●"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(c)
                setPadding(dp(7), 0, dp(7), 0)
                setOnClickListener { textColor = c; floatingText?.setTextColor(c) }
            })
        }
        box.addView(colors)
        val actions = LinearLayout(this).apply { gravity = Gravity.END }
        actions.addView(TextView(this).apply {
            text = "TUTUP"; setTextColor(Color.WHITE); setPadding(dp(12), dp(13), dp(8), dp(7))
            setOnClickListener { closeEditor() }
        })
        actions.addView(TextView(this).apply {
            text = "SIMPAN"; setTextColor(0xFFCDBBFF.toInt()); setPadding(dp(12), dp(13), dp(8), dp(7))
            setOnClickListener { textValue = input.text.toString(); textVisible = true; updateFloatingText(); closeEditor() }
        })
        box.addView(actions)
        showEditor(box, input, 175)
    }

    private fun openWebEditor() {
        closeEditor()
        val box = editorBox("TAMBAH WEBSOURCE")
        val input = EditText(this).apply {
            hint = "Tempel URL browser-source baru"; setSingleLine(true)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setTextColor(Color.WHITE); setHintTextColor(0xFFAAAAAA.toInt())
            setPadding(dp(9), dp(7), dp(9), dp(7)); setBackgroundColor(0xFF34364A.toInt())
        }
        box.addView(input, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(9) })
        box.addView(TextView(this).apply {
            text = "${webFrames.size} WebSource sedang tampil. Setiap URL akan dibuat sebagai jendela terpisah."
            textSize = 11f; setTextColor(0xFFB9BCE0.toInt()); setPadding(0, dp(8), 0, 0)
        })
        val actions = LinearLayout(this).apply { gravity = Gravity.END }
        actions.addView(TextView(this).apply {
            text = "TUTUP"; setTextColor(Color.WHITE); setPadding(dp(12), dp(13), dp(8), dp(7))
            setOnClickListener { closeEditor() }
        })
        actions.addView(TextView(this).apply {
            text = "TAMBAHKAN"; setTextColor(0xFFCDBBFF.toInt()); setPadding(dp(12), dp(13), dp(8), dp(7))
            setOnClickListener {
                val url = normalize(input.text.toString())
                if (url.isNotBlank()) { addWebSource(url); closeEditor() }
                else Toast.makeText(this@OverlayService, "Masukkan URL terlebih dahulu", Toast.LENGTH_SHORT).show()
            }
        })
        box.addView(actions)
        showEditor(box, input, 180)
    }

    private fun showEditor(box: View, input: EditText, y: Int) {
        editor = box
        val p = lp(dp(330), -2, true).apply {
            x = dp(10); this.y = dp(y)
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        wm.addView(box, p)
        input.requestFocus()
        input.post { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
    }

    private fun closeEditor() {
        editor?.let {
            try {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(it.windowToken, 0)
                wm.removeView(it)
            } catch (_: Exception) {}
        }
        editor = null
    }

    private fun addWebSource(raw: String) {
        val url = normalize(raw)
        if (url.isBlank()) return
        val id = nextWebId++
        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }
        val title = TextView(this).apply {
            text = "WEB $id"; textSize = 10f; setTextColor(0xCCFFFFFF.toInt())
            setPadding(dp(5), dp(3), dp(4), dp(3)); setBackgroundColor(0x55000000)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "×"; textSize = 17f; setTextColor(Color.WHITE)
            setPadding(dp(8), dp(1), dp(8), dp(1)); setBackgroundColor(0x55000000)
            setOnClickListener { removeWebSource(id) }
        }
        header.addView(close)
        val view = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl(url)
        }
        frame.addView(header, LinearLayout.LayoutParams(-1, dp(34)))
        frame.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        val resize = TextView(this).apply {
            text = "⤢"; textSize = 17f; gravity = Gravity.CENTER
            setTextColor(0xCCFFFFFF.toInt()); setBackgroundColor(0x55000000)
            setPadding(dp(5), 0, dp(5), 0)
        }
        frame.addView(resize, LinearLayout.LayoutParams(dp(34), dp(27)).apply { gravity = Gravity.END })
        val width = (resources.displayMetrics.widthPixels * 0.78f).toInt().coerceAtLeast(dp(180))
        val height = (resources.displayMetrics.heightPixels * 0.32f).toInt().coerceAtLeast(dp(140))
        val p = lp(width, height).apply {
            x = dp(10 + ((id - 1) % 3) * 18)
            y = dp(120 + ((id - 1) % 4) * 24)
        }
        clampParams(p)
        wm.addView(frame, p)
        webFrames[id] = frame
        webViews[id] = view
        drag(title, frame, p)
        resize.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f; var startY = 0f; var startW = 0; var startH = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { startX=e.rawX; startY=e.rawY; startW=p.width; startH=p.height; return true }
                    MotionEvent.ACTION_MOVE -> {
                        p.width = (startW + e.rawX - startX).toInt().coerceIn(dp(150), resources.displayMetrics.widthPixels)
                        p.height = (startH + e.rawY - startY).toInt().coerceIn(dp(110), resources.displayMetrics.heightPixels)
                        clampParams(p)
                        try { wm.updateViewLayout(frame, p) } catch (_: Exception) {}
                        return true
                    }
                    MotionEvent.ACTION_UP -> return true
                }
                return true
            }
        })
    }

    private fun removeWebSource(id: Int) {
        webFrames.remove(id)?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        webViews.remove(id)?.let { it.stopLoading(); it.destroy() }
    }
    private fun clearWebSources() { webFrames.keys.toList().forEach { removeWebSource(it) } }

    private fun normalize(value: String): String {
        val v = value.trim()
        return if (v.isBlank() || v.startsWith("https://") || v.startsWith("http://")) v else "https://$v"
    }

    private fun drag(handle: View, target: View, params: WindowManager.LayoutParams) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx=event.rawX; sy=event.rawY; ox=params.x; oy=params.y; moved=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=event.rawX-sx; val dy=event.rawY-sy
                    if (kotlin.math.abs(dx)>dp(3) || kotlin.math.abs(dy)>dp(3)) moved=true
                    params.x=ox+dx.toInt(); params.y=oy+dy.toInt()
                    clampParams(params)
                    try { wm.updateViewLayout(target,params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved && handle===target) handle.performClick(); true }
                else -> true
            }
        }
    }

    private fun clampParams(p: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val maxX = (dm.widthPixels - if (p.width > 0) p.width else dp(80)).coerceAtLeast(0)
        val maxY = (dm.heightPixels - if (p.height > 0) p.height else dp(60)).coerceAtLeast(0)
        p.x = p.x.coerceIn(0, maxX)
        p.y = p.y.coerceIn(0, maxY)
    }

    private fun clampAllWindows() {
        if (!::wm.isInitialized) return
        val entries = mutableListOf<Pair<View, WindowManager.LayoutParams>>()
        fun add(v: View?) {
            if (v != null) {
                val p = v.layoutParams as? WindowManager.LayoutParams
                if (p != null) entries.add(v to p)
            }
        }
        add(toolbar); add(bubble); add(floatingText)
        webFrames.values.forEach { add(it) }
        entries.forEach { (v,p) ->
            clampParams(p)
            try { wm.updateViewLayout(v,p) } catch (_: Exception) {}
        }
    }

    private fun stopOverlay() {
        closeEditor()
        clearWebSources()
        listOf(toolbar, bubble, floatingText).forEach { view ->
            view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        }
        toolbar = null; bubble = null; floatingText = null
        orientationListener?.disable(); orientationListener = null
        stopForeground(true); stopSelf()
    }
    override fun onDestroy() {
        orientationListener?.disable(); orientationListener = null
        if (::wm.isInitialized) stopOverlay()
        super.onDestroy()
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}