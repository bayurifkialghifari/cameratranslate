package com.karuhundeveloper.cameratranslate.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme
import kotlin.math.roundToInt

/**
 * Swiss minimalist brand mark matching CameraTransfer's icon grammar:
 * Optical Cobalt rounded tile, 4 crisp viewfinder brackets, source glyph bars,
 * and obsidian translated overlay card.
 */
@Composable
fun CameraTranslateMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = Color(0xFF1E5CE6),
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
        )

        val fg = Color(0xFFFAFAF8)
        val dark = Color(0xFF111318)
        val sw = w * 0.052f
        val stroke = Stroke(width = sw, cap = StrokeCap.Butt, join = StrokeJoin.Miter)
        val pad = w * 0.19f
        val arm = w * 0.16f

        val brackets = Path().apply {
            moveTo(pad, pad + arm); lineTo(pad, pad); lineTo(pad + arm, pad)
            moveTo(w - pad - arm, pad); lineTo(w - pad, pad); lineTo(w - pad, pad + arm)
            moveTo(w - pad, h - pad - arm); lineTo(w - pad, h - pad); lineTo(w - pad - arm, h - pad)
            moveTo(pad + arm, h - pad); lineTo(pad, h - pad); lineTo(pad, h - pad - arm)
        }
        drawPath(brackets, color = fg, style = stroke)

        // Source text bars (top-left)
        drawRect(color = fg, topLeft = Offset(w * 0.30f, h * 0.31f), size = Size(w * 0.27f, h * 0.10f))
        drawRect(color = fg, topLeft = Offset(w * 0.30f, h * 0.45f), size = Size(w * 0.18f, h * 0.07f))

        // Inpainted translated overlay block (bottom-right)
        drawRect(color = dark, topLeft = Offset(w * 0.45f, h * 0.54f), size = Size(w * 0.27f, h * 0.17f))
        drawRect(color = fg, topLeft = Offset(w * 0.50f, h * 0.605f), size = Size(w * 0.17f, h * 0.042f))
    }
}

/** Smooth 3-option segmented pill for Standard / Manga / Screen modes. */
@Composable
fun ModeSegmentedPill(
    selected: ScanMode,
    onSelect: (ScanMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TranslateTheme.palette
    val items = ScanMode.entries
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(palette.surfaceMuted)
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / items.size
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(stiffness = 500f, dampingRatio = 0.85f),
            label = "modeThumb",
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.toPx().roundToInt(), 0) }
                .fillMaxHeight()
                .fillMaxWidth(1f / items.size)
                .shadow(elevation = 1.dp, shape = RoundedCornerShape(19.dp))
                .clip(RoundedCornerShape(19.dp))
                .background(palette.surface),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            items.forEach { mode ->
                val isSelected = mode == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) palette.accent else palette.muted,
                    label = "modeTextColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(19.dp))
                        .clickable { onSelect(mode) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = modeLabel(mode),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                    )
                }
            }
        }
    }
}

@Composable
fun modeLabel(mode: ScanMode): String = when (mode) {
    ScanMode.STANDARD -> stringResource(R.string.mode_standard)
    ScanMode.MANGA -> stringResource(R.string.mode_manga)
    ScanMode.SCREEN -> stringResource(R.string.mode_screen)
}

@Composable
fun langDisplayName(lang: LangCode): String = when (lang) {
    LangCode.JA -> stringResource(R.string.lang_ja)
    LangCode.EN -> stringResource(R.string.lang_en)
    LangCode.ID -> stringResource(R.string.lang_id)
    LangCode.KO -> stringResource(R.string.lang_ko)
    LangCode.ZH -> stringResource(R.string.lang_zh)
    LangCode.HI -> stringResource(R.string.lang_hi)
    LangCode.FR -> stringResource(R.string.lang_fr)
    LangCode.DE -> stringResource(R.string.lang_de)
    LangCode.ES -> stringResource(R.string.lang_es)
    LangCode.TH -> stringResource(R.string.lang_th)
    LangCode.VI -> stringResource(R.string.lang_vi)
}

@Composable
fun StatusPill(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
