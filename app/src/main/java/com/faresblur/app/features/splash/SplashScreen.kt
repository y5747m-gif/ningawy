package com.faresblur.app.features.splash

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import kotlinx.coroutines.delay

/**
 * Splash: the FARES BLUR shield drawn procedurally (no bitmap assets) with a
 * scanning blue pulse. Purely decorative, and it never blocks longer than the
 * animation itself needs.
 */
@Composable
fun SplashScreen(strings: FaresStrings, onFinished: () -> Unit) {
    val palette = faresPalette
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "pulse",
    )

    var entered by remember { mutableStateOf(false) }
    val entrance by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = tween(650),
        label = "splashIn",
    )

    LaunchedEffect(Unit) {
        entered = true
        delay(1250)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.16f), palette.background),
                    center = Offset.Unspecified,
                    radius = 900f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = entrance
                scaleY = entrance
                alpha = entrance.coerceIn(0f, 1f)
            },
        ) {
            Canvas(modifier = Modifier.size(132.dp)) {
                val w = size.width
                val h = size.height
                val stroke = w * 0.035f
                val shield = Path().apply {
                    moveTo(w / 2f, h * 0.06f)
                    lineTo(w * 0.88f, h * 0.20f)
                    lineTo(w * 0.88f, h * 0.52f)
                    quadraticBezierTo(w * 0.88f, h * 0.86f, w / 2f, h * 0.96f)
                    quadraticBezierTo(w * 0.12f, h * 0.86f, w * 0.12f, h * 0.52f)
                    lineTo(w * 0.12f, h * 0.20f)
                    close()
                }
                drawPath(
                    path = shield,
                    brush = Brush.verticalGradient(listOf(palette.accent.copy(alpha = 0.35f), Color.Transparent)),
                )
                drawPath(
                    path = shield,
                    color = palette.accentSecondary.copy(alpha = 0.35f + 0.65f * pulse),
                    style = Stroke(width = stroke),
                )
                // eye
                val eye = Path().apply {
                    moveTo(w * 0.30f, h * 0.47f)
                    quadraticBezierTo(w / 2f, h * 0.30f, w * 0.70f, h * 0.47f)
                    quadraticBezierTo(w / 2f, h * 0.64f, w * 0.30f, h * 0.47f)
                }
                drawPath(eye, palette.textPrimary, style = Stroke(width = stroke * 0.8f))
                drawCircle(
                    color = palette.accent,
                    radius = w * 0.055f,
                    center = Offset(w / 2f, h * 0.47f),
                )
                // scanning line
                val scanY = h * (0.60f + 0.20f * pulse)
                drawLine(
                    color = palette.accentSecondary.copy(alpha = 0.55f),
                    start = Offset(w * 0.24f, scanY),
                    end = Offset(w * 0.76f, scanY),
                    strokeWidth = stroke * 0.5f,
                )
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
