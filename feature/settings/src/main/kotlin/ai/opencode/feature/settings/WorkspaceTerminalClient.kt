package ai.opencode.feature.settings

import ai.opencode.core.dependencies.DependencyKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class TerminalLineKind {
    Command,
    Info,
    Success,
    Error,
    Normal,
}

data class TerminalOutputLine(
    val id: Long,
    val text: String,
    val kind: TerminalLineKind = TerminalLineKind.Normal,
)

data class WorkspaceTerminalState(
    val title: String = "Workspace Terminal",
    val commandPreview: String = "",
    val isRunning: Boolean = false,
    val succeeded: Boolean? = null,
    val summary: String? = null,
    val lines: List<TerminalOutputLine> = emptyList(),
)

interface WorkspaceTerminalClient {
    val state: StateFlow<WorkspaceTerminalState>

    fun beginTask(title: String, commandPreview: String)
    fun appendLine(text: String, kind: TerminalLineKind? = null)
    fun completeTask(success: Boolean, summary: String)
    fun registerJob(job: Job?)
    fun cancelActiveTask()
    fun dismissTask() {}

    companion object Key : DependencyKey<WorkspaceTerminalClient> {
        private val inertState = MutableStateFlow(WorkspaceTerminalState())

        override val liveValue: WorkspaceTerminalClient = object : WorkspaceTerminalClient {
            override val state: StateFlow<WorkspaceTerminalState> = inertState
            override fun beginTask(title: String, commandPreview: String) {}
            override fun appendLine(text: String, kind: TerminalLineKind?) {}
            override fun completeTask(success: Boolean, summary: String) {}
            override fun registerJob(job: Job?) {}
            override fun cancelActiveTask() {}
        }

        override val testValue: WorkspaceTerminalClient = liveValue
    }
}
