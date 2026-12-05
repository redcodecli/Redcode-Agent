package ai.opencode.app

import ai.opencode.app.runtime.LiveOpenCodePluginManager
import ai.opencode.app.runtime.LiveWorkspaceTerminalManager
import ai.opencode.app.runtime.LocalRuntimeClient
import ai.opencode.app.runtime.LocalRuntimeState
import ai.opencode.core.testing.TestIsolationRule
import ai.opencode.feature.settings.OpenCodePluginCatalog
import ai.opencode.server.OpenCodeClient
import ai.opencode.server.OpenCodeServer
import com.sun.net.httpserver.HttpServer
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
import java.net.InetSocketAddress

class LiveOpenCodePluginManagerTests {
    @get:Rule val isolation = TestIsolationRule()
    @get:Rule val tempFolder = TemporaryFolder()

    @Test
    fun top30CatalogHasExactly30UniquePlugins() {
        val list = OpenCodePluginCatalog.top30
        assertEquals(30, list.size)
        assertEquals(30, list.map { it.packageName }.toSet().size)
    }

    @Test
    fun parseInstallSpecsHandlesNpmCommandsBunAndRejectsInjection() {
        assertEquals(
            listOf("oh-my-opencode"),
            OpenCodePluginCatalog.parseInstallSpecs("npm install oh-my-opencode").getOrThrow(),
        )
        assertEquals(
            listOf("@tarquinen/opencode-dcp@latest"),
            OpenCodePluginCatalog.parseInstallSpecs("npm i -g @tarquinen/opencode-dcp@latest").getOrThrow(),
        )
        assertEquals(
            listOf("opencode-mem", "opencode-rules"),
            OpenCodePluginCatalog.parseInstallSpecs("bun add opencode-mem opencode-rules").getOrThrow(),
        )
        assertTrue(OpenCodePluginCatalog.parseInstallSpecs("oh-my-opencode; rm -rf /").isFailure)
        assertTrue(OpenCodePluginCatalog.parseInstallSpecs("   ").isFailure)
    }

    @Test
    fun installCheckUpdatesAndRemoveOperateOnOpenCodeConfigAndLiveTerminal() = runTest {
        val baseDir = tempFolder.newFolder("plugins-base")
        val rootfs = File(baseDir, "ubuntu-rootfs").apply { mkdirs() }
        val terminal = LiveWorkspaceTerminalManager()
        var reloadCalled = false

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
                val cfgDir = File(rootfs, "root/.config/opencode").apply { mkdirs() }
                if (script.contains("npm --prefix /root/.config/opencode install")) {
                    onOutputLine("added 5 packages in 2s")
                    File(cfgDir, "node_modules/oh-my-opencode").apply {
                        mkdirs()
                        File(this, "package.json").writeText("""{"name":"oh-my-opencode","version":"1.0.0"}""")
                    }
                    File(cfgDir, "package.json").writeText("""{"dependencies":{"oh-my-opencode":"^1.0.0"}}""")
                } else if (script.contains("npm --prefix /root/.config/opencode uninstall")) {
                    onOutputLine("removed 5 packages")
                    File(cfgDir, "node_modules/oh-my-opencode").deleteRecursively()
                    File(cfgDir, "package.json").writeText("""{"dependencies":{}}""")
                }
                return Result.success("ok")
            }
            override fun stopServer() {}
            override fun markPermissionsPrompted() {}
        }

        val mockRegistry = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                val body = """{"version":"1.2.0"}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }

        try {
            val manager = LiveOpenCodePluginManager(
                localRuntimeProvider = { fakeRuntime },
                openCodeClientProvider = {
                    OpenCodeClient.testValue.copy(
                        reloadLocation = {
                            reloadCalled = true
                            true
                        },
                    )
                },
                terminalProvider = { terminal },
                npmRegistryBaseUrl = "http://127.0.0.1:${mockRegistry.address.port}",
            )

            val installRes = manager.installPluginSpecs(listOf("oh-my-opencode"))
            assertTrue(installRes.isSuccess)
            assertTrue(reloadCalled)
            assertEquals(true, terminal.state.value.succeeded)
            assertTrue(terminal.state.value.lines.any { it.text.contains("added 5 packages") })

            val cfgText = File(rootfs, "root/.config/opencode/opencode.json").readText()
            assertTrue(cfgText.contains("\"plugins\""))
            assertTrue(cfgText.contains("\"oh-my-opencode\""))

            val installedItem = manager.state.value.items.first { it.packageName == "oh-my-opencode" }
            assertTrue(installedItem.isInstalled)
            assertEquals("1.0.0", installedItem.installedVersion)

            assertTrue(LiveOpenCodePluginManager.isRemoteNewer("1.2.0", "1.0.0"))

            val removeRes = manager.removePluginSpec("oh-my-opencode")
            assertTrue(removeRes.isSuccess)
            val afterRemove = manager.state.value.items.first { it.packageName == "oh-my-opencode" }
            assertFalse(afterRemove.isInstalled)
        } finally {
            mockRegistry.stop(0)
        }
    }
}
