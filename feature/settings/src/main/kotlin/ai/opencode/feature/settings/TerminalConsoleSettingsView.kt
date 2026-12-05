package ai.opencode.feature.settings

import ai.opencode.core.dependencies.dependency
import ai.opencode.core.ui.OpenCodeFonts
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodePrimaryButton
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSecondaryButton
import ai.opencode.core.ui.OpenCodeButtonRole
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.settings.serverconfig.ConfigStatusBadge
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.opencode.core.ui.OpenCodeTopBar
import ai.opencode.core.ui.OpenCodeTopBarBackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalConsoleSettingsView(store: SettingsStore) {
    val terminal = remember { dependency(WorkspaceTerminalClient) }
    val state by terminal.state.collectAsState()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(state.lines.size) {
        if (state.lines.isNotEmpty()) {
            listState.animateScrollToItem(state.lines.lastIndex)
        }
    }

    val canvas = OpenCodeTheme.colors.groupedCanvas
    val colors = OpenCodeTheme.colors

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = SettingsText.typography,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = canvas,
            topBar = {
                OpenCodeTopBar(
                    title = {
                        Text(
                            text = state.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigation = {
                        OpenCodeTopBarBackButton(onClick = { store.send(SettingsFeature.Action.BackTapped) })
                    },
                    actions = {
                        OpenCodeIconButton(
                            symbol = if (copiedNotice) SFSymbol.Checkmark else SFSymbol.DocOnDoc,
                            contentDescription = "Copy terminal output",
                            onClick = {
                                val text = state.lines.joinToString("\n") { it.text }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("OpenCode Terminal", text))
                                copiedNotice = true
                            },
                            style = OpenCodeIconButtonStyle.Standard,
                        )
                    },
                    containerColor = canvas,
                )
            },
            bottomBar = {
                Surface(
                    color = canvas,
                    border = BorderStroke(0.5.dp, colors.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.isRunning) {
                            OpenCodeSecondaryButton(
                                text = "Stop",
                                onClick = { terminal.cancelActiveTask() },
                                role = OpenCodeButtonRole.Destructive,
                                modifier = Modifier.weight(1f),
                            )
                            OpenCodePrimaryButton(
                                text = "Run in Background",
                                onClick = { store.send(SettingsFeature.Action.BackTapped) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            OpenCodePrimaryButton(
                                text = "Done",
                                onClick = { store.send(SettingsFeature.Action.BackTapped) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = colors.groupedCard,
                    shape = RoundedCornerShape(OpenCodeRadius.card),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Executing live in OpenCode workspace…",
                                style = SettingsText.summary.copy(fontWeight = FontWeight.Medium),
                                color = colors.text,
                                modifier = Modifier.weight(1f),
                            )
                            ConfigStatusBadge(
                                text = "LIVE",
                                color = SettingsTint.Blue.color(),
                            )
                        } else {
                            val ok = state.succeeded == true
                            Text(
                                text = state.summary ?: if (ok) "Completed" else "Stopped",
                                style = SettingsText.summary.copy(fontWeight = FontWeight.Medium),
                                color = if (ok) colors.text else colors.destructive,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ConfigStatusBadge(
                                text = if (ok) "SUCCESS" else "FAILED",
                                color = if (ok) SettingsTint.Green.color() else colors.destructive,
                            )
                        }
                    }
                }

                // True dark real-time terminal output canvas
                Surface(
                    color = Color(0xFF0D1117),
                    shape = RoundedCornerShape(OpenCodeRadius.card),
                    border = BorderStroke(1.dp, Color(0xFF30363D)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    if (state.lines.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Waiting for output…",
                                style = OpenCodeTextStyles.footnote.copy(fontFamily = OpenCodeFonts.monospace),
                                color = Color(0xFF8B949E),
                            )
                        }
                    } else {
                        SelectionContainer {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                items(state.lines, key = { it.id }) { line ->
                                    val lineColor = when (line.kind) {
                                        TerminalLineKind.Command -> Color(0xFF58A6FF)
                                        TerminalLineKind.Info -> Color(0xFF79C0FF)
                                        TerminalLineKind.Success -> Color(0xFF3FB950)
                                        TerminalLineKind.Error -> Color(0xFFF85149)
                                        TerminalLineKind.Normal -> Color(0xFFE6EDF3)
                                    }
                                    Text(
                                        text = line.text,
                                        color = lineColor,
                                        style = OpenCodeTextStyles.caption1.copy(
                                            fontFamily = OpenCodeFonts.monospace,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
