package ai.opencode.feature.settings

import ai.opencode.core.dependencies.DependencyKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class PluginCategory(val title: String) {
    AgentsAndOrchestration("Agents & Orchestration"),
    MemoryAndContext("Memory & Context"),
    AuthAndProviders("Auth & Model Routing"),
    WorkflowAndDevTools("Workflow & DevTools"),
}

data class OpenCodePluginDescriptor(
    val packageName: String,
    val displayName: String,
    val summary: String,
    val category: PluginCategory,
)

data class InstalledPluginItem(
    val packageName: String,
    val displayName: String,
    val summary: String,
    val category: PluginCategory?,
    val isInstalled: Boolean = false,
    val installedVersion: String? = null,
    val latestVersion: String? = null,
    val hasUpdate: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
)

data class PluginManagerState(
    val isRefreshing: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val activePackage: String? = null,
    val configPathDisplay: String = "~/.config/opencode/opencode.json",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val items: List<InstalledPluginItem> = OpenCodePluginCatalog.top30.map {
        InstalledPluginItem(
            packageName = it.packageName,
            displayName = it.displayName,
            summary = it.summary,
            category = it.category,
        )
    },
    val customInstalled: List<InstalledPluginItem> = emptyList(),
)

object OpenCodePluginCatalog {
    val top30: List<OpenCodePluginDescriptor> = listOf(
        // Agents & Orchestration (8)
        OpenCodePluginDescriptor(
            packageName = "oh-my-opencode",
            displayName = "Oh My OpenCode",
            summary = "Batteries-included multi-model orchestration, background subagents, LSP & AST tools",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "oh-my-opencode-slim",
            displayName = "Oh My OpenCode Slim",
            summary = "Lightweight multi-agent orchestration & parallel subagent harness",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "@workit-dev/opencode",
            displayName = "Workit OpenCode",
            summary = "Native engineering tools, adaptive policy checks & 16 structured method skills",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-conductor",
            displayName = "OpenCode Conductor",
            summary = "Context-driven development workflow with structured planning and verification",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "@kompassdev/opencode",
            displayName = "Kompass",
            summary = "Architectural repository navigation plugin for fewer wrong turns",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-plugin-openspec",
            displayName = "OpenSpec Agent",
            summary = "Integrates OpenSpec specification planning and change validation workflows",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "oh-my-agent-opencode",
            displayName = "Oh My Agent Bridge",
            summary = "Lifecycle hook bridge connecting OpenCode with reusable agent pipelines",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        OpenCodePluginDescriptor(
            packageName = "@boyingliu01/opencode-plugin",
            displayName = "XP-Gate Quality Workflows",
            summary = "Automated XP-Gate quality checks and structured workflow skills",
            category = PluginCategory.AgentsAndOrchestration,
        ),
        // Memory & Context (7)
        OpenCodePluginDescriptor(
            packageName = "@tarquinen/opencode-dcp",
            displayName = "Dynamic Context Pruning",
            summary = "Prunes stale tool outputs to cut token spend on long coding sessions",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-mem",
            displayName = "OpenCode Mem",
            summary = "Persistent vector coding memory powered by local libSQL search",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-supermemory",
            displayName = "Supermemory",
            summary = "Cross-session semantic memory and project recall integration",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "@cortexkit/opencode-magic-context",
            displayName = "Magic Context",
            summary = "Automatic cross-session context carryover and project memory manager",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "@openviking/opencode-plugin",
            displayName = "OpenViking Context",
            summary = "Unified repository retrieval, recall, and session compaction plugin",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "@mastra/opencode",
            displayName = "Mastra Observational Memory",
            summary = "Structured observational memory layer for complex repositories",
            category = PluginCategory.MemoryAndContext,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-self-improvement",
            displayName = "Self-Improvement Memory",
            summary = "Learns recurring facts, decisions, and commands across sessions",
            category = PluginCategory.MemoryAndContext,
        ),
        // Auth & Model Routing (8)
        OpenCodePluginDescriptor(
            packageName = "opencode-google-antigravity-auth",
            displayName = "Google Antigravity Auth",
            summary = "OAuth provider plugin for Gemini models via Google Antigravity",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "@ex-machina/opencode-anthropic-auth",
            displayName = "Anthropic OAuth Auth",
            summary = "Anthropic account OAuth integration for Claude models",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "@magpie-community/opencode-cursor-auth",
            displayName = "Cursor Auth Provider",
            summary = "Use Cursor Pro/Teams subscriptions inside OpenCode sessions",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-gitlab-auth",
            displayName = "GitLab Duo Auth",
            summary = "GitLab OAuth authentication and provider integration",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-poe-auth",
            displayName = "Poe Auth Provider",
            summary = "Poe OAuth authentication plugin for multi-model inference",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-models-discovery",
            displayName = "Models Auto-Discovery",
            summary = "Dynamic model catalog discovery for OpenAI-compatible providers",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "@smart-coders-hq/opencode-model-fallback",
            displayName = "Smart Model Fallback",
            summary = "Ordered model fallback chains with automatic rate-limit failover",
            category = PluginCategory.AuthAndProviders,
        ),
        OpenCodePluginDescriptor(
            packageName = "@azumag/opencode-rate-limit-fallback",
            displayName = "Rate Limit Fallback",
            summary = "Automatically switches to backup models when a provider throttles",
            category = PluginCategory.AuthAndProviders,
        ),
        // Workflow & DevTools (7)
        OpenCodePluginDescriptor(
            packageName = "opencode-rules",
            displayName = "OpenCode Rules",
            summary = "Discovers project Markdown rule files and injects them into prompts",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-pty",
            displayName = "OpenCode PTY",
            summary = "Interactive PTY manager for background processes and live stdin",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-auto-resume",
            displayName = "Auto Resume",
            summary = "Recovers stalled thinking/streaming turns automatically",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-scheduler",
            displayName = "OpenCode Scheduler",
            summary = "Schedule recurring automated coding tasks on Linux cron/systemd",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "openrtk",
            displayName = "Rust Token Killer (RTK)",
            summary = "Compresses noisy CLI/test logs to reduce context token usage",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "@joe-broadhead/opencode-github",
            displayName = "GitHub Workflow Plugin",
            summary = "Native GitHub issues, pull requests & code review integration",
            category = PluginCategory.WorkflowAndDevTools,
        ),
        OpenCodePluginDescriptor(
            packageName = "opencode-readseek",
            displayName = "OpenCode ReadSeek",
            summary = "Anchored line-range file operations & structural symbol navigation",
            category = PluginCategory.WorkflowAndDevTools,
        ),
    )

    private val shellMetaRegex = Regex("[;&|`$()<>\\\\\\n\\r]")

    /**
     * Parses a raw package name OR a pasted npm/bun install command (e.g.
     * `npm install oh-my-opencode`, `npm i -g @scope/pkg@latest`, `bun add pkg`)
     * into validated npm package specs.
     */
    fun parseInstallSpecs(rawInput: String): Result<List<String>> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an npm package or install command."))
        }
        if (shellMetaRegex.containsMatchIn(trimmed)) {
            return Result.failure(IllegalArgumentException("Unsupported shell characters in plugin command."))
        }
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an npm package or install command."))
        }

        val cleaned = mutableListOf<String>()
        var idx = 0
        val head = tokens[0].lowercase()
        if (head == "npm" || head == "pnpm" || head == "bun" || head == "yarn") {
            idx = 1
            if (idx < tokens.size && tokens[idx].lowercase() in setOf("install", "i", "add", "update", "up")) {
                idx++
            }
        }
        while (idx < tokens.size) {
            val tok = tokens[idx]
            idx++
            if (tok.startsWith("-")) continue
            cleaned += tok.removeSurrounding("\"").removeSurrounding("'")
        }
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("No npm package name found in command."))
        }
        val validSpecRegex = Regex("^(@[a-zA-Z0-9._-]+/)?[a-zA-Z0-9._-]+(@[a-zA-Z0-9._^~>=<*+-]+)?$")
        for (spec in cleaned) {
            if (!validSpecRegex.matches(spec)) {
                return Result.failure(IllegalArgumentException("Invalid npm package spec: $spec"))
            }
        }
        return Result.success(cleaned.distinct())
    }
}

interface PluginManagerClient {
    val state: StateFlow<PluginManagerState>

    fun refresh(force: Boolean = false)
    fun checkUpdates()
    fun startInstallFromCommand(commandOrPackage: String)
    fun startInstallPlugin(packageName: String)
    fun startUpdatePlugin(packageName: String)
    fun startUpdateAllPlugins()
    fun startRemovePlugin(packageName: String)
    fun dismissFeedback() {}

    companion object Key : DependencyKey<PluginManagerClient> {
        private val inertState = MutableStateFlow(PluginManagerState())

        override val liveValue: PluginManagerClient = object : PluginManagerClient {
            override val state: StateFlow<PluginManagerState> = inertState
            override fun refresh(force: Boolean) {}
            override fun checkUpdates() {}
            override fun startInstallFromCommand(commandOrPackage: String) {}
            override fun startInstallPlugin(packageName: String) {}
            override fun startUpdatePlugin(packageName: String) {}
            override fun startUpdateAllPlugins() {}
            override fun startRemovePlugin(packageName: String) {}
        }

        override val testValue: PluginManagerClient = liveValue
    }
}
