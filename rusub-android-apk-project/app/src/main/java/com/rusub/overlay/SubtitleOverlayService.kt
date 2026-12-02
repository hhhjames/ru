package com.rusub.overlay

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SubtitleOverlayService : Service() {
    companion object {
        @Volatile var sourceLang: String = "auto" // "auto" | "ru" | "en"
        @Volatile var offlineOnly: Boolean = false
        private var instance: SubtitleOverlayService? = null

        fun onCaptionCaptured(rawCaption: String) {
            instance?.handleIncomingCaption(rawCaption)
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var barLayout: LinearLayout
    private lateinit var barParams: WindowManager.LayoutParams
    private lateinit var zhTextView: TextView
    private lateinit var srcTextView: TextView
    private lateinit var metaTextView: TextView
    private lateinit var langButton: Button
    private lateinit var posButton: Button
    private var miniLayout: LinearLayout? = null
    private var miniBodyView: TextView? = null
    private var isAbovePreset = true
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val history = ArrayDeque<Pair<String, String>>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        val prefs = getSharedPreferences("rusub_prefs", MODE_PRIVATE)
        sourceLang = prefs.getString("source_lang", "auto") ?: "auto"
        offlineOnly = prefs.getBoolean("offline_only", false)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createFloatingBar()
    }

    private fun createFloatingBar() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        barParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 420
        }

        barLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 18, 28, 20)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60B111E"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#33FFFFFF"))
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        metaTextView = TextView(this).apply {
            text = "俄影译 · 按住拖动"
            textSize = 11f
            setTextColor(Color.parseColor("#93C5FD"))
        }

        langButton = Button(this).apply {
            text = langLabel()
            textSize = 11f
            setOnClickListener {
                sourceLang = when (sourceLang) {
                    "auto" -> "ru"
                    "ru" -> "en"
                    else -> "auto"
                }
                getSharedPreferences("rusub_prefs", MODE_PRIVATE).edit().putString("source_lang", sourceLang).apply()
                text = langLabel()
            }
        }

        posButton = Button(this).apply {
            text = "移至下方"
            textSize = 11f
            setOnClickListener {
                isAbovePreset = !isAbovePreset
                barParams.y = if (isAbovePreset) 420 else 760
                text = if (isAbovePreset) "移至下方" else "移至上方"
                wm.updateViewLayout(barLayout, barParams)
            }
        }

        val miniBtn = Button(this).apply {
            text = "小窗"
            textSize = 11f
            setOnClickListener { toggleMiniWindow() }
        }

        topRow.addView(metaTextView)
        topRow.addView(langButton)
        topRow.addView(posButton)
        topRow.addView(miniBtn)

        zhTextView = TextView(this).apply {
            text = "等待官方 YouTube 俄语或英语字幕…"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 4)
        }

        srcTextView = TextView(this).apply {
            text = ""
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
        }

        barLayout.addView(topRow)
        barLayout.addView(zhTextView)
        barLayout.addView(srcTextView)

        attachDragListener(barLayout, barParams)
        wm.addView(barLayout, barParams)
    }

    private fun langLabel(): String = when (sourceLang) {
        "ru" -> "俄语源"
        "en" -> "英语源"
        else -> "俄/英自动"
    }

    private fun attachDragListener(target: View, params: WindowManager.LayoutParams) {
        var initX = 0
        var initY = 0
        var downX = 0f
        var downY = 0f
        target.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    downX = ev.rawX
                    downY = ev.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (ev.rawX - downX).toInt()
                    params.y = initY + (ev.rawY - downY).toInt()
                    wm.updateViewLayout(target, params)
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleMiniWindow() {
        if (miniLayout != null) {
            wm.removeView(miniLayout)
            miniLayout = null
            miniBodyView = null
            return
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val miniParams = WindowManager.LayoutParams(
            860,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F50F172A"))
                cornerRadius = 32f
                setStroke(2, Color.parseColor("#4494A3B8"))
            }
        }

        val header = TextView(this).apply {
            text = "俄影译 · 小窗口语详情（按住拖动，点悬浮条“小窗”收起）"
            textSize = 13f
            setTextColor(Color.parseColor("#93C5FD"))
        }

        val body = TextView(this).apply {
            text = buildHistorySummary()
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 14, 0, 0)
        }

        container.addView(header)
        container.addView(body)
        attachDragListener(container, miniParams)
        wm.addView(container, miniParams)
        miniLayout = container
        miniBodyView = body
    }

    private fun buildHistorySummary(): String {
        if (history.isEmpty()) return "播放带俄语或英文字幕的 YouTube 视频后，这里会实时显示双语对照与最近记录。"
        return history.take(6).joinToString("\n\n") { (src, zh) -> "$src\n→ $zh" }
    }

    private fun handleIncomingCaption(raw: String) {
        val hasRu = OfflineSubtitleTranslator.hasCyrillic(raw)
        val hasEn = OfflineSubtitleTranslator.hasLatin(raw)
        if (sourceLang == "ru" && !hasRu) return
        if (sourceLang == "en" && !hasEn) return
        if (!hasRu && !hasEn) return

        // 1. Instant 0ms offline translation
        val local = OfflineSubtitleTranslator.translate(raw, sourceLang)
        updateUI(local.sourceText, local.zhText, "本地离线 · ${local.detectedLang.uppercase()}")

        if (offlineOnly || BuildConfig.FREE_TIER_API_ORIGIN.isBlank()) return

        // 2. Optional strict Free-Tier API refinement
        scope.launch {
            val refined = callFreeTierApi(raw, local.detectedLang)
            if (!refined.isNullOrBlank()) {
                updateUI(raw, refined, "免费层 AI · ${local.detectedLang.uppercase()}")
            }
        }
    }

    private fun callFreeTierApi(text: String, detectedLang: String): String? {
        return try {
            val url = URL("${BuildConfig.FREE_TIER_API_ORIGIN}/api/translate")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val cueObj = JSONObject().apply {
                put("id", "apk-1")
                if (detectedLang == "ru") put("ru", text) else {
                    put("ru", "")
                    put("en", text)
                }
            }
            val payload = JSONObject().apply {
                put("sourceLang", sourceLang)
                put("cues", JSONArray().put(cueObj))
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) return null
            val respText = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(respText).optJSONArray("translations")
            arr?.optJSONObject(0)?.optString("zh")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun updateUI(src: String, zh: String, tag: String) {
        mainHandler.post {
            metaTextView.text = "俄影译 · $tag"
            zhTextView.text = zh
            srcTextView.text = src
            if (history.firstOrNull()?.first != src) {
                history.addFirst(src to zh)
                while (history.size > 15) history.removeLast()
            } else {
                history.removeFirst()
                history.addFirst(src to zh)
            }
            miniBodyView?.text = buildHistorySummary()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        scope.cancel()
        if (::barLayout.isInitialized) wm.removeView(barLayout)
        miniLayout?.let { wm.removeView(it) }
    }
}
