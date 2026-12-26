package org.unishiasy.vehiclelog.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.unishiasy.vehiclelog.R

internal const val SPLASH_OVERLAY_TEST_TAG = "farmoon_splash_overlay"
internal const val SPLASH_PROGRESS_TEST_TAG = "farmoon_splash_progress"

private val SplashPillSurface = Color(0xFF121514)
private val SplashPillStrokeLight = Color(0x14000000)
private val SplashPillStrokeDark = Color(0x28FFFFFF)
private val SplashWheelInk = Color(0xFFF2F5F3)
private val SplashGaugeTrack = Color(0xFF3A403D)
private val SplashGaugeAccent = Color(0xFF62DEA8)

private const val GAUGE_START_ANGLE_DEG = 135f
private const val GAUGE_PEAK_ANGLE_DEG = 378f
private const val GAUGE_REST_ANGLE_DEG = 315f
private const val READY_TIMEOUT_MS = 1_400L

/**
 * Full-screen animated launch overlay that hands off seamlessly from the Android 12+ system
 * splash screen. Animates the steering wheel rotation and odometer ignition sweep inside the
 * brand pill while displaying a minimal progress bar until initial vehicle data is ready.
 */
@Composable
internal fun FarmoonSplashOverlay(
    isReady: Boolean,
    darkTheme: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = ValueAnimator.areAnimatorsEnabled(),
) {
    val latestIsReady by rememberUpdatedState(isReady)
    val latestOnFinished by rememberUpdatedState(onFinished)

    val badgeScale = remember { Animatable(if (animationsEnabled) 0.92f else 1f) }
    val wheelRotation = remember { Animatable(if (animationsEnabled) -32f else 0f) }
    val gaugeArcFraction = remember { Animatable(if (animationsEnabled) 0.15f else 1f) }
    val needleAngle = remember { Animatable(if (animationsEnabled) GAUGE_START_ANGLE_DEG else GAUGE_REST_ANGLE_DEG) }
    val brandReveal = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val loadingProgress = remember { Animatable(if (animationsEnabled) 0.08f else 1f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            if (!latestIsReady) {
                withTimeoutOrNull(READY_TIMEOUT_MS) {
                    snapshotFlow { latestIsReady }.first { it }
                }
            }
            latestOnFinished()
            return@LaunchedEffect
        }

        // Phase 1: Entrance + steering wheel turn + odometer ignition sweep + loading ramp
        // All timing uses Compose Animatable delayMillis so Robolectric mainClock settles deterministically.
        coroutineScope {
            launch {
                badgeScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, delayMillis = 120, easing = FastOutSlowInEasing),
                )
            }
            launch {
                wheelRotation.animateTo(
                    targetValue = 18f,
                    animationSpec = tween(durationMillis = 520, delayMillis = 120, easing = FastOutSlowInEasing),
                )
                wheelRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = 200f,
                    ),
                )
            }
            launch {
                gaugeArcFraction.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, delayMillis = 120, easing = FastOutSlowInEasing),
                )
            }
            launch {
                needleAngle.animateTo(
                    targetValue = GAUGE_PEAK_ANGLE_DEG,
                    animationSpec = tween(durationMillis = 540, delayMillis = 120, easing = FastOutSlowInEasing),
                )
                needleAngle.animateTo(
                    targetValue = GAUGE_REST_ANGLE_DEG,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = 200f,
                    ),
                )
            }
            launch {
                brandReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 440, delayMillis = 320, easing = FastOutSlowInEasing),
                )
            }
            launch {
                loadingProgress.animateTo(
                    targetValue = 0.85f,
                    animationSpec = tween(durationMillis = 1050, delayMillis = 120, easing = FastOutSlowInEasing),
                )
            }
        }

        // Phase 2: Wait for real startup readiness (bounded so a stuck load never traps the user)
        if (!latestIsReady) {
            withTimeoutOrNull(READY_TIMEOUT_MS) {
                snapshotFlow { latestIsReady }.first { it }
            }
        }

        // Phase 3: Complete loading bar, brief hold via delayMillis so finished emblem reads clearly, then exit
        loadingProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        )
        coroutineScope {
            launch {
                exitAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 260, delayMillis = 220, easing = FastOutSlowInEasing),
                )
            }
            launch {
                exitScale.animateTo(
                    targetValue = 1.04f,
                    animationSpec = tween(durationMillis = 260, delayMillis = 220, easing = FastOutSlowInEasing),
                )
            }
        }
        latestOnFinished()
    }

    val canvasBackground = MaterialTheme.colorScheme.background
    val accentColor = MaterialTheme.colorScheme.primary
    val loadingLabel = stringResource(R.string.splash_loading)
    val tagline = stringResource(R.string.splash_tagline)
    val pillBorderColor = if (darkTheme) SplashPillStrokeDark else SplashPillStrokeLight

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(SPLASH_OVERLAY_TEST_TAG)
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(canvasBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp, vertical = 28.dp),
    ) {
        // Center brand pill + wordmark + tagline
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Subtle ambient glow behind the pill badge
                Box(
                    modifier = Modifier
                        .size(width = 212.dp, height = 132.dp)
                        .graphicsLayer { alpha = 0.35f + (0.35f * brandReveal.value) }
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (darkTheme) 0.22f else 0.14f),
                                    Color.Transparent,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                AnimatedFarmoonPillBadge(
                    wheelRotationDeg = wheelRotation.value,
                    gaugeArcFraction = gaugeArcFraction.value,
                    needleAngleDeg = needleAngle.value,
                    pillBorderColor = pillBorderColor,
                    modifier = Modifier
                        .size(width = 160.dp, height = 98.dp)
                        .graphicsLayer {
                            scaleX = badgeScale.value
                            scaleY = badgeScale.value
                        },
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = brandReveal.value
                    translationY = (1f - brandReveal.value) * 14f
                },
            ) {
                FarmoonWordmark(
                    fontSize = 26.sp,
                    inkColor = MaterialTheme.colorScheme.onBackground,
                    accentColor = accentColor,
                    isHeading = false,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom minimal loading bar + status caption
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .graphicsLayer { alpha = brandReveal.value }
                .semantics(mergeDescendants = true) {
                    contentDescription = loadingLabel
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MinimalSplashProgressBar(
                progress = loadingProgress.value,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                indicatorColor = accentColor,
                modifier = Modifier
                    .width(136.dp)
                    .height(4.dp)
                    .testTag(SPLASH_PROGRESS_TEST_TAG),
            )
            Text(
                text = loadingLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun AnimatedFarmoonPillBadge(
    wheelRotationDeg: Float,
    gaugeArcFraction: Float,
    needleAngleDeg: Float,
    pillBorderColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cornerRadius = h / 2f

        // Pill capsule background
        drawRoundRect(
            color = SplashPillSurface,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        )
        drawRoundRect(
            color = pillBorderColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.2.dp.toPx()),
        )

        val cy = h * 0.5f
        val leftCx = w * 0.305f
        val rightCx = w * 0.695f
        val r = h * 0.275f
        val rimStroke = r * 0.24f
        val spokeStroke = r * 0.21f
        val hubRadius = r * 0.23f

        // Left: Rotating 3-spoke steering wheel
        rotate(degrees = wheelRotationDeg, pivot = Offset(leftCx, cy)) {
            drawCircle(
                color = SplashWheelInk,
                radius = r,
                center = Offset(leftCx, cy),
                style = Stroke(width = rimStroke),
            )
            drawLine(
                color = SplashWheelInk,
                start = Offset(leftCx - r * 0.86f, cy - r * 0.08f),
                end = Offset(leftCx - r * 0.22f, cy + r * 0.02f),
                strokeWidth = spokeStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = SplashWheelInk,
                start = Offset(leftCx + r * 0.22f, cy + r * 0.02f),
                end = Offset(leftCx + r * 0.86f, cy - r * 0.08f),
                strokeWidth = spokeStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = SplashWheelInk,
                start = Offset(leftCx, cy + r * 0.22f),
                end = Offset(leftCx, cy + r * 0.86f),
                strokeWidth = spokeStroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = SplashGaugeAccent,
                radius = hubRadius,
                center = Offset(leftCx, cy),
            )
        }

        // Right: Odometer gauge with animated arc + ignition-sweep needle
        drawCircle(
            color = SplashGaugeTrack,
            radius = r,
            center = Offset(rightCx, cy),
            style = Stroke(width = rimStroke),
        )
        drawArc(
            color = SplashGaugeAccent,
            startAngle = GAUGE_START_ANGLE_DEG,
            sweepAngle = 270f * gaugeArcFraction.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(rightCx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimStroke, cap = StrokeCap.Round),
        )

        val needleRad = Math.toRadians(needleAngleDeg.toDouble())
        val needleLen = r * 0.66f
        val needleEnd = Offset(
            x = rightCx + (cos(needleRad) * needleLen).toFloat(),
            y = cy + (sin(needleRad) * needleLen).toFloat(),
        )
        drawLine(
            color = SplashWheelInk,
            start = Offset(rightCx, cy),
            end = needleEnd,
            strokeWidth = spokeStroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = SplashGaugeAccent,
            radius = hubRadius,
            center = Offset(rightCx, cy),
        )
    }
}

@Composable
private fun MinimalSplashProgressBar(
    progress: Float,
    trackColor: Color,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier.clip(CircleShape)) {
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
        val fillWidth = (size.width * clamped).coerceAtLeast(size.height)
        drawRoundRect(
            color = indicatorColor,
            topLeft = Offset.Zero,
            size = Size(fillWidth, size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
    }
}
