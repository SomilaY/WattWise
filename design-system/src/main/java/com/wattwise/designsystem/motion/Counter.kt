package com.wattwise.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember

@Composable
fun animateCountAsState(target: Float, durationMillis: Int = 1000): State<Float> {
    val reduceMotion = rememberReduceMotion()
    // Start at 0 (the count-up effect), or straight at the target if motion is reduced.
    val animatable = remember { Animatable(if (reduceMotion) target else 0f) }

    LaunchedEffect(target, reduceMotion) {
        if (reduceMotion) animatable.snapTo(target)
        else animatable.animateTo(target, tween(durationMillis, easing = FastOutSlowInEasing))
    }
    return animatable.asState()
}