package ai.opencode.app

import ai.opencode.app.runtime.LiveLocalRuntimeClient
import ai.opencode.app.runtime.LiveToolchainManager
import ai.opencode.app.runtime.LiveWorkspaceTerminalManager
import ai.opencode.app.runtime.LocalRuntimeClient
import ai.opencode.app.runtime.LocalRuntimeState
import ai.opencode.core.sharing.SharedStore
import ai.opencode.core.testing.TestIsolationRule
import ai.opencode.feature.settings.ToolInstallStatus
import ai.opencode.feature.settings.ToolchainCatalog
import ai.opencode.feature.settings.ToolchainCategory
import ai.opencode.server.OpenCodeClient
import ai.opencode.server.OpenCodeServer
import ai.opencode.server.config.LiveOpenCodeConfigManager
import ai.opencode.server.config.OpenCodeConfigHostBridge
import ai.opencode.server.model.OpenCodeAgentConfig
import ai.opencode.server.model.OpenCodeAgentMode
import ai.opencode.server.model.OpenCodeConfigDocument
import ai.opencode.core.dependencies.withDependenciesSuspending
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LiveToolchainManagerTests {
    @get:Rule val isolation = TestIsolationRule()
    @get:Rule val tempFolder = TemporaryFolder()

    @Test
    fun catalogHasReactAndroidBuildAndAdvancedCategoriesWithoutBundledAssets() {
        val ids = ToolchainCatalog.all.map { it.id }.toSet()
        assertTrue("react-vite" in ids)
        assertTrue("bun-deno" in ids)
        assertTrue("playwright-headless" in ids)
        assertTrue("android-build-sdk" in ids)
        assertTrue("android-ndk-cmake" in ids)
        assertTrue("jdk-21" in ids)
        assertTrue("jdk-17" in ids)
        assertTrue("lsp-pack" in ids)
        assertTrue("python-tooling" in ids)
        assertTrue("golang" in ids)
        assertTrue("rust-cargo" in ids)
        assertTrue("cli-power-pack" in ids)
        assertTrue("security-audit-tools" in ids)
        assertTrue("duckdb-data-cli" in ids)
        assertTrue(ToolchainCatalog.all.any { it.category == ToolchainCategory.WebAndReact })
        assertTrue(ToolchainCatalog.all.any { it.category == ToolchainCategory.AndroidBuild })
    }

    @Test
    fun prootCommandExposesAndroidSdkAndJavaHomeWhenInstalledOnDisk() {
        val baseDir = tempFolder.newFolder("tools-proot-base")
        val libsDir = tempFolder.newFolder("tools-proot-libs")
        val rootfs = File(baseDir, "ubuntu-rootfs")
        File(rootfs, "usr/lib/android-sdk/platform-tools").mkdirs()
        File(rootfs, "usr/lib/jvm/java-17-openjdk-arm64/bin").mkdirs()
        File(rootfs, "root/.cargo/bin").mkdirs()

        val client = LiveLocalRuntimeClient(
            contextProvider = { error("context not required") },
            storeProvider = { AppTestShared().store },
            runtimeBaseDirOverride = baseDir,
            nativeLibDirOverride = libsDir,
        )

        val cmd = client.buildProotCommand(listOf("/usr/local/bin/redcode", "serve"))
        assertTrue(cmd.contains("BASH_ENV=/etc/profile.d/redcode-tools.sh"))
        assertTrue(cmd.contains("XDG_CONFIG_HOME=/root/.config"))
        assertTrue(cmd.contains("REDCODE_CONFIG_DIR=/root/.config/redcode"))
        assertTrue(cmd.contains("ANDROID_HOME=/usr/lib/android-sdk"))
        assertTrue(cmd.contains("JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64"))
        val pathArg = cmd.first { it.startsWith("PATH=") }
        assertTrue(pathArg.contains("/usr/lib/android-sdk/platform-tools"))
        assertTrue(pathArg.contains("/root/.cargo/bin"))
    }

    @Test
    fun installAndUninstallStreamTerminalLogsAndAutoRefreshStateOnDisk() = runTest {
        val baseDir = tempFolder.newFolder("toolchain-mgr-base")
        val rootfs = File(baseDir, "ubuntu-rootfs")
        rootfs.mkdirs()

        val recordedScripts = mutableListOf<String>()
        val terminal = LiveWorkspaceTerminalManager()
        val fakeRuntime = object : LocalRuntimeClient {
            override val isManagedRuntimeEnabled = true
            override val state: StateFlow<LocalRuntimeState> = MutableStateFlow(LocalRuntimeState())
            override fun isSetupComplete() = true
            override fun hasInstalledRuntimeOnDisk() = true
            override fun runtimeRootDirectory() = rootfs
            override fun getOrCreateServerPassword() = "Redcode"
            override fun buildLocalServer() = OpenCodeServer(url = "http://127.0.0.1:4440", username = "opencode", password = "Redcode", name = "Redcode")
            override suspend fun isServerHealthy() = true
            override suspend fun ensureSetupAndStart() = Result.success(buildLocalServer())
            override suspend fun startServerIfReady() = Result.success(buildLocalServer())
            override suspend fun runGuestShell(script: String, onOutputLine: (String) -> Unit): Result<String> {
                recordedScripts += script
                if (script.contains("vite")) {
                    onOutputLine("added 42 packages in 3s")
                    File(rootfs, "var/lib/redcode-tools").mkdirs()
                    File(rootfs, "var/lib/redcode-tools/react-vite.installed").writeText("")
                    File(rootfs, "usr/local/bin").mkdirs()
                    File(rootfs, "usr/local/bin/vite").writeText("#!/bin/sh\n")
                    File(rootfs, "usr/local/bin/tsc").writeText("#!/bin/sh\n")
                }
                if (script.contains("npm uninstall")) {
                    onOutputLine("removed 42 packages")
                    File(rootfs, "var/lib/redcode-tools/react-vite.installed").delete()
                    File(rootfs, "usr/local/bin/vite").delete()
                    File(rootfs, "usr/local/bin/tsc").delete()
                }
                return Result.success("ok")
            }

            override fun stopServer() {}
            override fun markPermissionsPrompted() {}
        }

        val manager = LiveToolchainManager(
            localRuntimeProvider = { fakeRuntime },
            terminalProvider = { terminal },
        )
        val installRes = manager.installTool("react-vite")
        assertTrue(installRes.isSuccess)
        assertTrue(recordedScripts.any { it.contains("create-vite") })
        assertEquals(
            ToolInstallStatus.Installed,
            manager.state.value.items.first { it.tool.id == "react-vite" }.status,
        )
        assertFalse(terminal.state.value.isRunning)
        assertEquals(true, terminal.state.value.succeeded)
        assertTrue(terminal.state.value.lines.any { it.text.contains("added 42 packages") })

        val uninstallRes = manager.uninstallTool("react-vite")
        assertTrue(uninstallRes.isSuccess)
        assertEquals(
            ToolInstallStatus.NotInstalled,
            manager.state.value.items.first { it.tool.id == "react-vite" }.status,
        )
    }

    @Test
    fun mergeAgentsMarksAllBuiltInAgentsEvenWithChatAndSubagents() = runTest {
        val runtimeRoot = tempFolder.newFolder("agents-builtin")
        File(runtimeRoot, "root/.config/redcode").mkdirs()
        File(runtimeRoot, "root/.config/redcode/redcode.json").writeText(
            """{"agents":{"my-helper":{"mode":"primary","description":"Custom helper"}}}""",
        )
        val server = OpenCodeServer(url = "http://127.0.0.1:4440", username = "opencode", password = "Redcode", name = "Redcode")
        val manager = LiveOpenCodeConfigManager()

        withDependenciesSuspending({
            this[SharedStore] = SharedStore.inMemory()
            this[OpenCodeConfigHostBridge] = object : OpenCodeConfigHostBridge {
                override fun resolveHostFile(server: OpenCodeServer, serverPath: String): File? {
                    val rel = serverPath.removePrefix("/")
                    return File(runtimeRoot, rel)
                }
            }
            this[OpenCodeClient] = OpenCodeClient.testValue.copy(
                configDocuments = { _, _ ->
                    listOf(OpenCodeConfigDocument(type = "document", path = "/root/.config/redcode/redcode.json"))
                },
                allAgents = { _, _ ->
                    listOf(
                        OpenCodeAgentConfig(id = "build", name = "Build", mode = OpenCodeAgentMode.Primary),
                        OpenCodeAgentConfig(id = "plan", name = "Plan", mode = OpenCodeAgentMode.Primary),
                        OpenCodeAgentConfig(id = "chat", name = "Chat", mode = OpenCodeAgentMode.Primary),
                        OpenCodeAgentConfig(id = "reviewer", name = "Reviewer", mode = OpenCodeAgentMode.Subagent),
                    )
                },
            )
        }) {
            val loaded = manager.loadState(server).getOrThrow()
            val customOnly = loaded.agents.filter { !it.isBuiltIn }
            assertEquals(listOf("my-helper"), customOnly.map { it.id })
            assertTrue(loaded.agents.first { it.id == "chat" }.isBuiltIn)
            assertTrue(loaded.agents.first { it.id == "reviewer" }.isBuiltIn)
            assertFalse(loaded.agents.first { it.id == "my-helper" }.isBuiltIn)
        }
    }
}
