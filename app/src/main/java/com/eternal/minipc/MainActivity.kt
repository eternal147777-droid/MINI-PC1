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
import androidx.browser.customtabs.CustomTabsIntent
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.text.InputType
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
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

    // Never claim to be desktop Chrome from inside Android WebView.
    // That creates an inconsistent browser fingerprint and can trigger site risk checks.
    private fun applyBrowserMode(web: WebView) {
        web.settings.userAgentString = WebSettings.getDefaultUserAgent(this)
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

    private fun desktopIcon(symbol: String, caption: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = "$symbol\\n$caption"
            textSize = 13f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setShadowLayer(dp(2).toFloat(), 1f, 1f, Color.BLACK)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            setOnLongClickListener {
                Toast.makeText(this@MainActivity, caption, Toast.LENGTH_SHORT).show()
                true
            }
        }

    private fun showDesktop() {
        browser = null
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(0, 92, 158), Color.rgb(0, 48, 92), Color.rgb(8, 28, 62))
            )
        }

        // Desktop workspace: shortcuts on the left, open space in the center.
        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val shortcuts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        fun addShortcut(symbol: String, caption: String, action: () -> Unit) {
            shortcuts.addView(desktopIcon(symbol, caption, action),
                LinearLayout.LayoutParams(dp(88), dp(92)))
        }
        addShortcut("🖥️", "Этот ПК") { thisPc() }
        addShortcut("☁️", "Диск E:") { showCloudDrive() }
        addShortcut("🌐", "Браузер") { showBrowser() }
        addShortcut("📁", "Документы") { openFiles() }
        addShortcut("🪟", "Windows") { openWindowsEnvironment() }
        addShortcut("🗑️", "Корзина") {
            AlertDialog.Builder(this).setTitle("Корзина")
                .setMessage("Корзина пока не подключена к файловой системе MINI-ПК.")
                .setPositiveButton("ОК", null).show()
        }
        workspace.addView(shortcuts, LinearLayout.LayoutParams(dp(92), -1))
        val desktopSpace = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        desktopSpace.addView(label("MINI-ПК", 30f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setShadowLayer(dp(4).toFloat(), 2f, 2f, Color.BLACK)
        })
        desktopSpace.addView(label("Рабочий стол Android Edition", 15f, Color.WHITE).apply {
            gravity = Gravity.CENTER
        })
        workspace.addView(desktopSpace, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(workspace, LinearLayout.LayoutParams(-1, 0, 1f))

        // Windows-like taskbar with Start, search, pinned apps and system tray.
        val taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(24, 29, 38))
            setPadding(dp(6), dp(3), dp(8), dp(3))
        }
        fun taskItem(text: String, width: Int = 54, action: () -> Unit) {
            val item = TextView(this).apply {
                this.text = text
                textSize = 15f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
                setBackgroundResource(android.R.drawable.list_selector_background)
            }
            taskbar.addView(item, LinearLayout.LayoutParams(dp(width), dp(46)))
        }
        taskItem("⊞", 52) { startMenu() }
        val search = TextView(this).apply {
            text = "Поиск"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            background = GradientDrawable().apply {
                setColor(Color.rgb(55, 62, 74))
                cornerRadius = dp(4).toFloat()
            }
            isClickable = true
            setOnClickListener {
                val field = EditText(this@MainActivity).apply { hint = "Найти приложение или в интернете" }
                AlertDialog.Builder(this@MainActivity).setTitle("Поиск")
                    .setView(field)
                    .setPositiveButton("Искать") { _, _ ->
                        val query = field.text.toString().trim()
                        if (query.isNotEmpty()) {
                            if (query.contains(".") || query.contains(" ")) {
                                showBrowser()
                                addressBar?.setText(query)
                                navigate(query)
                            } else startMenu()
                        }
                    }.setNegativeButton("Отмена", null).show()
            }
        }
        taskbar.addView(search, LinearLayout.LayoutParams(0, dp(38), 1f).apply {
            marginStart = dp(4); marginEnd = dp(8)
        })
        taskItem("🌐") { showBrowser() }
        taskItem("📁") { openFiles() }
        taskItem("🪟") { openWindowsEnvironment() }
        taskbar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        taskbar.addView(label("MINI-ПК", 11f, Color.WHITE).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(dp(62), dp(46)))
        taskbar.addView(label(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date()),
            13f, Color.WHITE, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(dp(58), dp(46)))
        root.addView(taskbar, LinearLayout.LayoutParams(-1, dp(52)))
        setContentView(root)
    }

    private fun startMenu() {
        val items = arrayOf("Браузер", "Windows-программы", "Этот компьютер", "Google Drive (E:)", "Файлы", "Настройки", "О программе")
        AlertDialog.Builder(this).setTitle("Пуск — MINI-ПК").setItems(items) { _, which ->
            when (which) {
                0 -> showBrowser()
                1 -> openWindowsEnvironment()
                2 -> thisPc()
                3 -> showCloudDrive()
                4 -> openFiles()
                5 -> startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                6 -> about()
            }
        }.show()
    }

    private fun openWindowsEnvironment() {
        AlertDialog.Builder(this)
            .setTitle("Windows-программы")
            .setMessage("Открыть встроенную среду Winlator? Она запускает совместимые Windows-программы через Wine. Совместимость и скорость зависят от программы и графического драйвера телефона.")
            .setPositiveButton("Открыть среду") { _, _ ->
                try {
                    startActivity(Intent(this, com.winlator.MainActivity::class.java))
                } catch (e: Exception) {
                    Toast.makeText(this, "Не удалось открыть Windows-среду: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("Добавить EXE/MSI") { _, _ -> chooseWindowsInstaller() }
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
        if (requestCode == 43 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            try {
                contentResolver.takePersistableUriPermission(uri, flags)
                settingsPrefs.edit().putString("google_drive_tree_uri", uri.toString()).apply()
                Toast.makeText(this, "Диск E: подключён", Toast.LENGTH_LONG).show()
                showCloudDrive()
            } catch (e: Exception) { Toast.makeText(this, "Не удалось подключить: ${e.message}", Toast.LENGTH_LONG).show() }
        } else if (requestCode == 44 && resultCode == RESULT_OK) {
            uploadToGoogleDrive(data?.data ?: return)
        } else if (requestCode == 42 && resultCode == RESULT_OK) {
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

    private fun connectGoogleDrive() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, 43)
    }

    private fun cloudFolder(): DocumentFile? {
        val raw = settingsPrefs.getString("google_drive_tree_uri", null) ?: return null
        return DocumentFile.fromTreeUri(this, Uri.parse(raw))
    }

    private fun showCloudDrive() {
        val folder = cloudFolder()
        if (folder == null || !folder.canRead()) {
            AlertDialog.Builder(this).setTitle("Диск E: — Google Drive")
                .setMessage("Подключи папку Google Drive. Войди в Google Drive в Android, затем выбери папку в системном окне.")
                .setPositiveButton("Подключить") { _, _ -> connectGoogleDrive() }
                .setNegativeButton("Закрыть", null).show()
            return
        }
        val files = folder.listFiles()
        val labels = files.map { (if (it.isDirectory) "📁  " else "📄  ") + (it.name ?: "Без имени") }.toMutableList()
        labels.add("＋  Отправить файл телефона в Google Drive")
        AlertDialog.Builder(this).setTitle("Диск E: — Google Drive")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == files.size) {
                    val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
                    startActivityForResult(pick, 44)
                } else if (files[which].isFile) {
                    try {
                        val outDir = java.io.File(getExternalFilesDir(null), "CloudDrive").apply { mkdirs() }
                        val safeName = (files[which].name ?: "cloud-file").replace(Regex("[^A-Za-z0-9._ -]"), "_")
                        val outFile = java.io.File(outDir, safeName)
                        contentResolver.openInputStream(files[which].uri).use { input ->
                            requireNotNull(input).use { source -> outFile.outputStream().use { source.copyTo(it) } }
                        }
                        AlertDialog.Builder(this).setTitle("Файл загружен")
                            .setMessage(outFile.absolutePath + " — локальная копия готова для открытия программами.")
                            .setPositiveButton("ОК", null).show()
                    } catch (e: Exception) { Toast.makeText(this, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show() }
                } else { Toast.makeText(this, "Выбранная папка содержит вложенные файлы; открой её в Google Drive.", Toast.LENGTH_LONG).show() }
            }.show()
    }

    private fun uploadToGoogleDrive(uri: Uri) {
        try {
            val folder = cloudFolder() ?: throw IllegalStateException("Сначала подключи Google Drive")
            val name = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "MINI-PC-upload"
            val target = folder.createFile(contentResolver.getType(uri) ?: "application/octet-stream", name) ?: throw IllegalStateException("Не удалось создать файл")
            contentResolver.openInputStream(uri).use { input -> requireNotNull(input).use { source -> contentResolver.openOutputStream(target.uri, "w").use { output -> requireNotNull(output).use { source.copyTo(it) } } } }
            Toast.makeText(this, "Файл отправлен в Google Drive", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(this, "Ошибка отправки: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    private fun thisPc() {
        val cloud = if (cloudFolder() != null) "E: Google Drive — подключён" else "E: Google Drive — не подключён"
        AlertDialog.Builder(this).setTitle("Этот компьютер")
            .setItems(arrayOf("C: Системные файлы MINI-ПК", "D: Память телефона", cloud)) { _, which ->
                when (which) { 0 -> Toast.makeText(this, "C: — системная область MINI-ПК", Toast.LENGTH_SHORT).show(); 1 -> openFiles(); 2 -> showCloudDrive() }
            }.show()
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
        // Keep WebView for normal browsing, but hand likely identity-provider
        // and sign-in pages to the system browser. Many providers reject embedded WebViews.
        android.webkit.CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val host = (uri.host ?: "").lowercase()
                val pathAndQuery = (uri.encodedPath.orEmpty() + "?" + uri.encodedQuery.orEmpty()).lowercase()
                val identityHost = listOf(
                    "accounts.google.", "login.microsoftonline.", "login.live.com",
                    "appleid.apple.com", "facebook.com", "instagram.com",
                    "auth0.com", "okta.com", "login.yahoo.com"
                ).any { host.contains(it) }
                val signInPath = listOf(
                    "/login", "/log-in", "/signin", "/sign-in", "/oauth",
                    "/authorize", "/authentication", "/account/sign", "/auth/"
                ).any { pathAndQuery.contains(it) }
                if (identityHost || signInPath) {
                    try {
                        CustomTabsIntent.Builder().build().launchUrl(this@MainActivity, uri)
                    } catch (_: Exception) {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Exception) {
                            return false
                        }
                    }
                    return true
                }
                return false
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (address.hasFocus().not()) address.setText(url)
            }
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                browser = null
                Toast.makeText(this@MainActivity, "Страница завершила работу WebView. Открой сайт заново.", Toast.LENGTH_LONG).show()
                showBrowser()
                return true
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
        val options = arrayOf("Новая вкладка", "Обновить страницу", "Загрузки", "Поделиться ссылкой", "Открыть в системном браузере", "Открыть сайт в Chrome / браузере", "О Windows-среде")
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
                    try {
                        CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(web.url ?: "https://www.google.com"))
                    } catch (e: Exception) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: "https://www.google.com")))
                    }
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
