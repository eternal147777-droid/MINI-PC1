package com.eternal.minipc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val dark = Color.rgb(28, 38, 52)
    private val blue = Color.rgb(20, 72, 125)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        window.decorView.systemUiVisibility = 0
        showDesktop()
    }

    private fun label(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = true
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }

    private fun button(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 16f
            minHeight = dp(58)
            minimumHeight = dp(58)
            minWidth = 0
            minimumWidth = 0
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { action() }
        }

    private fun showDesktop() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(blue)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        root.addView(
            label("MINI-ПК   |   Android Edition", 22f, Color.WHITE, true),
            LinearLayout.LayoutParams(-1, dp(52))
        )
        root.addView(
            label("Добро пожаловать на рабочий стол", 16f),
            LinearLayout.LayoutParams(-1, dp(42))
        )

        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        row1.addView(button("🌐  Браузер") { showBrowser() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(6) })
        row1.addView(button("📁  Файлы") { openFiles() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginStart = dp(6) })

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        row2.addView(button("⚙  Настройки") {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        }, LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(6) })
        row2.addView(button("ⓘ  О программе") { about() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginStart = dp(6) })

        root.addView(row1, LinearLayout.LayoutParams(-1, dp(70)))
        root.addView(row2, LinearLayout.LayoutParams(-1, dp(70)))
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(dark)
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        taskbar.addView(button("☰  Пуск") { startMenu() },
            LinearLayout.LayoutParams(0, dp(52), 1f))
        taskbar.addView(label("MINI-ПК", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(taskbar, LinearLayout.LayoutParams(-1, dp(60)))

        setContentView(root)
    }

    private fun startMenu() {
        val items = arrayOf("Браузер", "Файлы", "Настройки", "О программе")
        AlertDialog.Builder(this).setTitle("Пуск — MINI-ПК").setItems(items) { _, which ->
            when (which) {
                0 -> showBrowser()
                1 -> openFiles()
                2 -> startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                3 -> about()
            }
        }.show()
    }

    private fun about() {
        AlertDialog.Builder(this).setTitle("MINI-ПК 1.0")
            .setMessage("Собственный рабочий стол для Android. Это не Windows 10 и пока не запускает Windows EXE самостоятельно. Для EXE нужен отдельный совместимый Wine/Winlator-движок.")
            .setPositiveButton("Понятно", null).show()
    }

    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 41)
    }

    private fun showBrowser() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(dark)
            gravity = Gravity.CENTER_VERTICAL
        }
        val address = EditText(this).apply {
            setSingleLine(true)
            hint = "Введите адрес сайта"
            setText("https://www.google.com")
            setTextColor(Color.BLACK)
        }
        val web = WebView(this)
        val go = Button(this).apply {
            text = "Перейти"
            isAllCaps = false
            setOnClickListener {
                var url = address.text.toString().trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
                web.loadUrl(url)
            }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, dp(56), 1f))
        bar.addView(go)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.loadUrl("https://www.google.com")
        page.addView(bar)
        page.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(button("← На рабочий стол") { web.destroy(); showDesktop() })
        setContentView(page)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        showDesktop()
    }
}
