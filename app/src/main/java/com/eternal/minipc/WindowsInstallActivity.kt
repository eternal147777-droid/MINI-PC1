package com.eternal.minipc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Guided Windows installer hand-off. The actual setup UI is rendered by Wine inside Winlator.
 */
class WindowsInstallActivity : Activity() {
    private lateinit var installer: File
    private var fableProfile = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = intent.getStringExtra("installer_name") ?: run { finish(); return }
        installer = File(File(filesDir, "windows/installers"), name)
        if (!installer.isFile || !(name.endsWith(".exe", true) || name.endsWith(".msi", true))) {
            Toast.makeText(this, "Установщик не найден", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        fableProfile = name.contains("fable", true)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 24, 32, 24)
            setBackgroundColor(Color.rgb(20, 31, 48))
        }
        root.addView(TextView(this).apply {
            text = "Установка Windows-программы"
            textSize = 25f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "\nФайл: ${installer.name}\n\nДалее MINI-ПК подготовит отдельный Wine-контейнер и откроет обычное окно установщика Windows. Язык, папку установки и остальные шаги выбирай в самом установщике."
            textSize = 16f
            setTextColor(Color.LTGRAY)
        })
        val fable = Button(this).apply {
            text = if (fableProfile) "✓ Профиль Fable: включить VC++ 2005" else "Профиль Fable: The Lost Chapters"
            isAllCaps = false
            setOnClickListener {
                fableProfile = !fableProfile
                text = if (fableProfile) "✓ Профиль Fable: включить VC++ 2005" else "Профиль Fable: The Lost Chapters"
            }
        }
        root.addView(fable)
        root.addView(Button(this).apply {
            text = "Установить"
            isAllCaps = false
            setOnClickListener { beginInstall() }
        })
        root.addView(Button(this).apply {
            text = "Отмена"
            isAllCaps = false
            setOnClickListener { finish() }
        })
        setContentView(root)
    }

    private fun beginInstall() {
        val rootFS = com.winlator.xenvironment.RootFS.find(this)
        if (!rootFS.isValid) {
            AlertDialog.Builder(this)
                .setTitle("Сначала подготовить Windows-среду")
                .setMessage("Системные файлы Wine ещё не установлены. Открой Winlator и дождись завершения первоначальной подготовки, затем вернись в Игровой центр и запусти установку снова.")
                .setPositiveButton("Открыть Winlator") { _, _ ->
                    startActivity(Intent(this, WinlatorEntryActivity::class.java))
                    finish()
                }
                .setNegativeButton("Позже", null)
                .show()
            return
        }
        setBusy(true)
        WindowsRuntime(this).installAndLaunch(this, installer, fableProfile) { success, message ->
            runOnUiThread {
                setBusy(false)
                if (success) {
                    Toast.makeText(this, "Установщик открыт в Wine. Заверши мастер установки.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    AlertDialog.Builder(this).setTitle("Не удалось начать установку")
                        .setMessage(message)
                        .setPositiveButton("Понятно", null).show()
                }
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        window.setFlags(
            if (busy) android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0,
            android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        )
    }
}
