package com.karuhundeveloper.cameratranslate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.core.UiState
import com.karuhundeveloper.cameratranslate.engine.CurrencyConverter
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ModelState
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme
import com.karuhundeveloper.cameratranslate.util.formatRate

@Composable
fun ModelsAndFxScreen(
    uiState: UiState,
    refreshingRates: Boolean,
    onBack: () -> Unit,
    onDownloadModel: (LangCode) -> Unit,
    onDeleteModel: (LangCode) -> Unit,
    onToggleCurrency: (Boolean) -> Unit,
    onToggleUnits: (Boolean) -> Unit,
    onToggleInpaint: (Boolean) -> Unit,
    onSelectTargetCurrency: (String) -> Unit,
    onEditRate: (currencyCode: String, newDirectRateToTarget: Double) -> Unit,
    onRefreshRates: () -> Unit,
    onResetRates: () -> Unit,
) {
    val palette = TranslateTheme.palette
    var editingCurrency by remember { mutableStateOf<String?>(null) }
    var rateInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = palette.text,
                )
            }
            Text(
                text = stringResource(R.string.models_fx_title),
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Section 1: Offline Language Packs
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.section_languages),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.section_languages_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    LangCode.entries.forEachIndexed { idx, lang ->
                        val state = if (lang == LangCode.EN) {
                            ModelState.READY
                        } else {
                            uiState.modelStates[lang.bcp47] ?: ModelState.UNKNOWN
                        }
                        if (idx > 0) HorizontalDivider(color = palette.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = langDisplayName(lang),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = palette.text,
                                )
                                Text(
                                    text = when {
                                        lang == LangCode.EN -> stringResource(R.string.pack_bundled)
                                        state == ModelState.READY -> stringResource(R.string.pack_ready)
                                        state == ModelState.DOWNLOADING -> stringResource(R.string.pack_downloading)
                                        else -> stringResource(R.string.pack_missing)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state == ModelState.READY) palette.success else palette.muted,
                                )
                            }
                            when {
                                lang == LangCode.EN -> StatusPill(
                                    label = "HUB",
                                    bg = palette.successSoft,
                                    fg = palette.success,
                                )
                                state == ModelState.DOWNLOADING -> CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = palette.accentText,
                                )
                                state == ModelState.READY -> IconButton(onClick = { onDeleteModel(lang) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = palette.muted,
                                    )
                                }
                                else -> TextButton(onClick = { onDownloadModel(lang) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = palette.accentText,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.download), color = palette.accentText)
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Offline FX & Units Toggles
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.section_fx),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ToggleRow(
                        label = stringResource(R.string.toggle_currency),
                        checked = uiState.autoCurrency,
                        onCheckedChange = onToggleCurrency,
                    )
                    HorizontalDivider(color = palette.divider)
                    ToggleRow(
                        label = stringResource(R.string.toggle_units),
                        checked = uiState.autoUnits,
                        onCheckedChange = onToggleUnits,
                    )
                    HorizontalDivider(color = palette.divider)
                    ToggleRow(
                        label = stringResource(R.string.toggle_inpaint),
                        checked = uiState.inpaintEnabled,
                        onCheckedChange = onToggleInpaint,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.target_currency_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CurrencyConverter.SUPPORTED_TARGETS.forEach { code ->
                            val selected = uiState.targetCurrency == code
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) palette.accent else palette.surfaceMuted,
                                modifier = Modifier.clickable { onSelectTargetCurrency(code) },
                            ) {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onAccent else palette.text,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    val sourceLabel = uiState.ratesSource.ifBlank { stringResource(R.string.fx_seed_source) }
                    Text(
                        text = stringResource(R.string.fx_updated_label, sourceLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val editableCodes = listOf("JPY", "USD", "EUR", "KRW", "CNY", "GBP", "THB", "SGD", "MYR")
                        .filter { it != uiState.targetCurrency }
                    editableCodes.forEachIndexed { idx, code ->
                        if (idx > 0) HorizontalDivider(color = palette.divider)
                        val direct = CurrencyConverter.directRate(code, uiState.targetCurrency, uiState.ratesPerUsd)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingCurrency = code
                                    rateInput = formatRate(direct)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "1 $code",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.text,
                                modifier = Modifier.width(68.dp),
                            )
                            Text(
                                text = "= ${formatRate(direct)} ${uiState.targetCurrency}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRefreshRates,
                            enabled = !refreshingRates,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (refreshingRates) {
                                    stringResource(R.string.refreshing_rates)
                                } else {
                                    stringResource(R.string.refresh_rates)
                                },
                            )
                        }
                        TextButton(onClick = onResetRates) {
                            Text(stringResource(R.string.reset), color = palette.muted)
                        }
                    }
                }
            }
        }
    }

    val targetEdit = editingCurrency
    if (targetEdit != null) {
        AlertDialog(
            onDismissRequest = { editingCurrency = null },
            title = {
                Text(stringResource(R.string.edit_rate_title, targetEdit, uiState.targetCurrency))
            },
            text = {
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = { rateInput = it },
                    label = { Text(stringResource(R.string.edit_rate_hint, targetEdit, uiState.targetCurrency)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = rateInput.replace(",", ".").toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            onEditRate(targetEdit, parsed)
                        }
                        editingCurrency = null
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCurrency = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TranslateTheme.palette.text,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
