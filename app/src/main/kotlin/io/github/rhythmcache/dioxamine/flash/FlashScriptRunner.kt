package io.github.rhythmcache.dioxamine.flash

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rhythmcache.dioxamine.core.FileUtils
import io.github.rhythmcache.dioxamine.fastboot.FastbootViewModel
import io.github.rhythmcache.dioxamine.fastboot.LogEntry
import io.github.rhythmcache.dioxamine.fastboot.LogLevel
import io.github.rhythmcache.fastboot.FastbootClient
import io.github.rhythmcache.fastboot.FastbootException
import io.github.rhythmcache.fastboot.Progress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FlashRunStatus { IDLE, RUNNING, COMPLETED, FAILED, CANCELLED }

data class ScriptFileEntry(
    val relativePath: String,
    val displayName: String,
    val uri: Uri,
)

/**
 * Holds state for the Flash `.sh` script tab, indexes files in a user-picked SAF folder via
 * [DocumentsContract], and executes parsed [FlashStep] sequences over [FastbootViewModel].
 */
class FlashScriptViewModel : ViewModel() {
    var folderName by mutableStateOf<String?>(null)
        private set

    var folderUri by mutableStateOf<Uri?>(null)
        private set

    var scripts by mutableStateOf<List<ScriptFileEntry>>(emptyList())
        private set

    var selectedScript by mutableStateOf<ScriptFileEntry?>(null)
        private set

    var parsedSteps by mutableStateOf<List<FlashStep>>(emptyList())
        private set

    var missingImages by mutableStateOf<List<String>>(emptyList())
        private set

    var runStatus by mutableStateOf(FlashRunStatus.IDLE)
        private set

    var currentStepIndex by mutableIntStateOf(-1)
        private set

    var currentStepLabel by mutableStateOf<String?>(null)
        private set

    var currentByteProgress by mutableStateOf<Progress?>(null)
        private set

    val logs = mutableStateListOf<LogEntry>()

    private var indexedFiles: Map<String, Uri> = emptyMap()
    private var indexedByBaseName: Map<String, List<Uri>> = emptyMap()
    private var runJob: Job? = null

    val isRunning: Boolean
        get() = runStatus == FlashRunStatus.RUNNING

    fun clearLogs() {
        logs.clear()
    }

    private fun appendLog(
        level: LogLevel,
        message: String,
        fastbootVm: FastbootViewModel? = null,
    ) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            logs += LogEntry(level = level, text = message)
            fastbootVm?.logExternal(level, "[Flash] $message")
        }
    }

    fun onFolderSelected(
        context: Context,
        treeUri: Uri,
    ) {
        if (isRunning) return
        folderUri = treeUri
        folderName = FileUtils.resolveDisplayName(context, treeUri, fallbackToLastPathSegment = true) ?: "ROM Folder"
        scripts = emptyList()
        selectedScript = null
        parsedSteps = emptyList()
        missingImages = emptyList()
        runStatus = FlashRunStatus.IDLE
        currentStepIndex = -1
        currentStepLabel = null

        viewModelScope.launch {
            appendLog(LogLevel.SYSTEM, "Scanning folder: $folderName")
            val (relMap, baseMap, foundScripts) =
                withContext(Dispatchers.IO) {
                    indexFolderTree(context, treeUri)
                }
            indexedFiles = relMap
            indexedByBaseName = baseMap
            scripts = foundScripts
            appendLog(LogLevel.INFO, "Found ${relMap.size} files and ${foundScripts.size} .sh script(s)")

            val preferred = pickPreferredScript(foundScripts)
            if (preferred != null) {
                selectScript(context, preferred)
            }
        }
    }

    fun selectScript(
        context: Context,
        entry: ScriptFileEntry,
    ) {
        if (isRunning) return
        selectedScript = entry
        runStatus = FlashRunStatus.IDLE
        currentStepIndex = -1
        currentStepLabel = null

        viewModelScope.launch {
            val content =
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(entry.uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
            if (content == null) {
                parsedSteps = emptyList()
                missingImages = emptyList()
                appendLog(LogLevel.ERROR, "Could not read ${entry.relativePath}")
                return@launch
            }
            val steps = FlashScriptParser.parse(content)
            val missing = FlashScriptParser.referencedImagePaths(steps).filter { resolveImageUri(it) == null }
            parsedSteps = steps
            missingImages = missing
            appendLog(LogLevel.SYSTEM, "Loaded ${entry.relativePath} (${steps.size} step(s))")
            if (missing.isNotEmpty()) {
                appendLog(LogLevel.ERROR, "Missing image(s): ${missing.joinToString(", ")}")
            }
        }
    }

    fun stopFlashing() {
        if (!isRunning) return
        runJob?.cancel()
    }

    fun startFlashing(
        context: Context,
        fastbootVm: FastbootViewModel,
    ) {
        if (isRunning) return
        val script = selectedScript ?: return
        val steps = parsedSteps
        if (steps.isEmpty()) {
            appendLog(LogLevel.ERROR, "No executable fastboot commands found in ${script.relativePath}")
            return
        }
        if (!fastbootVm.isConnected) {
            appendLog(LogLevel.ERROR, "No Fastboot device connected")
            return
        }
        if (missingImages.isNotEmpty()) {
            appendLog(LogLevel.ERROR, "Cannot start: missing image files: ${missingImages.joinToString(", ")}")
            return
        }

        val appContext = context.applicationContext
        runStatus = FlashRunStatus.RUNNING
        currentStepIndex = 0
        currentByteProgress = null
        appendLog(LogLevel.SYSTEM, "Starting ${script.relativePath} (${steps.size} steps)…", fastbootVm)

        runJob =
            viewModelScope.launch {
                try {
                    for ((index, step) in steps.withIndex()) {
                        currentStepIndex = index
                        currentByteProgress = null
                        val hasMoreSteps = index < steps.lastIndex
                        executeStep(appContext, fastbootVm, step, hasMoreSteps)
                    }
                    currentStepIndex = steps.size
                    currentStepLabel = null
                    currentByteProgress = null
                    runStatus = FlashRunStatus.COMPLETED
                    appendLog(LogLevel.RESULT, "All ${steps.size} step(s) finished successfully!", fastbootVm)
                } catch (_: CancellationException) {
                    currentStepLabel = null
                    currentByteProgress = null
                    runStatus = FlashRunStatus.CANCELLED
                    appendLog(LogLevel.SYSTEM, "Flashing stopped by user.", fastbootVm)
                } catch (e: Exception) {
                    currentStepLabel = null
                    currentByteProgress = null
                    runStatus = FlashRunStatus.FAILED
                    appendLog(LogLevel.ERROR, "Stopped with error: ${e.message ?: e.javaClass.simpleName}", fastbootVm)
                }
            }
    }

    private suspend fun executeStep(
        context: Context,
        fastbootVm: FastbootViewModel,
        step: FlashStep,
        hasMoreSteps: Boolean,
    ) {
        when (step) {
            is FlashStep.Flash -> {
                val uri = resolveImageUri(step.imagePath) ?: error("File not found: ${step.imagePath}")
                currentStepLabel = "flash ${step.partition}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] flash ${step.partition} ${step.imagePath}", fastbootVm)
                withOpenedImage(context, uri) { fd, size ->
                    fastbootVm.executeLocked("Flashing ${step.partition}") { client, maxChunk ->
                        client.flash(
                            partition = step.partition,
                            fd = fd,
                            size = size,
                            onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) },
                            onProgress = { progress -> currentByteProgress = progress },
                            maxChunkSize = maxChunk,
                        )
                    }
                }
                appendLog(LogLevel.RESULT, "OKAY (${step.partition})", fastbootVm)
            }
            is FlashStep.Boot -> {
                val uri = resolveImageUri(step.imagePath) ?: error("File not found: ${step.imagePath}")
                currentStepLabel = "boot ${step.imagePath}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] boot ${step.imagePath}", fastbootVm)
                withOpenedImage(context, uri) { fd, size ->
                    fastbootVm.executeLocked("Booting image") { client, _ ->
                        client.boot(
                            fd = fd,
                            size = size,
                            onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) },
                            onProgress = { progress -> currentByteProgress = progress },
                        )
                    }
                }
                appendLog(LogLevel.RESULT, "OKAY", fastbootVm)
            }
            is FlashStep.Stage -> {
                val uri = resolveImageUri(step.imagePath) ?: error("File not found: ${step.imagePath}")
                currentStepLabel = "stage ${step.imagePath}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] stage ${step.imagePath}", fastbootVm)
                withOpenedImage(context, uri) { fd, size ->
                    fastbootVm.executeLocked("Staging image") { client, _ ->
                        client.stage(
                            fd = fd,
                            size = size,
                            onProgress = { progress -> currentByteProgress = progress },
                        )
                    }
                }
                appendLog(LogLevel.RESULT, "OKAY", fastbootVm)
            }
            is FlashStep.Erase -> {
                currentStepLabel = "erase ${step.partition}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] erase ${step.partition}", fastbootVm)
                fastbootVm.executeLocked("Erasing ${step.partition}") { client, _ ->
                    client.erase(step.partition, onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) })
                }
                appendLog(LogLevel.RESULT, "OKAY", fastbootVm)
            }
            is FlashStep.SetActive -> {
                currentStepLabel = "set_active ${step.slot}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] set_active ${step.slot}", fastbootVm)
                fastbootVm.executeLocked("Setting slot ${step.slot}") { client, _ ->
                    client.setActive(step.slot, onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) })
                }
                appendLog(LogLevel.RESULT, "OKAY", fastbootVm)
            }
            is FlashStep.GetVar -> {
                currentStepLabel = "getvar ${step.name}"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] getvar ${step.name}", fastbootVm)
                val value =
                    fastbootVm.executeLocked("Reading ${step.name}") { client, _ ->
                        client.getVar(step.name)
                    }
                appendLog(LogLevel.INFO, "${step.name}: $value", fastbootVm)
            }
            is FlashStep.VerifyProduct -> {
                currentStepLabel = "verify product (${step.expectedPattern})"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] checking product matches '${step.expectedPattern}'", fastbootVm)
                val actual =
                    fastbootVm.executeLocked("Checking product") { client, _ ->
                        client.getVar("product").trim()
                    }
                val regex = runCatching { Regex(step.expectedPattern, RegexOption.IGNORE_CASE) }.getOrNull()
                val matches =
                    actual.contains(step.expectedPattern, ignoreCase = true) ||
                        (regex != null && regex.containsMatchIn(actual))
                if (!matches) {
                    error("Device product mismatch: expected '${step.expectedPattern}', got '$actual'")
                }
                appendLog(LogLevel.RESULT, "Product OK: $actual", fastbootVm)
            }
            is FlashStep.Reboot -> {
                val targetLabel = step.target ?: "system"
                currentStepLabel = "reboot $targetLabel"
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] reboot $targetLabel", fastbootVm)
                fastbootVm.executeLocked("Rebooting to $targetLabel") { client, _ ->
                    if (step.target == null || step.target == "system") {
                        client.reboot(
                            FastbootClient.RebootTarget.SYSTEM,
                            onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) },
                        )
                    } else {
                        client.reboot(
                            step.target,
                            onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) },
                        )
                    }
                }
                appendLog(LogLevel.RESULT, "OKAY (rebooting to $targetLabel)", fastbootVm)
                val shouldWait = hasMoreSteps && (step.target == "bootloader" || step.target == "fastboot")
                if (shouldWait) {
                    currentStepLabel = "Waiting for device in $targetLabel…"
                    appendLog(LogLevel.SYSTEM, "Waiting for device to reconnect in $targetLabel (up to 60s)…", fastbootVm)
                    delay(2500)
                    val reconnected = fastbootVm.waitForReconnect(timeoutMs = 60_000L)
                    if (!reconnected) {
                        error("Timed out waiting for device to reconnect in $targetLabel mode")
                    }
                    appendLog(LogLevel.SYSTEM, "Device reconnected.", fastbootVm)
                }
            }
            is FlashStep.Sleep -> {
                val millis = (step.seconds * 1000.0).toLong().coerceAtLeast(0L)
                currentStepLabel = "sleep ${step.seconds}s"
                appendLog(LogLevel.INFO, "[L${step.lineNumber}] waiting ${step.seconds}s…", fastbootVm)
                delay(millis)
            }
            is FlashStep.RawCommand -> {
                currentStepLabel = step.wireCommand
                appendLog(LogLevel.COMMAND, "[L${step.lineNumber}] ${step.wireCommand}", fastbootVm)
                val res =
                    fastbootVm.executeLocked(step.wireCommand) { client, _ ->
                        client.rawCommand(step.wireCommand, onInfo = { info -> appendLog(LogLevel.INFO, info, fastbootVm) })
                    }
                if (res.response.isNotBlank()) {
                    appendLog(LogLevel.INFO, res.response, fastbootVm)
                }
                appendLog(LogLevel.RESULT, "OKAY", fastbootVm)
            }
            is FlashStep.Unsupported -> {
                error("Line ${step.lineNumber}: ${step.reason} (${step.rawLine})")
            }
        }
    }

    private suspend fun withOpenedImage(
        context: Context,
        uri: Uri,
        block: suspend (java.io.FileDescriptor, Long) -> Unit,
    ) {
        val pfd =
            withContext(Dispatchers.IO) {
                context.contentResolver.openFileDescriptor(uri, "r")
            } ?: throw FastbootException.Io("Could not open image file: $uri")

        pfd.use { descriptor ->
            val size =
                if (descriptor.statSize > 0L) {
                    descriptor.statSize
                } else {
                    queryOpenableSize(context, uri)
                }
            if (size <= 0L) {
                throw FastbootException.Io("Could not determine file size for $uri")
            }
            block(descriptor.fileDescriptor, size)
        }
    }

    private fun queryOpenableSize(
        context: Context,
        uri: Uri,
    ): Long =
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }

    private fun resolveImageUri(rawPath: String): Uri? {
        val normalized = FlashScriptParser.normalizeScriptPath(rawPath).lowercase()
        indexedFiles[normalized]?.let { return it }
        val baseName = normalized.substringAfterLast('/')
        val matches = indexedByBaseName[baseName].orEmpty()
        return if (matches.size == 1) matches[0] else null
    }

    private fun pickPreferredScript(list: List<ScriptFileEntry>): ScriptFileEntry? {
        val priority = listOf("flash_all.sh", "flash-all.sh", "flash_all_except_storage.sh", "flash_all_except_data_storage.sh")
        for (name in priority) {
            list.firstOrNull { it.displayName.equals(name, ignoreCase = true) }?.let { return it }
        }
        return list.firstOrNull()
    }

    private fun indexFolderTree(
        context: Context,
        treeUri: Uri,
    ): Triple<Map<String, Uri>, Map<String, List<Uri>>, List<ScriptFileEntry>> {
        val relMap = LinkedHashMap<String, Uri>()
        val baseMap = LinkedHashMap<String, MutableList<Uri>>()
        val foundScripts = mutableListOf<ScriptFileEntry>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<Pair<String, String>>()
        queue.add(rootDocId to "")

        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )

        while (queue.isNotEmpty()) {
            val (parentDocId, prefix) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            try {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext()) {
                        if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) continue
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: continue
                        val mime = cursor.getString(mimeIdx) ?: ""
                        val relPath = if (prefix.isEmpty()) name else "$prefix/$name"
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(docId to relPath)
                        } else {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val key = relPath.lowercase()
                            relMap[key] = docUri
                            val baseKey = name.lowercase()
                            baseMap.getOrPut(baseKey) { mutableListOf() } += docUri
                            if (name.endsWith(".sh", ignoreCase = true)) {
                                foundScripts += ScriptFileEntry(relPath, name, docUri)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable subdirectories gracefully
            }
        }

        foundScripts.sortBy { it.relativePath.lowercase() }
        return Triple(relMap, baseMap, foundScripts)
    }
}
