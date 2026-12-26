package com.karuhundeveloper.cameratranslate.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.cameratranslate.BuildConfig
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(
    historyCount: Int,
    onDismiss: () -> Unit,
    onOpenModelsFx: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    val palette = TranslateTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
            Text(
                text = stringResource(R.string.menu_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = palette.divider)

            MenuItemRow(
                label = stringResource(R.string.menu_models_fx),
                icon = { Icon(Icons.Rounded.Translate, null, tint = palette.accentText) },
                onClick = { onDismiss(); onOpenModelsFx() },
            )
            MenuItemRow(
                label = stringResource(R.string.menu_history, historyCount),
                icon = { Icon(Icons.Rounded.History, null, tint = palette.accentText) },
                onClick = { onDismiss(); onOpenHistory() },
            )
            MenuItemRow(
                label = stringResource(R.string.menu_how_it_works),
                icon = { Icon(Icons.Rounded.Info, null, tint = palette.accentText) },
                onClick = { onDismiss(); onOpenHelp() },
            )
            MenuItemRow(
                label = stringResource(R.string.menu_github),
                icon = { Icon(painterResource(R.drawable.ic_github), null, tint = palette.text) },
                onClick = { onDismiss(); onOpenGitHub() },
            )
        }
    }
}

@Composable
private fun MenuItemRow(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = TranslateTheme.palette.text,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowItWorksSheet(onDismiss: () -> Unit) {
    val palette = TranslateTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.help_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
            )
            StageItem(stringResource(R.string.help_stage_1_title), stringResource(R.string.help_stage_1_body))
            StageItem(stringResource(R.string.help_stage_2_title), stringResource(R.string.help_stage_2_body))
            StageItem(stringResource(R.string.help_stage_3_title), stringResource(R.string.help_stage_3_body))
            StageItem(stringResource(R.string.help_stage_4_title), stringResource(R.string.help_stage_4_body))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.accentSoft,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.help_honest_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun StageItem(title: String, body: String) {
    val palette = TranslateTheme.palette
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.accentText,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    title: String,
    selected: LangCode,
    onSelect: (LangCode) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = TranslateTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LangCode.entries.forEachIndexed { idx, lang ->
                if (idx > 0) HorizontalDivider(color = palette.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(lang)
                            onDismiss()
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = langDisplayName(lang),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (lang == selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (lang == selected) palette.accentText else palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (lang == selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentText)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxInspectorSheet(
    block: TrackedBlock,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = TranslateTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.inspector_title),
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
            if (!block.isTranslated) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningBackground,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.inspector_model_missing),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningText,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            Column {
                Text(
                    text = stringResource(R.string.inspector_translated),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = block.displayText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.text,
                )
            }
            HorizontalDivider(color = palette.divider)
            Column {
                Text(
                    text = stringResource(R.string.inspector_original),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
            if (block.conversions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.successSoft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.inspector_conversions),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.success,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        block.conversions.forEach { cv ->
                            Text(
                                text = "${cv.original}  →  ${cv.converted}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.text,
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onCopy(block.displayText) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Icon(Icons.Rounded.ContentCopy, null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.inspector_copy_translated))
                }
                OutlinedButton(
                    onClick = { onCopy(block.text) },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.copy))
                }
            }
        }
    }
}

@Composable
fun OverlayPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.overlay_permission_title)) },
        text = { Text(stringResource(R.string.overlay_permission_body)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.open_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
