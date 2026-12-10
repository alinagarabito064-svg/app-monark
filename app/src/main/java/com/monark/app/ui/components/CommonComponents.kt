package com.monark.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.SaleOrder
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun formatBs(amount: Double): String = String.format(Locale.US, "%.2f Bs", amount)

fun openWhatsAppWithText(context: Context, phone: String? = null, message: String) {
    val cleanPhone = phone?.filter { it.isDigit() } ?: ""
    val encoded = URLEncoder.encode(message, "UTF-8")
    val url = if (cleanPhone.isNotEmpty()) {
        "https://wa.me/$cleanPhone?text=$encoded"
    } else {
        "https://wa.me/?text=$encoded"
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}

fun buildReceiptText(order: SaleOrder, locationName: String): String = buildString {
    appendLine("MONARK - ${order.receiptType.label}")
    appendLine("Nro: ${order.receiptNumber}")
    appendLine("Sucursal: $locationName")
    appendLine("Fecha: ${order.createdAt}")
    appendLine("Cliente: ${order.customerName}")
    appendLine("Entrega: ${order.deliveryType.label}")
    if (order.deliveryType == DeliveryType.ENVIO_DOMICILIO && !order.deliveryAddress.isNullOrBlank()) {
        appendLine("Dirección: ${order.deliveryAddress}")
        appendLine("Envío (${String.format(Locale.US, "%.1f", order.deliveryDistanceKm)} km): ${formatBs(order.deliveryFeeBs)}")
    }
    appendLine("-----------------------------")
    order.items.forEach {
        appendLine("${it.quantity}x ${it.productName} (${it.variantLabel}) - ${formatBs(it.unitPriceBs * it.quantity)}")
    }
    appendLine("-----------------------------")
    if (order.discountBs > 0) appendLine("Descuento: -${formatBs(order.discountBs)}")
    if (order.pointsDiscountBs > 0) appendLine("Canje (${order.pointsUsed} pts): -${formatBs(order.pointsDiscountBs)}")
    if (order.deliveryFeeBs > 0) appendLine("Costo envío: ${formatBs(order.deliveryFeeBs)}")
    appendLine("TOTAL: ${formatBs(order.totalBs)}")
    appendLine("Pago: ${order.paymentMethod.label}")
    val bankRef = order.bankTransactionId ?: order.qrId
    if (!bankRef.isNullOrBlank()) appendLine("Banco Monark Ref: $bankRef")
    if (order.changeBs > 0) appendLine("Cambio: ${formatBs(order.changeBs)}")
    appendLine("Estado: ${order.status}")
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OfflineBanner(
    isOffline: Boolean,
    pendingCount: Int,
    onClick: () -> Unit
) {
    if (!isOffline && pendingCount == 0) return
    val bgColor = if (isOffline) MonarkWarning else MonarkNavy
    Surface(
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOffline) {
                        "Modo sin conexión (RNF-05) · $pendingCount pendiente(s)"
                    } else {
                        "Conectado · $pendingCount operación(es) por sincronizar"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "Ver cola",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun generateQrBitmap(data: String, pxSize: Int = 512): Bitmap? = try {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    val matrix = QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, pxSize, pxSize, hints)
    val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until matrix.width) {
        for (y in 0 until matrix.height) {
            bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    bmp
} catch (_: Exception) {
    null
}

private fun generateCode128Bitmap(code: String, width: Int = 640, height: Int = 140): Bitmap? = try {
    val matrix = Code128Writer().encode(code, BarcodeFormat.CODE_128, width, height)
    val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until matrix.width) {
        for (y in 0 until matrix.height) {
            bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    bmp
} catch (_: Exception) {
    try {
        val fallback = MultiFormatWriter().encode(code, BarcodeFormat.CODE_39, width, height)
        val bmp = Bitmap.createBitmap(fallback.width, fallback.height, Bitmap.Config.ARGB_8888)
        for (x in 0 until fallback.width) {
            for (y in 0 until fallback.height) {
                bmp.setPixel(x, y, if (fallback[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
fun QrCodeVisual(
    data: String,
    size: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val qrBitmap = remember(data) { generateQrBitmap(data) }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Código QR",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = data,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black
                )
            }
        }
    }
}

@Composable
fun BarcodeVisual(
    code: String,
    modifier: Modifier = Modifier
) {
    val barBitmap = remember(code) { generateCode128Bitmap(code) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(Color.White, RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (barBitmap != null) {
            Image(
                bitmap = barBitmap.asImageBitmap(),
                contentDescription = "Código de barras $code",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.labelMedium,
            color = Color.Black
        )
    }
}

@Composable
fun ReceiptDialog(
    order: SaleOrder,
    locationName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${order.receiptType.label} · ${order.receiptNumber}", fontWeight = FontWeight.Bold)
                Text(locationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fecha: ${order.createdAt}", style = MaterialTheme.typography.bodySmall)
                Text("Cliente: ${order.customerName}", style = MaterialTheme.typography.bodySmall)
                if (order.sellerName != null) {
                    Text("Vendedor: ${order.sellerName}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Entrega: ${order.deliveryType.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                if (order.deliveryType == DeliveryType.ENVIO_DOMICILIO && !order.deliveryAddress.isNullOrBlank()) {
                    Text("Dirección: ${order.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Distancia: ${String.format(Locale.US, "%.1f", order.deliveryDistanceKm)} km · Envío: ${formatBs(order.deliveryFeeBs)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                order.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${item.quantity}x ${item.productName} (${item.variantLabel})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(formatBs(item.unitPriceBs * item.quantity), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                if (order.discountBs > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Descuento:", style = MaterialTheme.typography.bodySmall)
                        Text("-${formatBs(order.discountBs)}", style = MaterialTheme.typography.bodySmall, color = MonarkSuccess)
                    }
                }
                if (order.pointsDiscountBs > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Canje (${order.pointsUsed} pts):", style = MaterialTheme.typography.bodySmall)
                        Text("-${formatBs(order.pointsDiscountBs)}", style = MaterialTheme.typography.bodySmall, color = MonarkSuccess)
                    }
                }
                if (order.deliveryFeeBs > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Costo de envío:", style = MaterialTheme.typography.bodySmall)
                        Text(formatBs(order.deliveryFeeBs), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TOTAL:", fontWeight = FontWeight.Bold)
                    Text(formatBs(order.totalBs), fontWeight = FontWeight.Bold, color = MonarkNavy)
                }
                Text("Pago: ${order.paymentMethod.label}", style = MaterialTheme.typography.bodySmall)
                if (!order.qrId.isNullOrBlank() || !order.bankTransactionId.isNullOrBlank()) {
                    BancoMonarkReceiptBadge(
                        qrId = order.qrId,
                        transactionId = order.bankTransactionId
                    )
                }
                if (order.changeBs > 0) {
                    Text("Cambio devuelto: ${formatBs(order.changeBs)}", style = MaterialTheme.typography.bodySmall)
                }
                if (order.createdOffline) {
                    StatusPill("Generado sin conexión (pendiente de sincronizar)", MonarkWarning)
                }
                if (order.deliveryLat != null && order.deliveryLng != null) {
                    OutlinedButton(
                        onClick = {
                            openExternalMapDirections(
                                context,
                                order.deliveryLat,
                                order.deliveryLng,
                                order.deliveryAddress ?: "Entrega ${order.receiptNumber}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver ruta en Mapa")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                openWhatsAppWithText(context, message = buildReceiptText(order, locationName))
            }) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Enviar WhatsApp")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun PasswordEyeIcon(
    visible: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()

        val eyePath = Path().apply {
            moveTo(w * 0.08f, h * 0.50f)
            quadraticBezierTo(w * 0.50f, h * 0.14f, w * 0.92f, h * 0.50f)
            quadraticBezierTo(w * 0.50f, h * 0.86f, w * 0.08f, h * 0.50f)
            close()
        }
        drawPath(
            path = eyePath,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawCircle(
            color = tint,
            radius = w * 0.14f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = stroke)
        )
        if (!visible) {
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.16f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null
) {
    var passwordVisible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        isError = isError,
        supportingText = supportingText,
        leadingIcon = leadingIcon,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                PasswordEyeIcon(
                    visible = passwordVisible,
                    tint = if (passwordVisible) MonarkNavy else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthDatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    label: String = "Fecha de nacimiento",
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }

    val utcFormatter = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
    }

    val initialMillis = remember(value) {
        val parsed = value.trim().takeIf { it.isNotEmpty() }?.let { raw ->
            runCatching { utcFormatter.parse(raw)?.time }.getOrNull()
        }
        parsed ?: runCatching { utcFormatter.parse("1997-12-15")?.time }.getOrNull()
    }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("AAAA-MM-DD") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = {
                IconButton(onClick = { showPicker = true }) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "Elegir fecha en calendario",
                        tint = MonarkNavy
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true }
        )
    }

    if (showPicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(utcFormatter.format(Date(millis)))
                        }
                        showPicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
