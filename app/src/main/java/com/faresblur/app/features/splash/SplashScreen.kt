package com.faresblur.app.features.splash

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faresblur.app.R
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import kotlinx.coroutines.delay

/**
 * Splash: the FARES BLUR brand mark (the glowing winged "F" from
 * `res/drawable-nodpi/logo_splash.png`, generated from
 * `assets/brand/logo-source.jpg` by tools/generate_brand_assets.py) with a
 * gentle breathing pulse. Purely decorative, and it never blocks longer
 * than the animation itself needs.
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
                    colors = listOf(palette.accentDeep.copy(alpha = 0.35f), palette.background),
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
            Image(
                painter = painterResource(R.drawable.logo_splash),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(210.dp)
                    .height(175.dp)
                    .graphicsLayer { alpha = 0.82f + 0.18f * pulse },
            )
            Spacer(Modifier.height(22.dp))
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
