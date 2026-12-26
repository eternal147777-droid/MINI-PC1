package com.eternal.minipc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.core.AppUtils
import com.winlator.xenvironment.RootFS
import org.json.JSONObject
import java.io.File

/**
 * Private installer storage and Winlator container hand-off.
 * A copied installer is not considered installed until its own Windows setup completes.
 */
class WindowsRuntime(context: Context) {
    private val appContext = context.applicationContext
    private val root = File(context.filesDir, "windows").apply { mkdirs() }
    val installers = File(root, "installers").apply { mkdirs() }
    val prefix = File(root, "prefix").apply { mkdirs() }
    val programs = File(root, "programs").apply { mkdirs() }
    val logs = File(root, "logs").apply { mkdirs() }
    private val installerDrive = File(root, "drive").apply { mkdirs() }

    val androidAbi: String
        get() = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

    val isArm64: Boolean
        get() = Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" }

    // Winlator's RootFS is the runtime payload used by the integrated launcher.
    val isRuntimeReady: Boolean
        get() = RootFS.find(appContext).isValid

    fun importInstaller(context: Context, uri: Uri): File {
        val name = safeFileName(uri.lastPathSegment ?: "installer.exe")
        require(name.endsWith(".exe", true) || name.endsWith(".msi", true)) {
            "Выберите файл .exe или .msi"
        }
        val destination = uniqueFile(installers, name)
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не удалось открыть выбранный файл" }
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        return destination
    }

    fun importInstallerFolder(context: Context, treeUri: Uri): File {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: throw IllegalArgumentException("Не удалось открыть выбранную папку")
        require(tree.isDirectory) { "Нужно выбрать папку с файлами установщика" }
        val name = safeFileName(tree.name ?: "game_install_media")
        val destination = uniqueDirectory(installers, name)
        destination.mkdirs()
        copyDocumentTree(context, tree, destination)
        require(destination.walkTopDown().any { it.isFile && it.extension.equals("exe", true) }) { "В выбранной папке не найдено ни одного EXE" }
        return destination
    }

    private fun copyDocumentTree(context: Context, source: DocumentFile, target: File) {
        if (source.isDirectory) {
            if (!target.exists() && !target.mkdirs()) throw IllegalStateException("Не удалось создать папку")
            source.listFiles().forEach { child -> copyDocumentTree(context, child, File(target, safeFileName(child.name ?: "file"))) }
        } else if (source.isFile) {
            context.contentResolver.openInputStream(source.uri).use { input ->
                requireNotNull(input) { "Не удалось прочитать файл" }
                target.parentFile?.mkdirs()
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun uniqueDirectory(parent: File, name: String): File {
        var candidate = File(parent, name)
        var index = 2
        while (candidate.exists()) { candidate = File(parent, "${name}_${index}"); index++ }
        return candidate
    }
    /**
     * Creates a dedicated Winlator container, maps a private app directory as F:,
     * and opens the selected setup executable using Winlator's documented exec_path intent.
     */
    fun installAndLaunch(
        activity: Activity,
        installer: File,
        fableProfile: Boolean,
        callback: (Boolean, String) -> Unit
    ) {
        if (!RootFS.find(appContext).isValid) {
            callback(false, "Системные файлы Winlator ещё не готовы. Открой Winlator и дождись подготовки.")
            return
        }
        if (!installer.isFile || !installer.canonicalPath.startsWith(installers.canonicalPath + File.separator)) {
            callback(false, "Установщик не найден в локальной библиотеке.")
            return
        }
        if (!installer.name.endsWith(".exe", true)) {
            callback(false, "Сейчас автоматический запуск мастера поддерживается для EXE. MSI можно импортировать, но прямой запуск MSI ещё не подключён.")
            return
        }

        val sourceRoot: File = if (installer.parentFile == installers) installer else {
            var top: File? = installer.parentFile
            while (top?.parentFile != installers && top?.parentFile != null) top = top.parentFile
            top ?: installer.parentFile ?: installer
        }
        val gameDir = File(installerDrive, safeFileName(sourceRoot.name)).apply { mkdirs() }
        val stagedInstaller = if (sourceRoot == installer) File(gameDir, installer.name)
            else File(gameDir, installer.relativeTo(sourceRoot).path)
        try {
            if (sourceRoot == installer) {
                installer.inputStream().use { input -> stagedInstaller.outputStream().use { output -> input.copyTo(output) } }
            } else {
                sourceRoot.walkTopDown().forEach { source ->
                    val target = File(gameDir, source.relativeTo(sourceRoot).path)
                    if (source.isDirectory) target.mkdirs() else {
                        target.parentFile?.mkdirs()
                        source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                    }
                }
            }
        } catch (e: Exception) {
            callback(false, "Не удалось подготовить файлы установщика: ${e.message}")
            return
        }

        val winComponents = if (fableProfile) {
            Container.DEFAULT_WINCOMPONENTS.replace("vcrun2005=0", "vcrun2005=1")
        } else Container.DEFAULT_WINCOMPONENTS

        val data = JSONObject().apply {
            put("name", if (fableProfile) "Fable: The Lost Chapters" else installer.nameWithoutExtension)
            put("screenSize", "800x600")
            put("wincomponents", winComponents)
            put("drives", Container.DEFAULT_DRIVES + "F:" + gameDir.absolutePath)
            put("startupSelection", Container.STARTUP_SELECTION_ESSENTIAL.toInt())
        }

        val manager = ContainerManager(activity)
        manager.createContainerAsync(data) { container ->
            if (container == null) {
                activity.runOnUiThread { callback(false, "Winlator не смог создать отдельный контейнер. Проверь свободное место и повтори попытку.") }
                return@createContainerAsync
            }
            activity.runOnUiThread {
                try {
                    // Winlator maps exec_path to the container's DOS drive and starts it through winhandler.
                    val intent = Intent(activity, com.winlator.XServerDisplayActivity::class.java).apply {
                        putExtra("container_id", container.id)
                        putExtra("exec_path", stagedInstaller.absolutePath)
                    }
                    activity.startActivity(intent)
                    callback(true, "Установщик передан в Wine.")
                } catch (e: Exception) {
                    callback(false, "Контейнер создан, но не удалось открыть установщик: ${e.message}")
                }
            }
        }
    }

    private fun uniqueFile(directory: File, originalName: String): File {
        val base = originalName.substringBeforeLast('.', originalName)
        val ext = originalName.substringAfterLast('.', "")
        var candidate = File(directory, originalName)
        var index = 2
        while (candidate.exists()) {
            candidate = File(directory, "${base}_${index}" + if (ext.isNotEmpty()) ".${ext}" else "")
            index++
        }
        return candidate
    }

    private fun safeFileName(value: String): String {
        val clean = value.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
        return clean.ifBlank { "installer.exe" }
    }
}
