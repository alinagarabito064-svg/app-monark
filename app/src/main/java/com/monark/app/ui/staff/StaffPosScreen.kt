package com.monark.app.ui.staff

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.monark.app.data.model.*
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.network.BancoMonarkClient
import com.monark.app.network.BancoMonarkQrRequest
import com.monark.app.network.BancoMonarkQrStatus
import com.monark.app.ui.components.*
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashRegisterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    val openSession = state.cashSessions.firstOrNull { it.cashierId == currentUser.id && it.isOpen }
    val movements = remember(state.cashMovements, openSession) {
        if (openSession != null) state.cashMovements.filter { it.sessionId == openSession.id } else emptyList()
    }

    var openingAmountText by remember { mutableStateOf("500") }
    var movType by remember { mutableStateOf("EGRESO") }
    var movAmountText by remember { mutableStateOf("") }
    var movReason by remember { mutableStateOf("") }
    var countedCashText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Caja y Arqueo") },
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
            if (openSession == null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Apertura de Caja (RF-12)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Sucursal: ${repo.locationName(currentUser.assignedLocationId ?: "SUC_CENTRAL")}")
                        Text("Regla 10.1: Solo puedes tener una caja abierta a la vez.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = openingAmountText,
                            onValueChange = { openingAmountText = it },
                            label = { Text("Monto inicial (Bs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val amount = openingAmountText.toDoubleOrNull() ?: -1.0
                                if (amount < 0) {
                                    isError = true
                                    feedback = "Ingresa un monto inicial válido"
                                } else {
                                    repo.openCashSession(amount).fold(
                                        onSuccess = {
                                            isError = false
                                            feedback = "Caja abierta con ${formatBs(amount)}"
                                        },
                                        onFailure = {
                                            isError = true
                                            feedback = it.message
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Abrir Caja")
                        }
                    }
                }
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Turno abierto", fontWeight = FontWeight.Bold)
                            StatusPill("ACTIVA", MonarkSuccess)
                        }
                        Text("Apertura: ${openSession.openedAt}", style = MaterialTheme.typography.bodySmall)
                        Text("Monto inicial: ${formatBs(openSession.openingAmountBs)}")
                        Text("Ventas en efectivo: ${formatBs(openSession.cashSalesBs)}")
                        Text("Ventas QR: ${formatBs(openSession.qrSalesBs)}")
                        Text("Ingresos: ${formatBs(openSession.cashInBs)} · Egresos: ${formatBs(openSession.cashOutBs)}")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Efectivo esperado en caja: ${formatBs(openSession.expectedCashBs())}",
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavy
                        )
                    }
                }

                // Movimientos de caja
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Registrar Movimiento de Caja", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = movType == "INGRESO", onClick = { movType = "INGRESO" }, label = { Text("Ingreso") })
                            FilterChip(selected = movType == "EGRESO", onClick = { movType = "EGRESO" }, label = { Text("Egreso") })
                        }
                        OutlinedTextField(
                            value = movAmountText,
                            onValueChange = { movAmountText = it },
                            label = { Text("Monto (Bs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = movReason,
                            onValueChange = { movReason = it },
                            label = { Text("Motivo obligatorio") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val amt = movAmountText.toDoubleOrNull() ?: 0.0
                                repo.registerCashMovement(openSession.id, movType, amt, movReason).fold(
                                    onSuccess = {
                                        isError = false
                                        feedback = "Movimiento registrado"
                                        movAmountText = ""
                                        movReason = ""
                                    },
                                    onFailure = {
                                        isError = true
                                        feedback = it.message
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Registrar Movimiento")
                        }
                    }
                }

                if (movements.isNotEmpty()) {
                    Text("Movimientos del turno", fontWeight = FontWeight.Bold)
                    movements.forEach { m ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${m.type}: ${m.reason}", fontWeight = FontWeight.Medium)
                                Text(m.createdAt, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = (if (m.type == "INGRESO") "+" else "-") + formatBs(m.amountBs),
                                color = if (m.type == "INGRESO") MonarkSuccess else MonarkError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider()
                    }
                }

                // Cierre y arqueo
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Cierre de Caja y Arqueo", fontWeight = FontWeight.Bold)
                        Text("Si la diferencia supera 100 Bs se enviará alerta automática a Gerencia y Dueñas.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = countedCashText,
                            onValueChange = { countedCashText = it },
                            label = { Text("Efectivo contado físicamente (Bs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val counted = countedCashText.toDoubleOrNull()
                                if (counted == null || counted < 0) {
                                    isError = true
                                    feedback = "Ingresa el monto contado"
                                } else {
                                    repo.closeCashSession(openSession.id, counted).fold(
                                        onSuccess = { closed ->
                                            isError = false
                                            feedback = "Caja cerrada. Diferencia: ${formatBs(closed.differenceBs ?: 0.0)}"
                                            countedCashText = ""
                                        },
                                        onFailure = {
                                            isError = true
                                            feedback = it.message
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MonarkError),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cerrar Caja y Conciliar")
                        }
                    }
                }
            }

            feedback?.let {
                Text(it, color = if (isError) MonarkError else MonarkSuccess, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPosScreen(
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val isOffline by repo.isOfflineMode.collectAsState()
    val currentUser = user ?: return

    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }
    var locationId by remember(currentUser) {
        mutableStateOf(
            if (currentUser.assignedLocationId != null && currentUser.assignedLocationId != "DEP_CENTRAL")
                currentUser.assignedLocationId!! else "SUC_CENTRAL"
        )
    }

    var searchQuery by remember { mutableStateOf("") }
    var posCart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var selectedCustomer by remember { mutableStateOf<CustomerProfile?>(null) }
    var customerQuery by remember { mutableStateOf("") }
    var showCustomerDialog by remember { mutableStateOf(false) }

    val sellers = remember(state.users) { state.users.filter { it.hasSubrole(Subrole.VENDEDOR) } }
    var selectedSellerId by remember(currentUser) {
        mutableStateOf(if (currentUser.hasSubrole(Subrole.VENDEDOR)) currentUser.id else sellers.firstOrNull()?.id)
    }

    var manualDiscountText by remember { mutableStateOf("0") }
    var pointsToRedeemText by remember { mutableStateOf("0") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.EFECTIVO) }
    var cashReceivedText by remember { mutableStateOf("") }
    var qrAmountText by remember { mutableStateOf("") }
    var receiptType by remember { mutableStateOf(ReceiptType.TICKET) }

    val coroutineScope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var generatedOrder by remember { mutableStateOf<SaleOrder?>(null) }
    var activePosQr by remember { mutableStateOf<BancoMonarkQrRequest?>(null) }
    var posQrRefreshKey by remember { mutableIntStateOf(0) }
    var posQrStatus by remember { mutableStateOf(BancoMonarkQrStatus.PENDING) }
    var posBankTransactionId by remember { mutableStateOf<String?>(null) }
    var isCheckingPosQr by remember { mutableStateOf(false) }
    var posBankFeedback by remember { mutableStateOf<String?>(null) }

    val cashierNeedsBox = currentUser.hasSubrole(Subrole.CAJERO) &&
        !currentUser.canSeeAllLocations() &&
        !currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL) &&
        repo.getOpenSessionForCashier(currentUser.id) == null

    // Manejar código escaneado por cámara (producto o tarjeta digital del cliente)
    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            val foundProduct = repo.findVariantByCode(scannedCode)
            if (foundProduct != null) {
                val (prod, variant) = foundProduct
                val existing = posCart.find { it.variant.id == variant.id }
                posCart = if (existing != null) {
                    posCart.map { if (it.variant.id == variant.id) it.copy(quantity = it.quantity + 1) else it }
                } else {
                    posCart + CartItem(prod, variant, 1)
                }
                isError = false
                message = "Escaneado: ${prod.name} (${variant.label()})"
            } else {
                val cust = state.customers.firstOrNull { it.digitalCardCode.equals(scannedCode.trim(), ignoreCase = true) }
                if (cust != null) {
                    selectedCustomer = cust
                    isError = false
                    message = "Cliente asociado: ${cust.name} (${cust.pointsBalance} pts)"
                } else {
                    isError = true
                    message = "Código no reconocido: $scannedCode"
                }
            }
            onConsumeScannedCode()
        }
    }

    val subtotal = posCart.sumOf {
        val factor = if (it.product.promoDiscountPercent > 0) 1.0 - it.product.promoDiscountPercent / 100.0 else 1.0
        it.product.salePriceBs * factor * it.quantity
    }
    val discountPct = manualDiscountText.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val afterManual = subtotal * (1.0 - discountPct / 100.0)
    val ptsUsed = pointsToRedeemText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val ptsDiscount = (ptsUsed / 100) * 10.0
    val totalToPay = (afterManual - ptsDiscount).coerceAtLeast(0.0)

    LaunchedEffect(paymentMethod, totalToPay, qrAmountText, locationId, posQrRefreshKey, isOffline) {
        if (!isOffline && (paymentMethod == PaymentMethod.QR_BANCO_MONARK || paymentMethod == PaymentMethod.COMBINADO) && totalToPay > 0) {
            if (paymentMethod == PaymentMethod.COMBINADO) {
                delay(300L)
            }
            val qrAmt = if (paymentMethod == PaymentMethod.QR_BANCO_MONARK) {
                totalToPay
            } else {
                qrAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: totalToPay
            }
            if (qrAmt > 0) {
                posQrStatus = BancoMonarkQrStatus.LOADING
                posBankTransactionId = null
                posBankFeedback = null
                activePosQr = BancoMonarkClient.createDynamicQr(
                    context = context,
                    amountBs = qrAmt,
                    reference = "POS-${System.currentTimeMillis().toString().takeLast(5)}",
                    branchId = locationId
                )
                posQrStatus = BancoMonarkQrStatus.PENDING
            } else {
                activePosQr = null
            }
        } else {
            activePosQr = null
            posBankTransactionId = null
        }
    }

    LaunchedEffect(activePosQr, isOffline) {
        val qr = activePosQr ?: return@LaunchedEffect
        if (!qr.isRemote || isOffline) return@LaunchedEffect
        while (posQrStatus == BancoMonarkQrStatus.PENDING) {
            delay(3000L)
            val status = BancoMonarkClient.checkQrStatus(context, qr.qrId)
            if (status?.status.equals("PAGADO", ignoreCase = true)) {
                posQrStatus = BancoMonarkQrStatus.PAID
                posBankTransactionId = status?.transactionId
                posBankFeedback = "Pago QR confirmado automáticamente"
                break
            } else if (status?.status.equals("EXPIRADO", ignoreCase = true)) {
                posQrStatus = BancoMonarkQrStatus.EXPIRED
                posBankFeedback = "QR expirado; toca 'Nuevo QR' para regenerar."
                break
            }
        }
    }

    val searchResults = remember(state.variants, state.products, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else state.variants.mapNotNull { v ->
            val p = state.products.firstOrNull { it.id == v.productId } ?: return@mapNotNull null
            if (p.name.contains(searchQuery, true) || v.sku.contains(searchQuery, true) || v.barcode.contains(searchQuery, true)) {
                p to v
            } else null
        }.take(6)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Punto de Venta") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenScanner) {
                        Text("Escanear")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isOffline) {
                StatusPill("MODO SIN CONEXIÓN (RNF-05): Las ventas en efectivo se guardarán en cola local", MonarkWarning)
            }
            if (cashierNeedsBox) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        text = "Aviso RF-12: Debes abrir tu caja antes de registrar cobros como Cajero.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (currentUser.canSeeAllLocations()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    branches.forEach { b ->
                        FilterChip(selected = locationId == b.id, onClick = { locationId = b.id }, label = { Text(b.name) })
                    }
                }
            } else {
                Text("Sucursal: ${repo.locationName(locationId)}", fontWeight = FontWeight.SemiBold)
            }

            // Buscador de producto / SKU
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar producto, SKU o código de barras") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Default.Add, contentDescription = "Escanear")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            searchResults.forEach { (prod, variant) ->
                val stock = variant.stockAt(locationId)
                Card(
                    onClick = {
                        if (stock > 0) {
                            val existing = posCart.find { it.variant.id == variant.id }
                            posCart = if (existing != null) {
                                posCart.map { if (it.variant.id == variant.id) it.copy(quantity = it.quantity + 1) else it }
                            } else posCart + CartItem(prod, variant, 1)
                            searchQuery = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${prod.name} (${variant.label()})", fontWeight = FontWeight.Bold)
                            Text("SKU: ${variant.sku} · Stock: $stock", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatBs(prod.salePriceBs), fontWeight = FontWeight.Bold, color = MonarkNavy)
                    }
                }
            }

            // Carrito POS
            if (posCart.isNotEmpty()) {
                Text("Carrito actual", fontWeight = FontWeight.Bold)
                posCart.forEach { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${item.product.name} (${item.variant.label()})", fontWeight = FontWeight.Medium)
                            Text(formatBs(item.product.salePriceBs), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = {
                            posCart = if (item.quantity <= 1) posCart.filterNot { it.variant.id == item.variant.id }
                            else posCart.map { if (it.variant.id == item.variant.id) it.copy(quantity = it.quantity - 1) else it }
                        }) { Text("-") }
                        Text("${item.quantity}")
                        TextButton(onClick = {
                            posCart = posCart.map { if (it.variant.id == item.variant.id) it.copy(quantity = it.quantity + 1) else it }
                        }) { Text("+") }
                        IconButton(onClick = { posCart = posCart.filterNot { it.variant.id == item.variant.id } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Quitar")
                        }
                    }
                    HorizontalDivider()
                }
            }

            // Cliente y Vendedor
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showCustomerDialog = true }, modifier = Modifier.weight(1f)) {
                    Text(selectedCustomer?.let { "${it.name} (${it.pointsBalance} pts)" } ?: "Asociar Cliente")
                }
                if (selectedCustomer != null) {
                    TextButton(onClick = { selectedCustomer = null; pointsToRedeemText = "0" }) {
                        Text("Quitar")
                    }
                }
            }

            if (currentUser.hasSubrole(Subrole.CAJERO) || currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL) || currentUser.hasSubrole(Subrole.GERENTE_GENERAL)) {
                Text("Vendedor asignado:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sellers.forEach { s ->
                        FilterChip(
                            selected = selectedSellerId == s.id,
                            onClick = { selectedSellerId = s.id },
                            label = { Text(s.name.substringBefore(" (")) }
                        )
                    }
                }
            }

            // Descuento manual y canje de puntos
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = manualDiscountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) manualDiscountText = it },
                    label = { Text("Desc. manual (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                if (currentUser.hasSubrole(Subrole.CAJERO) || currentUser.hasSubrole(Subrole.DUENA)) {
                    OutlinedTextField(
                        value = pointsToRedeemText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) pointsToRedeemText = it },
                        label = { Text("Canje pts (100=10Bs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = selectedCustomer != null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            selectedCustomer?.let { cust ->
                if (currentUser.hasSubrole(Subrole.CAJERO) || currentUser.hasSubrole(Subrole.DUENA)) {
                    val maxPtsByCap = (((afterManual * 0.20) / 10.0).toInt() * 100).coerceAtMost((cust.pointsBalance / 100) * 100)
                    Text(
                        text = "Saldo cliente: ${cust.pointsBalance} pts · Máx canjeable (20%): $maxPtsByCap pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            if (currentUser.hasSubrole(Subrole.CAJERO) && repo.getOpenSessionForCashier(currentUser.id) == null) {
                StatusPill("Aviso: No tienes una caja abierta en este turno", MonarkWarning)
            }

            if (discountPct > 0 && !currentUser.hasSubrole(Subrole.DUENA) &&
                (!currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL) && !currentUser.hasSubrole(Subrole.GERENTE_GENERAL) || discountPct > 25)
            ) {
                OutlinedButton(
                    onClick = {
                        repo.requestAuthorization(
                            type = AuthorizationType.DESCUENTO_MANUAL,
                            locationId = locationId,
                            description = "Descuento manual $discountPct% en POS (${formatBs(subtotal)})",
                            discountPercent = discountPct,
                            amountBs = subtotal * discountPct / 100.0
                        ).fold(
                            onSuccess = {
                                isError = false
                                message = "Solicitud enviada a ${if (discountPct > 25) "Dueña" else "Gerente"}"
                            },
                            onFailure = {
                                isError = true
                                message = it.message
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Solicitar autorización de descuento ($discountPct%)")
                }
            }

            // Tipo de comprobante y medio de pago
            Text("Comprobante", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptType.entries.forEach { rt ->
                    FilterChip(selected = receiptType == rt, onClick = { receiptType = rt }, label = { Text(rt.label) })
                }
            }

            Text("Medio de pago", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.forEach { pm ->
                    FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm.label) })
                }
            }

            if (paymentMethod == PaymentMethod.EFECTIVO || paymentMethod == PaymentMethod.COMBINADO) {
                OutlinedTextField(
                    value = cashReceivedText,
                    onValueChange = { cashReceivedText = it },
                    label = { Text("Efectivo recibido (Bs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (paymentMethod == PaymentMethod.COMBINADO) {
                OutlinedTextField(
                    value = qrAmountText,
                    onValueChange = { qrAmountText = it },
                    label = { Text("Monto pagado por QR (Bs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (paymentMethod == PaymentMethod.QR_BANCO_MONARK || paymentMethod == PaymentMethod.COMBINADO) {
                val posQrDisplayAmount = if (paymentMethod == PaymentMethod.QR_BANCO_MONARK) {
                    totalToPay
                } else {
                    qrAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: totalToPay
                }
                BancoMonarkPaymentCard(
                    qr = activePosQr,
                    amountBs = posQrDisplayAmount,
                    branchLabel = repo.locationName(locationId),
                    status = posQrStatus,
                    transactionId = posBankTransactionId,
                    isOffline = isOffline,
                    isCheckingStatus = isCheckingPosQr,
                    onRegenerate = { posQrRefreshKey++ },
                    onCheckStatus = if (activePosQr?.isRemote == true) {
                        {
                            val qr = activePosQr ?: return@BancoMonarkPaymentCard
                            isCheckingPosQr = true
                            coroutineScope.launch {
                                val status = BancoMonarkClient.checkQrStatus(context, qr.qrId)
                                isCheckingPosQr = false
                                when {
                                    status?.status.equals("PAGADO", ignoreCase = true) -> {
                                        posQrStatus = BancoMonarkQrStatus.PAID
                                        posBankTransactionId = status?.transactionId
                                        posBankFeedback = "Pago confirmado (${status?.transactionId ?: qr.qrId})"
                                    }
                                    status?.status.equals("EXPIRADO", ignoreCase = true) -> {
                                        posQrStatus = BancoMonarkQrStatus.EXPIRED
                                        posBankFeedback = "QR expirado; genera uno nuevo."
                                    }
                                    status != null -> {
                                        posBankFeedback = "Estado actual: ${status.status}"
                                    }
                                    else -> {
                                        posBankFeedback = "No se pudo consultar el estado."
                                    }
                                }
                            }
                        }
                    } else null,
                    onOpenBankApp = { qr ->
                        val opened = BancoMonarkClient.openBancoMonarkApp(context, qr)
                        posBankFeedback = if (opened) null else "App Banco Monark no instalada; escanea el QR."
                    },
                    onShareQr = { qr ->
                        BancoMonarkClient.shareQrDetails(context, qr)
                    },
                    feedbackMessage = posBankFeedback
                )
            }

            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("TOTAL A COBRAR:", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(formatBs(totalToPay), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MonarkNavy)
            }

            val cashPaid = cashReceivedText.toDoubleOrNull() ?: if (paymentMethod == PaymentMethod.EFECTIVO) totalToPay else 0.0
            val qrPaid = qrAmountText.toDoubleOrNull() ?: if (paymentMethod == PaymentMethod.QR_BANCO_MONARK) totalToPay else 0.0
            if (paymentMethod == PaymentMethod.EFECTIVO && cashPaid > totalToPay) {
                Text("Cambio a devolver: ${formatBs(cashPaid - totalToPay)}", color = MonarkSuccess, fontWeight = FontWeight.Bold)
            }

            message?.let {
                Text(it, color = if (isError) MonarkError else MonarkSuccess)
            }

            Button(
                onClick = {
                    val actualCash = if (paymentMethod == PaymentMethod.EFECTIVO && cashReceivedText.isBlank()) totalToPay else (cashReceivedText.toDoubleOrNull() ?: 0.0)
                    val actualQr = if (paymentMethod == PaymentMethod.QR_BANCO_MONARK) totalToPay else (qrAmountText.toDoubleOrNull() ?: 0.0)
                    repo.processPosSale(
                        locationId = locationId,
                        items = posCart,
                        customerId = selectedCustomer?.id,
                        sellerId = selectedSellerId,
                        manualDiscountPercent = discountPct,
                        pointsToRedeem = ptsUsed,
                        paymentMethod = paymentMethod,
                        cashReceivedBs = actualCash,
                        qrAmountBs = actualQr,
                        receiptType = receiptType,
                        qrId = activePosQr?.qrId,
                        bankTransactionId = posBankTransactionId
                    ).fold(
                        onSuccess = { order ->
                            isError = false
                            message = "Venta registrada: ${order.receiptNumber}"
                            posCart = emptyList()
                            manualDiscountText = "0"
                            pointsToRedeemText = "0"
                            cashReceivedText = ""
                            qrAmountText = ""
                            posBankTransactionId = null
                            posBankFeedback = null
                            generatedOrder = order
                        },
                        onFailure = {
                            isError = true
                            message = it.message
                        }
                    )
                },
                enabled = posCart.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Confirmar Cobro y Emitir Comprobante")
            }
        }
    }

    if (showCustomerDialog) {
        val matches = repo.findCustomerByCardOrQuery(customerQuery)
        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            title = { Text("Buscar Cliente o Tarjeta") },
            text = {
                Column(modifier = Modifier.heightIn(max = 340.dp)) {
                    OutlinedTextField(
                        value = customerQuery,
                        onValueChange = { customerQuery = it },
                        label = { Text("Nombre, correo o código MONARK-CLI") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn {
                        items(matches, key = { it.id }) { c ->
                            TextButton(
                                onClick = {
                                    selectedCustomer = c
                                    showCustomerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${c.name} · ${c.pointsBalance} pts" + if (c.isVip) " (VIP)" else "")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerDialog = false }) { Text("Cerrar") }
            }
        )
    }

    generatedOrder?.let { order ->
        ReceiptDialog(
            order = order,
            locationName = repo.locationName(order.locationId),
            onDismiss = { generatedOrder = null }
        )
    }
}
