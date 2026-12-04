package ai.opencode.app.runtime

import ai.opencode.core.dependencies.dependency
import ai.opencode.feature.settings.ToolInstallStatus
import ai.opencode.feature.settings.ToolchainCatalog
import ai.opencode.feature.settings.ToolchainClient
import ai.opencode.feature.settings.ToolchainItemState
import ai.opencode.feature.settings.ToolchainState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal data class ToolInstallRecipe(
    val installScript: String,
    val uninstallScript: String,
    val detectPaths: List<String>,
    val requireAllPaths: Boolean = false,
)

class LiveToolchainManager(
    private val localRuntimeProvider: () -> LocalRuntimeClient = { dependency(LocalRuntimeClient) },
) : ToolchainClient {

    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(ToolchainState())
    override val state: StateFlow<ToolchainState> = _state.asStateFlow()

    override fun refresh(force: Boolean) {
        scope.launch {
            refreshInternal()
        }
    }

    override fun dismissFeedback() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    override suspend fun installTool(toolId: String): Result<Unit> = mutex.withLock {
        val descriptor = ToolchainCatalog.all.firstOrNull { it.id == toolId }
            ?: return@withLock Result.failure(IllegalArgumentException("Unknown tool: $toolId"))
        val recipe = RECIPES[toolId]
            ?: return@withLock Result.failure(IllegalArgumentException("No recipe for: $toolId"))

        val runtime = localRuntimeProvider()
        _state.update { current ->
            current.copy(
                activeToolId = toolId,
                progressMessage = "Preparing workspace…",
                statusMessage = null,
                errorMessage = null,
                items = current.items.map { item ->
                    if (item.tool.id == toolId) item.copy(status = ToolInstallStatus.Installing, errorMessage = null)
                    else item
                },
            )
        }

        try {
            if (!runtime.isSetupComplete()) {
                val setupResult = runtime.ensureSetupAndStart()
                if (setupResult.isFailure) {
                    val msg = setupResult.exceptionOrNull()?.message ?: "Could not prepare workspace."
                    markFailed(toolId, msg)
                    return@withLock Result.failure(setupResult.exceptionOrNull() ?: IllegalStateException(msg))
                }
            }

            _state.update { it.copy(progressMessage = "Downloading & installing packages…") }
            val fullScript = buildString {
                appendLine("set -euo pipefail")
                appendLine("export DEBIAN_FRONTEND=noninteractive")
                appendLine("mkdir -p /var/lib/redcode-tools /etc/profile.d")
                appendLine(recipe.installScript)
                appendLine(PROFILE_SYNC_SCRIPT)
                appendLine("touch /var/lib/redcode-tools/${toolId}.installed")
            }

            val result = runtime.runGuestShell(fullScript) { line ->
                val clean = sanitizeProgressLine(line)
                if (clean != null) {
                    _state.update { current ->
                        if (current.activeToolId == toolId) current.copy(progressMessage = clean) else current
                    }
                }
            }

            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.message ?: "Installation failed."
                markFailed(toolId, msg)
                return@withLock Result.failure(result.exceptionOrNull() ?: IllegalStateException(msg))
            }

            val refreshed = scanInstalledItems(runtime.runtimeRootDirectory())
            _state.update {
                it.copy(
                    activeToolId = null,
                    progressMessage = null,
                    statusMessage = "${descriptor.name} installed and ready for Redcode agents.",
                    errorMessage = null,
                    items = refreshed,
                )
            }
            Result.success(Unit)
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            val msg = t.message ?: "Installation failed."
            markFailed(toolId, msg)
            Result.failure(t)
        }
    }

    override suspend fun uninstallTool(toolId: String): Result<Unit> = mutex.withLock {
        val descriptor = ToolchainCatalog.all.firstOrNull { it.id == toolId }
            ?: return@withLock Result.failure(IllegalArgumentException("Unknown tool: $toolId"))
        val recipe = RECIPES[toolId]
            ?: return@withLock Result.failure(IllegalArgumentException("No recipe for: $toolId"))

        val runtime = localRuntimeProvider()
        _state.update { current ->
            current.copy(
                activeToolId = toolId,
                progressMessage = "Removing ${descriptor.name}…",
                statusMessage = null,
                errorMessage = null,
            )
        }

        try {
            val fullScript = buildString {
                appendLine("set -euo pipefail")
                appendLine("export DEBIAN_FRONTEND=noninteractive")
                appendLine(recipe.uninstallScript)
                appendLine("rm -f /var/lib/redcode-tools/${toolId}.installed")
            }
            val result = runtime.runGuestShell(fullScript)
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.message ?: "Could not remove ${descriptor.name}."
                _state.update {
                    it.copy(activeToolId = null, progressMessage = null, errorMessage = msg)
                }
                return@withLock Result.failure(result.exceptionOrNull() ?: IllegalStateException(msg))
            }

            val refreshed = scanInstalledItems(runtime.runtimeRootDirectory())
            _state.update {
                it.copy(
                    activeToolId = null,
                    progressMessage = null,
                    statusMessage = "${descriptor.name} removed.",
                    errorMessage = null,
                    items = refreshed,
                )
            }
            Result.success(Unit)
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            _state.update {
                it.copy(activeToolId = null, progressMessage = null, errorMessage = t.message ?: "Removal failed.")
            }
            Result.failure(t)
        }
    }

    private suspend fun refreshInternal() {
        val runtime = localRuntimeProvider()
        val scanned = withContext(Dispatchers.IO) {
            scanInstalledItems(runtime.runtimeRootDirectory())
        }
        _state.update { current ->
            val merged = scanned.map { scannedItem ->
                if (current.activeToolId == scannedItem.tool.id) {
                    scannedItem.copy(status = ToolInstallStatus.Installing)
                } else {
                    scannedItem
                }
            }
            current.copy(isRefreshing = false, items = merged)
        }
    }

    private fun markFailed(toolId: String, message: String) {
        _state.update { current ->
            current.copy(
                activeToolId = null,
                progressMessage = null,
                errorMessage = message,
                items = current.items.map { item ->
                    if (item.tool.id == toolId) item.copy(status = ToolInstallStatus.Failed, errorMessage = message)
                    else item
                },
            )
        }
    }

    internal fun scanInstalledItems(rootDir: File?): List<ToolchainItemState> =
        ToolchainCatalog.all.map { descriptor ->
            val installed = isToolInstalled(rootDir, descriptor.id)
            ToolchainItemState(
                tool = descriptor,
                status = if (installed) ToolInstallStatus.Installed else ToolInstallStatus.NotInstalled,
            )
        }

    internal fun isToolInstalled(rootDir: File?, toolId: String): Boolean {
        if (rootDir == null || !rootDir.isDirectory) return false
        val marker = File(rootDir, "var/lib/redcode-tools/${toolId}.installed")
        val recipe = RECIPES[toolId] ?: return marker.exists()
        val pathsExist = if (recipe.requireAllPaths) {
            recipe.detectPaths.all { File(rootDir, it).exists() }
        } else {
            recipe.detectPaths.any { File(rootDir, it).exists() }
        }
        return marker.exists() || pathsExist
    }

    private fun sanitizeProgressLine(raw: String): String? {
        val line = raw.trim()
        if (line.isEmpty()) return null
        val lower = line.lowercase()
        if (lower.contains("ubuntu-rootfs") || lower.contains("/data/")) return null
        return when {
            lower.startsWith("get:") || lower.startsWith("hit:") -> "Fetching package index…"
            lower.startsWith("unpacking ") -> "Unpacking ${line.removePrefix("Unpacking ").substringBefore(" ")}"
            lower.startsWith("setting up ") -> "Configuring ${line.removePrefix("Setting up ").substringBefore(" ")}"
            lower.startsWith("added ") && lower.contains("package") -> line
            line.length in 4..80 -> line
            else -> null
        }
    }

    companion object {
        private const val PROFILE_SYNC_SCRIPT = """
cat > /etc/profile.d/redcode-tools.sh <<'EOF'
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
if [ -d "/usr/lib/android-sdk/platform-tools" ]; then
  export ANDROID_HOME="/usr/lib/android-sdk"
  export ANDROID_SDK_ROOT="/usr/lib/android-sdk"
  export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/usr/lib/android-sdk/platform-tools:/usr/lib/android-sdk/build-tools/debian"
fi
if [ -d "/usr/lib/jvm/java-17-openjdk-arm64" ]; then
  export JAVA_HOME="/usr/lib/jvm/java-17-openjdk-arm64"
fi
EOF
chmod 644 /etc/profile.d/redcode-tools.sh
"""

        private fun aptInstall(packages: String): String = """
dpkg --configure -a >/dev/null 2>&1 || true
apt-get update -y
apt-get install -y --no-install-recommends $packages
apt-get clean
""".trimIndent()

        private fun aptRemove(packages: String): String = """
apt-get remove -y $packages >/dev/null 2>&1 || true
apt-get autoremove -y >/dev/null 2>&1 || true
apt-get clean
""".trimIndent()

        private fun npmInstall(packages: String): String = """
command -v npm >/dev/null 2>&1 || { echo "Node.js/npm not found in workspace"; exit 1; }
npm install -g --no-audit --no-fund --loglevel=error $packages
""".trimIndent()

        private fun npmUninstall(packages: String): String = """
if command -v npm >/dev/null 2>&1; then
  npm uninstall -g $packages >/dev/null 2>&1 || true
fi
""".trimIndent()

        internal val RECIPES: Map<String, ToolInstallRecipe> = mapOf(
            "react-vite" to ToolInstallRecipe(
                installScript = npmInstall("typescript vite create-vite tsx eslint prettier"),
                uninstallScript = npmUninstall("typescript vite create-vite tsx eslint prettier"),
                detectPaths = listOf("usr/local/bin/vite", "usr/local/bin/tsc"),
                requireAllPaths = true,
            ),
            "nextjs-tailwind" to ToolInstallRecipe(
                installScript = npmInstall("create-next-app tailwindcss @tailwindcss/cli"),
                uninstallScript = npmUninstall("create-next-app tailwindcss @tailwindcss/cli"),
                detectPaths = listOf("usr/local/bin/create-next-app", "usr/local/bin/tailwindcss"),
                requireAllPaths = true,
            ),
            "pnpm-yarn" to ToolInstallRecipe(
                installScript = npmInstall("pnpm yarn"),
                uninstallScript = npmUninstall("pnpm yarn"),
                detectPaths = listOf("usr/local/bin/pnpm", "usr/local/bin/yarn"),
                requireAllPaths = true,
            ),
            "expo-react-native" to ToolInstallRecipe(
                installScript = npmInstall("create-expo-app eas-cli"),
                uninstallScript = npmUninstall("create-expo-app eas-cli"),
                detectPaths = listOf("usr/local/bin/create-expo-app", "usr/local/bin/eas"),
                requireAllPaths = true,
            ),
            "android-build-sdk" to ToolInstallRecipe(
                installScript = aptInstall("openjdk-17-jdk-headless gradle android-sdk android-sdk-build-tools android-sdk-platform-tools apksigner zipalign"),
                uninstallScript = aptRemove("gradle android-sdk android-sdk-build-tools android-sdk-platform-tools apksigner zipalign"),
                detectPaths = listOf("usr/bin/gradle", "usr/bin/adb", "usr/bin/apksigner"),
                requireAllPaths = true,
            ),
            "jdk-17" to ToolInstallRecipe(
                installScript = aptInstall("openjdk-17-jdk-headless"),
                uninstallScript = aptRemove("openjdk-17-jdk-headless"),
                detectPaths = listOf("usr/lib/jvm/java-17-openjdk-arm64/bin/javac", "usr/bin/javac"),
                requireAllPaths = false,
            ),
            "kotlin-maven" to ToolInstallRecipe(
                installScript = aptInstall("kotlin maven"),
                uninstallScript = aptRemove("kotlin maven"),
                detectPaths = listOf("usr/bin/kotlinc", "usr/bin/mvn"),
                requireAllPaths = true,
            ),
            "apktool" to ToolInstallRecipe(
                installScript = aptInstall("apktool"),
                uninstallScript = aptRemove("apktool"),
                detectPaths = listOf("usr/bin/apktool"),
                requireAllPaths = true,
            ),
            "python-tooling" to ToolInstallRecipe(
                installScript = aptInstall("python3-pip python3-venv python3-dev"),
                uninstallScript = aptRemove("python3-pip python3-venv python3-dev"),
                detectPaths = listOf("usr/bin/pip3"),
                requireAllPaths = true,
            ),
            "c-cpp-build" to ToolInstallRecipe(
                installScript = aptInstall("build-essential clang cmake ninja-build pkg-config"),
                uninstallScript = aptRemove("clang cmake ninja-build"),
                detectPaths = listOf("usr/bin/gcc", "usr/bin/clang", "usr/bin/cmake"),
                requireAllPaths = true,
            ),
            "golang" to ToolInstallRecipe(
                installScript = aptInstall("golang-go"),
                uninstallScript = aptRemove("golang-go"),
                detectPaths = listOf("usr/bin/go"),
                requireAllPaths = true,
            ),
            "rust-cargo" to ToolInstallRecipe(
                installScript = aptInstall("rustc cargo"),
                uninstallScript = aptRemove("rustc cargo"),
                detectPaths = listOf("usr/bin/rustc", "usr/bin/cargo"),
                requireAllPaths = true,
            ),
            "github-cli" to ToolInstallRecipe(
                installScript = aptInstall("gh"),
                uninstallScript = aptRemove("gh"),
                detectPaths = listOf("usr/bin/gh"),
                requireAllPaths = true,
            ),
            "sqlite-postgres" to ToolInstallRecipe(
                installScript = aptInstall("sqlite3 postgresql-client"),
                uninstallScript = aptRemove("sqlite3 postgresql-client"),
                detectPaths = listOf("usr/bin/sqlite3", "usr/bin/psql"),
                requireAllPaths = true,
            ),
            "media-archive" to ToolInstallRecipe(
                installScript = aptInstall("ffmpeg imagemagick zip unzip jq"),
                uninstallScript = aptRemove("ffmpeg imagemagick"),
                detectPaths = listOf("usr/bin/ffmpeg", "usr/bin/jq"),
                requireAllPaths = true,
            ),
        )
    }
}
