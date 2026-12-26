package com.eternal.minipc

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Private storage and capability probe for MINI-PC's future integrated Windows runtime.
 *
 * This class deliberately does not pretend that Android can execute PE files.
 * A real Wine + x86/x64 runtime must be supplied before installers can be launched.
 */
class WindowsRuntime(context: Context) {
    private val root = File(context.filesDir, "windows").apply { mkdirs() }
    val installers = File(root, "installers").apply { mkdirs() }
    val prefix = File(root, "prefix").apply { mkdirs() }
    val programs = File(root, "programs").apply { mkdirs() }
    val logs = File(root, "logs").apply { mkdirs() }

    val androidAbi: String
        get() = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

    val isArm64: Boolean
        get() = Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" }

    // True only when the actual runtime payload and its launcher are installed.
    val isRuntimeReady: Boolean
        get() = File(root, "runtime/bin/wine").canExecute() &&
            File(root, "runtime/bin/box64").canExecute()

    fun importInstaller(context: Context, uri: Uri): File {
        val name = safeFileName(uri.lastPathSegment ?: "installer.exe")
        require(name.endsWith(".exe", true) || name.endsWith(".msi", true)) {
            "Выберите файл .exe или .msi"
        }
        val destination = File(installers, name)
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не удалось открыть выбранный файл" }
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        return destination
    }

    private fun safeFileName(value: String): String {
        val clean = value.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
        return clean.ifBlank { "installer.exe" }
    }
}
