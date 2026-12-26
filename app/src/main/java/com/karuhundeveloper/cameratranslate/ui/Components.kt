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
 * Clean standalone brand mark inspired by sibling app TeddyGuard's silhouette simplicity:
 * a single plump Acid Volt camera-bubble (no outer cage box) with a small rangefinder
 * viewfinder bump, bottom-left speech tail, crisp white iris ring, obsidian pupil, and sparkle.
 */
@Composable
fun CameraTranslateMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 108f
        val sy = h / 108f
        val s = minOf(sx, sy)

        val volt = Color(0xFFC8F135)
        val ink = Color(0xFF101114)
        val lensWhite = Color(0xFFFAFAF8)

        // Subtle rounded viewfinder prism bump on top (vintage compact camera silhouette)
        drawRoundRect(
            color = volt,
            topLeft = Offset(38f * sx, 16f * sy),
            size = Size(32f * sx, 18f * sy),
            cornerRadius = CornerRadius(7f * s, 7f * s),
        )

        // Tiny shutter pill on top-right
        drawRoundRect(
            color = ink,
            topLeft = Offset(74f * sx, 21f * sy),
            size = Size(10f * sx, 6f * sy),
            cornerRadius = CornerRadius(3f * s, 3f * s),
        )

        // Main plump speech-bubble camera body
        drawRoundRect(
            color = volt,
            topLeft = Offset(14f * sx, 26f * sy),
            size = Size(80f * sx, 56f * sy),
            cornerRadius = CornerRadius(24f * s, 24f * s),
        )

        // Soft bottom-left speech bubble tail
        val tail = Path().apply {
            moveTo(28f * sx, 76f * sy)
            lineTo(20f * sx, 94f * sy)
            lineTo(44f * sx, 80f * sy)
            close()
        }
        drawPath(path = tail, color = volt)

        // Crisp subtle ink outline around body + bump for extra pop on light stone paper
        drawRoundRect(
            color = Color(0x1F101114),
            topLeft = Offset(14f * sx, 26f * sy),
            size = Size(80f * sx, 56f * sy),
            cornerRadius = CornerRadius(24f * s, 24f * s),
            style = Stroke(width = 1.6f * s),
        )

        // Big friendly optical lens ring (centered)
        val cx = 54f * sx
        val cy = 54f * sy
        drawCircle(color = lensWhite, radius = 19.5f * s, center = Offset(cx, cy))
        drawCircle(color = ink, radius = 11.5f * s, center = Offset(cx, cy))

        // Tiny crisp sparkle glint inside lens pupil
        drawCircle(
            color = lensWhite,
            radius = 3.6f * s,
            center = Offset(58.5f * sx, 49.2f * sy),
        )

        // Clean minimal side viewfinder dot
        drawCircle(
            color = ink,
            radius = 3.0f * s,
            center = Offset(26.5f * sx, 38.5f * sy),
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
