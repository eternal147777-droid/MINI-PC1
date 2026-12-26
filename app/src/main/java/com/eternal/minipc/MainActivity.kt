package com.eternal.minipc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.DownloadListener
import android.app.DownloadManager
import android.os.Environment
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebSettings
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.text.InputType
import android.net.Uri
import java.net.URLEncoder

class MainActivity : Activity() {
    private val dark = Color.rgb(28, 38, 52)
    private val blue = Color.rgb(20, 72, 125)
    private var browser: WebView? = null
    private var addressBar: EditText? = null
    private var pageTitle: TextView? = null
    private var loading: ProgressBar? = null
    private val settingsPrefs by lazy { getSharedPreferences("mini_pc_settings", MODE_PRIVATE) }
    private val pcMode: Boolean
        get() = settingsPrefs.getBoolean("pc_mode", true)

    private fun applyBrowserMode(web: WebView) {
        web.settings.userAgentString = if (pcMode) {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        } else {
            WebSettings.getDefaultUserAgent(this)
        }
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.settings.textZoom = 100
    }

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
            minHeight = dp(52)
            minimumHeight = dp(52)
            minWidth = 0
            minimumWidth = 0
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { action() }
        }

    private fun showDesktop() {
        browser = null
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(blue)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        root.addView(label("MINI-ПК   |   Android Edition", 22f, Color.WHITE, true),
            LinearLayout.LayoutParams(-1, dp(52)))
        root.addView(label("Добро пожаловать на рабочий стол", 16f),
            LinearLayout.LayoutParams(-1, dp(42)))
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(button("🌐  Браузер") { showBrowser() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(6) })
        row1.addView(button("📁  Файлы") { openFiles() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginStart = dp(6) })
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(button("⚙  Настройки") {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        }, LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(6) })
        row2.addView(button("ⓘ  О программе") { about() },
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginStart = dp(6) })
        root.addView(row1, LinearLayout.LayoutParams(-1, dp(70)))
        root.addView(row2, LinearLayout.LayoutParams(-1, dp(70)))
        root.addView(button("🪟  Windows-программы") { openWindowsEnvironment() }, LinearLayout.LayoutParams(-1, dp(58)))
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
        val items = arrayOf("Браузер", "Windows-программы", "Файлы", "Настройки", "О программе")
        AlertDialog.Builder(this).setTitle("Пуск — MINI-ПК").setItems(items) { _, which ->
            when (which) {
                0 -> showBrowser()
                1 -> openWindowsEnvironment()
                2 -> openFiles()
                3 -> startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                4 -> about()
            }
        }.show()
    }

    private fun openWindowsEnvironment() {
        val runtime = WindowsRuntime(this)
        val details = buildString {
            append("MINI-ПК Windows Runtime\\n\\n")
            append("Архитектура телефона: ${runtime.androidAbi}\\n")
            append("ARM64: ${if (runtime.isArm64) "поддерживается" else "не обнаружен"}\\n")
            append("Wine: ${if (runtime.isRuntimeReady) "готов" else "ещё не встроен"}\\n")
            append("Эмулятор x86/x64: ${if (runtime.isRuntimeReady) "готов" else "ещё не встроен"}\\n\\n")
            append(if (runtime.isRuntimeReady) {
                "Среда готова к запуску совместимых Windows-программ."
            } else {
                "Сейчас MINI-ПК умеет сохранять установщики в собственную папку, но пока не может запускать EXE. Для этого нужны реальные ARM64-сборки Wine и x86/x64-эмулятора. Не буду показывать фиктивную установку."
            })
            append("\\n\\nПапка установщиков: files/windows/installers")
        }
        AlertDialog.Builder(this)
            .setTitle("Windows-программы")
            .setMessage(details)
            .setPositiveButton("Добавить EXE/MSI") { _, _ -> chooseWindowsInstaller() }
            .setNeutralButton("Мои установщики") { _, _ ->
                val files = runtime.installers.listFiles()?.joinToString("\\n") { it.name }
                    ?.ifBlank { "Папка пока пустая" } ?: "Папка пока пустая"
                AlertDialog.Builder(this).setTitle("Сохранённые установщики")
                    .setMessage(files)
                    .setPositiveButton("ОК", null).show()
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun chooseWindowsInstaller() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/vnd.microsoft.portable-executable",
                "application/x-msi",
                "application/octet-stream"
            ))
        }
        startActivityForResult(intent, 42)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 42 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val saved = WindowsRuntime(this).importInstaller(this, uri)
                AlertDialog.Builder(this)
                    .setTitle("Установщик сохранён")
                    .setMessage("${saved.name}\\n\\nФайл находится внутри MINI-ПК. Запуск станет доступен после встраивания и проверки Wine + x86/x64 runtime.")
                    .setPositiveButton("Понятно", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this, e.message ?: "Не удалось сохранить установщик", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun about() {
        AlertDialog.Builder(this).setTitle("MINI-ПК 1.0")
            .setMessage("Рабочий стол и встроенный браузер на Android WebView (Chromium). Это не Windows 10 и пока не запускает Windows EXE самостоятельно.")
            .setPositiveButton("Понятно", null).show()
    }

    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 41)
    }

    private fun navigate(input: String) {
        val raw = input.trim()
        if (raw.isEmpty()) return
        val target = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> "https://www.google.com/search?q=" + URLEncoder.encode(raw, "UTF-8")
        }
        browser?.loadUrl(target)
    }

    private fun showBrowser() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(dp(6), dp(4), dp(6), dp(2))
        }

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pageTitle = label("Новая вкладка", 14f, Color.WHITE, true)
        tabRow.addView(pageTitle, LinearLayout.LayoutParams(0, dp(34), 1f))
        tabRow.addView(button("＋") {
            addressBar?.setText("https://www.google.com")
            browser?.loadUrl("https://www.google.com")
        }, LinearLayout.LayoutParams(dp(48), dp(42)))
        tabRow.addView(button("⋮") { browserMenu() },
            LinearLayout.LayoutParams(dp(48), dp(42)))
        top.addView(tabRow)

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val address = EditText(this).apply {
            setSingleLine(true)
            textSize = 14f
            hint = "Поиск или введите адрес"
            setText("https://www.google.com")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(12), 0, dp(8), 0)
            background = GradientDrawable().apply {
                setColor(Color.rgb(54, 65, 80))
                cornerRadius = dp(24).toFloat()
            }
        }
        addressBar = address
        addressRow.addView(address, LinearLayout.LayoutParams(0, dp(46), 1f))
        addressRow.addView(button("↻") { browser?.reload() },
            LinearLayout.LayoutParams(dp(48), dp(46)))
        top.addView(addressRow)
        address.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER)) {
                navigate(address.text.toString())
                true
            } else false
        }

        loading = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        top.addView(loading, LinearLayout.LayoutParams(-1, dp(3)))

        val web = WebView(this)
        browser = web
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        applyBrowserMode(web)
        web.settings.builtInZoomControls = true
        web.settings.displayZoomControls = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return false
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (address.hasFocus().not()) address.setText(url)
            }
        }
        web.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    setTitle(fileName)
                    setDescription("Загрузка в MINI-ПК")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setAllowedOverMetered(true)
                    setAllowedOverRoaming(false)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                }
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                manager.enqueue(request)
                Toast.makeText(this, "Загрузка началась. Файл появится в папке Загрузки.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Не удалось начать загрузку", Toast.LENGTH_LONG).show()
            }
        })
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                loading?.progress = newProgress
                loading?.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
            override fun onReceivedTitle(view: WebView, title: String?) {
                pageTitle?.text = title ?: "Браузер"
            }
        }

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(245, 246, 248))
        }
        bottom.addView(button("‹") { if (web.canGoBack()) web.goBack() else Toast.makeText(this@MainActivity, "Нет предыдущей страницы", Toast.LENGTH_SHORT).show() },
            LinearLayout.LayoutParams(0, dp(50), 1f))
        bottom.addView(button("›") { if (web.canGoForward()) web.goForward() },
            LinearLayout.LayoutParams(0, dp(50), 1f))
        bottom.addView(button("⌂") { web.loadUrl("https://www.google.com") },
            LinearLayout.LayoutParams(0, dp(50), 1f))
        bottom.addView(button("Поделиться") {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, web.url ?: "")
            }
            startActivity(Intent.createChooser(share, "Поделиться ссылкой"))
        }, LinearLayout.LayoutParams(0, dp(50), 1.5f))
        bottom.addView(button("Рабочий стол") {
            web.stopLoading()
            web.destroy()
            browser = null
            showDesktop()
        }, LinearLayout.LayoutParams(0, dp(50), 1.5f))

        page.addView(top, LinearLayout.LayoutParams(-1, -2))
        page.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(bottom, LinearLayout.LayoutParams(-1, dp(54)))
        setContentView(page)
        web.loadUrl("https://www.google.com")
    }

    private fun browserMenu() {
        val options = arrayOf("Новая вкладка", "Обновить страницу", "Загрузки", "Поделиться ссылкой", "Открыть в системном браузере", "Режим ПК: ${if (pcMode) "включён" else "выключен"}", "О Windows-среде")
        AlertDialog.Builder(this).setItems(options) { _, which ->
            val web = browser ?: return@setItems
            when (which) {
                0 -> web.loadUrl("https://www.google.com")
                1 -> web.reload()
                2 -> startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                3 -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, web.url ?: "")
                    }
                    startActivity(Intent.createChooser(send, "Поделиться ссылкой"))
                }
                4 -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: "https://www.google.com")))
                5 -> {
                    settingsPrefs.edit().putBoolean("pc_mode", !pcMode).apply()
                    applyBrowserMode(web)
                    web.reload()
                    Toast.makeText(this, if (pcMode) "Режим ПК включён. Страницы будут запрашиваться как в Chrome на Windows." else "Режим ПК выключен. Используется стандартный Android WebView.", Toast.LENGTH_LONG).show()
                }
                6 -> AlertDialog.Builder(this).setTitle("Windows-среда")
                    .setMessage("MINI-ПК может скачивать установщики .exe. Для их запуска нужен отдельный совместимый Wine/Winlator runtime. Само приложение пока не содержит Windows или Wine и не может запускать EXE самостоятельно.")
                    .setPositiveButton("Понятно", null).show()
            }
        }.show()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        val web = browser
        if (web != null && web.canGoBack()) {
            web.goBack()
        } else if (web != null) {
            web.stopLoading()
            web.destroy()
            browser = null
            showDesktop()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        browser?.destroy()
        browser = null
        super.onDestroy()
    }
}
