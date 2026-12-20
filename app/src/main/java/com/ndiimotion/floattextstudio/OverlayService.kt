package com.ndiimotion.floattextstudio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import android.text.InputType
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.max

class OverlayService : Service() {
    companion object {
        const val ACTION_START = "com.ndiimotion.floattextstudio.START"
        const val ACTION_STOP = "com.ndiimotion.floattextstudio.STOP"
    }

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var bubble: TextView? = null
    private var editorPanel: View? = null
    private var widgetPicker: View? = null
    private var modal: View? = null
    private var editMode = false
    private var nextId = 1
    private var lastTextId: Int? = null
    private val widgets = linkedMapOf<Int, Widget>()
    private var orientationListener: OrientationEventListener? = null

    private val blue = 0xFF2D7DEB.toInt()
    private val panelColor = 0xFF202020.toInt()
    private val cardColor = 0xFF2B2B2B.toInt()
    private val palette = intArrayOf(
        Color.WHITE, Color.YELLOW, Color.CYAN, 0xFFFF66CC.toInt(),
        0xFF7CFF6B.toInt(), Color.RED, 0xFFFFA500.toInt()
    )

    private data class Widget(
        val id: Int,
        val web: Boolean,
        val root: FrameLayout,
        val lp: WindowManager.LayoutParams,
        val header: LinearLayout,
        val resize: TextView,
        val moveHandle: TextView,
        var webView: WebView? = null,
        var textView: TextView? = null,
        var text: String = "",
        var url: String = "",
        var size: Float = 34f,
        var color: Int = Color.WHITE,
        var opacity: Int = 100
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopOverlay()
            return START_NOT_STICKY
        }
        startForegroundCompat()
        if (!::wm.isInitialized) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (bubble == null) {
            createBubble()
            restoreWidgets()
        }
        if (orientationListener == null) {
            orientationListener = object : OrientationEventListener(this) {
                override fun onOrientationChanged(orientation: Int) {
                    handler.removeCallbacksAndMessages(null)
                    handler.postDelayed({ clampAll() }, 250)
                }
            }.also { if (it.canDetectOrientation()) it.enable() }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val channel = "da_overlay_channel"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, "D.A Overlays", NotificationManager.IMPORTANCE_LOW))
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        startForeground(77, builder.setContentTitle("D.A OVERLAYS aktif")
            .setContentText("WebSource dan Text overlay siap digunakan")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build())
    }

    private fun lp(width: Int, height: Int, focusable: Boolean = false) =
        WindowManager.LayoutParams(width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                (if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

    private fun createBubble() {
        val view = TextView(this).apply {
            text = "D.A"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            background = rounded(blue, 0, 25)
            elevation = dp(5).toFloat()
        }
        bubble = view
        val params = lp(dp(54), dp(54)).apply { x = dp(12); y = dp(230) }
        wm.addView(view, params)
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = event.rawX; sy = event.rawY; ox = params.x; oy = params.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - sx; val dy = event.rawY - sy
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) moved = true
                    params.x = ox + dx.toInt(); params.y = oy + dy.toInt()
                    clamp(params)
                    try { wm.updateViewLayout(view, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleEditor()
                    true
                }
                else -> true
            }
        }
    }

    private fun toggleEditor() {
        if (editorPanel != null || widgetPicker != null) {
            remove(editorPanel); editorPanel = null
            remove(widgetPicker); widgetPicker = null
            editMode = false
            refreshWidgets()
        } else {
            editMode = true
            refreshWidgets()
            showEditorPanel()
        }
    }

    private fun showEditorPanel() {
        remove(widgetPicker); widgetPicker = null
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(7), dp(14), dp(8))
            background = rounded(0xF21D1D1D.toInt(), 0, 20)
            elevation = dp(8).toFloat()
        }
        val dragHandle = TextView(this).apply {
            text = "━━━━"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFF888888.toInt())
            contentDescription = "Geser panel editor"
        }
        panel.addView(dragHandle, LinearLayout.LayoutParams(-1, dp(24)))
        val tabs = LinearLayout(this).apply { gravity = Gravity.CENTER }
        tabs.addView(tab("Editor", true) { editMode = true; refreshWidgets() }, weight())
        tabs.addView(tab("Stream", false) {
            Toast.makeText(this@OverlayService, "Mode Stream", Toast.LENGTH_SHORT).show()
        }, weight())
        tabs.addView(tab("Activity", false) {
            Toast.makeText(this@OverlayService, "Activity belum tersedia", Toast.LENGTH_SHORT).show()
        }, weight())
        panel.addView(tabs, LinearLayout.LayoutParams(-1, dp(35)))

        val actions = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(panelAction("Remove all", "▣") { removeAllWidgets() }, weight())
        actions.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(TextView(this).apply {
            text = "+"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(blue, 0, 50)
            elevation = dp(4).toFloat()
            setOnClickListener { showWidgetPicker() }
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        actions.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(panelAction("Layers", "◆") {
            Toast.makeText(this@OverlayService, "${widgets.size} widget aktif", Toast.LENGTH_SHORT).show()
        }, weight())
        panel.addView(actions, LinearLayout.LayoutParams(-1, dp(58)))

        editorPanel = panel
        // Panel editor mengambang di tengah-bawah dan dapat dipindahkan lewat handle.
        val panelWidth = (screenWidth() * .78f).toInt().coerceIn(dp(260), dp(360))
        val params = lp(panelWidth, dp(128)).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenWidth() - panelWidth) / 2).coerceAtLeast(0)
            y = (screenHeight() * .58f).toInt().coerceAtMost(screenHeight() - dp(150))
        }
        var startX = 0f
        var startY = 0f
        var originX = 0
        var originY = 0
        dragHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX; startY = event.rawY
                    originX = params.x; originY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = originX + (event.rawX - startX).toInt()
                    params.y = originY + (event.rawY - startY).toInt()
                    clamp(params)
                    try { wm.updateViewLayout(panel, params) } catch (_: Exception) {}
                    true
                }
                else -> true
            }
        }
        wm.addView(panel, params)
    }

    private fun showWidgetPicker() {
        remove(editorPanel); editorPanel = null
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(9), dp(18), dp(20))
            background = rounded(0xFF202020.toInt(), 0, 22)
            elevation = dp(10).toFloat()
        }
        sheet.addView(TextView(this).apply {
            text = "━"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xFF777777.toInt())
        }, LinearLayout.LayoutParams(-1, dp(20)))
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(this).apply {
            text = "Add widget"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, dp(42), 1f))
        top.addView(TextView(this).apply {
            text = "×"; textSize = 26f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            setOnClickListener { closePicker() }
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        sheet.addView(top)
        sheet.addView(TextView(this).apply {
            text = "Create widget"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF9E9E9E.toInt())
            setPadding(0, dp(14), 0, dp(8))
        })
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
        row.addView(tile("🌐", "Web-source", 0xFF438CC6.toInt()) {
            closePicker(); showEditorPanel(); showWebForm(null)
        }, weight())
        row.addView(tile("T", "Text", blue) {
            closePicker(); showEditorPanel(); showTextForm(null)
        }, weight())
        row.addView(tile("✎", "Edit text", 0xFFC66A91.toInt()) {
            closePicker(); showEditorPanel()
            val existing = lastTextId?.let { widgets[it] } ?: widgets.values.lastOrNull { !it.web }
            if (existing == null) {
                Toast.makeText(this@OverlayService, "Belum ada Text. Tambahkan Text terlebih dahulu.", Toast.LENGTH_SHORT).show()
            } else {
                showTextForm(existing)
            }
        }, weight())
        sheet.addView(row, LinearLayout.LayoutParams(-1, dp(112)))
        widgetPicker = sheet
        val params = lp(-1, dp(270)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 0
        }
        wm.addView(sheet, params)
    }

    private fun closePicker() {
        remove(widgetPicker)
        widgetPicker = null
    }

    private fun tile(icon: String, name: String, color: Int, action: () -> Unit): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { action() }
        }
        tile.addView(TextView(this).apply {
            text = icon; textSize = 25f; gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = rounded(color, 0, 18)
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        tile.addView(TextView(this).apply {
            text = name; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(0, dp(8), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        return tile
    }

    private fun tab(name: String, selected: Boolean, action: () -> Unit) = TextView(this).apply {
        text = name
        gravity = Gravity.CENTER
        textSize = 13f
        setTextColor(if (selected) Color.BLACK else 0xFFBDBDBD.toInt())
        background = if (selected) rounded(Color.WHITE, 0, 30) else null
        setOnClickListener { action() }
    }

    private fun panelAction(name: String, icon: String, action: () -> Unit) =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setOnClickListener { action() }
            addView(TextView(this@OverlayService).apply {
                text = icon; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
            addView(TextView(this@OverlayService).apply {
                text = name; textSize = 12f; setTextColor(Color.WHITE); setPadding(dp(5), 0, 0, 0)
            })
        }

    private fun createWidget(web: Boolean): Widget {
        val id = nextId++
        val root = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        val content: View = if (web) {
            WebView(this).apply {
                setBackgroundColor(Color.TRANSPARENT)
                isClickable = true
                isFocusable = true
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }
        } else {
            TextView(this).apply {
                text = "Tulis teks di sini"
                textSize = 34f
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                includeFontPadding = false
                setPadding(dp(5), dp(6), dp(5), dp(6))
                paintFlags = paintFlags or Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                background = null
            }
        }
        root.addView(content, FrameLayout.LayoutParams(-1, -1))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), 0, dp(4), 0)
            background = rounded(0xCC252525.toInt(), 0, 5)
            visibility = View.GONE
        }
        header.addView(TextView(this).apply {
            text = if (web) "Web $id" else "Text $id"
            textSize = 10f; setTextColor(Color.WHITE); setPadding(dp(5), 0, dp(5), 0)
        }, LinearLayout.LayoutParams(0, -1, 1f))
        header.addView(control("⚙") { editWidget(id) }, LinearLayout.LayoutParams(dp(34), dp(30)))
        header.addView(control("×") { removeWidget(id) }, LinearLayout.LayoutParams(dp(30), dp(30)))
        root.addView(header, FrameLayout.LayoutParams(-1, dp(31), Gravity.TOP))

        val resize = TextView(this).apply {
            text = "↘"; textSize = 25f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); background = rounded(0xCC252525.toInt(), 0, 6)
            visibility = View.GONE
        }
        root.addView(resize, FrameLayout.LayoutParams(dp(50), dp(50), Gravity.BOTTOM or Gravity.RIGHT))

        val moveHandle = TextView(this).apply {
            text = "⠿"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(0xCC202020.toInt(), 0, 24)
            elevation = dp(6).toFloat()
            visibility = View.GONE
            contentDescription = "Geser overlay"
        }
        root.addView(moveHandle, FrameLayout.LayoutParams(dp(54), dp(42), Gravity.CENTER))

        val width = if (web) (screenWidth() * .58f).toInt().coerceAtLeast(dp(150)) else dp(240)
        val height = if (web) (screenHeight() * .20f).toInt().coerceAtLeast(dp(110)) else dp(64)
        val params = lp(width, height).apply {
            x = dp(24 + ((id - 1) % 3) * 18)
            y = dp(150 + ((id - 1) % 4) * 24)
        }
        val item = Widget(id, web, root, params, header, resize, moveHandle)
        if (web) item.webView = content as WebView else item.textView = content as TextView
        widgets[id] = item
        wm.addView(root, params)
        applyMode(item)
        header.setOnTouchListener(dragListener(item))
        moveHandle.setOnTouchListener(dragListener(item))
        resize.setOnTouchListener(resizeListener(item))
        return item
    }

    private fun control(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 17f; gravity = Gravity.CENTER
        setTextColor(Color.WHITE); setOnClickListener { action() }
    }

    private fun dragListener(item: Widget): View.OnTouchListener {
        var data: FloatArray? = null
        return View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    data = floatArrayOf(event.rawX, event.rawY, item.lp.x.toFloat(), item.lp.y.toFloat())
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    data?.let {
                        item.lp.x = it[2].toInt() + (event.rawX - it[0]).toInt()
                        item.lp.y = it[3].toInt() + (event.rawY - it[1]).toInt()
                        clamp(item.lp)
                        try { wm.updateViewLayout(item.root, item.lp) } catch (_: Exception) {}
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun resizeListener(item: Widget): View.OnTouchListener {
        var data: FloatArray? = null
        return View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    data = floatArrayOf(event.rawX, event.rawY, item.lp.width.toFloat(), item.lp.height.toFloat())
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    data?.let {
                        item.lp.width = (it[2] + event.rawX - it[0]).toInt().coerceIn(dp(90), screenWidth())
                        item.lp.height = (it[3] + event.rawY - it[1]).toInt().coerceIn(dp(48), screenHeight())
                        clamp(item.lp)
                        try { wm.updateViewLayout(item.root, item.lp) } catch (_: Exception) {}
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun applyMode(item: Widget) {
        item.header.visibility = if (editMode) View.VISIBLE else View.GONE
        item.resize.visibility = if (editMode) View.VISIBLE else View.GONE
        item.moveHandle.visibility = if (editMode) View.VISIBLE else View.GONE
        item.root.foreground = if (editMode) GradientDrawable().apply {
            setColor(Color.TRANSPARENT); setStroke(dp(1), blue)
        } else null
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        // Web-source tetap menerima sentuhan pada mode biasa agar tombol/alert
        // di halaman browser dapat digunakan. Text overlay dibuat tembus sentuhan
        // supaya tidak menghalangi kontrol game. Saat mode Editor semua widget
        // menerima sentuhan untuk drag, resize, dan pengaturan.
        if (!editMode && !item.web) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        item.lp.flags = flags
        try { wm.updateViewLayout(item.root, item.lp) } catch (_: Exception) {}
    }

    private fun refreshWidgets() = widgets.values.forEach { applyMode(it) }

    private fun showTextForm(existing: Widget?) {
        val created = existing == null
        val item = existing ?: createWidget(false)
        lastTextId = item.id
        val panel = formPanel(if (existing == null) "Add text" else "Edit text")
        val input = EditText(this).apply {
            setText(item.text.ifBlank { "Tulis teks di sini" })
            hint = "Tulis teks overlay"
            setTextColor(Color.WHITE); setHintTextColor(0xFF9E9E9E.toInt())
            textSize = 16f; minLines = 2; maxLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(cardColor, 0, 9)
        }
        field(panel, "TEXT", input, dp(94))
        val sizeLabel = caption("Font size: ${item.size.toInt()} sp")
        panel.addView(sizeLabel)
        val sizeBar = seek(item.size.toInt() - 12, 88)
        panel.addView(sizeBar, LinearLayout.LayoutParams(-1, dp(42)))
        sizeBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                item.size = (value + 12).toFloat()
                sizeLabel.text = "Font size: ${item.size.toInt()} sp"
                item.textView?.textSize = item.size
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        panel.addView(caption("TEXT COLOR"))
        val colors = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        palette.forEach { color ->
            colors.addView(TextView(this).apply {
                text = if (item.color == color) "✓" else "●"
                textSize = if (item.color == color) 15f else 22f
                gravity = Gravity.CENTER; setTextColor(color)
                setOnClickListener {
                    item.color = color; item.textView?.setTextColor(color)
                    for (i in 0 until colors.childCount) {
                        val child = colors.getChildAt(i) as TextView
                        val selected = palette[i] == color
                        child.text = if (selected) "✓" else "●"
                        child.textSize = if (selected) 15f else 22f
                    }
                }
            }, LinearLayout.LayoutParams(0, dp(46), 1f))
        }
        panel.addView(colors)
        showModal(panel, input, onCancel = {
            if (created) removeWidget(item.id)
        }) {
            item.text = input.text.toString()
            item.textView?.apply {
                text = item.text
                textSize = item.size
                setTextColor(item.color)
                paintFlags = paintFlags or Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG
            }
            editMode = true
            refreshWidgets()
        }
    }

    private fun showWebForm(existing: Widget?) {
        val created = existing == null
        val item = existing ?: createWidget(true)
        val panel = formPanel(if (existing == null) "Add Web-source" else "Web-source settings")
        val url = EditText(this).apply {
            setText(item.url)
            hint = "Paste browser-source URL / Sociabuzz"
            setTextColor(Color.WHITE); setHintTextColor(0xFF9E9E9E.toInt())
            textSize = 14f; setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(cardColor, 0, 9)
        }
        field(panel, "ADDRESS URL", url, dp(50))
        val dimensions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val widthInput = numberField(item.lp.width.toString())
        val heightInput = numberField(item.lp.height.toString())
        val w = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(caption("WIDTH (PX)")); addView(widthInput, LinearLayout.LayoutParams(-1, dp(48)))
        }
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(caption("HEIGHT (PX)")); addView(heightInput, LinearLayout.LayoutParams(-1, dp(48)))
        }
        dimensions.addView(w, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(10) })
        dimensions.addView(h, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(dimensions)
        val opacityLabel = caption("WIDGET TRANSPARENCY: ${item.opacity}%")
        panel.addView(opacityLabel)
        val opacityBar = seek(item.opacity, 100)
        panel.addView(opacityBar, LinearLayout.LayoutParams(-1, dp(42)))
        opacityBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                item.opacity = value
                opacityLabel.text = "WIDGET TRANSPARENCY: $value%"
                item.webView?.alpha = value / 100f
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        showModal(panel, url, onCancel = {
            if (created) removeWidget(item.id)
        }) {
            item.url = url.text.toString().trim().let {
                if (it.isBlank() || it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
            }
            item.lp.width = (widthInput.text.toString().toIntOrNull() ?: item.lp.width).coerceIn(dp(150), screenWidth())
            item.lp.height = (heightInput.text.toString().toIntOrNull() ?: item.lp.height).coerceIn(dp(110), screenHeight())
            item.webView?.alpha = item.opacity / 100f
            clamp(item.lp)
            try { wm.updateViewLayout(item.root, item.lp) } catch (_: Exception) {}
            if (item.url.isNotBlank()) item.webView?.loadUrl(item.url)
            editMode = true
            refreshWidgets()
        }
    }

    private fun editWidget(id: Int) {
        val item = widgets[id] ?: return
        if (item.web) showWebForm(item) else showTextForm(item)
    }

    private fun formPanel(title: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(14))
        background = rounded(panelColor, 0, 14)
        addView(TextView(this@OverlayService).apply {
            text = title; textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); setPadding(0, 0, 0, dp(12))
        })
    }

    private fun field(parent: LinearLayout, name: String, view: View, height: Int) {
        parent.addView(caption(name))
        parent.addView(view, LinearLayout.LayoutParams(-1, height).apply { bottomMargin = dp(10) })
    }

    private fun caption(value: String) = TextView(this).apply {
        text = value; textSize = 11f
        setTextColor(0xFF9E9E9E.toInt())
        setPadding(0, dp(7), 0, dp(6))
    }

    private fun numberField(value: String) = EditText(this).apply {
        setText(value); setTextColor(Color.WHITE); textSize = 14f
        inputType = InputType.TYPE_CLASS_NUMBER
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = rounded(cardColor, 0, 9)
    }

    private fun seek(progressValue: Int, maxValue: Int) = SeekBar(this).apply {
        max = maxValue
        progress = progressValue.coerceIn(0, maxValue)
        progressTintList = android.content.res.ColorStateList.valueOf(blue)
        thumbTintList = android.content.res.ColorStateList.valueOf(blue)
    }

    private fun showModal(panel: LinearLayout, input: EditText, onCancel: () -> Unit = {}, save: () -> Unit) {
        closeModal()
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(0x99000000.toInt())
            isClickable = true
        }
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(panel)
        }
        val buttons = LinearLayout(this).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        buttons.addView(TextView(this).apply {
            text = "CANCEL"; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { onCancel(); closeModal() }
        })
        buttons.addView(TextView(this).apply {
            text = "SAVE"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(blue, 0, 9)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { save(); closeModal() }
        })
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panelColor, 0, 16)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(buttons, LinearLayout.LayoutParams(-1, dp(58)))
        }
        overlay.addView(content, FrameLayout.LayoutParams(-1, -1).apply {
            setMargins(dp(12), dp(42), dp(12), dp(42))
        })
        modal = overlay
        val params = lp(-1, -1, true).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            dimAmount = .35f
        }
        wm.addView(overlay, params)
        input.requestFocus()
        input.postDelayed({
            try {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Exception) {}
        }, 180)
    }

    private fun closeModal() {
        modal?.let {
            try {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(it.windowToken, 0)
            } catch (_: Exception) {}
            remove(it)
        }
        modal = null
    }

    private fun removeWidget(id: Int, persist: Boolean = true) {
        val item = widgets.remove(id) ?: return
        if (lastTextId == id) lastTextId = widgets.values.lastOrNull { !it.web }?.id
        remove(item.root)
        item.webView?.apply {
            stopLoading()
            loadUrl("about:blank")
            removeAllViews()
            destroy()
        }
        if (persist) saveWidgets()
    }

    private fun removeAllWidgets() {
        closeModal()
        widgets.keys.toList().forEach { removeWidget(it) }
        Toast.makeText(this, "Semua widget dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun saveWidgets() {
        if (!::wm.isInitialized) return
        val array = JSONArray()
        widgets.values.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id); put("web", item.web)
                put("x", item.lp.x); put("y", item.lp.y)
                put("width", item.lp.width); put("height", item.lp.height)
                put("text", item.text); put("url", item.url)
                put("size", item.size.toDouble()); put("color", item.color)
                put("opacity", item.opacity)
            })
        }
        getSharedPreferences("da_overlay_state", MODE_PRIVATE).edit()
            .putString("widgets", array.toString()).putInt("next_id", nextId).apply()
    }

    private fun restoreWidgets() {
        val prefs = getSharedPreferences("da_overlay_state", MODE_PRIVATE)
        val raw = prefs.getString("widgets", null) ?: return
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val saved = array.getJSONObject(i)
                val id = saved.optInt("id", nextId)
                val item = createWidget(saved.optBoolean("web", false))
                if (item.id != id) {
                    widgets.remove(item.id); widgets[id] = item
                    (item.header.getChildAt(0) as? TextView)?.text = if (item.web) "Web $id" else "Text $id"
                }
                item.text = saved.optString("text", ""); item.url = saved.optString("url", "")
                item.size = saved.optDouble("size", 34.0).toFloat()
                item.color = saved.optInt("color", Color.WHITE); item.opacity = saved.optInt("opacity", 100)
                item.lp.x = saved.optInt("x", item.lp.x); item.lp.y = saved.optInt("y", item.lp.y)
                item.lp.width = saved.optInt("width", item.lp.width); item.lp.height = saved.optInt("height", item.lp.height)
                clamp(item.lp)
                item.textView?.apply { text = item.text.ifBlank { "Tulis teks di sini" }; textSize = item.size; setTextColor(item.color) }
                item.webView?.apply { alpha = item.opacity / 100f; if (item.url.isNotBlank()) loadUrl(item.url) }
                try { wm.updateViewLayout(item.root, item.lp) } catch (_: Exception) {}
                if (!item.web) lastTextId = id
                nextId = max(nextId, id + 1)
            }
            nextId = max(nextId, prefs.getInt("next_id", nextId)); refreshWidgets()
        } catch (_: Exception) { Toast.makeText(this, "Data overlay tersimpan tidak dapat dibaca", Toast.LENGTH_LONG).show() }
    }

    private fun remove(view: View?) {
        if (view != null) try { wm.removeView(view) } catch (_: Exception) {}
    }

    private fun clampAll() {
        if (!::wm.isInitialized) return
        widgets.values.forEach {
            clamp(it.lp)
            try { wm.updateViewLayout(it.root, it.lp) } catch (_: Exception) {}
        }
        bubble?.let { view ->
            val params = view.layoutParams as? WindowManager.LayoutParams
            if (params != null) {
                clamp(params)
                try { wm.updateViewLayout(view, params) } catch (_: Exception) {}
            }
        }
    }

    private fun clamp(params: WindowManager.LayoutParams) {
        params.x = params.x.coerceIn(0, max(0, screenWidth() - if (params.width > 0) params.width else dp(70)))
        params.y = params.y.coerceIn(0, max(0, screenHeight() - if (params.height > 0) params.height else dp(70)))
    }

    private fun screenWidth(): Int {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return metrics.widthPixels
    }

    private fun screenHeight(): Int {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return metrics.heightPixels
    }

    private fun weight() = LinearLayout.LayoutParams(0, -1, 1f)

    private fun rounded(color: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun stopOverlay() {
        saveWidgets()
        closeModal()
        remove(widgetPicker); widgetPicker = null
        remove(editorPanel); editorPanel = null
        widgets.keys.toList().forEach { removeWidget(it, persist = false) }
        remove(bubble); bubble = null
        orientationListener?.disable(); orientationListener = null
        handler.removeCallbacksAndMessages(null)
        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        if (::wm.isInitialized) {
            closeModal()
            remove(widgetPicker)
            remove(editorPanel)
            saveWidgets()
            widgets.keys.toList().forEach { removeWidget(it, persist = false) }
            remove(bubble); bubble = null
        }
        orientationListener?.disable(); orientationListener = null
        super.onDestroy()
    }
}