package com.wattwise.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.motion.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class WelcomePageData(
    val title: String,
    val body: String,
    val illustrationDescription: String,   // read aloud by TalkBack
)

private val welcomePages = listOf(
    WelcomePageData(
        title = "Understand Your Electricity",
        body = "See where your power goes, what it costs, and how your usage changes day to day.",
        illustrationDescription = "Illustration of a dashboard with a bar chart of daily electricity use",
    ),
    WelcomePageData(
        title = "Predict Your Usage",
        body = "WattWise learns from your readings and estimates when your units will run out. We always show what is measured and what is estimated.",
        illustrationDescription = "Illustration of a forecast line, solid for measured data and dashed for estimated data",
    ),
    WelcomePageData(
        title = "Save Money & Stay Prepared",
        body = "Know roughly how many days you have left, spot costly habits, and top up before the lights go out.",
        illustrationDescription = "Illustration of a countdown ring showing days of electricity remaining",
    ),
)

@Composable
fun WelcomeScreen(onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { welcomePages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == welcomePages.lastIndex

    EnergyBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()      // keeps content clear of status/navigation bars
                .padding(24.dp),
        ) {
            // Skip button (hidden on the last page, but the space is kept so nothing jumps)
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End) {
                if (!isLastPage) {
                    TextButton(onClick = onFinished, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Skip", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                WelcomePageContent(
                    index = index,
                    // Motion-based transition: the page shrinks and fades as it swipes away.
                    // Reading pagerState inside graphicsLayer {} avoids recomposing every frame.
                    modifier = Modifier.graphicsLayer {
                        val offset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction)
                            .absoluteValue.coerceIn(0f, 1f)
                        alpha = 1f - offset * 0.6f
                        scaleX = 1f - offset * 0.08f
                        scaleY = 1f - offset * 0.08f
                    },
                )
            }

            PageIndicator(
                pageCount = welcomePages.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 24.dp),
            )

            PremiumButton(
                text = if (isLastPage) "Get started" else "Next",
                onClick = {
                    if (isLastPage) onFinished()
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WelcomePageContent(index: Int, modifier: Modifier = Modifier) {
    val data = welcomePages[index]

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlassCard(Modifier.fillMaxWidth().height(260.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = data.illustrationDescription },
                contentAlignment = Alignment.Center,
            ) {
                when (index) {
                    0 -> DashboardIllustration(Modifier.fillMaxSize().padding(8.dp))
                    1 -> ForecastIllustration(Modifier.fillMaxSize().padding(8.dp))
                    else -> CountdownIllustration()
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        Text(data.title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(data.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// The selected dot stretches into a pill; colors cross-fade.
@Composable
private fun PageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics { contentDescription = "Page ${currentPage + 1} of $pageCount" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(pageCount) { i ->
            val selected = i == currentPage
            val width = animateDpAsState(if (selected) 28.dp else 8.dp, label = "dotWidth")
            val color = animateColorAsState(
                if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                label = "dotColor",
            )
            Box(Modifier.height(8.dp).width(width.value).clip(CircleShape).background(color.value))
        }
    }
}

// ---------------------------------------------------------------
// Illustrations. Each one "grows in" the first time it appears
// (or just appears instantly if reduced motion is on).
// ---------------------------------------------------------------
@Composable
private fun rememberEntrance(): Animatable<Float, AnimationVector1D> {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) progress.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    return progress
}

@Composable
private fun DashboardIllustration(modifier: Modifier = Modifier) {
    val progress = rememberEntrance()
    val blue = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val heights = remember { listOf(0.35f, 0.55f, 0.42f, 0.8f, 0.6f, 0.95f, 0.5f) }

    Canvas(modifier) {
        val barWidth = size.width / (heights.size * 2f)
        heights.forEachIndexed { i, h ->
            val barHeight = size.height * h * progress.value      // bars rise as progress goes 0 -> 1
            val x = barWidth * (i * 2 + 0.5f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(cyan, blue), startY = size.height - barHeight, endY = size.height),
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

@Composable
private fun ForecastIllustration(modifier: Modifier = Modifier) {
    val progress = rememberEntrance()
    val blue = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val ys = remember { listOf(0.75f, 0.6f, 0.68f, 0.5f, 0.55f, 0.4f, 0.45f, 0.3f, 0.35f, 0.22f) }
    val splitIndex = 5     // points 0..5 are "measured", 5..9 are "estimated"

    Canvas(modifier) {
        fun point(i: Int, yOffset: Float = 0f) =
            Offset(size.width * i / (ys.size - 1), size.height * (ys[i] + yOffset))

        // Reveal left-to-right as progress grows
        clipRect(left = 0f, top = 0f, right = size.width * progress.value, bottom = size.height) {

            // Solid line = measured
            val measured = Path().apply {
                moveTo(point(0).x, point(0).y)
                for (i in 1..splitIndex) lineTo(point(i).x, point(i).y)
            }
            drawPath(measured, blue, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))

            // Soft band that widens = growing uncertainty
            val band = Path().apply {
                moveTo(point(splitIndex).x, point(splitIndex).y)
                for (i in splitIndex + 1 until ys.size) {
                    val spread = 0.04f * (i - splitIndex)
                    lineTo(point(i, -spread).x, point(i, -spread).y)
                }
                for (i in ys.size - 1 downTo splitIndex + 1) {
                    val spread = 0.04f * (i - splitIndex)
                    lineTo(point(i, spread).x, point(i, spread).y)
                }
                close()
            }
            drawPath(band, cyan.copy(alpha = 0.15f))

            // Dashed line = estimated
            val estimated = Path().apply {
                moveTo(point(splitIndex).x, point(splitIndex).y)
                for (i in splitIndex + 1 until ys.size) lineTo(point(i).x, point(i).y)
            }
            drawPath(
                estimated, cyan,
                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
            )

            // "Now" marker where measured turns into estimated
            drawCircle(cyan, radius = 7.dp.toPx(), center = point(splitIndex))
        }
    }
}

@Composable
private fun CountdownIllustration() {
    val progress = rememberEntrance()
    val blue = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(190.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                brush = Brush.sweepGradient(listOf(blue, cyan, blue), center = center),
                startAngle = -90f,
                sweepAngle = 360f * 0.7f * progress.value,     // ring fills to 70%
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("15", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface)
            Text("days (example)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}