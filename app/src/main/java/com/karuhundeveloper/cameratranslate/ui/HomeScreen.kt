package com.karuhundeveloper.cameratranslate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.core.UiState
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme

/**
 * Home screen mirroring CameraTransfer's calm industrial layout with Acid Volt / Obsidian identity:
 * top bar -> left-aligned hero -> dual action cards -> mode segmented pill -> Offline FX summary card.
 */
@Composable
fun HomeScreen(
    uiState: UiState,
    onSelectMode: (ScanMode) -> Unit,
    onSwapLanguages: () -> Unit,
    onPickSource: () -> Unit,
    onPickTarget: () -> Unit,
    onOpenCamera: () -> Unit,
    onToggleBubble: () -> Unit,
    onOpenModelsFx: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    val palette = TranslateTheme.palette
    val missingLang = when {
        uiState.sourceLang != LangCode.EN &&
            uiState.modelStates[uiState.sourceLang.bcp47] != com.karuhundeveloper.cameratranslate.engine.ModelState.READY ->
            uiState.sourceLang.displayShort
        uiState.targetLang != LangCode.EN &&
            uiState.modelStates[uiState.targetLang.bcp47] != com.karuhundeveloper.cameratranslate.engine.ModelState.READY ->
            uiState.targetLang.displayShort
        else -> null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CameraTranslateMark(modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenGitHub) {
                Icon(
                    painter = painterResource(R.drawable.ic_github),
                    contentDescription = stringResource(R.string.github),
                    tint = palette.text,
                )
            }
            IconButton(onClick = onOpenHelp) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.help),
                    tint = palette.text,
                )
            }
            IconButton(onClick = onOpenMenu) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.menu),
                    tint = palette.text,
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val compact = maxHeight < 580.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 20.dp),
                verticalArrangement = if (compact) Arrangement.Top else Arrangement.Center,
            ) {
                if (compact) Spacer(modifier = Modifier.height(14.dp))

                // Hero mark + title + uppercase tagline
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CameraTranslateMark(modifier = Modifier.size(58.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 29.sp),
                            color = palette.text,
                        )
                        Text(
                            text = stringResource(R.string.brand_tagline),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.6.sp,
                            ),
                            color = palette.accentText,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Compact inline language pair bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = langDisplayName(uiState.sourceLang),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onPickSource)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                        IconButton(onClick = onSwapLanguages, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = stringResource(R.string.swap_languages),
                                tint = palette.accentText,
                            )
                        }
                        Text(
                            text = langDisplayName(uiState.targetLang),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onPickTarget)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Dual primary action cards matching CameraTransfer proportions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HomeActionCard(
                        title = stringResource(R.string.action_camera),
                        subtitle = stringResource(R.string.action_camera_desc),
                        icon = Icons.Rounded.CameraAlt,
                        filled = true,
                        onClick = onOpenCamera,
                        modifier = Modifier.weight(1f),
                    )
                    HomeActionCard(
                        title = if (uiState.isBubbleRunning) {
                            stringResource(R.string.action_bubble_active)
                        } else {
                            stringResource(R.string.action_bubble)
                        },
                        subtitle = if (uiState.isBubbleRunning) {
                            stringResource(R.string.action_bubble_stop)
                        } else {
                            stringResource(R.string.action_bubble_desc)
                        },
                        icon = Icons.Rounded.PictureInPictureAlt,
                        filled = false,
                        highlightBorder = uiState.isBubbleRunning,
                        onClick = onToggleBubble,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                ModeSegmentedPill(
                    selected = uiState.mode,
                    onSelect = onSelectMode,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (uiState.mode) {
                        ScanMode.STANDARD -> stringResource(
                            R.string.mode_meta_standard,
                            uiState.sourceLang.displayShort,
                            uiState.targetLang.displayShort,
                        )
                        ScanMode.MANGA -> stringResource(
                            R.string.mode_meta_manga,
                            uiState.sourceLang.displayShort,
                            uiState.targetLang.displayShort,
                        )
                        ScanMode.SCREEN -> stringResource(
                            R.string.mode_meta_screen,
                            uiState.sourceLang.displayShort,
                            uiState.targetLang.displayShort,
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                if (compact) Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Calm bottom status card — Offline Models & FX manager
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenModelsFx)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.card_models_fx),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            label = if (uiState.activePairOfflineReady) {
                                stringResource(R.string.offline_ready_badge)
                            } else {
                                stringResource(R.string.ocr_only_badge)
                            },
                            bg = if (uiState.activePairOfflineReady) palette.successSoft else palette.warningBackground,
                            fg = if (uiState.activePairOfflineReady) palette.success else palette.warningText,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (missingLang == null) {
                            stringResource(
                                R.string.card_offline_ready,
                                uiState.sourceLang.displayShort,
                                uiState.targetLang.displayShort,
                                uiState.downloadedPackCount,
                                LangCode.entries.size,
                            )
                        } else {
                            stringResource(R.string.card_model_needed, missingLang)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.card_fx_only,
                            if (uiState.autoCurrency) uiState.targetCurrency else stringResource(R.string.state_off),
                            if (uiState.autoUnits) stringResource(R.string.state_on) else stringResource(R.string.state_off),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.card_models_fx),
                    tint = palette.muted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    filled: Boolean,
    highlightBorder: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TranslateTheme.palette
    val bg = if (filled) palette.accent else palette.surface
    val fg = if (filled) palette.onAccent else palette.text
    val subFg = if (filled) palette.onAccent.copy(alpha = 0.84f) else palette.muted
    val iconTint = if (filled) palette.onAccent else palette.accentText
    val iconBg = if (filled) palette.onAccent.copy(alpha = 0.14f) else palette.accentSoft
    val border = when {
        filled -> null
        highlightBorder -> BorderStroke(1.5.dp, palette.accent)
        else -> BorderStroke(1.dp, palette.border)
    }

    Surface(
        modifier = modifier.height(176.dp),
        shape = RoundedCornerShape(24.dp),
        color = bg,
        border = border,
        shadowElevation = if (filled) 2.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconBg,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = fg,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = subFg,
                    maxLines = 2,
                )
            }
        }
    }
}
