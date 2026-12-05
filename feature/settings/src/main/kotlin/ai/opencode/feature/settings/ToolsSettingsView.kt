package ai.opencode.feature.settings

import ai.opencode.core.dependencies.dependency
import ai.opencode.core.ui.OpenCodeAlertDialog
import ai.opencode.core.ui.OpenCodeContentUnavailable
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSearchField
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
fun ToolsSettingsView(store: SettingsStore) {
    val toolchain = remember { dependency(ToolchainClient) }
    val state by toolchain.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var uninstallCandidate by remember { mutableStateOf<ToolchainDescriptor?>(null) }

    LaunchedEffect(Unit) {
        toolchain.refresh(force = true)
    }
    LaunchedEffect(state.activeToolId) {
        if (state.activeToolId == null) {
            toolchain.refresh(force = false)
        }
    }

    val normalizedQuery = query.trim().lowercase()
    val filteredItems = remember(state.items, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            state.items
        } else {
            state.items.filter { item ->
                val t = item.tool
                t.name.lowercase().contains(normalizedQuery) ||
                    t.summary.lowercase().contains(normalizedQuery) ||
                    t.commandsHint.lowercase().contains(normalizedQuery) ||
                    t.category.title.lowercase().contains(normalizedQuery)
            }
        }
    }

    val installedCount = remember(state.items) {
        state.items.count { it.status == ToolInstallStatus.Installed }
    }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_tools_title),
        store = store,
        actions = {
            if (state.activeToolId != null) {
                OpenCodeIconButton(
                    symbol = SFSymbol.Terminal,
                    contentDescription = "View live terminal",
                    onClick = { store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole)) },
                    style = OpenCodeIconButtonStyle.Standard,
                )
            }
            OpenCodeIconButton(
                symbol = SFSymbol.ArrowClockwise,
                contentDescription = stringResource(R.string.settings_config_refresh),
                onClick = { toolchain.refresh(force = true) },
                style = OpenCodeIconButtonStyle.Standard,
            )
        },
    ) {
        item(key = "tools-search") {
            OpenCodeSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.settings_tools_search_placeholder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        if (state.activeToolId != null || state.errorMessage != null || state.statusMessage != null) {
            item(key = "tools-banners") {
                ToolchainStatusBanners(
                    state = state,
                    onDismiss = { toolchain.dismissFeedback() },
                )
            }
        }

        if (filteredItems.isEmpty()) {
            item(key = "tools-empty") {
                OpenCodeContentUnavailable(
                    symbol = SFSymbol.Magnifyingglass,
                    title = stringResource(R.string.settings_tools_search_empty),
                    modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                )
            }
        } else {
            ToolchainCategory.entries.forEach { category ->
                val group = filteredItems.filter { it.tool.category == category }
                if (group.isNotEmpty()) {
                    settingsSection(
                        key = "tools-${category.name}",
                        header = category.title,
                    ) {
                        group.forEachIndexed { idx, item ->
                            if (idx > 0) SettingsDivider(inset = true)
                            ToolchainRow(
                                item = item,
                                anyBusy = state.activeToolId != null,
                                onInstall = {
                                    toolchain.startInstallTool(item.tool.id)
                                    store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                                },
                                onUninstallTap = {
                                    uninstallCandidate = item.tool
                                },
                            )
                        }
                    }
                }
            }
        }

        footerOnly(key = "tools-footer") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "$installedCount / ${state.items.size} toolchains ready for OpenCode agents",
                    style = SettingsText.summary.copy(fontWeight = FontWeight.Medium),
                    color = OpenCodeTheme.colors.secondaryText,
                )
                Text(
                    text = stringResource(R.string.settings_tools_footer_note),
                    style = SettingsText.summary,
                    color = OpenCodeTheme.colors.tertiaryText,
                )
            }
        }
    }

    uninstallCandidate?.let { target ->
        val titleText = stringResource(R.string.settings_tools_uninstall_title, target.name)
        val bodyText = stringResource(R.string.settings_tools_uninstall_message)
        val confirmText = stringResource(R.string.settings_config_delete)
        val cancelText = stringResource(ai.opencode.core.R.string.common_cancel)
        OpenCodeAlertDialog(
            onDismissRequest = { uninstallCandidate = null },
            title = { Text(titleText) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        uninstallCandidate = null
                        toolchain.startUninstallTool(target.id)
                        store.send(SettingsFeature.Action.PagePushed(SettingsPage.TerminalConsole))
                    },
                ) {
                    Text(confirmText, color = OpenCodeTheme.colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { uninstallCandidate = null }) {
                    Text(cancelText)
                }
            },
        )
    }
}

@Composable
private fun ToolchainStatusBanners(
    state: ToolchainState,
    onDismiss: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    if (state.activeToolId != null) {
        val activeName = state.items.firstOrNull { it.tool.id == state.activeToolId }?.tool?.name ?: "Tool"
        val detail = state.progressMessage?.takeIf { it.isNotBlank() } ?: stringResource(R.string.settings_tools_installing)
        ToolsBannerCard(
            message = "$activeName — $detail",
            tint = SettingsTint.Blue.color(),
            isSpinning = true,
            actionLabel = null,
            onAction = {},
        )
    }
    state.errorMessage?.let { err ->
        ToolsBannerCard(
            message = sanitizeUserError(err, "Could not complete tool installation."),
            tint = colors.destructive,
            isSpinning = false,
            actionLabel = stringResource(R.string.settings_config_dismiss),
            onAction = onDismiss,
        )
    }
    state.statusMessage?.let { msg ->
        ToolsBannerCard(
            message = sanitizeUserError(msg, "Tool setup complete."),
            tint = SettingsTint.Green.color(),
            isSpinning = false,
            actionLabel = stringResource(R.string.settings_config_dismiss),
            onAction = onDismiss,
        )
    }
}

@Composable
private fun ToolsBannerCard(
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
private fun ToolchainRow(
    item: ToolchainItemState,
    anyBusy: Boolean,
    onInstall: () -> Unit,
    onUninstallTap: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val tool = item.tool
    val tint = when (tool.category) {
        ToolchainCategory.WebAndReact -> SettingsTint.Blue.color()
        ToolchainCategory.AndroidBuild -> SettingsTint.Green.color()
        ToolchainCategory.Languages -> SettingsTint.Purple.color()
        ToolchainCategory.DevOpsAndMedia -> SettingsTint.Orange.color()
    }
    val symbol = when (tool.category) {
        ToolchainCategory.WebAndReact -> SFSymbol.Globe
        ToolchainCategory.AndroidBuild -> SFSymbol.HammerFill
        ToolchainCategory.Languages -> SFSymbol.Terminal
        ToolchainCategory.DevOpsAndMedia -> SFSymbol.Gearshape2Fill
    }

    SettingsRowFrame(
        onClick = {
            if (!anyBusy && (item.status == ToolInstallStatus.NotInstalled || item.status == ToolInstallStatus.Failed)) {
                onInstall()
            }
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
                    text = tool.name,
                    style = SettingsText.title,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.status == ToolInstallStatus.Installed) {
                    ConfigStatusBadge(
                        text = stringResource(R.string.settings_tools_installed),
                        color = SettingsTint.Green.color(),
                    )
                } else {
                    SettingsBadge(tool.sizeHint)
                }
            }
            Text(
                text = tool.summary,
                style = SettingsText.summary,
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tool.commandsHint,
                style = OpenCodeTextStyles.caption1,
                color = colors.tertiaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when (item.status) {
            ToolInstallStatus.Installing -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }
            ToolInstallStatus.Installed -> {
                OpenCodeIconButton(
                    symbol = SFSymbol.Trash,
                    contentDescription = stringResource(R.string.settings_config_delete),
                    onClick = { if (!anyBusy) onUninstallTap() },
                    tint = colors.secondaryText,
                    style = OpenCodeIconButtonStyle.Standard,
                )
            }
            ToolInstallStatus.NotInstalled, ToolInstallStatus.Failed -> {
                val actionTint = if (item.status == ToolInstallStatus.Failed) SettingsTint.Orange.color() else tint
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(actionTint.copy(alpha = if (anyBusy) 0.06f else 0.14f))
                        .clickable(enabled = !anyBusy) { onInstall() }
                        .openCodeTapTarget()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OpenCodeIcon(
                        symbol = SFSymbol.SquareAndArrowDown,
                        contentDescription = null,
                        size = 13.dp,
                        tint = if (anyBusy) colors.tertiaryText else actionTint,
                    )
                    Text(
                        text = stringResource(
                            if (item.status == ToolInstallStatus.Failed) R.string.settings_tools_retry
                            else R.string.settings_tools_install,
                        ),
                        style = OpenCodeTextStyles.caption1.copy(fontWeight = FontWeight.SemiBold),
                        color = if (anyBusy) colors.tertiaryText else actionTint,
                    )
                }
            }
        }
    }
}
