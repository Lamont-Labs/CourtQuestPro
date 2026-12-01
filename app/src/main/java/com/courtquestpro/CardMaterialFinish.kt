package com.courtquestpro

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.abs

/** Keeps edge reflections on the card frame and follows the player's horizontal drag. */
@Composable
internal fun CardMaterialFinish(style: PlayerCardStyle, tilt: State<Float>) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val w = size.width
        val h = size.height
        val colors = when (style) {
            PlayerCardStyle.HOLOGRAPHIC -> listOf(Color.Cyan, Color(0xFFB197FF), Color.White, Color(0xFF9AEBDB))
            PlayerCardStyle.CLASSIC -> listOf(Color(0xFFB98A41), Color(0xFFFFE8B8), Color.White)
            PlayerCardStyle.BATTLE -> listOf(Color(0xFFFF5B0A), Color(0xFF28D6DE), Color(0xFFEC56AC))
            PlayerCardStyle.OBSIDIAN -> listOf(Color(0xFFFFD36C), Color.White, Color(0xFF704515))
            PlayerCardStyle.PLAYBOOK -> listOf(Color(0xFF43A5FF), Color.White, Color(0xFFFF5B0A))
        }
        val leftRail = Path().apply {
            moveTo(w * .025f, h * .02f)
            lineTo(w * .12f, h * .045f)
            lineTo(w * .07f, h * .79f)
            lineTo(w * .025f, h * .84f)
            close()
        }
        val rightRail = Path().apply {
            moveTo(w * .91f, h * .10f)
            lineTo(w * .98f, h * .04f)
            lineTo(w * .98f, h * .84f)
            lineTo(w * .93f, h * .78f)
            close()
        }
        onDrawBehind {
            val lean = (tilt.value / 12f).coerceIn(-1f, 1f)
            val light = .06f + .13f * abs(lean)
            val gradient = Brush.linearGradient(
                colors.map { it.copy(alpha = light) },
                start = Offset(w * lean * .32f, 0f),
                end = Offset(w * (1f + lean * .32f), h * .60f)
            )
            drawPath(leftRail, gradient)
            drawPath(rightRail, gradient)
        }
    })
}
