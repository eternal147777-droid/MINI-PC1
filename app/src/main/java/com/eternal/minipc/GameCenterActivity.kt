package com.eternal.minipc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * MINI-PC game hub. It manages local installer imports and device-side game settings.
 * It does not claim that an imported installer is playable until the Winlator runtime is ready.
 */
class GameCenterActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("mini_pc_gaming", MODE_PRIVATE) }
    private lateinit var content: LinearLayout

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun text(value: String, size: Float = 16f, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

    private fun action(value: String, callback: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            minHeight = dp(48)
            setOnClickListener { callback() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(15, 25, 40)
        window.navigationBarColor = Color.rgb(15, 25, 40)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            setBackgroundColor(Color.rgb(20, 31, 48))
        }
        val scroll = android.widget.ScrollView(this).apply { addView(content) }
        setContentView(scroll)
        render()
    }

    private fun render() {
        content.removeAllViews()
        content.addView(text("🎮 Игровой центр", 25f))
        content.addView(text("TECNO POVA 7 Neo • Helio G100 • Mali-G57", 14f, Color.LTGRAY))
        content.addView(text("Настройки ниже — рекомендации для этого телефона. Они не разгоняют процессор и не заменяют графический драйвер.", 14f, Color.LTGRAY))
        content.addView(action("＋ Добавить установщик EXE/MSI") { pickInstaller() })
        content.addView(action("📁 Импортировать папку игры целиком") { pickInstallerFolder() })
        content.addView(action("Открыть библиотеку и установщики") { showLibrary() })
        content.addView(action("⚙ Профиль производительности") { performanceSettings() })
        content.addView(action("🎮 Проверить GameSir X5 Lite") { controllerInfo() })
        content.addView(action("🧩 Совместимость Fable: The Lost Chapters") { fableCompatibility() })
        content.addView(action("Открыть Winlator") { openWinlator() })
        content.addView(action("← На рабочий стол") { finish() })
        val files = installerFiles()
        content.addView(text("Сохранено установщиков: ${files.size}", 15f))
        if (files.isEmpty()) content.addView(text("Пока пусто. Добавь свой легальный установщик или игру, которую уже имеешь.", 14f, Color.LTGRAY))
        else files.take(8).forEach { content.addView(text("• ${it.name}", 14f)) }
        content.addView(text("Важно: наличие файла EXE/MSI ещё не означает, что игра запустится. Нужны Wine/Box64, подходящий графический backend и тест на телефоне.", 13f, Color.rgb(255, 210, 130)))
    }

    private fun installerFiles(): List<File> =
        File(filesDir, "windows/installers").listFiles()?.filter { it.isDirectory || (it.isFile && (it.extension.equals("exe", true) || it.extension.equals("msi", true))) }?.sortedBy { it.name.lowercase() } ?: emptyList()

    private fun pickInstaller() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/vnd.microsoft.portable-executable",
                "application/x-msi",
                "application/octet-stream"
            ))
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, 710)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 710 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val file = WindowsRuntime(this).importInstaller(this, uri)
                Toast.makeText(this, "Сохранено: ${file.name}", Toast.LENGTH_LONG).show()
                render()
                startActivity(Intent(this, WindowsInstallActivity::class.java).putExtra("installer_name", file.name))
            } catch (e: Exception) {
                Toast.makeText(this, e.message ?: "Не удалось импортировать файл", Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == 711 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val folder = WindowsRuntime(this).importInstallerFolder(this, uri)
                Toast.makeText(this, "Папка скопирована: ${folder.name}", Toast.LENGTH_LONG).show()
                render()
                startActivity(Intent(this, WindowsInstallActivity::class.java).putExtra("installer_folder", folder.name))
            } catch (e: Exception) {
                Toast.makeText(this, e.message ?: "Не удалось импортировать папку", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pickInstallerFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        @Suppress("DEPRECATION")
        startActivityForResult(intent, 711)
    }

    private fun showLibrary() {
        val files = installerFiles()
        if (files.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Библиотека игр")
                .setMessage("Здесь будут отображаться добавленные EXE/MSI. Сначала импортируй установщик.")
                .setPositiveButton("Добавить") { _, _ -> pickInstaller() }
                .setNegativeButton("Закрыть", null).show()
            return
        }
        val names = files.map { it.name }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Локальная библиотека")
            .setItems(names) { _, which ->
                val selected = files[which]
                val intent = Intent(this, WindowsInstallActivity::class.java)
                if (selected.isDirectory) intent.putExtra("installer_folder", selected.name) else intent.putExtra("installer_name", selected.name)
                startActivity(intent)
            }.show()
    }

    private fun performanceSettings() {
        val profiles = arrayOf(
            "Экономный — меньше нагрев и расход",
            "Сбалансированный — рекомендуемый",
            "Максимальная производительность — выше нагрев"
        )
        val selected = prefs.getInt("profile", 1).coerceIn(0, 2)
        AlertDialog.Builder(this).setTitle("Профиль производительности")
            .setSingleChoiceItems(profiles, selected) { dialog, which ->
                prefs.edit().putInt("profile", which).apply()
                dialog.dismiss()
                render()
            }
            .setNeutralButton("Рекомендации") { _, _ ->
                AlertDialog.Builder(this).setTitle("Рекомендуемые настройки")
                    .setMessage("Для Mali-G57 начни с разрешения контейнера 800×600 или 960×540, низких/средних эффектов и ограничения 30 FPS. Отключи тени и MSAA. Не выбирай Turnip: это драйвер для Adreno, а не Mali. Реальная совместимость зависит от версии Winlator и доступного backend.")
                    .setPositiveButton("Понятно", null).show()
            }
            .setNegativeButton("Закрыть", null).show()
    }

    private fun fableCompatibility() {
        AlertDialog.Builder(this).setTitle("Fable: The Lost Chapters — зависимости")
            .setMessage(
                "Профиль для оригинальной Fable: The Lost Chapters (2005), не Anniversary.\\n\\n" +
                "DirectX 9.0c: установщик игры содержит Support\\\\DirectX9\\\\DXSETUP.exe. Позволь ему завершить установку внутри Wine.\\n\\n" +
                "DirectX: d3dx9_32.dll. Она уже присутствует в наборе системных DLL Winlator и копируется в новый контейнер.\\n\\n" +
                "Visual C++ 2005: msvcp80.dll, msvcr80.dll, msvcm80.dll. В Winlator включи компонент vcrun2005 в настройках контейнера перед установкой игры.\\n\\n" +
                "Visual C++ 7.1: msvcp71.dll и msvcr71.dll. Эти DLL также входят в системный набор Winlator.\\n\\n" +
                "Важно: наличие встроенных DLL не равно установленному Microsoft Redistributable. MINI-ПК пока не включает vcrun2005 автоматически и ещё не запускает установщик игры из своей библиотеки. Не пропускай DXSETUP, если он запускается установщиком."
            )
            .setPositiveButton("Понятно", null)
            .setNeutralButton("Открыть Winlator") { _, _ -> openWinlator() }
            .show()
    }

    private fun controllerInfo() {
        val ids = InputDevice.getDeviceIds()
        val gamepads = ids.toList().mapNotNull { deviceId -> InputDevice.getDevice(deviceId) }.filter {
            (it.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (it.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        }
        val details = if (gamepads.isEmpty()) {
            "Android сейчас не сообщает о подключённом геймпаде. Подключи GameSir X5 Lite по USB-C и открой этот экран снова."
        } else gamepads.joinToString("\n\n") { device ->
            "${device.name}\nID: ${device.id}\nИсточники: ${device.sources}"
        } + "\n\nПроверь назначение кнопок в настройках управления Winlator."
        AlertDialog.Builder(this).setTitle("Геймпад")
            .setMessage(details)
            .setPositiveButton("Открыть Winlator") { _, _ -> openWinlator() }
            .setNegativeButton("Закрыть", null).show()
    }

    private fun openWinlator() {
        try {
            startActivity(Intent(this, WinlatorEntryActivity::class.java))
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Winlator недоступен")
                .setMessage("Не удалось открыть среду: ${e.message}")
                .setPositiveButton("ОК", null).show()
        }
    }
}
