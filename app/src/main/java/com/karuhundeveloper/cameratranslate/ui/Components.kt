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
 * Dribbble-inspired anti-slop brand mark:
 * Deep obsidian lens squircle, subtle optical depth ring, opposing Acid Volt + white
 * aperture arcs (live scan & swap motion), crisp geometric "A" glyph, and a central
 * live laser scanline slicing down into translated bars.
 */
@Composable
fun CameraTranslateMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val volt = Color(0xFFC8F135)
        val white = Color(0xFFFAFAF8)
        val obsidian = Color(0xFF101114)
        val ringBg = Color(0xFF1A1D23)

        // Matte obsidian squircle base
        drawRoundRect(
            color = obsidian,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
        )

        // Subtle inner lens depth circle
        drawCircle(
            color = ringBg,
            radius = w * 0.36f,
            center = Offset(w * 0.5f, h * 0.5f),
        )

        // Thin hairline rim so the mark separates cleanly on dark backgrounds
        drawRoundRect(
            color = Color(0x28FFFFFF),
            topLeft = Offset(w * 0.01f, w * 0.01f),
            size = Size(w * 0.98f, h * 0.98f),
            cornerRadius = CornerRadius(w * 0.235f, w * 0.235f),
            style = Stroke(width = maxOf(1f, w * 0.018f)),
        )

        // Dual opposing aperture arcs (top-left Acid Volt, bottom-right crisp white)
        val arcPad = w * 0.20f
        val arcSize = Size(w - arcPad * 2f, h - arcPad * 2f)
        val arcStroke = Stroke(width = w * 0.062f, cap = StrokeCap.Round)
        drawArc(
            color = volt,
            startAngle = 192f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(arcPad, arcPad),
            size = arcSize,
            style = arcStroke,
        )
        drawArc(
            color = white,
            startAngle = 12f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(arcPad, arcPad),
            size = arcSize,
            style = arcStroke,
        )

        // Subtle directional tick at top of Acid Volt arc
        val arrow = Path().apply {
            moveTo(w * 0.59f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.23f)
            lineTo(w * 0.58f, h * 0.275f)
        }
        drawPath(
            path = arrow,
            color = volt,
            style = Stroke(width = w * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Geometric "A" source glyph above the laser scanline
        val aOuter = Path().apply {
            moveTo(w * 0.44f, h * 0.305f)
            lineTo(w * 0.535f, h * 0.305f)
            lineTo(w * 0.64f, h * 0.535f)
            lineTo(w * 0.56f, h * 0.535f)
            lineTo(w * 0.532f, h * 0.472f)
            lineTo(w * 0.432f, h * 0.472f)
            lineTo(w * 0.405f, h * 0.535f)
            lineTo(w * 0.33f, h * 0.535f)
            close()
        }
        drawPath(path = aOuter, color = white)

        val aHole = Path().apply {
            moveTo(w * 0.484f, h * 0.37f)
            lineTo(w * 0.448f, h * 0.435f)
            lineTo(w * 0.518f, h * 0.435f)
            close()
        }
        drawPath(path = aHole, color = ringBg)

        // Central Acid Volt laser scanline (live OCR -> translate)
        drawRoundRect(
            color = volt,
            topLeft = Offset(w * 0.22f, h * 0.545f),
            size = Size(w * 0.56f, h * 0.06f),
            cornerRadius = CornerRadius(h * 0.03f, h * 0.03f),
        )

        // Translated output bars beneath the scanline
        drawRoundRect(
            color = volt,
            topLeft = Offset(w * 0.35f, h * 0.648f),
            size = Size(w * 0.30f, h * 0.052f),
            cornerRadius = CornerRadius(h * 0.026f, h * 0.026f),
        )
        drawRoundRect(
            color = white,
            topLeft = Offset(w * 0.415f, h * 0.728f),
            size = Size(w * 0.17f, h * 0.044f),
            cornerRadius = CornerRadius(h * 0.022f, h * 0.022f),
        )
    }
}

/** Smooth 3-option segmented pill for Standard / Manga / Screen modes. */
@Composable
fun ModeSegmentedPill(
    selected: ScanMode,
    onSelect: (ScanMode) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
) {
    val palette = TranslateTheme.palette
    val items = ScanMode.entries
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)

    val trackBg = if (darkSurface) Color(0xFF1A1D22) else palette.surfaceMuted
    val thumbBg = if (darkSurface) Color(0xFF2B2F37) else palette.surface
    val activeText = if (darkSurface) Color(0xFFC8F135) else palette.accentText
    val inactiveText = if (darkSurface) Color(0xFF9EA2AB) else palette.muted

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(trackBg)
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
                .shadow(elevation = if (darkSurface) 0.dp else 1.dp, shape = RoundedCornerShape(19.dp))
                .clip(RoundedCornerShape(19.dp))
                .background(thumbBg),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            items.forEach { mode ->
                val isSelected = mode == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) activeText else inactiveText,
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
