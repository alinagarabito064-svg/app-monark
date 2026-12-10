package com.monark.app.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monark.app.R
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkRuby
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val SplashCleanBackground = Color(0xFFF7F7F7)
private val SplashMutedText = Color(0xFF7B808E)

@Composable
fun SplashScreen(onContinue: () -> Unit) {
    val scale = remember { Animatable(0.90f) }
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(20f) }
    var navigated by remember { mutableStateOf(false) }

    fun navigateOnce() {
        if (!navigated) {
            navigated = true
            onContinue()
        }
    }

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing)) }
        launch { scale.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing)) }
        launch { offsetY.animateTo(0f, animationSpec = tween(700, easing = FastOutSlowInEasing)) }
        delay(2400L)
        navigateOnce()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "splashMotion")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatOffset"
    )
    val dotPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dotPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashCleanBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { navigateOnce() }
    ) {
        // Contenido superior y central limpio: Logo MONARK fundido + tagline + marca de agua line-art
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .padding(top = 72.dp, bottom = 190.dp)
                .alpha(alpha.value)
                .scale(scale.value)
                .offset { IntOffset(0, offsetY.value.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.monark_logo),
                contentDescription = "MONARK Multitienda de Moda",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .heightIn(max = 175.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Tu estilo, tus puntos y tus envíos en un solo lugar.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
                color = SplashMutedText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Íconos line-art tenues flotantes estilo marca de agua minimalista
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(148.dp)
            ) {
                val navyTint = MonarkNavy.copy(alpha = 0.16f)
                val rubyTint = MonarkRuby.copy(alpha = 0.15f)
                val symbolTint = MonarkNavy.copy(alpha = 0.13f)
                val strokeWidth = 1.4.dp.toPx()

                // 1. Bolsa de compras minimalista (izquierda-arriba)
                drawShoppingBagLineArt(
                    center = Offset(size.width * 0.20f, size.height * 0.28f + floatOffset.dp.toPx()),
                    iconSize = 30.dp.toPx(),
                    color = navyTint,
                    strokeWidth = strokeWidth
                )

                // 2. Etiqueta / diamante de moda (derecha-centro)
                drawFashionTagLineArt(
                    center = Offset(size.width * 0.78f, size.height * 0.44f - (floatOffset * 0.8f).dp.toPx()),
                    iconSize = 28.dp.toPx(),
                    color = rubyTint,
                    strokeWidth = strokeWidth
                )

                // 3. Tarjeta / QR minimalista (abajo-centro)
                drawCardQrLineArt(
                    center = Offset(size.width * 0.48f, size.height * 0.78f + (floatOffset * 0.7f).dp.toPx()),
                    iconSize = 32.dp.toPx(),
                    color = navyTint,
                    strokeWidth = strokeWidth
                )

                // Símbolos geométricos sutiles (+, -, ◇, •)
                drawPlusSymbol(
                    center = Offset(size.width * 0.86f, size.height * 0.18f),
                    arm = 4.5.dp.toPx(),
                    color = symbolTint,
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    color = symbolTint,
                    start = Offset(size.width * 0.50f - 5.dp.toPx(), size.height * 0.14f),
                    end = Offset(size.width * 0.50f + 5.dp.toPx(), size.height * 0.14f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawDiamondSymbol(
                    center = Offset(size.width * 0.47f, size.height * 0.46f),
                    radius = 5.dp.toPx(),
                    color = rubyTint,
                    strokeWidth = 1.2.dp.toPx()
                )
                drawPlusSymbol(
                    center = Offset(size.width * 0.17f, size.height * 0.72f),
                    arm = 4.dp.toPx(),
                    color = symbolTint,
                    strokeWidth = 1.2.dp.toPx()
                )
                drawCircle(
                    color = navyTint,
                    radius = 2.5.dp.toPx(),
                    center = Offset(size.width * 0.66f, size.height * 0.74f)
                )
            }
        }

        // Olas translúcidas superpuestas animadas en la parte inferior
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val w = size.width
            val h = size.height

            val shiftBack = sin(wavePhase) * 18.dp.toPx()
            val shiftMid = sin(wavePhase + 1.4f) * 14.dp.toPx()
            val shiftFront = sin(wavePhase + 2.8f) * 10.dp.toPx()

            // Capa trasera translúcida
            val backPath = Path().apply {
                moveTo(0f, h * 0.34f + shiftBack * 0.25f)
                cubicTo(
                    w * 0.28f, h * 0.12f - shiftBack * 0.35f,
                    w * 0.62f, h * 0.50f + shiftBack * 0.35f,
                    w, h * 0.24f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = backPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        MonarkRuby.copy(alpha = 0.16f),
                        MonarkNavy.copy(alpha = 0.18f)
                    )
                )
            )

            // Capa intermedia translúcida
            val midPath = Path().apply {
                moveTo(0f, h * 0.46f)
                cubicTo(
                    w * 0.32f, h * 0.62f + shiftMid * 0.35f,
                    w * 0.68f, h * 0.22f - shiftMid * 0.35f,
                    w, h * 0.42f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = midPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        MonarkNavy.copy(alpha = 0.42f),
                        MonarkRuby.copy(alpha = 0.40f)
                    )
                )
            )

            // Capa frontal principal (azul marino oscuro -> marino -> rubí)
            val frontPath = Path().apply {
                moveTo(0f, h * 0.56f + shiftFront * 0.2f)
                cubicTo(
                    w * 0.30f, h * 0.36f - shiftFront * 0.3f,
                    w * 0.72f, h * 0.68f + shiftFront * 0.3f,
                    w, h * 0.48f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = frontPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(MonarkNavyDark, MonarkNavy, MonarkRuby)
                )
            )
        }

        // 3 puntitos discretos sobre la ola frontal
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeIndex = dotPulse.toInt().coerceIn(0, 2)
            repeat(3) { idx ->
                val isHighlighted = idx == activeIndex
                Box(
                    modifier = Modifier
                        .size(if (isHighlighted) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isHighlighted) MonarkGold else Color.White.copy(alpha = 0.55f)
                        )
                )
            }
        }
    }
}

private fun DrawScope.drawShoppingBagLineArt(
    center: Offset,
    iconSize: Float,
    color: Color,
    strokeWidth: Float
) {
    val bodyW = iconSize * 0.86f
    val bodyH = iconSize * 0.72f
    val left = center.x - bodyW / 2f
    val top = center.y - bodyH / 2f + iconSize * 0.12f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    val handlePath = Path().apply {
        moveTo(center.x - bodyW * 0.24f, top)
        cubicTo(
            center.x - bodyW * 0.24f, top - iconSize * 0.28f,
            center.x + bodyW * 0.24f, top - iconSize * 0.28f,
            center.x + bodyW * 0.24f, top
        )
    }
    drawPath(
        path = handlePath,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFashionTagLineArt(
    center: Offset,
    iconSize: Float,
    color: Color,
    strokeWidth: Float
) {
    val half = iconSize * 0.45f
    val tagPath = Path().apply {
        moveTo(center.x - half * 0.2f, center.y - half)
        lineTo(center.x + half * 0.9f, center.y - half * 0.9f)
        lineTo(center.x + half * 0.8f, center.y + half * 0.2f)
        lineTo(center.x - half * 0.1f, center.y + half)
        lineTo(center.x - half, center.y + half * 0.1f)
        close()
    }
    drawPath(
        path = tagPath,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawCircle(
        color = color,
        radius = strokeWidth * 1.15f,
        center = Offset(center.x + half * 0.45f, center.y - half * 0.45f),
        style = Stroke(width = strokeWidth * 0.85f)
    )
}

private fun DrawScope.drawCardQrLineArt(
    center: Offset,
    iconSize: Float,
    color: Color,
    strokeWidth: Float
) {
    val w = iconSize * 1.05f
    val h = iconSize * 0.72f
    val left = center.x - w / 2f
    val top = center.y - h / 2f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawLine(
        color = color,
        start = Offset(left, top + h * 0.34f),
        end = Offset(left + w, top + h * 0.34f),
        strokeWidth = strokeWidth
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(left + w * 0.14f, top + h * 0.54f),
        size = Size(w * 0.22f, h * 0.22f),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        style = Stroke(width = strokeWidth * 0.85f)
    )
}

private fun DrawScope.drawPlusSymbol(
    center: Offset,
    arm: Float,
    color: Color,
    strokeWidth: Float
) {
    drawLine(
        color = color,
        start = Offset(center.x - arm, center.y),
        end = Offset(center.x + arm, center.y),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - arm),
        end = Offset(center.x, center.y + arm),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawDiamondSymbol(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float
) {
    val diamond = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(
        path = diamond,
        color = color,
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
    )
}
