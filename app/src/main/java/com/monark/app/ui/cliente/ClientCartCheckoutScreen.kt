package com.monark.app.ui.cliente

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.monark.app.data.model.CartItem
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.SaleOrder
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.network.BancoMonarkClient
import com.monark.app.network.BancoMonarkQrRequest
import com.monark.app.network.BancoMonarkQrStatus
import com.monark.app.ui.components.*
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientCartScreen(
    onBack: () -> Unit,
    onCheckout: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val cartItems by repo.cartItems.collectAsState()
    val rawSubtotal = cartItems.sumOf { it.product.salePriceBs * it.quantity }
    val total = cartItems.sumOf {
        val factor = if (it.product.promoDiscountPercent > 0) 1.0 - it.product.promoDiscountPercent / 100.0 else 1.0
        it.product.salePriceBs * factor * it.quantity
    }
    val promoDiscount = (rawSubtotal - total).coerceAtLeast(0.0)
    val totalQty = cartItems.sumOf { it.quantity }

    Scaffold(
        containerColor = Color(0xFFF6F7FA),
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color(0xFFF6F7FA)),
                title = { Text("Carrito", fontWeight = FontWeight.Bold, color = MonarkNavyDark) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        bottomBar = {
            if (cartItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Color.White,
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Resumen del Pedido",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavyDark
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Artículos ($totalQty)", color = Color(0xFF7B808E), style = MaterialTheme.typography.bodyMedium)
                            Text(formatBs(rawSubtotal), color = MonarkNavyDark, fontWeight = FontWeight.Medium)
                        }
                        if (promoDiscount > 0.0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Descuento promos", color = MonarkSuccess, style = MaterialTheme.typography.bodyMedium)
                                Text("-${formatBs(promoDiscount)}", color = MonarkSuccess, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MonarkNavyDark)
                            Text(formatBs(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MonarkNavy)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onCheckout,
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("Continuar al Pago", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Tu carrito está vacío", color = Color(0xFF7B808E))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(cartItems, key = { it.variant.id }) { item ->
                    ClientCartRow(
                        item = item,
                        onIncrease = { repo.updateCartQuantity(item.variant.id, item.quantity + 1) },
                        onDecrease = { repo.updateCartQuantity(item.variant.id, item.quantity - 1) },
                        onRemove = { repo.removeFromCart(item.variant.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientCartRow(
    item: CartItem,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onRemove: () -> Unit
) {
    val unitPrice = item.product.salePriceBs * (1.0 - item.product.promoDiscountPercent / 100.0)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = item.product.imageUrls.firstOrNull(),
                contentDescription = item.product.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFECEEF4))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.product.name,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.variant.label()} · ${item.variant.sku}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7B808E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Quitar",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatBs(unitPrice * item.quantity),
                        color = MonarkNavy,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onDecrease,
                            shape = CircleShape,
                            color = Color(0xFFECEEF4),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("−", fontWeight = FontWeight.Bold, color = MonarkNavyDark)
                            }
                        }
                        Text(
                            text = String.format(Locale.US, "%02d", item.quantity),
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavyDark
                        )
                        Surface(
                            onClick = onIncrease,
                            shape = CircleShape,
                            color = MonarkNavy,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("+", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientCheckoutScreen(
    onBack: () -> Unit,
    onOrderCompleted: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val cartItems by repo.cartItems.collectAsState()

    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }
    var selectedBranchId by remember(branches) { mutableStateOf(branches.firstOrNull()?.id ?: "SUC_CENTRAL") }
    val selectedBranch = remember(branches, selectedBranchId) { branches.firstOrNull { it.id == selectedBranchId } }

    var deliveryType by remember { mutableStateOf(DeliveryType.RECOJO_SUCURSAL) }
    var deliveryLat by remember { mutableStateOf(selectedBranch?.latitude ?: -17.7833) }
    var deliveryLng by remember { mutableStateOf(selectedBranch?.longitude ?: -63.1821) }
    var deliveryAddress by remember { mutableStateOf("") }
    var lastAutoAddress by remember { mutableStateOf("") }
    var gpsNotice by remember { mutableStateOf<String?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsDisabledWarning by remember { mutableStateOf(false) }

    fun applyLiveGps() {
        if (!isDeviceLocationEnabled(context)) {
            gpsDisabledWarning = true
            isFetchingGps = false
            gpsNotice = "La ubicación (GPS) del teléfono está apagada."
            return
        }
        gpsDisabledWarning = false
        isFetchingGps = true
        gpsNotice = "Buscando tu ubicación en tiempo real..."
        requestCurrentGpsLocation(context) { loc ->
            isFetchingGps = false
            if (loc != null) {
                deliveryLat = loc.first
                deliveryLng = loc.second
                gpsNotice = "Ubicación GPS en tiempo real aplicada"
            } else {
                gpsNotice = "No se obtuvo señal GPS; verifica tu conexión o toca el mapa."
            }
        }
    }

    val canUseBirthday = customer?.let { repo.canUseBirthdayDiscount(it) } == true
    var applyBirthday by remember(canUseBirthday) { mutableStateOf(canUseBirthday) }

    val coroutineScope = rememberCoroutineScope()
    val isOffline by repo.isOfflineMode.collectAsState()
    var activeQr by remember { mutableStateOf<BancoMonarkQrRequest?>(null) }
    var qrRefreshKey by remember { mutableIntStateOf(0) }
    var qrStatus by remember { mutableStateOf(BancoMonarkQrStatus.LOADING) }
    var verifiedBankTxId by remember { mutableStateOf<String?>(null) }
    var isCheckingQr by remember { mutableStateOf(false) }
    var qrStatusText by remember { mutableStateOf("Esperando pago QR Banco Monark") }
    var bankFeedback by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var completedOrder by remember { mutableStateOf<SaleOrder?>(null) }
    var currentSupabaseOrderId by remember { mutableStateOf<Long?>(null) }
    var lastOrderSpecKey by remember { mutableStateOf<String?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            applyLiveGps()
        } else {
            gpsNotice = "Permiso de ubicación denegado; toca el mapa manualmente."
        }
    }

    val subtotal = cartItems.sumOf {
        val factor = if (it.product.promoDiscountPercent > 0) 1.0 - it.product.promoDiscountPercent / 100.0 else 1.0
        it.product.salePriceBs * factor * it.quantity
    }
    val discount = if (applyBirthday && canUseBirthday) subtotal * 0.10 else 0.0
    val afterDiscount = (subtotal - discount).coerceAtLeast(0.0)
    val distanceKm = remember(deliveryType, selectedBranch, deliveryLat, deliveryLng) {
        if (deliveryType == DeliveryType.ENVIO_DOMICILIO && selectedBranch != null) {
            haversineKm(selectedBranch.latitude, selectedBranch.longitude, deliveryLat, deliveryLng)
        } else 0.0
    }
    val deliveryFeeBs = remember(deliveryType, distanceKm, afterDiscount, customer) {
        if (deliveryType == DeliveryType.ENVIO_DOMICILIO) {
            calculateDeliveryFeeBs(distanceKm, afterDiscount, customer?.isVip == true)
        } else 0.0
    }
    val finalTotal = afterDiscount + deliveryFeeBs
    val orderSpecKey = "${selectedBranchId}|${deliveryType}|${deliveryAddress.trim()}|${cartItems.joinToString(",") { "${it.variant.sku}:${it.quantity}" }}"

    // Generar QR dinámico con Supabase Monark_Correc (reutilizando pedido al regenerar) o fallback local/API
    LaunchedEffect(orderSpecKey, qrRefreshKey, isOffline) {
        if (cartItems.isNotEmpty() && !isOffline) {
            qrStatus = BancoMonarkQrStatus.LOADING
            verifiedBankTxId = null
            bankFeedback = null

            val token = repo.currentSupabaseAccessToken()
            val supabaseResult = if (!token.isNullOrBlank()) {
                val existingId = currentSupabaseOrderId
                if (existingId != null && lastOrderSpecKey == orderSpecKey) {
                    BancoMonarkClient.initiateSupabasePayment(
                        accessToken = token,
                        orderId = existingId,
                        branchId = selectedBranchId,
                        amountBs = finalTotal,
                        metodo = "QR"
                    )
                } else {
                    if (existingId != null) {
                        BancoMonarkClient.cancelSupabaseOrder(token, existingId)
                        currentSupabaseOrderId = null
                    }
                    BancoMonarkClient.createSupabaseOrderAndQr(
                        accessToken = token,
                        branchId = selectedBranchId,
                        items = cartItems.map { it.variant.sku to it.quantity },
                        deliveryType = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) "DOMICILIO" else "RETIRO",
                        address = deliveryAddress.ifBlank { null },
                        phone = customer?.phone,
                        pointsToRedeem = 0
                    )
                }
            } else {
                null
            }

            if (supabaseResult != null && supabaseResult.isSuccess) {
                val created = supabaseResult.getOrThrow()
                currentSupabaseOrderId = created.supabaseOrderId
                lastOrderSpecKey = orderSpecKey
                activeQr = created
                qrStatus = BancoMonarkQrStatus.PENDING
                qrStatusText = "QR real en Monark_Correc (#${created.supabaseOrderId}) · esperando aprobación en banca..."
            } else {
                val supabaseErrMsg = supabaseResult?.exceptionOrNull()?.message
                val ref = "ONLINE-${System.currentTimeMillis().toString().takeLast(5)}"
                val created = BancoMonarkClient.createDynamicQr(context, finalTotal, ref, selectedBranchId)
                    .let { qr ->
                        if (supabaseErrMsg != null && !qr.isRemote) {
                            qr.copy(fallbackNotice = supabaseErrMsg)
                        } else qr
                    }
                activeQr = created
                qrStatus = BancoMonarkQrStatus.PENDING
                if (supabaseErrMsg != null && !created.isRemote) {
                    bankFeedback = "QR local de respaldo: $supabaseErrMsg"
                }
                qrStatusText = if (created.isRemote) {
                    "QR dinámico Banco Monark activo · esperando confirmación..."
                } else {
                    "QR estándar Banco Monark listo (escanea o abre tu app Banco Monark)"
                }
            }
        }
    }

    // Polling automático si hay backend de Banco Monark o pago_banca de Supabase
    LaunchedEffect(activeQr, isOffline) {
        val qr = activeQr ?: return@LaunchedEffect
        if (!qr.isRemote || isOffline) return@LaunchedEffect
        while (completedOrder == null) {
            delay(3000L)
            val status = BancoMonarkClient.checkQrStatus(context, qr.qrId, repo.currentSupabaseAccessToken())
            if (status?.status.equals("PAGADO", ignoreCase = true)) {
                qrStatus = BancoMonarkQrStatus.PAID
                verifiedBankTxId = status?.transactionId
                qrStatusText = "Pago confirmado por Banco Monark (${status?.transactionId ?: qr.qrId})"
                repo.placeClientOnlineOrder(
                    pickupLocationId = selectedBranchId,
                    applyBirthdayDiscount = applyBirthday,
                    deliveryType = deliveryType,
                    deliveryAddress = deliveryAddress,
                    deliveryLat = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLat else null,
                    deliveryLng = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLng else null,
                    qrId = qr.qrId,
                    bankTransactionId = status?.transactionId
                ).onSuccess {
                    errorMsg = null
                    completedOrder = it
                    coroutineScope.launch { repo.syncWithSupabase() }
                }.onFailure {
                    errorMsg = it.message
                }
                break
            } else if (status?.status.equals("EXPIRADO", ignoreCase = true)) {
                qrStatus = BancoMonarkQrStatus.EXPIRED
                qrStatusText = "QR expirado, generando nuevo..."
                delay(1200L)
                qrRefreshKey++
                break
            } else if (status?.status.equals("RECHAZADO", ignoreCase = true)) {
                qrStatus = BancoMonarkQrStatus.ERROR
                qrStatusText = "Pago rechazado por el banco. Genera un nuevo QR."
                break
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Entrega y Pago QR", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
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
            Text("Modalidad de entrega", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = deliveryType == DeliveryType.RECOJO_SUCURSAL,
                    onClick = { deliveryType = DeliveryType.RECOJO_SUCURSAL },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Recojo en sucursal")
                }
                SegmentedButton(
                    selected = deliveryType == DeliveryType.ENVIO_DOMICILIO,
                    onClick = { deliveryType = DeliveryType.ENVIO_DOMICILIO },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Envío a domicilio")
                }
            }

            Text(
                text = if (deliveryType == DeliveryType.RECOJO_SUCURSAL) "Selecciona la sucursal de recojo" else "Sucursal de despacho",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            branches.forEach { branch ->
                val allInStock = cartItems.all { it.variant.stockAt(branch.id) >= it.quantity }
                Card(
                    onClick = { selectedBranchId = branch.id },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedBranchId == branch.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedBranchId == branch.id, onClick = { selectedBranchId = branch.id })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(branch.name, fontWeight = FontWeight.Bold)
                            Text(branch.address, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = if (allInStock) "Todos tus productos disponibles aquí" else "Stock parcial o agotado en esta tienda",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allInStock) MonarkSuccess else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Card de Tiempo Estimado de Entrega
            val estimatedTimeText = remember(deliveryType, distanceKm) {
                calculateEstimatedDeliveryTime(deliveryType, distanceKm)
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF0F4FA),
                border = BorderStroke(1.dp, MonarkNavy.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MonarkNavy,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MonarkGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) "Tiempo estimado de llegada a domicilio" else "Tiempo de preparación para recojo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = estimatedTimeText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavy
                        )
                    }
                }
            }

            if (deliveryType == DeliveryType.ENVIO_DOMICILIO) {
                Text("Punto de entrega en el mapa (OpenStreetMap)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Toca el mapa o arrastra el pin rojo hasta tu ubicación exacta.", style = MaterialTheme.typography.bodySmall)
                MonarkOsmMapView(
                    branches = branches,
                    focusedBranch = selectedBranch,
                    deliveryLat = deliveryLat,
                    deliveryLng = deliveryLng,
                    allowPinSelection = true,
                    onPinSelected = { lat, lng ->
                        deliveryLat = lat
                        deliveryLng = lng
                        gpsNotice = null
                    },
                    onAddressResolved = { resolved ->
                        if (deliveryAddress.isBlank() || deliveryAddress == lastAutoAddress) {
                            deliveryAddress = resolved
                            lastAutoAddress = resolved
                        }
                    },
                    height = 250.dp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = !isFetchingGps,
                        onClick = {
                            if (hasLocationPermission(context)) {
                                applyLiveGps()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        }
                    ) {
                        if (isFetchingGps) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ubicando...")
                        } else {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Usar mi GPS")
                        }
                    }
                    Text(
                        text = String.format(Locale.US, "Dist: %.1f km · %s", distanceKm, if (deliveryFeeBs == 0.0) "Envío VIP Gratis" else formatBs(deliveryFeeBs)),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavy
                    )
                }
                gpsNotice?.let { notice ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (gpsDisabledWarning) MaterialTheme.colorScheme.error else MonarkSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        if (gpsDisabledWarning) {
                            TextButton(onClick = { openDeviceLocationSettings(context) }) {
                                Text("Activar GPS")
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = deliveryAddress,
                    onValueChange = { deliveryAddress = it },
                    label = { Text("Dirección exacta y referencia *") },
                    placeholder = { Text("Ej. Av. 16 de Julio #456, Edif. Sol piso 3, timbre 3B") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MonarkNavy) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (canUseBirthday) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyBirthday, onCheckedChange = { applyBirthday = it })
                    Text("Aplicar beneficio de cumpleaños (-10% único del año)")
                }
            }

            HorizontalDivider()

            Text("Resumen de pago", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            cartItems.forEach { item ->
                val unit = item.product.salePriceBs * (1.0 - item.product.promoDiscountPercent / 100.0)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.quantity}x ${item.product.name} (${item.variant.label()})", modifier = Modifier.weight(1f))
                    Text(formatBs(unit * item.quantity))
                }
            }
            if (discount > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Beneficio Cumpleaños (10%):", color = MonarkSuccess)
                    Text("-${formatBs(discount)}", color = MonarkSuccess)
                }
            }
            if (deliveryType == DeliveryType.ENVIO_DOMICILIO) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Envío (${String.format(Locale.US, "%.1f", distanceKm)} km):")
                    Text(if (deliveryFeeBs == 0.0) "Gratis" else formatBs(deliveryFeeBs))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total a pagar:", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(formatBs(finalTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MonarkNavy)
            }

            // Pago QR Banco Monark
            BancoMonarkPaymentCard(
                qr = activeQr,
                amountBs = finalTotal,
                branchLabel = selectedBranch?.name,
                status = qrStatus,
                transactionId = verifiedBankTxId,
                statusMessage = qrStatusText,
                isOffline = isOffline,
                isCheckingStatus = isCheckingQr,
                onRegenerate = { qrRefreshKey++ },
                onSimulatePayment = {
                    val qr = activeQr
                    if (qr != null) {
                        BancoMonarkClient.markLocalQrPaid(qr.qrId)
                        val tx = "TX_CONFIRMED_${System.currentTimeMillis().toString().takeLast(6)}"
                        verifiedBankTxId = tx
                        qrStatus = BancoMonarkQrStatus.PAID
                        qrStatusText = "Pago verificado por Banco Monark ($tx)"
                        bankFeedback = "¡Pago confirmado con éxito!"
                        errorMsg = null

                        if (qr.isRemote) {
                            coroutineScope.launch {
                                val token = repo.currentSupabaseAccessToken()
                                BancoMonarkClient.resolveBancaPayment(
                                    codigoUuid = qr.qrId,
                                    aprobado = true,
                                    motivo = "Aprobado en modo prueba Banco Monark",
                                    accessToken = token
                                )
                            }
                        }
                    }
                },
                onCheckStatus = if (activeQr?.isRemote == true) {
                    {
                        val qr = activeQr ?: return@BancoMonarkPaymentCard
                        isCheckingQr = true
                        coroutineScope.launch {
                            val status = BancoMonarkClient.checkQrStatus(context, qr.qrId, repo.currentSupabaseAccessToken())
                            isCheckingQr = false
                            when {
                                status?.status.equals("PAGADO", ignoreCase = true) -> {
                                    qrStatus = BancoMonarkQrStatus.PAID
                                    verifiedBankTxId = status?.transactionId
                                    qrStatusText = "Pago confirmado por Banco Monark (${status?.transactionId ?: qr.qrId})"
                                    bankFeedback = null
                                    errorMsg = null
                                }
                                status?.status.equals("EXPIRADO", ignoreCase = true) -> {
                                    qrStatus = BancoMonarkQrStatus.EXPIRED
                                    qrStatusText = "QR expirado; genera uno nuevo."
                                }
                                status != null -> {
                                    bankFeedback = "Estado actual en Banco Monark: ${status.status}"
                                }
                                else -> {
                                    bankFeedback = "No se pudo consultar el estado; intenta nuevamente."
                                }
                            }
                        }
                    }
                } else null,
                onOpenBankApp = { qr ->
                    val opened = BancoMonarkClient.openBancoMonarkApp(context, qr)
                    bankFeedback = if (opened) null else "App Banco Monark no instalada en este equipo. Escanea el QR o confirma manualmente."
                },
                onShareQr = { qr ->
                    BancoMonarkClient.shareQrDetails(context, qr)
                },
                feedbackMessage = bankFeedback
            )

            errorMsg?.let {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val isPaid = qrStatus == BancoMonarkQrStatus.PAID

            Button(
                onClick = {
                    if (!isPaid) {
                        // Verificar el estado real en Banco Monark antes de finalizar
                        val qr = activeQr
                        if (qr != null) {
                            isCheckingQr = true
                            coroutineScope.launch {
                                val status = BancoMonarkClient.checkQrStatus(context, qr.qrId, repo.currentSupabaseAccessToken())
                                isCheckingQr = false
                                if (status?.status.equals("PAGADO", ignoreCase = true)) {
                                    qrStatus = BancoMonarkQrStatus.PAID
                                    verifiedBankTxId = status?.transactionId
                                    qrStatusText = "Pago confirmado por Banco Monark (${status?.transactionId ?: qr.qrId})"
                                    bankFeedback = null
                                    
                                    val res = repo.placeClientOnlineOrder(
                                        pickupLocationId = selectedBranchId,
                                        applyBirthdayDiscount = applyBirthday,
                                        deliveryType = deliveryType,
                                        deliveryAddress = deliveryAddress,
                                        deliveryLat = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLat else null,
                                        deliveryLng = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLng else null,
                                        qrId = qr.qrId,
                                        bankTransactionId = status?.transactionId
                                    )
                                    res.fold(
                                        onSuccess = { order ->
                                            errorMsg = null
                                            completedOrder = order
                                        },
                                        onFailure = { errorMsg = it.message }
                                    )
                                } else {
                                    errorMsg = "⚠️ El pago QR aún no ha sido acreditado en el Banco Monark. Realiza la transferencia desde tu app bancaria o presiona 'Simular Pago Exitoso'."
                                }
                            }
                        }
                    } else {
                        // Pago verificado
                        val res = repo.placeClientOnlineOrder(
                            pickupLocationId = selectedBranchId,
                            applyBirthdayDiscount = applyBirthday,
                            deliveryType = deliveryType,
                            deliveryAddress = deliveryAddress,
                            deliveryLat = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLat else null,
                            deliveryLng = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLng else null,
                            qrId = activeQr?.qrId,
                            bankTransactionId = verifiedBankTxId
                        )
                        res.fold(
                            onSuccess = { order ->
                                errorMsg = null
                                completedOrder = order
                            },
                            onFailure = { errorMsg = it.message }
                        )
                    }
                },
                enabled = !isOffline && activeQr != null && qrStatus != BancoMonarkQrStatus.LOADING && qrStatus != BancoMonarkQrStatus.EXPIRED,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPaid) MonarkSuccess else MonarkNavy
                ),
                shape = RoundedCornerShape(25.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isCheckingQr) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verificando Pago en Banco Monark...", fontWeight = FontWeight.Bold)
                } else if (isPaid) {
                    Text("Finalizar Compra (Pago Confirmado ✓)", fontWeight = FontWeight.Bold)
                } else {
                    Text("Verificar Pago y Finalizar Compra", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    completedOrder?.let { order ->
        ReceiptDialog(
            order = order,
            locationName = repo.locationName(order.pickupLocationId ?: order.locationId),
            onDismiss = {
                completedOrder = null
                onOrderCompleted()
            }
        )
    }
}
