package com.monark.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.monark.app.network.BancoMonarkQrRequest
import com.monark.app.network.BancoMonarkQrStatus
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkNavyLight
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkSurface
import com.monark.app.ui.theme.MonarkWarning
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun BancoMonarkMonogram(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(MonarkNavyDark, MonarkNavy)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, MonarkGold)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "BM",
                    color = MonarkGold,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.38f).sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun QrCornerFrame(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MonarkGold.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier.padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
            Canvas(modifier = Modifier.matchParentSize()) {
                val stroke = 3.dp.toPx()
                val cornerLen = 18.dp.toPx()
                val w = size.width
                val h = size.height

                // Esquina superior izquierda
                drawLine(MonarkNavy, Offset(0f, cornerLen), Offset(0f, 0f), stroke, StrokeCap.Round)
                drawLine(MonarkNavy, Offset(0f, 0f), Offset(cornerLen, 0f), stroke, StrokeCap.Round)

                // Esquina superior derecha
                drawLine(MonarkGold, Offset(w - cornerLen, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
                drawLine(MonarkGold, Offset(w, 0f), Offset(w, cornerLen), stroke, StrokeCap.Round)

                // Esquina inferior izquierda
                drawLine(MonarkGold, Offset(0f, h - cornerLen), Offset(0f, h), stroke, StrokeCap.Round)
                drawLine(MonarkGold, Offset(0f, h), Offset(cornerLen, h), stroke, StrokeCap.Round)

                // Esquina inferior derecha
                drawLine(MonarkNavy, Offset(w - cornerLen, h), Offset(w, h), stroke, StrokeCap.Round)
                drawLine(MonarkNavy, Offset(w, h - cornerLen), Offset(w, h), stroke, StrokeCap.Round)
            }
        }
    }
}

private fun formatCountdown(remainingMillis: Long): String {
    val totalSecs = (remainingMillis / 1000L).coerceAtLeast(0L)
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun BancoMonarkPaymentCard(
    qr: BancoMonarkQrRequest?,
    amountBs: Double,
    branchLabel: String? = null,
    status: BancoMonarkQrStatus = BancoMonarkQrStatus.PENDING,
    transactionId: String? = null,
    statusMessage: String? = null,
    isOffline: Boolean = false,
    isCheckingStatus: Boolean = false,
    compact: Boolean = false,
    onRegenerate: () -> Unit,
    onCheckStatus: (() -> Unit)? = null,
    onSimulatePayment: (() -> Unit)? = null,
    onOpenBankApp: (BancoMonarkQrRequest) -> Unit,
    onShareQr: (BancoMonarkQrRequest) -> Unit,
    feedbackMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(qr?.qrId) { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var remainingMillis by remember(qr?.qrId, qr?.expiresAtMillis) {
        mutableLongStateOf(((qr?.expiresAtMillis ?: 0L) - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    LaunchedEffect(qr?.qrId, qr?.expiresAtMillis, status) {
        val currentQr = qr ?: return@LaunchedEffect
        if (status == BancoMonarkQrStatus.PAID || status == BancoMonarkQrStatus.EXPIRED) return@LaunchedEffect
        while (true) {
            val left = (currentQr.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            remainingMillis = left
            if (left <= 0L) break
            delay(1000L)
        }
    }

    val totalValidity = remember(qr?.qrId) {
        val currentQr = qr ?: return@remember 5 * 60 * 1000L
        (currentQr.expiresAtMillis - currentQr.createdAtMillis).coerceAtLeast(1000L)
    }
    val progressFraction = if (qr != null) {
        (remainingMillis.toFloat() / totalValidity.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val isTimerExpired = qr != null && remainingMillis <= 0L && status == BancoMonarkQrStatus.PENDING
    val effectiveStatus = if (isTimerExpired) BancoMonarkQrStatus.EXPIRED else status

    val (pillText, pillBg, pillFg) = when {
        isOffline -> Triple("Sin red", MonarkError, Color.White)
        effectiveStatus == BancoMonarkQrStatus.PAID -> Triple("Pagado", MonarkSuccess, Color.White)
        effectiveStatus == BancoMonarkQrStatus.EXPIRED -> Triple("Expirado", MonarkError, Color.White)
        effectiveStatus == BancoMonarkQrStatus.LOADING -> Triple("Generando...", MonarkGold, MonarkNavyDark)
        effectiveStatus == BancoMonarkQrStatus.ERROR -> Triple("Error", MonarkError, Color.White)
        qr?.isRemote == true -> Triple("API Activa", MonarkSuccess, Color.White)
        else -> Triple("QR Local", Color.White.copy(alpha = 0.18f), Color.White)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, MonarkNavy.copy(alpha = 0.12f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Cabecera oscura con degradado
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(MonarkNavyDark, MonarkNavy, Color(0xFF253252))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = if (compact) 12.dp else 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        BancoMonarkMonogram(size = if (compact) 32.dp else 38.dp)
                        Column {
                            Text(
                                text = "BANCO MONARK",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleSmall,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "QR Simple · BOB",
                                color = MonarkGold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = pillText,
                            color = pillFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Franja de monto y vigencia
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MonarkSurface)
                    .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monto exacto a pagar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = formatBs(amountBs),
                            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MonarkNavy
                        )
                        if (!branchLabel.isNullOrBlank()) {
                            Text(
                                text = branchLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MonarkNavy.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (qr != null && !isOffline && effectiveStatus != BancoMonarkQrStatus.PAID) {
                        val timerColor = when {
                            effectiveStatus == BancoMonarkQrStatus.EXPIRED -> MonarkError
                            remainingMillis < 60_000L -> MonarkWarning
                            else -> MonarkNavy
                        }
                        Surface(
                            color = timerColor.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "Vigencia",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = timerColor
                                )
                                Text(
                                    text = if (effectiveStatus == BancoMonarkQrStatus.EXPIRED) "00:00" else formatCountdown(remainingMillis),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = timerColor,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    }
                }

                if (qr != null && !isOffline && effectiveStatus != BancoMonarkQrStatus.PAID) {
                    val barColor = when {
                        effectiveStatus == BancoMonarkQrStatus.EXPIRED -> MonarkError
                        remainingMillis < 60_000L -> MonarkWarning
                        else -> MonarkGold
                    }
                    LinearProgressIndicator(
                        progress = { if (effectiveStatus == BancoMonarkQrStatus.EXPIRED) 0f else progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = barColor,
                        trackColor = MonarkNavyLight
                    )
                }
            }

            HorizontalDivider(color = MonarkNavy.copy(alpha = 0.08f))

            // Cuerpo QR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (compact) 12.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isOffline -> {
                        Surface(
                            color = MonarkError.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MonarkError.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MonarkError)
                                Column {
                                    Text(
                                        text = "Conexión requerida para QR Banco Monark",
                                        fontWeight = FontWeight.Bold,
                                        color = MonarkError,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "El modo sin conexión solo permite cobros en efectivo. Activa internet para generar el QR.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MonarkNavyDark
                                    )
                                }
                            }
                        }
                    }

                    effectiveStatus == BancoMonarkQrStatus.PAID -> {
                        Surface(
                            color = MonarkSuccess.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MonarkSuccess.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MonarkSuccess,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "Pago verificado por Banco Monark",
                                        fontWeight = FontWeight.Bold,
                                        color = MonarkSuccess,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Transacción: ${transactionId ?: qr?.qrId ?: "Confirmada"}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MonarkNavyDark
                                    )
                                }
                            }
                        }
                    }

                    qr == null || effectiveStatus == BancoMonarkQrStatus.LOADING -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = MonarkNavy, strokeWidth = 3.dp)
                            Text(
                                text = "Generando código QR seguro...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonarkNavy
                            )
                        }
                    }

                    else -> {
                        if (effectiveStatus == BancoMonarkQrStatus.EXPIRED) {
                            Surface(
                                color = MonarkError.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MonarkError.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "QR expirado",
                                        color = MonarkError,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    TextButton(onClick = onRegenerate) {
                                        Text("Generar nuevo QR", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        QrCornerFrame(onClick = { showFullscreen = true }) {
                            QrCodeVisual(
                                data = qr.payload,
                                size = if (compact) 156.dp else 196.dp
                            )
                        }

                        Text(
                            text = "Toca el QR para ampliar en pantalla completa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center
                        )

                        // Referencia QR + Copiar
                        Surface(
                            color = MonarkNavyLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Referencia QR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = qr.qrId,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MonarkNavy,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(qr.qrId))
                                        copied = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    if (copied) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MonarkSuccess,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("¡Copiado!", color = MonarkSuccess, fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("Copiar", color = MonarkNavy, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        if (!qr.fallbackNotice.isNullOrBlank()) {
                            Text(
                                text = qr.fallbackNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MonarkWarning,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank() && !isOffline) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (effectiveStatus == BancoMonarkQrStatus.PAID) MonarkSuccess else MonarkNavy,
                        textAlign = TextAlign.Center
                    )
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Surface(
                        color = MonarkNavyLight,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MonarkNavyDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Zona de acciones
                if (qr != null && !isOffline) {
                    if (effectiveStatus != BancoMonarkQrStatus.PAID && onSimulatePayment != null) {
                        OutlinedButton(
                            onClick = onSimulatePayment,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, MonarkSuccess),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MonarkSuccess)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MonarkSuccess, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("🧪 Simular Pago Exitoso (Modo Demo)", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Button(
                        onClick = { onOpenBankApp(qr) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MonarkNavy,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Abrir App Banco Monark", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFullscreen = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text("Ampliar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        if (qr.isRemote && onCheckStatus != null) {
                            OutlinedButton(
                                onClick = onCheckStatus,
                                enabled = !isCheckingStatus,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                if (isCheckingStatus) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Verificar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onRegenerate,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Nuevo QR", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { onShareQr(qr) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Compartir", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showFullscreen && qr != null) {
        BancoMonarkFullscreenQrDialog(
            qr = qr,
            branchLabel = branchLabel,
            remainingMillis = remainingMillis,
            onDismiss = { showFullscreen = false },
            onOpenBankApp = { onOpenBankApp(qr) }
        )
    }
}

@Composable
fun BancoMonarkFullscreenQrDialog(
    qr: BancoMonarkQrRequest,
    branchLabel: String? = null,
    remainingMillis: Long? = null,
    onDismiss: () -> Unit,
    onOpenBankApp: () -> Unit
) {
    var liveRemaining by remember(qr.qrId, remainingMillis) {
        mutableLongStateOf(remainingMillis ?: (qr.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(qr.qrId) {
        while (true) {
            val left = (qr.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            liveRemaining = left
            if (left <= 0L) break
            delay(1000L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(MonarkNavyDark, MonarkNavy)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BancoMonarkMonogram(size = 36.dp)
                            Column {
                                Text(
                                    text = "BANCO MONARK",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleSmall,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = qr.merchantName,
                                    color = MonarkGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = formatBs(qr.amountBs),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MonarkNavy
                    )
                    if (!branchLabel.isNullOrBlank()) {
                        Text(
                            text = branchLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    QrCornerFrame {
                        QrCodeVisual(data = qr.payload, size = 260.dp)
                    }

                    Surface(
                        color = MonarkNavyLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ref: ${qr.qrId}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MonarkNavy,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Vigencia ${formatCountdown(liveRemaining)}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (liveRemaining < 60_000L) MonarkWarning else MonarkNavy,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cerrar")
                        }
                        Button(
                            onClick = onOpenBankApp,
                            modifier = Modifier.weight(1.4f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy)
                        ) {
                            Text("Abrir App Banco Monark", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BancoMonarkReceiptBadge(
    qrId: String?,
    transactionId: String?,
    modifier: Modifier = Modifier
) {
    if (qrId.isNullOrBlank() && transactionId.isNullOrBlank()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MonarkNavyLight,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MonarkGold.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BancoMonarkMonogram(size = 28.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pago QR · Banco Monark",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MonarkNavy
                )
                if (!qrId.isNullOrBlank()) {
                    Text(
                        text = "Ref QR: $qrId",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonarkNavyDark
                    )
                }
                if (!transactionId.isNullOrBlank()) {
                    Text(
                        text = "Transacción: $transactionId",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonarkSuccess
                    )
                }
            }
        }
    }
}
