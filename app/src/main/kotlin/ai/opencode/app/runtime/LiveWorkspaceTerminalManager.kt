package ai.opencode.app.runtime

import ai.opencode.feature.settings.TerminalLineKind
import ai.opencode.feature.settings.TerminalOutputLine
import ai.opencode.feature.settings.WorkspaceTerminalClient
import ai.opencode.feature.settings.WorkspaceTerminalState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class LiveWorkspaceTerminalManager : WorkspaceTerminalClient {
    private val lineSeq = AtomicLong(0L)
    private val jobLock = Any()
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(WorkspaceTerminalState())
    override val state: StateFlow<WorkspaceTerminalState> = _state.asStateFlow()

    override fun beginTask(title: String, commandPreview: String) {
        val initialLines = buildList {
            if (commandPreview.isNotBlank()) {
                add(
                    TerminalOutputLine(
                        id = lineSeq.incrementAndGet(),
                        text = "$ $commandPreview",
                        kind = TerminalLineKind.Command,
                    ),
                )
            }
        }
        _state.value = WorkspaceTerminalState(
            title = title,
            commandPreview = commandPreview,
            isRunning = true,
            succeeded = null,
            summary = null,
            lines = initialLines,
        )
    }

    override fun appendLine(text: String, kind: TerminalLineKind?) {
        val clean = sanitizeTerminalLine(text)
        if (clean.isEmpty()) return
        val resolvedKind = kind ?: classifyLine(clean)
        val entry = TerminalOutputLine(
            id = lineSeq.incrementAndGet(),
            text = clean,
            kind = resolvedKind,
        )
        _state.update { current ->
            val updated = (current.lines + entry).let { list ->
                if (list.size > MAX_TERMINAL_LINES) list.takeLast(MAX_TERMINAL_LINES) else list
            }
            current.copy(lines = updated)
        }
    }

    override fun completeTask(success: Boolean, summary: String) {
        synchronized(jobLock) {
            activeJob = null
        }
        val marker = TerminalOutputLine(
            id = lineSeq.incrementAndGet(),
            text = if (success) "✓ $summary" else "✗ $summary",
            kind = if (success) TerminalLineKind.Success else TerminalLineKind.Error,
        )
        _state.update { current ->
            val updated = (current.lines + marker).let { list ->
                if (list.size > MAX_TERMINAL_LINES) list.takeLast(MAX_TERMINAL_LINES) else list
            }
            current.copy(
                isRunning = false,
                succeeded = success,
                summary = summary,
                lines = updated,
            )
        }
    }

    override fun registerJob(job: Job?) {
        synchronized(jobLock) {
            activeJob = job
        }
    }

    override fun cancelActiveTask() {
        val jobToCancel = synchronized(jobLock) {
            activeJob.also { activeJob = null }
        }
        jobToCancel?.cancel()
        appendLine("Task cancelled by user.", TerminalLineKind.Error)
        completeTask(success = false, summary = "Cancelled")
    }

    override fun dismissTask() {
        _state.update { it.copy(summary = null) }
    }

    private fun classifyLine(line: String): TerminalLineKind {
        val lower = line.lowercase()
        return when {
            line.startsWith("$ ") || line.startsWith("> ") -> TerminalLineKind.Command
            lower.startsWith("e:") ||
                lower.startsWith("err:") ||
                lower.contains("npm err!") ||
                lower.contains("error:") ||
                lower.startsWith("fatal:") -> TerminalLineKind.Error
            lower.startsWith("✓") ||
                (lower.startsWith("added ") && lower.contains("package")) ||
                lower.contains("successfully") -> TerminalLineKind.Success
            lower.startsWith("get:") ||
                lower.startsWith("hit:") ||
                lower.startsWith("unpacking ") ||
                lower.startsWith("setting up ") ||
                lower.startsWith("[") -> TerminalLineKind.Info
            else -> TerminalLineKind.Normal
        }
    }

    private fun sanitizeTerminalLine(raw: String): String {
        val noAnsi = ANSI_ESCAPE_REGEX.replace(raw, "")
        return noAnsi.trimEnd()
    }

    companion object {
        private const val MAX_TERMINAL_LINES = 1500
        private val ANSI_ESCAPE_REGEX = Regex("\\u001B\\[[0-9;]*[A-Za-z]")
    }
}
