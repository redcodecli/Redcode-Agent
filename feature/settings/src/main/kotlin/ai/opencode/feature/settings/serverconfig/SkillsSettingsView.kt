package ai.opencode.feature.settings.serverconfig

import ai.opencode.core.store.collectState
import ai.opencode.core.store.scope
import ai.opencode.core.ui.OpenCodeContentUnavailable
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSecondaryButton
import ai.opencode.core.ui.OpenCodeTextField
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.settings.R
import ai.opencode.feature.settings.SettingsBadge
import ai.opencode.feature.settings.SettingsDivider
import ai.opencode.feature.settings.SettingsFeature
import ai.opencode.feature.settings.SettingsPageScaffold
import ai.opencode.feature.settings.SettingsRowFrame
import ai.opencode.feature.settings.SettingsStore
import ai.opencode.feature.settings.SettingsText
import ai.opencode.feature.settings.SettingsTint
import ai.opencode.feature.settings.settingsSection
import ai.opencode.server.model.OpenCodeSkillConfig
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SkillsSettingsView(store: SettingsStore) {
    val configStore = remember(store) {
        store.scope(
            state = { it.serverConfig },
            action = { action: ServerConfigFeature.Action -> SettingsFeature.Action.ServerConfig(action) },
        )
    }
    val stateOrNull by configStore.collectState()
    val send = rememberServerConfigSend(store)
    val serverID = stateOrNull?.server?.persistenceID
    val context = LocalContext.current

    val pickSkillLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = resolveDocumentName(context, uri) ?: "skill.zip"
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@rememberLauncherForActivityResult
        send(ServerConfigFeature.Action.SkillImportSubmitted(fileName = fileName, bytes = bytes))
    }

    LaunchedEffect(configStore, serverID) {
        if (serverID != null) send(ServerConfigFeature.Action.Task)
    }
    DisposableEffect(configStore) {
        onDispose { send(ServerConfigFeature.Action.Disappeared) }
    }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_skills_title),
        store = store,
        actions = {
            OpenCodeIconButton(
                symbol = SFSymbol.SquareAndArrowUp,
                contentDescription = stringResource(R.string.settings_skills_upload),
                onClick = {
                    pickSkillLauncher.launch(arrayOf("application/zip", "application/octet-stream", "text/markdown", "*/*"))
                },
                style = OpenCodeIconButtonStyle.Standard,
            )
            OpenCodeIconButton(
                symbol = SFSymbol.Plus,
                contentDescription = stringResource(R.string.settings_skills_create),
                onClick = { send(ServerConfigFeature.Action.SkillCreateTapped) },
                style = OpenCodeIconButtonStyle.Standard,
            )
        },
    ) {
        val state = stateOrNull ?: return@SettingsPageScaffold
        item(key = "skills-banners") { ServerConfigStatusBanners(state, send) }

        item(key = "skills-actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OpenCodeSecondaryButton(
                    text = stringResource(R.string.settings_skills_upload),
                    onClick = {
                        pickSkillLauncher.launch(arrayOf("application/zip", "application/octet-stream", "text/markdown", "*/*"))
                    },
                    modifier = Modifier.weight(1f),
                )
                OpenCodeSecondaryButton(
                    text = stringResource(R.string.settings_skills_create),
                    onClick = { send(ServerConfigFeature.Action.SkillCreateTapped) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when {
            state.isLoading && state.managed.skills.isEmpty() -> item(key = "skills-loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = OpenCodeTheme.colors.secondaryText)
                }
            }
            state.managed.skills.isEmpty() -> item(key = "skills-empty") {
                OpenCodeContentUnavailable(
                    symbol = SFSymbol.SquareStack,
                    title = stringResource(R.string.settings_skills_empty_title),
                    description = stringResource(R.string.settings_skills_empty_desc),
                    modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                )
            }
            else -> {
                val custom = state.managed.skills.filter { !it.isBuiltIn }
                val builtin = state.managed.skills.filter { it.isBuiltIn }
                if (custom.isNotEmpty()) {
                    settingsSection(key = "skills-custom", header = "Custom Skills") {
                        custom.forEachIndexed { idx, skill ->
                            if (idx > 0) SettingsDivider(inset = true)
                            SkillCardRow(skill = skill, send = send)
                        }
                    }
                }
                if (builtin.isNotEmpty()) {
                    settingsSection(key = "skills-builtin", header = "Built-in Redcode Skills") {
                        builtin.forEachIndexed { idx, skill ->
                            if (idx > 0) SettingsDivider(inset = true)
                            SkillCardRow(skill = skill, send = send)
                        }
                    }
                }
            }
        }
    }

    val state = stateOrNull ?: return
    state.skillEditor?.let { ed ->
        SkillEditorPopup(editor = ed, send = send)
    }
    ServerConfigDeleteConfirmDialog(target = state.deleteTarget, send = send)
}

@Composable
private fun SkillCardRow(
    skill: OpenCodeSkillConfig,
    send: (ServerConfigFeature.Action) -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val tint = if (skill.isBuiltIn) SettingsTint.Teal.color() else SettingsTint.Orange.color()
    SettingsRowFrame(
        onClick = { if (skill.isEditable) send(ServerConfigFeature.Action.SkillEditTapped(skill)) },
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(tint.copy(alpha = 0.14f), RoundedCornerShape(OpenCodeRadius.control)),
            contentAlignment = Alignment.Center,
        ) {
            OpenCodeIcon(symbol = SFSymbol.SquareStack, contentDescription = null, size = 16.dp, tint = tint)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = skill.name,
                    style = SettingsText.title,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SettingsBadge(if (skill.isBuiltIn) "Built-in" else "@${skill.id}")
            }
            if (skill.description.isNotBlank()) {
                Text(
                    text = skill.description,
                    style = SettingsText.summary,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (skill.isEditable) {
            OpenCodeIconButton(
                symbol = SFSymbol.Trash,
                contentDescription = stringResource(R.string.settings_config_delete),
                onClick = { send(ServerConfigFeature.Action.SkillDeleteTapped(skill.id, skill.name)) },
                tint = colors.destructive,
                style = OpenCodeIconButtonStyle.Standard,
            )
        }
    }
}

@Composable
private fun SkillEditorPopup(
    editor: ServerConfigFeature.SkillEditorState,
    send: (ServerConfigFeature.Action) -> Unit,
) {
    val title = if (editor.originalId == null) {
        stringResource(R.string.settings_skills_create_title)
    } else {
        stringResource(R.string.settings_skills_edit_title)
    }
    ConfigAnimatedPopup(
        title = title,
        onDismiss = { send(ServerConfigFeature.Action.SkillEditorDismissed) },
    ) {
        ConfigFieldBlock(label = stringResource(R.string.settings_skills_field_name)) {
            OpenCodeTextField(
                value = editor.name,
                onValueChange = { send(ServerConfigFeature.Action.SkillEditorChanged(editor.copy(name = it))) },
                placeholder = "Code Auditor",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ConfigFieldBlock(label = stringResource(R.string.settings_skills_field_desc)) {
            OpenCodeTextField(
                value = editor.description,
                onValueChange = { send(ServerConfigFeature.Action.SkillEditorChanged(editor.copy(description = it))) },
                placeholder = "Use when auditing API security or inputs",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ConfigFieldBlock(label = stringResource(R.string.settings_skills_field_body)) {
            OpenCodeTextField(
                value = editor.instructions,
                onValueChange = { send(ServerConfigFeature.Action.SkillEditorChanged(editor.copy(instructions = it))) },
                placeholder = "## Workflow\n1. Inspect entrypoints...",
                singleLine = false,
                minLines = 5,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            )
        }
        editor.error?.let { ConfigErrorBanner(message = it) }
        PopupButtonRow(
            primaryLabel = stringResource(R.string.settings_config_save),
            secondaryLabel = stringResource(ai.opencode.core.R.string.common_cancel),
            isBusy = editor.isSaving,
            onPrimary = { send(ServerConfigFeature.Action.SkillSaveSubmitted) },
            onSecondary = { send(ServerConfigFeature.Action.SkillEditorDismissed) },
        )
    }
}

private fun resolveDocumentName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return@runCatching cursor.getString(idx)
        }
        null
    } ?: uri.lastPathSegment?.substringAfterLast('/')
}.getOrNull()
