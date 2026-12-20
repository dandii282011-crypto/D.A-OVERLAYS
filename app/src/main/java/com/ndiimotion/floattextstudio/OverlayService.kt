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
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import android.text.InputType

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var toolbar: View? = null
    private var bubble: TextView? = null
    private var floatingText: TextView? = null
    private var web: WebView? = null
    private var editor: View? = null
    private var note: EditText? = null
    private var textValue = "WELCOME TO MY LIVE!"
    private var textSizePx = 32f
    private var textColor = Color.WHITE
    private var webUrl = ""
    private var textX = 0
    private var textY = 220
    private var webX = 20
    private var webY = 330
    private var webW = 360
    private var webH = 260
    private var minimized = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        textValue = intent?.getStringExtra("text") ?: textValue
        textSizePx = (intent?.getIntExtra("size", 32) ?: 32).toFloat()
        textColor = intent?.getIntExtra("color", Color.WHITE) ?: Color.WHITE
        webUrl = normalize(intent?.getStringExtra("url").orEmpty())
        webW = (intent?.getIntExtra("web_width", 360) ?: 360).coerceIn(160, 900)
        webH = (intent?.getIntExtra("web_height", 260) ?: 260).coerceIn(100, 900)
        if (!::wm.isInitialized) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (toolbar == null) createToolbar()
        if (floatingText == null) createFloatingText() else floatingText?.apply {
            text = textValue
            textSize = textSizePx
            setTextColor(textColor)
            visibility = View.VISIBLE
        }
        if (webUrl.isNotBlank()) showWeb() else removeWeb()
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val id = "da_overlay"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(id, "D.A Overlays", NotificationManager.IMPORTANCE_LOW))
        val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, id) else Notification.Builder(this)
        startForeground(77, n.setContentTitle("D.A OVERLAYS aktif").setContentText("Floating toolbar berjalan").setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build())
    }

    private fun lp(w: Int, h: Int, focus: Boolean = false) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (focus) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun createToolbar() {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(5), dp(7), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xF01B1B2B.toInt()); cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0xFF8B5CF6.toInt())
            }
        }
        val brand = TextView(this).apply { text = "D.A"; textSize = 16f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(0xFFC9B8FF.toInt()); gravity = Gravity.CENTER; setPadding(dp(7),0,dp(7),0) }
        row.addView(brand)
        addButton(row, "T") { openEditor(false) }
        addButton(row, "WEB") { openEditor(true) }
        addButton(row, "SHOW") { floatingText?.visibility = if (floatingText?.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        addButton(row, "−") { minimizeToolbar() }
        addButton(row, "×") { stopOverlay() }
        toolbar = row
        val p = lp(-2, dp(52)).apply { x = dp(12); y = dp(80) }
        wm.addView(row, p)
        drag(brand, row, p)
        createBubble()
    }

    private fun addButton(row: LinearLayout, label: String, click: () -> Unit) {
        row.addView(TextView(this).apply {
            text = label; textSize = 11f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(dp(10),dp(10),dp(10),dp(10))
            setOnClickListener { click() }
        })
    }

    private fun createFloatingText() {
        val tv = TextView(this).apply {
            text = textValue; textSize = textSizePx; setTextColor(textColor)
            gravity = Gravity.CENTER; setPadding(dp(5),dp(3),dp(5),dp(3))
            setBackgroundColor(Color.TRANSPARENT)
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
        }
        floatingText = tv
        val p = lp(-2, -2).apply { x = dp(textX); y = dp(textY) }
        wm.addView(tv, p)
        drag(tv, tv, p)
        tv.setOnClickListener { openEditor(false) }
    }

    private fun createBubble() {
        val b = TextView(this).apply {
            text = "D.A"; textSize = 14f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0xFF7955E8.toInt()); cornerRadius = dp(18).toFloat() }
            elevation = dp(8).toFloat()
        }
        bubble = b
        val p = lp(dp(50), dp(50)).apply { x = dp(10); y = dp(400) }
        wm.addView(b, p)
        drag(b, b, p)
        b.setOnClickListener { showToolbar() }
    }

    private fun minimizeToolbar() {
        toolbar?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        toolbar = null; minimized = true
    }

    private fun showToolbar() {
        if (toolbar == null) { createToolbar(); minimized = false }
    }

    private fun openEditor(webMode: Boolean) {
        editor?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(12))
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0xF5222435.toInt()); cornerRadius = dp(16).toFloat(); setStroke(dp(1),0xFF8B5CF6.toInt()) }
        }
        box.addView(TextView(this).apply { text = if(webMode) "WEB SOURCE / ALERT" else "EDIT FLOATING TEXT"; textSize=15f; setTextColor(Color.WHITE); typeface=android.graphics.Typeface.DEFAULT_BOLD })
        val input = EditText(this).apply {
            setText(if(webMode) webUrl else textValue)
            hint = if(webMode) "https://browser-source..." else "Tulis teks live..."
            setTextColor(Color.WHITE); setHintTextColor(0xFFAAAAAA.toInt())
            setPadding(dp(10),dp(8),dp(10),dp(8)); setBackgroundColor(0xFF34364A.toInt())
            if(webMode) { setSingleLine(true); inputType=InputType.TYPE_TEXT_VARIATION_URI }
        }
        box.addView(input, LinearLayout.LayoutParams(-1, dp(if(webMode) 52 else 100)).apply { topMargin=dp(10) })
        if (!webMode) {
            val size = SeekBar(this).apply { max=88; progress=(textSizePx.toInt()-12).coerceIn(0,88) }
            box.addView(TextView(this).apply { text="Ukuran teks"; setTextColor(0xFFD5C9FF.toInt()) })
            box.addView(size)
            val colors = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            listOf(Color.WHITE,Color.YELLOW,Color.CYAN,0xFFFF66CC.toInt(),0xFF7CFF6B.toInt(),Color.RED).forEach { c ->
                colors.addView(TextView(this).apply { text="●"; textSize=25f; gravity=Gravity.CENTER; setTextColor(c); setPadding(dp(8),0,dp(8),0); setOnClickListener { textColor=c; floatingText?.setTextColor(c) } })
            }
            box.addView(colors)
            size.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean) { textSizePx=(v+12).toFloat(); floatingText?.textSize=textSizePx }
                override fun onStartTrackingTouch(s:SeekBar?) {}
                override fun onStopTrackingTouch(s:SeekBar?) {}
            })
        }
        val actions = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.END }
        val save = TextView(this).apply { text="SIMPAN"; setTextColor(0xFFCDBBFF.toInt()); setPadding(dp(16),dp(14),dp(8),dp(8)); setOnClickListener {
            if(webMode) { webUrl=normalize(input.text.toString()); if(webUrl.isBlank()) removeWeb() else showWeb() }
            else { textValue=input.text.toString(); floatingText?.text=textValue }
            closeEditor()
        } }
        val close = TextView(this).apply { text="TUTUP"; setTextColor(Color.WHITE); setPadding(dp(12),dp(14),dp(8),dp(8)); setOnClickListener { closeEditor() } }
        actions.addView(close); actions.addView(save); box.addView(actions)
        editor=box
        val p=lp(dp(330),-2,true).apply { x=dp(12); y=dp(150); flags=flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH }
        wm.addView(box,p)
        input.requestFocus()
        input.post { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT) }
    }

    private fun closeEditor() {
        editor?.let { try { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(it.windowToken,0); wm.removeView(it) } catch (_:Exception) {} }
        editor=null
    }

    private fun showTools() {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(8)); background=android.graphics.drawable.GradientDrawable().apply { setColor(0xF5222435.toInt()); cornerRadius=dp(14).toFloat() } }
        listOf("CATATAN","CLIPBOARD","STOPWATCH","SEMBUNYIKAN TEKS","TUTUP TOOLS").forEach { item ->
            val b=TextView(this).apply { text=item; setTextColor(Color.WHITE); textSize=13f; setPadding(dp(12),dp(12),dp(12),dp(12)) }
            b.setOnClickListener {
                when(item) {
                    "CATATAN" -> openNote()
                    "CLIPBOARD" -> { val cm=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager; textValue=if(cm.hasPrimaryClip()) cm.primaryClip?.getItemAt(0)?.coerceToText(this).toString() else "Clipboard kosong"; floatingText?.text=textValue }
                    "STOPWATCH" -> { textValue="00:00"; floatingText?.text=textValue; toast("Stopwatch: gunakan teks overlay; kontrol timer lengkap menyusul") }
                    "SEMBUNYIKAN TEKS" -> floatingText?.visibility=View.GONE
                }
                if(item!="CATATAN") { try { wm.removeView(box) } catch (_:Exception) {} }
            }
            box.addView(b)
        }
        val p=lp(dp(210),-2).apply { x=dp(150); y=dp(140) }
        wm.addView(box,p)
    }

    private fun openNote() {
        val e=EditText(this).apply { setText(textValue); setTextColor(Color.WHITE); setHint("Catatan..."); setBackgroundColor(0xEE25283A.toInt()); minLines=3 }
        val p=lp(dp(280),dp(160),true).apply { x=dp(20); y=dp(470) }
        wm.addView(e,p); e.setOnFocusChangeListener { _,has -> if(!has) { textValue=e.text.toString(); floatingText?.text=textValue; try { wm.removeView(e) } catch (_:Exception) {} } }
    }

    private fun showWeb() {
        if(webUrl.isBlank()) return
        removeWeb()
        val frame=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.TRANSPARENT) }
        val head=TextView(this).apply { text="D.A WEB SOURCE   ⋮   ×"; textSize=12f; setTextColor(Color.WHITE); setPadding(dp(10),dp(7),dp(10),dp(7)); setBackgroundColor(0xDD252538.toInt()); setOnClickListener { removeWeb() } }
        val view=WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT); setLayerType(View.LAYER_TYPE_HARDWARE,null)
            settings.javaScriptEnabled=true; settings.domStorageEnabled=true
            settings.loadsImagesAutomatically=true; settings.mixedContentMode=WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient=WebViewClient(); webChromeClient=WebChromeClient()
            loadUrl(webUrl)
        }
        web=view; frame.addView(head,LinearLayout.LayoutParams(-1,dp(32))); frame.addView(view,LinearLayout.LayoutParams(-1,0,1f))
        val p=lp(dp(webW),dp(webH)).apply { x=dp(webX); y=dp(webY) }
        wm.addView(frame,p); webFrame=frame; drag(head,frame,p)
    }
    private var webFrame: View?=null
    private fun removeWeb() {
        webFrame?.let { try { wm.removeView(it) } catch (_:Exception) {} }; webFrame=null
        web?.let { it.stopLoading(); it.destroy() }; web=null
    }

    private fun normalize(v:String)=if(v.isBlank()||v.startsWith("http://")||v.startsWith("https://")) v else "https://$v"
    private fun drag(handle:View,target:View,p:WindowManager.LayoutParams) {
        var sx=0; var sy=0; var ox=0; var oy=0
        handle.setOnTouchListener { _,e -> when(e.action) {
            MotionEvent.ACTION_DOWN -> { sx=e.rawX.toInt(); sy=e.rawY.toInt(); ox=p.x; oy=p.y; true }
            MotionEvent.ACTION_MOVE -> { p.x=ox+e.rawX.toInt()-sx; p.y=oy+e.rawY.toInt()-sy; try { wm.updateViewLayout(target,p) } catch (_:Exception) {}; true }
            else -> false
        } }
    }
    private fun stopOverlay() {
        closeEditor(); removeWeb()
        listOf(toolbar,bubble,floatingText).forEach { v -> v?.let { try { wm.removeView(it) } catch (_:Exception) {} } }
        toolbar=null; bubble=null; floatingText=null
        stopForeground(true); stopSelf()
    }
    override fun onDestroy() { if(::wm.isInitialized) stopOverlay(); super.onDestroy() }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
}