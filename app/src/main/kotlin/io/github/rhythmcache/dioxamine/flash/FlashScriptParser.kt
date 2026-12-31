package io.github.rhythmcache.dioxamine.flash

/**
 * A single parsed step from a Fastboot ROM `.sh` flashing script.
 *
 * Pure Kotlin (no Android dependencies) so it can be unit tested directly on the JVM.
 */
sealed class FlashStep {
    abstract val lineNumber: Int
    abstract val rawLine: String

    data class Flash(
        override val lineNumber: Int,
        override val rawLine: String,
        val partition: String,
        val imagePath: String,
    ) : FlashStep()

    data class Boot(
        override val lineNumber: Int,
        override val rawLine: String,
        val imagePath: String,
    ) : FlashStep()

    data class Stage(
        override val lineNumber: Int,
        override val rawLine: String,
        val imagePath: String,
    ) : FlashStep()

    data class Erase(
        override val lineNumber: Int,
        override val rawLine: String,
        val partition: String,
    ) : FlashStep()

    data class SetActive(
        override val lineNumber: Int,
        override val rawLine: String,
        val slot: String,
    ) : FlashStep()

    data class Reboot(
        override val lineNumber: Int,
        override val rawLine: String,
        val target: String?,
    ) : FlashStep()

    data class GetVar(
        override val lineNumber: Int,
        override val rawLine: String,
        val name: String,
    ) : FlashStep()

    data class VerifyProduct(
        override val lineNumber: Int,
        override val rawLine: String,
        val expectedPattern: String,
    ) : FlashStep()

    data class Sleep(
        override val lineNumber: Int,
        override val rawLine: String,
        val seconds: Double,
    ) : FlashStep()

    data class RawCommand(
        override val lineNumber: Int,
        override val rawLine: String,
        val wireCommand: String,
    ) : FlashStep()

    data class Unsupported(
        override val lineNumber: Int,
        override val rawLine: String,
        val reason: String,
    ) : FlashStep()
}

/**
 * Parses desktop Fastboot ROM `.sh` scripts (Xiaomi MIUI/HyperOS, Pixel, Lineage, etc.)
 * into safe [FlashStep] items executed directly over `fastboot-kt` instead of invoking `/bin/sh`.
 */
object FlashScriptParser {
    private val PRODUCT_CHECK_QUOTED_REGEX =
        Regex("""grep\s+(?:-[a-zA-Z]+\s+)*["']\^product:\s*\*?([^"']+)["']""")
    private val PRODUCT_CHECK_UNQUOTED_REGEX =
        Regex("""grep\s+(?:-[a-zA-Z]+\s+)*\^product:\s*\*?([^|\s&;]+)""")
    private val CONTROL_PREFIX_REGEX = Regex("""^(?:then|else|do)\s+""")
    private val REDIRECTION_REGEX = Regex("""^\d*>&?\d+$""")
    private val ASSIGNMENT_REGEX = Regex("""^[A-Za-z_][A-Za-z0-9_]*=.*$""")
    private val FASTBOOT_BIN_REGEX =
        Regex("""^(?:(?:\S*/)?fastboot(?:\.exe)?|\$\{?FASTBOOT\}?|\$\{?fastboot\}?)$""")
    private val SCRIPT_DIR_PREFIX_REGEX =
        Regex("""^(?:`dirname\s+\$0`|\$\(dirname\s+"?\$0"?\)|\$\{?CURRENT_DIR\}?|\$\{?PWD\}?|\$\{?SCRIPT_DIR\}?|\$\{?DIR\}?|\.)/+""")
    private val SHELL_SKIP_COMMANDS =
        setOf("set", "cd", "export", "echo", "printf", "exit", "if", "then", "else", "elif", "fi", "unset", "true", "false")

    /** Parses the full contents of a `.sh` flashing script into ordered [FlashStep] entries. */
    fun parse(scriptText: String): List<FlashStep> {
        val logicalLines = joinContinuationLines(scriptText)
        val steps = mutableListOf<FlashStep>()

        for ((lineNumber, logicalLine) in logicalLines) {
            val trimmed = logicalLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

            for (segment in splitCommands(trimmed)) {
                val cmd = segment.trim()
                if (cmd.isEmpty() || cmd.startsWith("#")) continue
                steps += parseCommandSegment(lineNumber, cmd)
            }
        }
        return steps
    }

    /** Returns every distinct relative image path referenced by file-sending steps. */
    fun referencedImagePaths(steps: List<FlashStep>): List<String> {
        val paths = linkedSetOf<String>()
        for (step in steps) {
            when (step) {
                is FlashStep.Flash -> paths += step.imagePath
                is FlashStep.Boot -> paths += step.imagePath
                is FlashStep.Stage -> paths += step.imagePath
                else -> Unit
            }
        }
        return paths.toList()
    }

    /** Returns true if any parsed step locks the bootloader (`oem lock` / `flashing lock`). */
    fun containsBootloaderLock(steps: List<FlashStep>): Boolean =
        steps.any { step ->
            if (step !is FlashStep.RawCommand) return@any false
            val cmd = step.wireCommand.trim().lowercase()
            cmd == "oem lock" || cmd.startsWith("oem lock ") ||
                cmd == "flashing lock" || cmd.startsWith("flashing lock ") ||
                cmd == "flashing lock_critical"
        }

    private fun stripLeadingControlKeywords(segment: String): String {
        var cur = segment.trimStart()
        while (true) {
            val match = CONTROL_PREFIX_REGEX.find(cur) ?: break
            cur = cur.substring(match.range.last + 1).trimStart()
        }
        return cur
    }

    private fun parseCommandSegment(
        lineNumber: Int,
        segment: String,
    ): List<FlashStep> {
        val unwrapped = stripLeadingControlKeywords(segment)
        if (unwrapped.isEmpty()) return emptyList()

        // Drop trailing "|| { echo ...; exit 1; }" / "|| exit 1" fallback after product check or flash
        val mainPipePart = stripFallbackBranch(unwrapped)

        // Special-case Xiaomi-style product guard: fastboot $* getvar product 2>&1 | grep -E "^product: *(onyx|onyx_in)$"
        if (mainPipePart.contains("getvar") && mainPipePart.contains("product") && mainPipePart.contains("|")) {
            val match =
                PRODUCT_CHECK_QUOTED_REGEX.find(mainPipePart)
                    ?: PRODUCT_CHECK_UNQUOTED_REGEX.find(mainPipePart)
            if (match != null) {
                return listOf(
                    FlashStep.VerifyProduct(
                        lineNumber = lineNumber,
                        rawLine = segment,
                        expectedPattern = match.groupValues[1].trim(),
                    ),
                )
            }
        }

        // Ignore trailing pipes (e.g. "| tee log.txt") when parsing the fastboot invocation itself
        val commandOnly = mainPipePart.substringBefore("|").trim()
        val tokens = tokenize(commandOnly)
        if (tokens.isEmpty()) return emptyList()

        val first = tokens[0]
        if (first in SHELL_SKIP_COMMANDS || ASSIGNMENT_REGEX.matches(first)) {
            return emptyList()
        }

        if (first == "sleep") {
            val seconds = tokens.getOrNull(1)?.toDoubleOrNull() ?: return emptyList()
            return listOf(FlashStep.Sleep(lineNumber, segment, seconds))
        }

        if (!FASTBOOT_BIN_REGEX.matches(first)) {
            return emptyList()
        }

        // Parse global fastboot flags before the subcommand
        var slotFlag: String? = null
        var wipeFlag = false
        var idx = 1
        while (idx < tokens.size) {
            val tok = tokens[idx]
            when {
                tok == "$*" || tok == "$@" || REDIRECTION_REGEX.matches(tok) -> idx++
                tok == "-s" || tok == "-S" || tok == "-i" || tok == "-c" -> idx += 2
                tok == "--slot" -> {
                    slotFlag = tokens.getOrNull(idx + 1)
                    idx += 2
                }
                tok.startsWith("--slot=") -> {
                    slotFlag = tok.substringAfter("=")
                    idx++
                }
                tok == "-w" -> {
                    wipeFlag = true
                    idx++
                }
                tok == "--disable-verity" || tok == "--disable-verification" ||
                    tok == "-v" || tok == "--verbose" || tok == "--unbuffered" ||
                    tok == "--skip-secondary" || tok == "--skip-reboot" -> idx++
                tok.startsWith("-") -> idx++
                else -> break
            }
        }

        val args =
            tokens
                .drop(idx)
                .filterNot { it == "$*" || it == "$@" || REDIRECTION_REGEX.matches(it) }

        if (args.isEmpty()) {
            return if (wipeFlag) {
                listOf(
                    FlashStep.Erase(lineNumber, segment, "userdata"),
                    FlashStep.Erase(lineNumber, segment, "metadata"),
                )
            } else {
                emptyList()
            }
        }

        val out = mutableListOf<FlashStep>()
        when (val sub = args[0]) {
            "flash" -> {
                val flashArgs = filterFlashSubFlags(args.drop(1))
                val partition = flashArgs.first.getOrNull(0)
                val rawPath = flashArgs.first.getOrNull(1)
                val effectiveSlot = flashArgs.second ?: slotFlag
                if (partition == null || rawPath == null) {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing partition or image path")
                } else {
                    val normalizedPath = normalizeScriptPath(rawPath)
                    val targets = expandSlotPartition(partition, effectiveSlot)
                    for (targetPart in targets) {
                        out += FlashStep.Flash(lineNumber, segment, targetPart, normalizedPath)
                    }
                }
            }
            "boot" -> {
                val rawPath = args.getOrNull(1)
                if (rawPath == null) {
                    out += FlashStep.RawCommand(lineNumber, segment, "boot")
                } else {
                    out += FlashStep.Boot(lineNumber, segment, normalizeScriptPath(rawPath))
                }
            }
            "stage" -> {
                val rawPath = args.getOrNull(1)
                if (rawPath == null) {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing file path for stage")
                } else {
                    out += FlashStep.Stage(lineNumber, segment, normalizeScriptPath(rawPath))
                }
            }
            "erase" -> {
                val partition = args.getOrNull(1)
                if (partition == null) {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing partition name for erase")
                } else {
                    out += FlashStep.Erase(lineNumber, segment, partition)
                }
            }
            "set_active" -> {
                val slot = args.getOrNull(1)
                if (slot == null) {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing slot for set_active")
                } else {
                    out += FlashStep.SetActive(lineNumber, segment, slot)
                }
            }
            "getvar" -> {
                val name = args.getOrNull(1) ?: "all"
                out += FlashStep.GetVar(lineNumber, segment, name)
            }
            "reboot" -> {
                val target = args.getOrNull(1)
                out += FlashStep.Reboot(lineNumber, segment, target)
            }
            "continue" -> out += FlashStep.RawCommand(lineNumber, segment, "continue")
            "shutdown" -> out += FlashStep.RawCommand(lineNumber, segment, "shutdown")
            "oem" -> out += FlashStep.RawCommand(lineNumber, segment, args.joinToString(" "))
            "flashing" -> out += FlashStep.RawCommand(lineNumber, segment, args.joinToString(" "))
            "gsi" -> out += FlashStep.RawCommand(lineNumber, segment, args.joinToString(" "))
            "snapshot-update" -> {
                val op = args.getOrNull(1)
                if (op != null) {
                    out += FlashStep.RawCommand(lineNumber, segment, "snapshot-update:$op")
                } else {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing snapshot-update argument")
                }
            }
            "create-logical-partition" -> {
                val name = args.getOrNull(1)
                val size = args.getOrNull(2)
                if (name != null && size != null) {
                    out += FlashStep.RawCommand(lineNumber, segment, "create-logical-partition:$name:$size")
                } else {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing arguments for create-logical-partition")
                }
            }
            "delete-logical-partition" -> {
                val name = args.getOrNull(1)
                if (name != null) {
                    out += FlashStep.RawCommand(lineNumber, segment, "delete-logical-partition:$name")
                } else {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing partition for delete-logical-partition")
                }
            }
            "resize-logical-partition" -> {
                val name = args.getOrNull(1)
                val size = args.getOrNull(2)
                if (name != null && size != null) {
                    out += FlashStep.RawCommand(lineNumber, segment, "resize-logical-partition:$name:$size")
                } else {
                    out += FlashStep.Unsupported(lineNumber, segment, "Missing arguments for resize-logical-partition")
                }
            }
            "update", "flashall" -> {
                out += FlashStep.Unsupported(lineNumber, segment, "'fastboot $sub' zip flashing is not supported in .sh script mode")
            }
            else -> {
                if (sub.startsWith("reboot-")) {
                    out += FlashStep.Reboot(lineNumber, segment, sub.removePrefix("reboot-"))
                } else {
                    out += FlashStep.Unsupported(lineNumber, segment, "Unsupported fastboot command: $sub")
                }
            }
        }

        if (wipeFlag) {
            out += FlashStep.Erase(lineNumber, segment, "userdata")
            out += FlashStep.Erase(lineNumber, segment, "metadata")
        }

        return out
    }

    private fun filterFlashSubFlags(rawArgs: List<String>): Pair<List<String>, String?> {
        val positional = mutableListOf<String>()
        var slot: String? = null
        var i = 0
        while (i < rawArgs.size) {
            val tok = rawArgs[i]
            when {
                tok == "--slot" -> {
                    slot = rawArgs.getOrNull(i + 1)
                    i += 2
                }
                tok.startsWith("--slot=") -> {
                    slot = tok.substringAfter("=")
                    i++
                }
                tok == "--disable-verity" || tok == "--disable-verification" || tok == "--force" -> i++
                else -> {
                    positional += tok
                    i++
                }
            }
        }
        return positional to slot
    }

    private fun expandSlotPartition(
        partition: String,
        slotFlag: String?,
    ): List<String> {
        val isAbPartition = partition.endsWith("_ab")
        val base = if (isAbPartition) partition.removeSuffix("_ab") else partition
        val hasExplicitSlot = base.endsWith("_a") || base.endsWith("_b")
        if (slotFlag == "all" && !hasExplicitSlot) {
            return listOf("${base}_a", "${base}_b")
        }
        if (slotFlag == "a" && !hasExplicitSlot) {
            return listOf("${base}_a")
        }
        if (slotFlag == "b" && !hasExplicitSlot) {
            return listOf("${base}_b")
        }
        if (isAbPartition) {
            return listOf("${base}_a", "${base}_b")
        }
        return listOf(partition)
    }

    internal fun normalizeScriptPath(rawPath: String): String {
        var cleaned = rawPath.trim().replace('\\', '/')
        // Remove common shell script dir prefixes like `dirname $0`/images/boot.img or $(dirname "$0")/boot.img
        cleaned = cleaned.replace(SCRIPT_DIR_PREFIX_REGEX, "")
        while (cleaned.startsWith("./")) {
            cleaned = cleaned.removePrefix("./")
        }
        return cleaned.trimStart('/')
    }

    private fun joinContinuationLines(scriptText: String): List<Pair<Int, String>> {
        val cleanedText = scriptText.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = cleanedText.split("\n")
        val result = mutableListOf<Pair<Int, String>>()
        val buffer = StringBuilder()
        var startLine = 1

        for ((index, line) in rawLines.withIndex()) {
            val lineNum = index + 1
            if (buffer.isEmpty()) {
                startLine = lineNum
            }
            val rightTrimmed = line.trimEnd()
            if (rightTrimmed.endsWith("\\") && !rightTrimmed.trimStart().startsWith("#")) {
                buffer.append(rightTrimmed.dropLast(1)).append(' ')
            } else {
                buffer.append(line)
                result += startLine to buffer.toString()
                buffer.clear()
            }
        }
        if (buffer.isNotEmpty()) {
            result += startLine to buffer.toString()
        }
        return result
    }

    private fun stripFallbackBranch(segment: String): String {
        var inSingle = false
        var inDouble = false
        var escaped = false
        var i = 0
        while (i < segment.length - 1) {
            val c = segment[i]
            when {
                escaped -> escaped = false
                c == '\\' && !inSingle -> escaped = true
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                !inSingle && !inDouble && c == '|' && segment[i + 1] == '|' -> {
                    return segment.substring(0, i).trim()
                }
            }
            i++
        }
        return segment
    }

    private fun splitCommands(line: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var inBacktick = false
        var escaped = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                escaped -> {
                    current.append(c)
                    escaped = false
                }
                c == '\\' && !inSingle -> {
                    current.append(c)
                    escaped = true
                }
                c == '\'' && !inDouble -> {
                    inSingle = !inSingle
                    current.append(c)
                }
                c == '"' && !inSingle -> {
                    inDouble = !inDouble
                    current.append(c)
                }
                c == '`' && !inSingle -> {
                    inBacktick = !inBacktick
                    current.append(c)
                }
                !inSingle && !inDouble && !inBacktick && c == ';' -> {
                    parts += current.toString()
                    current.clear()
                }
                !inSingle && !inDouble && !inBacktick && c == '&' && i + 1 < line.length && line[i + 1] == '&' -> {
                    parts += current.toString()
                    current.clear()
                    i++
                }
                !inSingle && !inDouble && !inBacktick && c == '#' -> break
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) {
            parts += current.toString()
        }
        return parts
    }

    internal fun tokenize(command: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var inBacktick = false
        var escaped = false
        var hasToken = false

        for (c in command) {
            when {
                escaped -> {
                    current.append(c)
                    escaped = false
                    hasToken = true
                }
                c == '\\' && !inSingle -> {
                    escaped = true
                    hasToken = true
                }
                c == '\'' && !inDouble -> {
                    inSingle = !inSingle
                    hasToken = true
                }
                c == '"' && !inSingle -> {
                    inDouble = !inDouble
                    hasToken = true
                }
                c == '`' && !inSingle -> {
                    inBacktick = !inBacktick
                    current.append(c)
                    hasToken = true
                }
                c.isWhitespace() && !inSingle && !inDouble && !inBacktick -> {
                    if (hasToken) {
                        tokens += current.toString()
                        current.clear()
                        hasToken = false
                    }
                }
                else -> {
                    current.append(c)
                    hasToken = true
                }
            }
        }
        if (hasToken) {
            tokens += current.toString()
        }
        return tokens
    }
}
