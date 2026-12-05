package ai.opencode.feature.settings

import ai.opencode.core.dependencies.DependencyKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ToolchainCategory(val title: String) {
    WebAndReact("Web, Runtimes & Browser"),
    AndroidBuild("Android Build, NDK & JVM"),
    Languages("Languages, Compilers & LSP"),
    DevOpsAndMedia("Security, Databases & CLI"),
}

enum class ToolInstallStatus {
    NotInstalled,
    Installing,
    Installed,
    Failed,
}

data class ToolchainDescriptor(
    val id: String,
    val name: String,
    val summary: String,
    val category: ToolchainCategory,
    val sizeHint: String,
    val commandsHint: String,
)

data class ToolchainItemState(
    val tool: ToolchainDescriptor,
    val status: ToolInstallStatus = ToolInstallStatus.NotInstalled,
    val errorMessage: String? = null,
)

data class ToolchainState(
    val isRefreshing: Boolean = false,
    val activeToolId: String? = null,
    val progressMessage: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val items: List<ToolchainItemState> = ToolchainCatalog.all.map { ToolchainItemState(it) },
)

object ToolchainCatalog {
    val all: List<ToolchainDescriptor> = listOf(
        // Web, Runtimes & Browser
        ToolchainDescriptor(
            id = "react-vite",
            name = "React, Vite & TypeScript",
            summary = "TypeScript, Vite bundler, create-vite, tsx, ESLint & Prettier for React/Web apps",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~28 MB",
            commandsHint = "vite · tsc · tsx · eslint",
        ),
        ToolchainDescriptor(
            id = "nextjs-tailwind",
            name = "Next.js & Tailwind CSS",
            summary = "Next.js app scaffolding and standalone Tailwind CSS v4 CLI",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~35 MB",
            commandsHint = "create-next-app · tailwindcss",
        ),
        ToolchainDescriptor(
            id = "bun-deno",
            name = "Bun & Deno Runtimes",
            summary = "Ultra-fast ARM64 Bun & Deno JS/TS runtimes, bundlers, and built-in test runners",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~95 MB",
            commandsHint = "bun · bunx · deno",
        ),
        ToolchainDescriptor(
            id = "pnpm-yarn",
            name = "pnpm & Yarn",
            summary = "Fast disk-efficient JavaScript & TypeScript package managers",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~15 MB",
            commandsHint = "pnpm · yarn",
        ),
        ToolchainDescriptor(
            id = "expo-react-native",
            name = "Expo & React Native",
            summary = "Expo CLI & EAS tools for building React Native mobile projects",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~45 MB",
            commandsHint = "create-expo-app · eas",
        ),
        ToolchainDescriptor(
            id = "playwright-headless",
            name = "Playwright & Browser QA",
            summary = "Playwright CLI & headless Chromium libs for automated UI testing & screenshots",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~260 MB",
            commandsHint = "playwright · chromium",
        ),

        // Android Build, NDK & JVM
        ToolchainDescriptor(
            id = "android-build-sdk",
            name = "Android Build SDK",
            summary = "OpenJDK 17, Gradle, Android SDK Build Tools, ADB, apksigner & zipalign",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~320 MB",
            commandsHint = "gradle · adb · aapt · apksigner",
        ),
        ToolchainDescriptor(
            id = "android-ndk-cmake",
            name = "Android Native NDK & JNI",
            summary = "Clang, LLD linker, CMake, Ninja, autoconf & native headers for C/C++ JNI builds",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~235 MB",
            commandsHint = "clang · lld · cmake · ninja",
        ),
        ToolchainDescriptor(
            id = "jdk-21",
            name = "OpenJDK 21 LTS",
            summary = "Modern Java 21 LTS compiler & JVM for AGP 8/9 and Android 15+ toolchains",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~200 MB",
            commandsHint = "java · javac · jshell",
        ),
        ToolchainDescriptor(
            id = "jdk-17",
            name = "OpenJDK 17 LTS",
            summary = "Java 17 compiler, JVM runtime & keytool for JVM and Android projects",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~190 MB",
            commandsHint = "java · javac · keytool",
        ),
        ToolchainDescriptor(
            id = "kotlin-maven",
            name = "Kotlin & Maven",
            summary = "Kotlin compiler and Apache Maven build automation",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~140 MB",
            commandsHint = "kotlinc · mvn",
        ),
        ToolchainDescriptor(
            id = "apktool",
            name = "APKTool & Smali",
            summary = "Decode, inspect resources/manifest, patch, and rebuild Android APK packages",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~185 MB",
            commandsHint = "apktool",
        ),

        // Languages, Compilers & LSP
        ToolchainDescriptor(
            id = "lsp-pack",
            name = "Multi-Language LSP Suite",
            summary = "TypeScript, Pyright (Python), Bash, HTML/CSS/JSON language servers for IDE-grade LSP",
            category = ToolchainCategory.Languages,
            sizeHint = "~45 MB",
            commandsHint = "typescript-language-server · pyright · bash-language-server",
        ),
        ToolchainDescriptor(
            id = "python-tooling",
            name = "Python Dev & uv",
            summary = "pip3, virtualenv, native C headers plus blazing-fast uv package manager",
            category = ToolchainCategory.Languages,
            sizeHint = "~80 MB",
            commandsHint = "python3 · pip3 · uv",
        ),
        ToolchainDescriptor(
            id = "c-cpp-build",
            name = "C/C++ & CMake Toolchain",
            summary = "GCC, G++, Clang, Make, CMake, Ninja, GDB & pkg-config for native builds",
            category = ToolchainCategory.Languages,
            sizeHint = "~220 MB",
            commandsHint = "gcc · clang · cmake · gdb",
        ),
        ToolchainDescriptor(
            id = "golang",
            name = "Go Toolchain & gopls",
            summary = "Ubuntu ARM64 Go compiler, formatter, test runner & Go LSP language server",
            category = ToolchainCategory.Languages,
            sizeHint = "~130 MB",
            commandsHint = "go · gofmt · gopls",
        ),
        ToolchainDescriptor(
            id = "rust-cargo",
            name = "Rust & Cargo",
            summary = "Rust compiler and Cargo package manager for systems & WebAssembly builds",
            category = ToolchainCategory.Languages,
            sizeHint = "~240 MB",
            commandsHint = "rustc · cargo",
        ),

        // Security, Databases & CLI
        ToolchainDescriptor(
            id = "cli-power-pack",
            name = "Modern CLI Power Pack",
            summary = "ripgrep, fd-find, bat, fzf, tree, tmux, yq & OpenSSH client for agent workflows",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~42 MB",
            commandsHint = "rg · fdfind · fzf · tmux · ssh",
        ),
        ToolchainDescriptor(
            id = "github-cli",
            name = "GitHub CLI",
            summary = "Manage PRs, issues, releases, and GitHub Actions workflows",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~15 MB",
            commandsHint = "gh",
        ),
        ToolchainDescriptor(
            id = "security-audit-tools",
            name = "Security & Static Audit",
            summary = "OpenSSL, Nmap, Netcat, Bandit SAST & jq for security audits & verification",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~55 MB",
            commandsHint = "openssl · nmap · bandit · jq",
        ),
        ToolchainDescriptor(
            id = "sqlite-postgres",
            name = "SQLite & PostgreSQL CLI",
            summary = "Database inspection and migration tools for local and remote databases",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~18 MB",
            commandsHint = "sqlite3 · psql",
        ),
        ToolchainDescriptor(
            id = "duckdb-data-cli",
            name = "DuckDB & Data CLI",
            summary = "High-speed analytical SQL engine for CSV/Parquet/JSON querying",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~40 MB",
            commandsHint = "duckdb · sqlite3 · jq",
        ),
        ToolchainDescriptor(
            id = "media-archive",
            name = "FFmpeg, ImageMagick & PDF",
            summary = "Audio/video/image processing, Poppler PDF extraction, zip/unzip & jq",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~125 MB",
            commandsHint = "ffmpeg · convert · pdftotext · jq",
        ),
    )
}

interface ToolchainClient {
    val state: StateFlow<ToolchainState>

    fun refresh(force: Boolean = false)
    fun startInstallTool(toolId: String)
    fun startUninstallTool(toolId: String)
    suspend fun installTool(toolId: String): Result<Unit>
    suspend fun uninstallTool(toolId: String): Result<Unit>
    fun dismissFeedback() {}

    companion object Key : DependencyKey<ToolchainClient> {
        private val inertState = MutableStateFlow(ToolchainState())

        override val liveValue: ToolchainClient = object : ToolchainClient {
            override val state: StateFlow<ToolchainState> = inertState
            override fun refresh(force: Boolean) {}
            override fun startInstallTool(toolId: String) {}
            override fun startUninstallTool(toolId: String) {}
            override suspend fun installTool(toolId: String): Result<Unit> = Result.success(Unit)
            override suspend fun uninstallTool(toolId: String): Result<Unit> = Result.success(Unit)
        }

        override val testValue: ToolchainClient = liveValue
    }
}
