package ai.opencode.feature.settings

import ai.opencode.core.dependencies.DependencyKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ToolchainCategory(val title: String) {
    WebAndReact("Web & React"),
    AndroidBuild("Android Build & JVM"),
    Languages("Languages & Compilers"),
    DevOpsAndMedia("Databases, CLI & Media"),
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
        ToolchainDescriptor(
            id = "react-vite",
            name = "React, Vite & TypeScript",
            summary = "TypeScript, Vite bundler, create-vite, tsx, ESLint & Prettier for React/Web apps",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~28 MB",
            commandsHint = "vite · tsc · tsx",
        ),
        ToolchainDescriptor(
            id = "nextjs-tailwind",
            name = "Next.js & Tailwind CSS",
            summary = "Next.js app scaffolding and standalone Tailwind CSS CLI",
            category = ToolchainCategory.WebAndReact,
            sizeHint = "~35 MB",
            commandsHint = "create-next-app · tailwindcss",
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
            id = "android-build-sdk",
            name = "Android Build SDK",
            summary = "OpenJDK 17, Gradle, Android SDK Build Tools, ADB, apksigner & zipalign",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~320 MB",
            commandsHint = "gradle · adb · aapt · apksigner",
        ),
        ToolchainDescriptor(
            id = "jdk-17",
            name = "OpenJDK 17",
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
            name = "APKTool",
            summary = "Decode, inspect resources/manifest, and rebuild Android APK packages",
            category = ToolchainCategory.AndroidBuild,
            sizeHint = "~185 MB",
            commandsHint = "apktool",
        ),
        ToolchainDescriptor(
            id = "python-tooling",
            name = "Python Dev (pip & venv)",
            summary = "pip package installer, virtual environments, and native C extension headers",
            category = ToolchainCategory.Languages,
            sizeHint = "~65 MB",
            commandsHint = "pip3 · venv",
        ),
        ToolchainDescriptor(
            id = "c-cpp-build",
            name = "C/C++ & CMake Toolchain",
            summary = "GCC, G++, Clang, Make, CMake, Ninja & pkg-config for native builds",
            category = ToolchainCategory.Languages,
            sizeHint = "~210 MB",
            commandsHint = "gcc · clang · cmake · ninja",
        ),
        ToolchainDescriptor(
            id = "golang",
            name = "Go Toolchain",
            summary = "Official Ubuntu ARM64 Go compiler, formatter, and test runner",
            category = ToolchainCategory.Languages,
            sizeHint = "~115 MB",
            commandsHint = "go · gofmt",
        ),
        ToolchainDescriptor(
            id = "rust-cargo",
            name = "Rust & Cargo",
            summary = "Rust compiler and Cargo package manager for systems & WebAssembly builds",
            category = ToolchainCategory.Languages,
            sizeHint = "~240 MB",
            commandsHint = "rustc · cargo",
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
            id = "sqlite-postgres",
            name = "SQLite & PostgreSQL CLI",
            summary = "Database inspection and migration tools for local and remote databases",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~18 MB",
            commandsHint = "sqlite3 · psql",
        ),
        ToolchainDescriptor(
            id = "media-archive",
            name = "FFmpeg, ImageMagick & jq",
            summary = "Audio/video/image processing, zip/unzip archives, and JSON transformation",
            category = ToolchainCategory.DevOpsAndMedia,
            sizeHint = "~110 MB",
            commandsHint = "ffmpeg · convert · jq · zip",
        ),
    )
}

interface ToolchainClient {
    val state: StateFlow<ToolchainState>

    fun refresh(force: Boolean = false)
    suspend fun installTool(toolId: String): Result<Unit>
    suspend fun uninstallTool(toolId: String): Result<Unit>
    fun dismissFeedback() {}

    companion object Key : DependencyKey<ToolchainClient> {
        private val inertState = MutableStateFlow(ToolchainState())

        override val liveValue: ToolchainClient = object : ToolchainClient {
            override val state: StateFlow<ToolchainState> = inertState
            override fun refresh(force: Boolean) {}
            override suspend fun installTool(toolId: String): Result<Unit> = Result.success(Unit)
            override suspend fun uninstallTool(toolId: String): Result<Unit> = Result.success(Unit)
        }

        override val testValue: ToolchainClient = liveValue
    }
}
