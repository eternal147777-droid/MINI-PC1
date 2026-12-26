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
 * Guided installer hand-off. Windows setup itself runs inside Winlator.
 */
class WindowsInstallActivity : Activity() {
    private lateinit var installer: File
    private var fableProfile = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = intent.getStringExtra("installer_name")
        val folderName = intent.getStringExtra("installer_folder")
        val base = File(filesDir, "windows/installers")
        if (name != null) {
            val file = File(base, name)
            if (!file.isFile) { fail("Установщик не найден"); return }
            showWizard(file)
        } else if (folderName != null) {
            val folder = File(base, folderName)
            if (!folder.isDirectory || !folder.canonicalPath.startsWith(base.canonicalPath + File.separator)) {
                fail("Папка установщика не найдена"); return
            }
            val executables = folder.walkTopDown().filter { it.isFile && it.extension.equals("exe", true) }.toList()
            if (executables.isEmpty()) { fail("В папке не найдено setup.exe или другого EXE"); return }
            val choices = executables.map { it.relativeTo(folder).path }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Выбери установщик Windows")
                .setItems(choices) { _, which -> showWizard(executables[which]) }
                .setOnCancelListener { finish() }.show()
        } else {
            fail("Не выбран установщик")
        }
    }

    private fun showWizard(file: File) {
        installer = file
        fableProfile = file.path.contains("fable", true) || file.parentFile?.path?.contains("fable", true) == true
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
            text = "\nФайл: ${installer.name}\nПуть: ${installer.parentFile?.name ?: ""}\n\nДалее MINI-ПК подготовит отдельный Wine-контейнер и откроет обычное окно установщика Windows. Если установщику нужны дополнительные файлы, они будут доступны рядом с ним на виртуальном диске F:."
            textSize = 16f
            setTextColor(Color.LTGRAY)
        })
        root.addView(Button(this).apply {
            text = if (fableProfile) "✓ Профиль Fable: включить VC++ 2005" else "Профиль Fable: The Lost Chapters"
            isAllCaps = false
            setOnClickListener {
                fableProfile = !fableProfile
                text = if (fableProfile) "✓ Профиль Fable: включить VC++ 2005" else "Профиль Fable: The Lost Chapters"
            }
        })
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

    private fun fail(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    private fun beginInstall() {
        if (!com.winlator.xenvironment.RootFS.find(this).isValid) {
            AlertDialog.Builder(this)
                .setTitle("Сначала подготовить Windows-среду")
                .setMessage("Системные файлы Wine ещё не готовы. Открой Winlator и дождись первоначальной подготовки, затем вернись в Игровой центр.")
                .setPositiveButton("Открыть Winlator") { _, _ ->
                    startActivity(Intent(this, WinlatorEntryActivity::class.java))
                    finish()
                }.setNegativeButton("Позже", null).show()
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
                        .setMessage(message).setPositiveButton("Понятно", null).show()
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
