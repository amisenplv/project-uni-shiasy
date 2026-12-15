package org.unishiasy.vehiclelog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.theme.OxaniumBrandFontFamily

/**
 * Farmoon brand wordmark in Oxanium Bold where the two "o" letters are rendered as a
 * minimalist steering wheel and an odometer gauge. Always laid out LTR even inside RTL screens.
 */
@Composable
internal fun FarmoonWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 23.sp,
    inkColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isHeading: Boolean = true,
) {
    val accessibleLabel = stringResource(R.string.app_name)
    val density = LocalDensity.current
    val glyphSize: Dp = with(density) { (fontSize * 0.69f).toDp() }
    val glyphTopOffset: Dp = with(density) { (fontSize * 0.09f).toDp() }
    val wordStyle = TextStyle(
        fontFamily = OxaniumBrandFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = fontSize * 1.1f,
        letterSpacing = (-0.3).sp,
        color = inkColor,
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.semantics(mergeDescendants = true) {
                contentDescription = accessibleLabel
                if (isHeading) heading()
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(text = "Farm", style = wordStyle, maxLines = 1)
            SteeringWheelGlyph(
                inkColor = inkColor,
                accentColor = accentColor,
                modifier = Modifier
                    .padding(top = glyphTopOffset)
                    .size(glyphSize),
            )
            OdometerGaugeGlyph(
                inkColor = inkColor,
                accentColor = accentColor,
                modifier = Modifier
                    .padding(top = glyphTopOffset)
                    .size(glyphSize),
            )
            Text(text = "n", style = wordStyle, maxLines = 1)
        }
    }
}

@Composable
private fun SteeringWheelGlyph(
    inkColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.375f
        val rimStroke = size.minDimension * 0.115f
        val spokeStroke = size.minDimension * 0.098f

        drawCircle(
            color = inkColor,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = rimStroke),
        )
        // Left, right, and lower steering spokes
        drawLine(
            color = inkColor,
            start = Offset(cx - r * 0.88f, cy - r * 0.08f),
            end = Offset(cx - r * 0.20f, cy + r * 0.02f),
            strokeWidth = spokeStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = inkColor,
            start = Offset(cx + r * 0.20f, cy + r * 0.02f),
            end = Offset(cx + r * 0.88f, cy - r * 0.08f),
            strokeWidth = spokeStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = inkColor,
            start = Offset(cx, cy + r * 0.20f),
            end = Offset(cx, cy + r * 0.88f),
            strokeWidth = spokeStroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = accentColor,
            radius = r * 0.21f,
            center = Offset(cx, cy),
        )
    }
}

@Composable
private fun OdometerGaugeGlyph(
    inkColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.375f
        val rimStroke = size.minDimension * 0.115f
        val needleStroke = size.minDimension * 0.092f

        drawCircle(
            color = inkColor.copy(alpha = 0.28f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = rimStroke),
        )
        drawArc(
            color = accentColor,
            startAngle = 135f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimStroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = inkColor,
            start = Offset(cx, cy),
            end = Offset(cx + r * 0.48f, cy - r * 0.48f),
            strokeWidth = needleStroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = accentColor,
            radius = r * 0.20f,
            center = Offset(cx, cy),
        )
    }
}
