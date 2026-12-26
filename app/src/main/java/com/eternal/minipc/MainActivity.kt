package com.eternal.minipc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        showDesktop()
    }

    private fun label(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 10, 16, 10)
        }

    private fun button(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 15f
            setOnClickListener { action() }
        }

    private fun showDesktop() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(20, 72, 125))
            setPadding(14, 14, 14, 10)
        }
        root.addView(label("MINI-ПК   |   Android Edition", 20f, Color.WHITE, true))
        root.addView(label("Добро пожаловать на рабочий стол", 14f))
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val row1 = LinearLayout(this)
        row1.addView(button("🌐  Браузер") { showBrowser() }, LinearLayout.LayoutParams(0, 76, 1f))
        row1.addView(button("📁  Файлы") { openFiles() }, LinearLayout.LayoutParams(0, 76, 1f))
        val row2 = LinearLayout(this)
        row2.addView(button("⚙  Настройки") { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }, LinearLayout.LayoutParams(0, 76, 1f))
        row2.addView(button("ⓘ  О программе") { about() }, LinearLayout.LayoutParams(0, 76, 1f))
        root.addView(row1)
        root.addView(row2)
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(dark)
        }
        taskbar.addView(button("☰ Пуск") { startMenu() }, LinearLayout.LayoutParams(0, 54, 1f))
        taskbar.addView(label("MINI-ПК", 14f), LinearLayout.LayoutParams(0, 54, 1f))
        root.addView(taskbar)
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
        bar.addView(address, LinearLayout.LayoutParams(0, 56, 1f))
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
