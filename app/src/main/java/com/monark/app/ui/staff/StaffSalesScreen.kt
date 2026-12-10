package com.monark.app.ui.staff

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.PaymentMethod
import com.monark.app.data.model.Reservation
import com.monark.app.data.model.SaleOrder
import com.monark.app.data.model.Subrole
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.network.BancoMonarkClient
import com.monark.app.network.BancoMonarkQrRequest
import com.monark.app.network.BancoMonarkQrStatus
import com.monark.app.ui.components.BancoMonarkPaymentCard
import com.monark.app.ui.components.MonarkOsmMapView
import com.monark.app.ui.components.ReceiptDialog
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.components.openExternalMapDirections
import com.monark.app.ui.components.openWhatsAppWithText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffReservationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return
    val locationId = currentUser.assignedLocationId ?: "SUC_CENTRAL"

    val visibleReservations = remember(state.reservations, currentUser) {
        if (currentUser.hasSubrole(Subrole.VENDEDOR) && !currentUser.canSeeAllLocations()) {
            state.reservations.filter {
                it.sellerId == currentUser.id || (it.sellerId == null && it.locationId == currentUser.assignedLocationId)
            }
        } else {
            state.reservations
        }
    }

    var showCreate by remember { mutableStateOf(false) }
    var selectedCustomerId by remember(state.customers) { mutableStateOf(state.customers.firstOrNull()?.id ?: "") }
    var selectedVariantId by remember(state.variants) { mutableStateOf(state.variants.firstOrNull()?.id ?: "") }
    var depositText by remember { mutableStateOf("100") }
    var completeTarget by remember { mutableStateOf<Reservation?>(null) }
    var completePayment by remember { mutableStateOf(PaymentMethod.EFECTIVO) }
    var completedOrder by remember { mutableStateOf<SaleOrder?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val isOffline by repo.isOfflineMode.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var resQr by remember { mutableStateOf<BancoMonarkQrRequest?>(null) }
    var resQrRefreshKey by remember { mutableIntStateOf(0) }
    var resQrStatus by remember { mutableStateOf(BancoMonarkQrStatus.PENDING) }
    var resBankTxId by remember { mutableStateOf<String?>(null) }
    var isCheckingResQr by remember { mutableStateOf(false) }
    var resBankFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(completeTarget, completePayment, resQrRefreshKey, isOffline) {
        val target = completeTarget
        if (target != null && completePayment == PaymentMethod.QR_BANCO_MONARK && !isOffline) {
            resQrStatus = BancoMonarkQrStatus.LOADING
            resBankTxId = null
            resBankFeedback = null
            resQr = BancoMonarkClient.createDynamicQr(
                context = context,
                amountBs = target.remainingBs,
                reference = "RES-${target.id}",
                branchId = target.locationId
            )
            resQrStatus = BancoMonarkQrStatus.PENDING
        } else {
            resQr = null
            resBankTxId = null
            resBankFeedback = null
        }
    }

    LaunchedEffect(resQr, completeTarget, completePayment, isOffline) {
        val qr = resQr ?: return@LaunchedEffect
        if (completeTarget == null || completePayment != PaymentMethod.QR_BANCO_MONARK || !qr.isRemote || isOffline) {
            return@LaunchedEffect
        }
        while (resQrStatus == BancoMonarkQrStatus.PENDING) {
            delay(3000L)
            val status = BancoMonarkClient.checkQrStatus(context, qr.qrId)
            if (status?.status.equals("PAGADO", ignoreCase = true)) {
                resQrStatus = BancoMonarkQrStatus.PAID
                resBankTxId = status?.transactionId
                resBankFeedback = "Pago QR confirmado por Banco Monark"
                break
            } else if (status?.status.equals("EXPIRADO", ignoreCase = true)) {
                resQrStatus = BancoMonarkQrStatus.EXPIRED
                resBankFeedback = "QR expirado; toca 'Nuevo QR' para regenerar."
                break
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Reservas (7 días)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreate = !showCreate }) {
                        Icon(Icons.Default.Add, contentDescription = "Nueva reserva")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "RF-14 / RN-11: Las reservas bloquean el producto por 7 días con abono y no generan comisión al vendedor.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )

            if (showCreate) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nueva Reserva en ${repo.locationName(locationId)}", fontWeight = FontWeight.Bold)
                        Text("Cliente:", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.customers.take(5).forEach { c ->
                                FilterChip(selected = selectedCustomerId == c.id, onClick = { selectedCustomerId = c.id }, label = { Text(c.name) })
                            }
                        }
                        Text("Producto:", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.variants.take(8).forEach { v ->
                                val p = state.products.firstOrNull { it.id == v.productId }
                                FilterChip(
                                    selected = selectedVariantId == v.id,
                                    onClick = { selectedVariantId = v.id },
                                    label = { Text("${p?.name?.take(14) ?: v.sku} (${v.size})") }
                                )
                            }
                        }
                        val selectedVar = state.variants.firstOrNull { it.id == selectedVariantId }
                        val selectedProd = selectedVar?.let { v -> state.products.firstOrNull { it.id == v.productId } }
                        selectedProd?.imageUrls?.firstOrNull()?.let { imgUrl ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = selectedProd.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Column {
                                    Text(selectedProd.name, fontWeight = FontWeight.SemiBold)
                                    Text("${selectedVar.label()} · ${formatBs(selectedProd.salePriceBs)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = depositText,
                            onValueChange = { depositText = it },
                            label = { Text("Abono inicial (Bs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val dep = depositText.toDoubleOrNull() ?: 0.0
                                repo.createReservation(selectedCustomerId, locationId, selectedVariantId, dep).fold(
                                    onSuccess = {
                                        feedback = "Reserva ${it.id} creada. Vence en 7 días."
                                        showCreate = false
                                    },
                                    onFailure = { feedback = it.message }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Confirmar Reserva")
                        }
                    }
                }
            }

            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleReservations, key = { it.id }) { res ->
                    val fallbackImg = remember(res.variantId, state.variants, state.products) {
                        val v = state.variants.firstOrNull { it.id == res.variantId }
                        v?.let { state.products.firstOrNull { p -> p.id == it.productId }?.imageUrls?.firstOrNull() }
                    }
                    val imageUrl = res.productImageUrl.ifBlank { fallbackImg.orEmpty() }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = imageUrl,
                                        contentDescription = res.productName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${res.productName} (${res.variantLabel})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            text = if (res.status == "Activa") "${res.daysRemaining}d rest." else res.status,
                                            color = when {
                                                res.status != "Activa" -> MonarkSuccess
                                                res.daysRemaining <= 2 -> MonarkWarning
                                                else -> MonarkNavy
                                            }
                                        )
                                    }
                                    Text("Cliente: ${res.customerName} · ${repo.locationName(res.locationId)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Total: ${formatBs(res.totalBs)} · Abono: ${formatBs(res.depositBs)} · Saldo: ${formatBs(res.remainingBs)}", fontWeight = FontWeight.Medium)
                                }
                            }
                            if (res.status == "Activa") {
                                OutlinedButton(onClick = { completeTarget = res }) {
                                    Text("Cobrar saldo y entregar (${formatBs(res.remainingBs)})")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    completeTarget?.let { res ->
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            title = { Text("Completar Reserva ${res.id}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${res.productName} (${res.variantLabel})")
                    Text("Saldo a cobrar: ${formatBs(res.remainingBs)}", fontWeight = FontWeight.Bold, color = MonarkNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = completePayment == PaymentMethod.EFECTIVO,
                            onClick = { completePayment = PaymentMethod.EFECTIVO },
                            label = { Text("Efectivo") }
                        )
                        FilterChip(
                            selected = completePayment == PaymentMethod.QR_BANCO_MONARK,
                            onClick = { completePayment = PaymentMethod.QR_BANCO_MONARK },
                            label = { Text("QR Banco Monark") }
                        )
                    }
                    if (completePayment == PaymentMethod.QR_BANCO_MONARK) {
                        BancoMonarkPaymentCard(
                            qr = resQr,
                            amountBs = res.remainingBs,
                            branchLabel = repo.locationName(res.locationId),
                            status = resQrStatus,
                            transactionId = resBankTxId,
                            isOffline = isOffline,
                            isCheckingStatus = isCheckingResQr,
                            compact = true,
                            onRegenerate = { resQrRefreshKey++ },
                            onCheckStatus = if (resQr?.isRemote == true) {
                                {
                                    val qr = resQr ?: return@BancoMonarkPaymentCard
                                    isCheckingResQr = true
                                    coroutineScope.launch {
                                        val status = BancoMonarkClient.checkQrStatus(context, qr.qrId)
                                        isCheckingResQr = false
                                        when {
                                            status?.status.equals("PAGADO", ignoreCase = true) -> {
                                                resQrStatus = BancoMonarkQrStatus.PAID
                                                resBankTxId = status?.transactionId
                                                resBankFeedback = "Pago confirmado (${status?.transactionId ?: qr.qrId})"
                                            }
                                            status?.status.equals("EXPIRADO", ignoreCase = true) -> {
                                                resQrStatus = BancoMonarkQrStatus.EXPIRED
                                                resBankFeedback = "QR expirado; genera uno nuevo."
                                            }
                                            status != null -> {
                                                resBankFeedback = "Estado actual: ${status.status}"
                                            }
                                            else -> {
                                                resBankFeedback = "No se pudo consultar el estado."
                                            }
                                        }
                                    }
                                }
                            } else null,
                            onOpenBankApp = { qr ->
                                val opened = BancoMonarkClient.openBancoMonarkApp(context, qr)
                                resBankFeedback = if (opened) null else "App Banco Monark no instalada; escanea el QR."
                            },
                            onShareQr = { qr ->
                                BancoMonarkClient.shareQrDetails(context, qr)
                            },
                            feedbackMessage = resBankFeedback
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repo.completeReservation(
                            reservationId = res.id,
                            paymentMethod = completePayment,
                            qrId = if (completePayment == PaymentMethod.QR_BANCO_MONARK) resQr?.qrId else null,
                            bankTransactionId = if (completePayment == PaymentMethod.QR_BANCO_MONARK) resBankTxId else null
                        ).fold(
                            onSuccess = { order ->
                                feedback = "Reserva completada: ${order.receiptNumber}"
                                completeTarget = null
                                completedOrder = order
                            },
                            onFailure = {
                                feedback = it.message
                                completeTarget = null
                            }
                        )
                    },
                    enabled = completePayment != PaymentMethod.QR_BANCO_MONARK || !isOffline
                ) { Text("Cobrar Saldo") }
            },
            dismissButton = {
                TextButton(onClick = { completeTarget = null }) { Text("Cancelar") }
            }
        )
    }

    completedOrder?.let { order ->
        ReceiptDialog(
            order = order,
            locationName = repo.locationName(order.locationId),
            onDismiss = { completedOrder = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffCustomersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()

    var query by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("1998-06-15") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val filtered = remember(state.customers, query) { repo.findCustomerByCardOrQuery(query) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Clientes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = !showAdd }) {
                        Icon(Icons.Default.Add, contentDescription = "Registrar cliente")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showAdd) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Registro voluntario de cliente (RF-13 / RN-12)", fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre completo") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono / WhatsApp") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = birthDate, onValueChange = { birthDate = it }, label = { Text("Cumpleaños (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                repo.registerCustomerByStaff(name, email, phone, birthDate).fold(
                                    onSuccess = {
                                        feedback = "Cliente ${it.name} registrado (${it.digitalCardCode})"
                                        name = ""; email = ""; phone = ""
                                        showAdd = false
                                    },
                                    onFailure = { feedback = it.message }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar Cliente")
                        }
                    }
                }
            }

            feedback?.let { Text(it, color = MonarkSuccess, fontWeight = FontWeight.SemiBold) }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar por nombre, correo o tarjeta") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { c ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.Bold)
                                Text("${c.email} · ${c.phone}", style = MaterialTheme.typography.bodySmall)
                                Text("Tarjeta: ${c.digitalCardCode} · ${c.pointsBalance} pts", style = MaterialTheme.typography.labelSmall)
                            }
                            if (c.isVip) StatusPill("VIP", MonarkGold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffCommissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()

    val mySales = remember(state.orders, user) {
        state.orders.filter { it.sellerId == user?.id }
    }
    val validSales = mySales.filter { it.status != "Anulado" }
    val totalSold = validSales.sumOf { it.totalBs }
    val totalCommission = totalSold * 0.03 // Sección 10.1: 3% sobre ventas pagadas

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mis Comisiones (3%)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MonarkNavy)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("Comisión acumulada del periodo (3%)", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f))
                    Text(formatBs(totalCommission), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MonarkGold)
                    Text("Sobre ${formatBs(totalSold)} en ${validSales.size} venta(s) pagada(s)", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Regla RN-11: Las reservas no generan comisión. Devoluciones/anulaciones se descuentan.", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                }
            }

            Text("Detalle por venta", fontWeight = FontWeight.Bold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mySales, key = { it.id }) { order ->
                    val isAnnulled = order.status == "Anulado"
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(order.receiptNumber, fontWeight = FontWeight.Bold)
                                Text("${order.createdAt} · Venta: ${formatBs(order.totalBs)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = if (isAnnulled) "-${formatBs(order.totalBs * 0.03)}" else "+${formatBs(order.totalBs * 0.03)}",
                                color = if (isAnnulled) MonarkError else MonarkSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffGoalsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()

    val goal = (user?.monthlyGoalBs ?: 15000.0).coerceAtLeast(1.0)
    val achieved = state.orders
        .filter { it.sellerId == user?.id && it.status != "Anulado" }
        .sumOf { it.totalBs }
    val pct = ((achieved / goal) * 100).toInt()
    val progress = (achieved / goal).toFloat().coerceIn(0f, 1f)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mis Metas") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Meta mensual asignada", fontWeight = FontWeight.Bold)
                        StatusPill(
                            text = when {
                                pct >= 100 -> "¡META ALCANZADA!"
                                pct >= 80 -> "Cerca de la meta"
                                else -> "$pct% completado"
                            },
                            color = if (pct >= 100) MonarkSuccess else if (pct >= 80) MonarkAccent else MonarkNavy
                        )
                    }
                    Text("${formatBs(achieved)} / ${formatBs(goal)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MonarkNavy)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(10.dp))
                    Text("Las metas mensuales son fijadas por la Dueña (RF-16 / Sección 10.1).", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffMySalesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var selectedOrder by remember { mutableStateOf<SaleOrder?>(null) }
    var annulTarget by remember { mutableStateOf<SaleOrder?>(null) }
    var annulReason by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val isManagerOrOwner = currentUser.hasSubrole(Subrole.DUENA) ||
        currentUser.hasSubrole(Subrole.GERENTE_GENERAL) ||
        currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL)

    val mySales = remember(state.orders, currentUser) {
        if (isManagerOrOwner) {
            state.orders.filter { o ->
                currentUser.canSeeAllLocations() || o.locationId == currentUser.assignedLocationId
            }
        } else {
            state.orders.filter { it.sellerId == currentUser.id || it.cashierId == currentUser.id }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (currentUser.hasSubrole(Subrole.CAJERO)) "Mis Ventas del Turno" else "Mis Ventas") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "RN-02 / RF-11: Sin costos ni márgenes visibles. Puedes emitir comprobante o solicitar cambio/anulación con motivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            if (mySales.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No registras ventas propias aún")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(mySales, key = { it.id }) { order ->
                        Card(onClick = { selectedOrder = order }, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${order.receiptType.label} ${order.receiptNumber}", fontWeight = FontWeight.Bold)
                                        Text("${order.customerName} · ${order.createdAt}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(formatBs(order.totalBs), fontWeight = FontWeight.Bold, color = MonarkNavy)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(order.status, if (order.status == "Anulado") MonarkError else MonarkSuccess)
                                    if (order.status != "Anulado" && (currentUser.hasSubrole(Subrole.CAJERO) || isManagerOrOwner)) {
                                        TextButton(onClick = {
                                            annulReason = ""
                                            annulTarget = order
                                        }) {
                                            Text("Solicitar anulación / cambio", color = MonarkError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedOrder?.let { order ->
        ReceiptDialog(
            order = order,
            locationName = repo.locationName(order.locationId),
            onDismiss = { selectedOrder = null }
        )
    }

    annulTarget?.let { order ->
        AlertDialog(
            onDismissRequest = { annulTarget = null },
            title = { Text("Solicitar anulación / devolución") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Comprobante: ${order.receiptNumber} (${formatBs(order.totalBs)})", style = MaterialTheme.typography.bodySmall)
                    Text("La solicitud quedará pendiente hasta que la autorice el Gerente o la Dueña (RF-11).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = annulReason,
                        onValueChange = { annulReason = it },
                        label = { Text("Motivo obligatorio (cambio, falla, error)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repo.requestOrderAnnulment(order.id, annulReason).fold(
                            onSuccess = {
                                feedback = "Solicitud enviada a autorización (${it.id})"
                                annulTarget = null
                            },
                            onFailure = {
                                feedback = it.message
                                annulTarget = null
                            }
                        )
                    },
                    enabled = annulReason.isNotBlank()
                ) { Text("Enviar Solicitud") }
            },
            dismissButton = {
                TextButton(onClick = { annulTarget = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffDeliveryOrdersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }
    var filterType by remember { mutableStateOf<DeliveryType?>(null) }

    val onlineOrders = remember(state.orders, currentUser, filterType) {
        state.orders.filter { o ->
            o.isOnlineOrder &&
                (currentUser.canSeeAllLocations() || o.locationId == currentUser.assignedLocationId) &&
                (filterType == null || o.deliveryType == filterType)
        }
    }

    var selectedOrderId by remember(onlineOrders) {
        mutableStateOf(
            onlineOrders.firstOrNull { it.deliveryType == DeliveryType.ENVIO_DOMICILIO }?.id
                ?: onlineOrders.firstOrNull()?.id
        )
    }
    val selectedOrder = onlineOrders.firstOrNull { it.id == selectedOrderId }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Pedidos Online y Envíos") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("Todos") })
                FilterChip(selected = filterType == DeliveryType.ENVIO_DOMICILIO, onClick = { filterType = DeliveryType.ENVIO_DOMICILIO }, label = { Text("Envío a domicilio") })
                FilterChip(selected = filterType == DeliveryType.RECOJO_SUCURSAL, onClick = { filterType = DeliveryType.RECOJO_SUCURSAL }, label = { Text("Recojo en sucursal") })
            }

            if (selectedOrder != null && selectedOrder.deliveryLat != null && selectedOrder.deliveryLng != null) {
                val originBranch = branches.firstOrNull { it.id == selectedOrder.locationId }
                MonarkOsmMapView(
                    branches = branches,
                    focusedBranch = originBranch,
                    deliveryLat = selectedOrder.deliveryLat,
                    deliveryLng = selectedOrder.deliveryLng,
                    allowPinSelection = false,
                    height = 210.dp
                )
            }

            feedback?.let { Text(it, color = MonarkSuccess, fontWeight = FontWeight.SemiBold) }

            if (onlineOrders.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No hay pedidos online en este alcance")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(onlineOrders, key = { it.id }) { order ->
                        val isSelected = order.id == selectedOrder?.id
                        val customer = state.customers.firstOrNull { it.id == order.customerId }
                        Card(
                            onClick = { selectedOrderId = order.id },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${order.receiptNumber} · ${order.customerName}", fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        text = order.status,
                                        color = if (order.status == "Entregado") MonarkSuccess else MonarkWarning
                                    )
                                }
                                Text("${order.deliveryType.label} · ${repo.locationName(order.locationId)}", style = MaterialTheme.typography.bodySmall)
                                if (!order.deliveryAddress.isNullOrBlank()) {
                                    Text(
                                        "Dirección: ${order.deliveryAddress} (${String.format(Locale.US, "%.1f", order.deliveryDistanceKm)} km)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text("Total: ${formatBs(order.totalBs)} · ${order.createdAt}", fontWeight = FontWeight.Medium)

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (order.deliveryLat != null && order.deliveryLng != null) {
                                        OutlinedButton(onClick = {
                                            openExternalMapDirections(
                                                context,
                                                order.deliveryLat,
                                                order.deliveryLng,
                                                order.deliveryAddress ?: order.customerName
                                            )
                                        }) {
                                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Abrir ruta")
                                        }
                                    }
                                    if (customer != null) {
                                        OutlinedButton(onClick = {
                                            openWhatsAppWithText(
                                                context,
                                                customer.phone,
                                                "Hola ${customer.name}, tu pedido Monark ${order.receiptNumber} está: ${order.status}."
                                            )
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("WhatsApp")
                                        }
                                    }
                                    if (order.deliveryType == DeliveryType.ENVIO_DOMICILIO && order.status == "Listo para envío") {
                                        Button(onClick = {
                                            repo.updateOrderStatus(order.id, "En camino").onSuccess {
                                                feedback = "${order.receiptNumber} marcado En camino"
                                            }
                                        }) { Text("Marcar En camino") }
                                    }
                                    if (order.status != "Entregado" && order.status != "Anulado") {
                                        Button(onClick = {
                                            repo.updateOrderStatus(order.id, "Entregado").onSuccess {
                                                feedback = "${order.receiptNumber} marcado Entregado"
                                            }
                                        }) { Text("Marcar Entregado") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
