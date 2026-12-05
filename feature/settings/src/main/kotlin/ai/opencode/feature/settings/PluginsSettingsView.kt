package ai.opencode.feature.settings

import ai.opencode.core.dependencies.dependency
import ai.opencode.core.ui.OpenCodeAlertDialog
import ai.opencode.core.ui.OpenCodeContentUnavailable
import ai.opencode.core.ui.OpenCodeFonts
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodePrimaryButton
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSearchField
import ai.opencode.core.ui.OpenCodeTextField
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.core.ui.openCodeTapTarget
import ai.opencode.feature.settings.serverconfig.ConfigStatusBadge
import ai.opencode.feature.settings.serverconfig.sanitizeUserError
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun PluginsSettingsView(store: SettingsStore) {
    val pluginManager = remember { dependency(PluginManagerClient) }
    val state by pluginManager.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var npmInput by remember { mutableStateOf("") }
    var removeCandidate by remember { mutableStateOf<InstalledPluginItem?>(null) }

    LaunchedEffect(Unit) {
        pluginManager.refresh(force = true)
    }
    LaunchedEffect(state.activePackage) {
        if (state.activePackage == null) {
            pluginManager.refresh(force = false)
        }
    }

    val normalizedQuery = query.trim().lowercase()
    val filteredTop = remember(state.items, normalizedQuery) {
        if (normalizedQuery.isEmpty()) state.items
        else state.items.filter { item ->
            item.displayName.lowercase().contains(normalizedQuery) ||
                item.packageName.lowercase().contains(normalizedQuery) ||
                item.summary.lowercase().contains(normalizedQuery) ||
                (item.category?.title?.lowercase()?.contains(normalizedQuery) == true)
        }
    }
    val filteredCustom = remember(state.customInstalled, normalizedQuery) {
        if (normalizedQuery.isEmpty()) state.customInstalled
        else state.customInstalled.filter { item ->
            item.displayName.lowercase().contains(normalizedQuery) ||
                item.packageName.lowercase().contains(normalizedQuery)
        }
    }

    val installedCount = remember(state.items, state.customInstalled) {
        state.items.count { it.isInstalled } + state.customInstalled.size
    }
    val updatesAvailable = remember(state.items, state.customInstalled) {
        (state.items + state.customInstalled).count { it.isInstalled && it.hasUpdate }
    }
    val npmHeaderText = stringResource(R.string.settings_plugins_npm_header)
    val customHeaderText = stringResource(R.string.settings_plugins_custom_header)

    SettingsPageScaffold(
        title = stringResource(R.string.settings_plugins_title),
        store = store,
        actions = {
            if (state.activePackage != null) {
                OpenCodeIconButton(
                    symbol = SFSymbol.Terminal,
                    contentDescription = "View live terminal",
                    onClick = { store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole)) },
                    style = OpenCodeIconButtonStyle.Standard,
                )
            }
            OpenCodeIconButton(
                symbol = SFSymbol.ArrowDownCircle,
                contentDescription = stringResource(R.string.settings_plugins_check_updates),
                onClick = { pluginManager.checkUpdates() },
                style = OpenCodeIconButtonStyle.Standard,
            )
            OpenCodeIconButton(
                symbol = SFSymbol.ArrowClockwise,
                contentDescription = stringResource(R.string.settings_config_refresh),
                onClick = { pluginManager.refresh(force = true) },
                style = OpenCodeIconButtonStyle.Standard,
            )
        },
    ) {
        settingsSection(
            key = "plugins-npm-install",
            header = npmHeaderText,
            footer = {
                Text(
                    text = stringResource(R.string.settings_plugins_npm_hint),
                    style = SettingsText.summary,
                    color = OpenCodeTheme.colors.secondaryText,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OpenCodeTextField(
                    value = npmInput,
                    onValueChange = { npmInput = it },
                    placeholder = "npm install oh-my-opencode",
                    singleLine = true,
                    textStyle = OpenCodeTextStyles.subheadline.copy(fontFamily = OpenCodeFonts.monospace),
                    modifier = Modifier.fillMaxWidth(),
                )
                OpenCodePrimaryButton(
                    text = stringResource(R.string.settings_plugins_run_npm),
                    enabled = npmInput.isNotBlank() && state.activePackage == null,
                    onClick = {
                        val command = npmInput.trim()
                        npmInput = ""
                        pluginManager.startInstallFromCommand(command)
                        store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (updatesAvailable > 0) {
            item(key = "plugins-update-all") {
                PluginBannerCard(
                    message = "$updatesAvailable plugin update(s) ready",
                    tint = SettingsTint.Blue.color(),
                    isSpinning = state.isCheckingUpdates,
                    actionLabel = stringResource(R.string.settings_plugins_update_all),
                    onAction = {
                        pluginManager.startUpdateAllPlugins()
                        store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                    },
                )
            }
        }

        if (state.errorMessage != null || state.statusMessage != null) {
            item(key = "plugins-feedback") {
                val isError = state.errorMessage != null
                val raw = state.errorMessage ?: state.statusMessage.orEmpty()
                PluginBannerCard(
                    message = sanitizeUserError(raw, raw),
                    tint = if (isError) OpenCodeTheme.colors.destructive else SettingsTint.Green.color(),
                    isSpinning = state.isCheckingUpdates,
                    actionLabel = stringResource(R.string.settings_config_dismiss),
                    onAction = { pluginManager.dismissFeedback() },
                )
            }
        }

        item(key = "plugins-search") {
            OpenCodeSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.settings_plugins_search_placeholder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        if (filteredCustom.isNotEmpty()) {
            settingsSection(
                key = "plugins-custom",
                header = customHeaderText,
            ) {
                filteredCustom.forEachIndexed { idx, item ->
                    if (idx > 0) SettingsDivider(inset = true)
                    PluginRow(
                        item = item,
                        anyBusy = state.activePackage != null,
                        onInstall = {
                            pluginManager.startInstallPlugin(item.packageName)
                            store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                        },
                        onUpdate = {
                            pluginManager.startUpdatePlugin(item.packageName)
                            store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                        },
                        onRemoveTap = { removeCandidate = item },
                    )
                }
            }
        }

        if (filteredTop.isEmpty() && filteredCustom.isEmpty()) {
            item(key = "plugins-empty") {
                OpenCodeContentUnavailable(
                    symbol = SFSymbol.Magnifyingglass,
                    title = stringResource(R.string.settings_plugins_search_empty),
                    modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                )
            }
        } else {
            PluginCategory.entries.forEach { category ->
                val group = filteredTop.filter { it.category == category }
                if (group.isNotEmpty()) {
                    settingsSection(
                        key = "plugins-${category.name}",
                        header = category.title,
                    ) {
                        group.forEachIndexed { idx, item ->
                            if (idx > 0) SettingsDivider(inset = true)
                            PluginRow(
                                item = item,
                                anyBusy = state.activePackage != null,
                                onInstall = {
                                    pluginManager.startInstallPlugin(item.packageName)
                                    store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                                },
                                onUpdate = {
                                    pluginManager.startUpdatePlugin(item.packageName)
                                    store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                                },
                                onRemoveTap = { removeCandidate = item },
                            )
                        }
                    }
                }
            }
        }

        footerOnly(key = "plugins-footer") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "$installedCount installed · ${OpenCodePluginCatalog.top30.size} curated OpenCode V2 plugins",
                    style = SettingsText.summary.copy(fontWeight = FontWeight.Medium),
                    color = OpenCodeTheme.colors.secondaryText,
                )
                Text(
                    text = stringResource(R.string.settings_plugins_footer_note),
                    style = SettingsText.summary,
                    color = OpenCodeTheme.colors.tertiaryText,
                )
            }
        }
    }

    removeCandidate?.let { target ->
        OpenCodeAlertDialog(
            onDismissRequest = { removeCandidate = null },
            title = { Text(stringResource(R.string.settings_plugins_remove_title, target.displayName)) },
            text = { Text(stringResource(R.string.settings_plugins_remove_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeCandidate = null
                        pluginManager.startRemovePlugin(target.packageName)
                        store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                    },
                ) {
                    Text(stringResource(R.string.settings_config_delete), color = OpenCodeTheme.colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeCandidate = null }) {
                    Text(stringResource(ai.opencode.core.R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun PluginBannerCard(
    message: String,
    tint: Color,
    isSpinning: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = colors.groupedCard,
        shape = RoundedCornerShape(OpenCodeRadius.card),
        border = BorderStroke(1.dp, colors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSpinning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Box(Modifier.size(8.dp).background(tint, CircleShape))
            }
            Text(
                text = message,
                style = SettingsText.summary,
                color = colors.text,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (actionLabel != null) {
                TextButton(onClick = onAction) {
                    Text(
                        actionLabel,
                        color = MaterialTheme.colorScheme.primary,
                        style = OpenCodeTextStyles.footnote.copy(fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }
}

@Composable
private fun PluginRow(
    item: InstalledPluginItem,
    anyBusy: Boolean,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
    onRemoveTap: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val tint = when (item.category) {
        PluginCategory.AgentsAndOrchestration -> SettingsTint.Purple.color()
        PluginCategory.MemoryAndContext -> SettingsTint.Teal.color()
        PluginCategory.AuthAndProviders -> SettingsTint.Blue.color()
        PluginCategory.WorkflowAndDevTools -> SettingsTint.Orange.color()
        null -> SettingsTint.Indigo.color()
    }
    val symbol = when (item.category) {
        PluginCategory.AgentsAndOrchestration -> SFSymbol.Person2
        PluginCategory.MemoryAndContext -> SFSymbol.Cpu
        PluginCategory.AuthAndProviders -> SFSymbol.KeyFill
        PluginCategory.WorkflowAndDevTools -> SFSymbol.ChevronLeftForwardslashChevronRight
        null -> SFSymbol.CircleHexagongridFill
    }

    SettingsRowFrame(
        onClick = {
            if (!anyBusy && !item.isInstalled) onInstall()
        },
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(tint.copy(alpha = 0.14f), RoundedCornerShape(OpenCodeRadius.control)),
            contentAlignment = Alignment.Center,
        ) {
            OpenCodeIcon(symbol = symbol, contentDescription = null, size = 16.dp, tint = tint)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.displayName,
                    style = SettingsText.title,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.isInstalled) {
                    val label = if (!item.installedVersion.isNullOrBlank()) {
                        "v${item.installedVersion}"
                    } else {
                        stringResource(R.string.settings_tools_installed)
                    }
                    ConfigStatusBadge(text = label, color = SettingsTint.Green.color())
                }
            }
            Text(
                text = item.summary,
                style = SettingsText.summary,
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.packageName,
                style = OpenCodeTextStyles.caption1.copy(fontFamily = OpenCodeFonts.monospace),
                color = colors.tertiaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when {
            item.isBusy -> {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            item.isInstalled && item.hasUpdate -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PluginActionPill(
                        label = stringResource(R.string.settings_plugins_update),
                        symbol = SFSymbol.ArrowDownCircle,
                        tint = SettingsTint.Blue.color(),
                        enabled = !anyBusy,
                        onClick = onUpdate,
                    )
                    OpenCodeIconButton(
                        symbol = SFSymbol.Trash,
                        contentDescription = stringResource(R.string.settings_config_delete),
                        onClick = { if (!anyBusy) onRemoveTap() },
                        tint = colors.secondaryText,
                        style = OpenCodeIconButtonStyle.Standard,
                    )
                }
            }
            item.isInstalled -> {
                OpenCodeIconButton(
                    symbol = SFSymbol.Trash,
                    contentDescription = stringResource(R.string.settings_config_delete),
                    onClick = { if (!anyBusy) onRemoveTap() },
                    tint = colors.secondaryText,
                    style = OpenCodeIconButtonStyle.Standard,
                )
            }
            else -> {
                PluginActionPill(
                    label = stringResource(R.string.settings_tools_install),
                    symbol = SFSymbol.SquareAndArrowDown,
                    tint = tint,
                    enabled = !anyBusy,
                    onClick = onInstall,
                )
            }
        }
    }
}

@Composable
private fun PluginActionPill(
    label: String,
    symbol: SFSymbol,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = if (enabled) 0.14f else 0.06f))
            .clickable(enabled = enabled) { onClick() }
            .openCodeTapTarget()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OpenCodeIcon(
            symbol = symbol,
            contentDescription = null,
            size = 13.dp,
            tint = if (enabled) tint else colors.tertiaryText,
        )
        Text(
            text = label,
            style = OpenCodeTextStyles.caption1.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) tint else colors.tertiaryText,
        )
    }
}
