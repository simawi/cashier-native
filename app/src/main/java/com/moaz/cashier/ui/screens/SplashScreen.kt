package com.moaz.cashier.ui.screens

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.moaz.cashier.R
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.tr
import kotlinx.coroutines.delay

/**
 * Branded splash (v1.10.13): the official CASHIER logo — exactly as the
 * owner sent it, never redesigned — springs in over a black brand
 * gradient with a cyan glow and a shine sweep, the name letters fade in
 * one by one, then the splash fades away to the auth/dashboard screen
 * that was already composing underneath, so it never delays real
 * loading. Tap anywhere to skip. If the system animator scale is off
 * (reduced motion), everything appears at once and the splash leaves
 * quickly.
 *
 * [restoreLightSystemBars] is the light-icon setting of the app theme,
 * restored when the splash leaves; while it shows, system bar icons are
 * light so they read on the black background in both themes.
 */
@Composable
fun SplashScreen(
    restoreLightSystemBars: Boolean,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val animationsEnabled = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    }

    val view = LocalView.current
    DisposableEffect(view, restoreLightSystemBars) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let {
            WindowCompat.getInsetsController(it, view)
        }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = restoreLightSystemBars
            controller?.isAppearanceLightNavigationBars = restoreLightSystemBars
        }
    }

    var started by remember { mutableStateOf(!animationsEnabled) }
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }
    LaunchedEffect(Unit) {
        started = true
        delay(if (animationsEnabled) 1500L else 450L)
        finish()
    }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.78f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splashLogoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "splashLogoAlpha"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "splashGlowAlpha"
    )
    val shineProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = 950,
            delayMillis = 350,
            easing = FastOutSlowInEasing
        ),
        label = "splashShine"
    )
    val taglineAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 500, delayMillis = 650),
        label = "splashTaglineAlpha"
    )
    val barProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = 1150,
            delayMillis = 250,
            easing = FastOutSlowInEasing
        ),
        label = "splashBarProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black,
                        MzColors.PrimaryDark,
                        Color.Black
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { finish() },
        contentAlignment = Alignment.Center
    ) {
        // Sizes derive from the window so short landscape heights
        // and narrow foldables never clip the logo/name column.
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
        val glowSize = minOf(
            330.dp, maxWidth - 24.dp, maxHeight * 0.52f
        ).coerceAtLeast(180.dp)
        val logoWidth = minOf(
            250.dp, maxWidth - 88.dp
        ).coerceAtLeast(150.dp)
        val compactSplash = maxHeight < 520.dp
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Cyan swoosh glow breathing in behind the logo plate.
                Box(
                    modifier = Modifier
                        .size(glowSize)
                        .graphicsLayer {
                            alpha = glowAlpha
                            val glowScale = 0.88f + 0.12f * glowAlpha
                            scaleX = glowScale
                            scaleY = glowScale
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MzColors.Cyan.copy(alpha = 0.34f),
                                    MzColors.Accent.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                // Official logo plate, exact artwork as sent.
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = logoAlpha
                            scaleX = logoScale
                            scaleY = logoScale
                            translationY = (1f - logoAlpha) * 36f
                        }
                        .shadow(
                            elevation = 18.dp,
                            shape = RoundedCornerShape(30.dp),
                            clip = false
                        )
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.Black)
                        .border(
                            width = 1.dp,
                            color = MzColors.Cyan.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(30.dp)
                        )
                        .padding(horizontal = 28.dp, vertical = 18.dp)
                ) {
                    Image(
                        painter = painterResource(
                            R.drawable.file_000000007d488211985af202f3499654
                        ),
                        contentDescription = tr("شعار CASHIER"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.width(logoWidth)
                    )
                    // Shine sweep crossing the plate once.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(30.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (-340 + 680 * shineProgress).dp)
                                .width(90.dp)
                                .fillMaxHeight()
                                .graphicsLayer { rotationZ = 18f }
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.26f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            Spacer(
                modifier = Modifier.height(
                    if (compactSplash) 14.dp else 34.dp
                )
            )

            // App name, letters fading in one by one. Force LTR:
            // in the Arabic (RTL) layout the Row would lay the
            // letter children right-to-left and show REIHSAC.
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                "CASHIER".forEachIndexed { index, letter ->
                    val letterAlpha by animateFloatAsState(
                        targetValue = if (started) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = 380,
                            delayMillis = 450 + index * 70
                        ),
                        label = "splashLetter$index"
                    )
                    Text(
                        text = letter.toString(),
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = letterAlpha
                            translationY = (1f - letterAlpha) * 16f
                        }
                    )
                }
            }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = tr("إدارة محلك باحتراف"),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 15.sp,
                modifier = Modifier.graphicsLayer { alpha = taglineAlpha }
            )

            Spacer(
                modifier = Modifier.height(
                    if (compactSplash) 16.dp else 36.dp
                )
            )

            // Thin brand progress line filling while the splash plays.
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(MzColors.Accent, MzColors.Cyan)
                            )
                        )
                )
            }
        }

        }
        Text(
            text = tr("جارٍ تجهيز CASHIER…"),
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .graphicsLayer { alpha = taglineAlpha }
        )
    }
}
