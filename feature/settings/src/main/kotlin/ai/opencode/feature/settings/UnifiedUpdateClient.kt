package ai.opencode.feature.settings

import ai.opencode.core.dependencies.DependencyKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class UnifiedUpdateState(
    val isChecking: Boolean = false,
    val isUpdatingCli: Boolean = false,
    val appVersionLabel: String = "",
    val cliInstalledVersion: String = "",
    val cliLatestVersion: String? = null,
    val appUpdateAvailable: Boolean = false,
    val cliUpdateAvailable: Boolean = false,
    val appReleaseTitle: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

interface UnifiedUpdateClient {
    val state: StateFlow<UnifiedUpdateState>

    fun refreshVersions()
    suspend fun checkAndUpdateAll()

    companion object Key : DependencyKey<UnifiedUpdateClient> {
        private val inertState = MutableStateFlow(UnifiedUpdateState())

        override val liveValue: UnifiedUpdateClient = object : UnifiedUpdateClient {
            override val state: StateFlow<UnifiedUpdateState> = inertState
            override fun refreshVersions() {}
            override suspend fun checkAndUpdateAll() {}
        }

        override val testValue: UnifiedUpdateClient = liveValue
    }
}
