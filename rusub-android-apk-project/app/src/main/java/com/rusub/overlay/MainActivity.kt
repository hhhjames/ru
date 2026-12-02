package com.rusub.overlay

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("rusub_prefs", MODE_PRIVATE)
        val root = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "俄影译 RuSub — 官方 YouTube 悬浮字幕"
            textSize = 20f
        }
        val subtitle = TextView(this).apply {
            text = "适配一加 13 (ColorOS 16.0.3.501)：支持在官方 YouTube App 字幕上方/下方悬浮简中译文、自由拖动、小窗查看详情，可选俄语或英语字幕源。"
            setPadding(0, 16, 0, 32)
        }

        // Source subtitle language selector (Auto / RU / EN)
        val langLabel = TextView(this).apply {
            text = "选择要翻译的 YouTube 字幕源语言："
            textSize = 15f
            setPadding(0, 8, 0, 12)
        }
        val langGroup = RadioGroup(this)
        val rbAuto = RadioButton(this).apply { text = "自动识别（俄语 / 英语字幕均可）"; id = 101 }
        val rbRu = RadioButton(this).apply { text = "仅翻译俄语字幕（RU → 简中）"; id = 102 }
        val rbEn = RadioButton(this).apply { text = "仅翻译英语字幕（适合俄语原声只配英字）"; id = 103 }
        langGroup.addView(rbAuto)
        langGroup.addView(rbRu)
        langGroup.addView(rbEn)

        when (prefs.getString("source_lang", "auto")) {
            "ru" -> langGroup.check(rbRu.id)
            "en" -> langGroup.check(rbEn.id)
            else -> langGroup.check(rbAuto.id)
        }
        langGroup.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                rbRu.id -> "ru"
                rbEn.id -> "en"
                else -> "auto"
            }
            prefs.edit().putString("source_lang", value).apply()
            SubtitleOverlayService.sourceLang = value
        }

        // Pure offline switch (0 API calls)
        val offlineSwitch = Switch(this).apply {
            text = "纯离线模式（0 API 请求，绝不消耗配额）"
            isChecked = prefs.getBoolean("offline_only", false)
            setPadding(0, 28, 0, 28)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("offline_only", checked).apply()
                SubtitleOverlayService.offlineOnly = checked
            }
        }

        val btnOverlayPerm = Button(this).apply {
            text = "1. 开启悬浮窗权限（在其他应用上层显示）"
            setOnClickListener {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                startActivity(intent)
            }
        }

        val btnA11yPerm = Button(this).apply {
            text = "2. 开启无障碍字幕捕获（仅读取 YouTube 字幕）"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "3. 启动可拖动悬浮字幕条"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    startService(Intent(this@MainActivity, SubtitleOverlayService::class.java))
                } else {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                }
            }
        }

        val tip = TextView(this).apply {
            text = "\n一加 13 / ColorOS 16 提示：\n• 若提示「受限设置」，请到 设置 → 应用管理 → 俄影译悬浮字幕 → 右上角三点 → 允许受限设置，再开启无障碍即可。\n• 启动后打开官方 YouTube App 并打开俄语或英语 CC 字幕，按住悬浮条顶部即可任意拖动，点「小窗」展开口语详情。"
            setPadding(0, 24, 0, 0)
        }

        box.addView(title)
        box.addView(subtitle)
        box.addView(langLabel)
        box.addView(langGroup)
        box.addView(offlineSwitch)
        box.addView(btnOverlayPerm)
        box.addView(btnA11yPerm)
        box.addView(btnStart)
        box.addView(tip)
        root.addView(box)
        setContentView(root)
    }
}
