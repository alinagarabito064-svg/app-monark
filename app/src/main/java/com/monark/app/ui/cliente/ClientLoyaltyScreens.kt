package com.monark.app.ui.cliente

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.monark.app.data.model.LocationType
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.BarcodeVisual
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkPlatinum
import com.monark.app.ui.components.BirthDatePickerField
import com.monark.app.ui.components.MonarkOsmMapView
import com.monark.app.ui.components.PasswordTextField
import com.monark.app.ui.components.QrCodeVisual
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.components.openExternalMapDirections
import com.monark.app.ui.components.openWhatsAppWithText
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientPointsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val history = remember(state.pointTransactions, customer) {
        state.pointTransactions.filter { it.customerId == customer?.id }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mis Puntos e Historial", fontWeight = FontWeight.Bold, color = Color.White) },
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
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MonarkNavy)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = MonarkGold, modifier = Modifier.size(40.dp))
                    Text("${customer?.pointsBalance ?: 0}", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Puntos disponibles (vencen al año)", color = Color.White.copy(alpha = 0.8f))
                    if ((customer?.pointsExpiringSoon ?: 0) > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill("${customer?.pointsExpiringSoon} pts próximos a vencer", MonarkWarning)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "1 punto por cada 10 Bs · Canje en caja: 100 pts = 10 Bs (máx 20%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }

            Text(
                text = "Historial de puntos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history, key = { it.id }) { tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Fecha: ${tx.createdAt}" + (tx.expiresAt?.let { " · Vence: $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = if (tx.type == "EARNED") "+${tx.points}" else "-${tx.points}",
                            color = if (tx.type == "EARNED") MonarkSuccess else MonarkError,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientVipLevelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val customer by repo.currentCustomer.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mi Nivel VIP", fontWeight = FontWeight.Bold, color = Color.White) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            customer?.let { c ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (c.isVip) MonarkNavy else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = if (c.isVip) "NIVEL ACTUAL: CLIENTE VIP" else "NIVEL ACTUAL: CLIENTE REGULAR",
                            color = if (c.isVip) MonarkGold else MonarkNavy,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (c.isVip) "Disfrutas de doble acumulación de puntos y acceso anticipado a promociones."
                            else "Alcanza 3.000 Bs en 12 meses u 8 compras en 6 meses para ser VIP.",
                            color = if (c.isVip) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text("Progreso hacia requisitos VIP (Sección 10.1)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                val amountProgress = (c.total12MonthsBs / 3000.0).toFloat().coerceIn(0f, 1f)
                Text("Compras acumuladas en 12 meses: ${formatBs(c.total12MonthsBs)} / 3,000.00 Bs")
                LinearProgressIndicator(progress = { amountProgress }, modifier = Modifier.fillMaxWidth())

                val freqProgress = (c.purchases6Months / 8f).coerceIn(0f, 1f)
                Text("Frecuencia en 6 meses: ${c.purchases6Months} / 8 compras")
                LinearProgressIndicator(progress = { freqProgress }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientBenefitsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val isBday = customer?.let { repo.isBirthdayMonth(it) } == true

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mis Beneficios", fontWeight = FontWeight.Bold, color = Color.White) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = if (isBday) Color(0xFFFFF8E1) else MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Beneficio de Cumpleaños", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        StatusPill(if (isBday) "ACTIVO ESTE MES" else "En tu mes", if (isBday) MonarkSuccess else MonarkNavy)
                    }
                    Text("10% de descuento en una compra durante tu mes de cumpleaños. Sin autorización adicional.")
                    Text("Tu fecha registrada: ${customer?.birthDate ?: "-"}", style = MaterialTheme.typography.bodySmall)
                }
            }

            Text("Ofertas y promociones exclusivas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            state.promotions.filter { it.isApproved }.forEach { promo ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(promo.title, fontWeight = FontWeight.Bold)
                            StatusPill(if (promo.vipOnly) "Solo VIP" else "General", if (promo.vipOnly) MonarkGold else MonarkAccent)
                        }
                        Text(promo.description, style = MaterialTheme.typography.bodyMedium)
                        Text("Válido hasta ${promo.validUntil}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalCardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val customer by repo.currentCustomer.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Tarjeta Digital de Cliente", fontWeight = FontWeight.Bold, color = Color.White) },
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            customer?.let { c ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MonarkNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("MONARK FIDELIDAD", color = MonarkGold, fontWeight = FontWeight.Bold)
                        Text(c.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        StatusPill(if (c.isVip) "CLIENTE VIP · DOBLE PUNTOS" else "CLIENTE REGISTRADO", if (c.isVip) MonarkGold else Color.White)
                        QrCodeVisual(data = c.digitalCardCode, size = 190.dp)
                        BarcodeVisual(code = c.digitalCardCode, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Presenta este código en caja para asociar tu compra y acumular o canjear puntos.",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientReservationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val reservations = remember(state.reservations, customer) {
        state.reservations.filter { it.customerId == customer?.id }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mis Reservas", fontWeight = FontWeight.Bold, color = Color.White) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Las reservas vencen a los 7 días si no se cancela el saldo en sucursal (RF-14).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (reservations.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No tienes reservas activas")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(reservations, key = { it.id }) { res ->
                        val fallbackImg = remember(res.variantId, state.variants, state.products) {
                            val v = state.variants.firstOrNull { it.id == res.variantId }
                            v?.let { state.products.firstOrNull { p -> p.id == it.productId }?.imageUrls?.firstOrNull() }
                        }
                        val imageUrl = res.productImageUrl.ifBlank { fallbackImg.orEmpty() }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${res.productName} (${res.variantLabel})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill("Vence en ${res.daysRemaining}d", if (res.daysRemaining <= 2) MonarkWarning else MonarkNavy)
                                    }
                                    Text("Sucursal: ${repo.locationName(res.locationId)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Total: ${formatBs(res.totalBs)} · Abonado: ${formatBs(res.depositBs)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Saldo pendiente: ${formatBs(res.remainingBs)}", fontWeight = FontWeight.Bold, color = MonarkAccent)
                                    Text("Fecha límite: ${res.expiresAt}", style = MaterialTheme.typography.labelSmall)
                                }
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
fun ClientCreditScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val customer by repo.currentCustomer.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mi Crédito", fontWeight = FontWeight.Bold, color = Color.White) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            customer?.let { c ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Saldo pendiente", style = MaterialTheme.typography.labelMedium)
                        Text(formatBs(c.creditBalanceBs), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MonarkNavy)
                        Text("Fecha de pago: ${c.creditDueDate ?: "Sin deuda pendiente"}")
                        if (c.creditOverdueDays > 0) {
                            StatusPill("Atraso de ${c.creditOverdueDays} día(s)", MonarkError)
                        } else {
                            StatusPill("Crédito al día", MonarkSuccess)
                        }
                    }
                }
                Text(
                    text = "Sección 10.1: Solo consulta en la app. Los abonos y pagos de crédito se realizan en sucursal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }
    var focusedBranch by remember(branches) { mutableStateOf(branches.firstOrNull()) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Sucursales Monark", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MonarkOsmMapView(
                    branches = branches,
                    focusedBranch = focusedBranch,
                    allowPinSelection = false,
                    height = 240.dp
                )
            }
            items(branches, key = { it.id }) { branch ->
                val isSelected = focusedBranch?.id == branch.id
                Card(
                    onClick = { focusedBranch = branch },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MonarkNavy)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(branch.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(branch.address)
                        Text(branch.schedule, style = MaterialTheme.typography.bodySmall)
                        Text("Tel: ${branch.phone}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                openExternalMapDirections(context, branch.latitude, branch.longitude, branch.name)
                            }) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cómo llegar")
                            }
                            OutlinedButton(onClick = {
                                openWhatsAppWithText(context, branch.phone, "Hola Monark ${branch.name}, quisiera consultar por un producto.")
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("WhatsApp")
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
fun ClientNotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val list = remember(state.notifications, customer) {
        state.notifications.filter { it.targetCustomerId == customer?.id }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = { Text("Notificaciones", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                actions = {
                    if (list.any { !it.isRead }) {
                        TextButton(onClick = { repo.markAllNotificationsReadForCustomer() }) {
                            Text("Leer todo")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No tienes notificaciones")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { n ->
                    Card(
                        onClick = { repo.markNotificationRead(n.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(n.title, fontWeight = FontWeight.Bold)
                                if (!n.isRead) StatusPill("Nueva", MonarkAccent)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(n.message, style = MaterialTheme.typography.bodySmall)
                            Text(n.createdAt, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientProfileScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToOrders: () -> Unit = {}
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()

    var name by remember(customer) { mutableStateOf(customer?.name ?: "") }
    var phone by remember(customer) { mutableStateOf(customer?.phone ?: "") }
    var birthDate by remember(customer) { mutableStateOf(customer?.birthDate ?: "") }
    var pref by remember(customer) { mutableStateOf(customer?.contactPref ?: "WhatsApp") }
    var savedMsg by remember { mutableStateOf(false) }

    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var passMsg by remember { mutableStateOf<String?>(null) }
    var passErr by remember { mutableStateOf(false) }

    val activeOrder = remember(state.orders, customer) {
        state.orders.firstOrNull { o ->
            o.customerId == customer?.id &&
                !o.status.contains("Entregado", true) &&
                !o.status.contains("Cancelado", true) &&
                !o.status.contains("Anulado", true)
        }
    }

    Scaffold(
        containerColor = Color(0xFFF6F7FA),
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text("Mi Perfil", fontWeight = FontWeight.Bold, color = Color.White) },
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
            val initials = remember(name) {
                name.trim().split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .joinToString("")
                    .ifBlank { "M" }
            }

            // Tarjeta superior de cuenta estilo Settings
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MonarkNavy,
                        border = BorderStroke(1.5.dp, MonarkGold),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!customer?.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = customer?.avatarUrl,
                                    contentDescription = "Foto de perfil",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = initials,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name.ifBlank { "Cliente Monark" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavyDark
                        )
                        Text(
                            text = customer?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7B808E)
                        )
                    }
                    if (customer?.isVip == true) {
                        StatusPill("VIP", MonarkGold)
                    }
                }
            }

            // Tarjeta de Pedido Activo en Curso (si existe)
            activeOrder?.let { order ->
                val estTime = order.estimatedDeliveryTime ?: com.monark.app.ui.components.calculateEstimatedDeliveryTime(order.deliveryType, order.deliveryDistanceKm)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MonarkNavy,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MonarkGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pedido Activo #${order.receiptNumber}", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            StatusPill(order.status, MonarkGold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "📍 Dirección: ${order.deliveryAddress ?: "Recojo en sucursal"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonarkPlatinum
                        )
                        Text(
                            text = "⏱️ Tiempo estimado: $estTime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonarkGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onNavigateToOrders,
                            colors = ButtonDefaults.buttonColors(containerColor = MonarkGold),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Seguimiento Completo en Mapa", color = MonarkNavy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Tarjeta de Apariencia y Tema (Modo Claro / Modo Oscuro)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Apariencia y Tema",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val darkThemeState by repo.isDarkTheme.collectAsState()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = darkThemeState == false,
                            onClick = { repo.setDarkThemeMode(false) },
                            label = { Text("☀️ Claro") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = darkThemeState == true,
                            onClick = { repo.setDarkThemeMode(true) },
                            label = { Text("🌙 Oscuro") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = darkThemeState == null,
                            onClick = { repo.setDarkThemeMode(null) },
                            label = { Text("📱 Sistema") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Tarjeta de datos personales con selector de calendario
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Datos personales",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavyDark
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Teléfono / WhatsApp") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    BirthDatePickerField(
                        value = birthDate,
                        onDateSelected = { birthDate = it },
                        label = "Fecha de cumpleaños",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Preferencia de contacto", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = pref == "WhatsApp", onClick = { pref = "WhatsApp" }, label = { Text("WhatsApp") })
                        FilterChip(selected = pref == "Correo", onClick = { pref = "Correo" }, label = { Text("Correo") })
                    }

                    Button(
                        onClick = {
                            repo.updateCustomerProfile(name, phone, birthDate, pref)
                            savedMsg = true
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Guardar cambios", fontWeight = FontWeight.Bold)
                    }
                    if (savedMsg) {
                        Text("Datos actualizados correctamente", color = MonarkSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Tarjeta de seguridad con PasswordTextField (ver/ocultar contraseña)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Seguridad",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavyDark
                    )
                    PasswordTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = "Contraseña actual",
                        modifier = Modifier.fillMaxWidth()
                    )
                    PasswordTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = "Nueva contraseña (mín. 4 caracteres)",
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            repo.changeCustomerPassword(currentPass, newPass).fold(
                                onSuccess = {
                                    passErr = false
                                    passMsg = "Contraseña actualizada"
                                    currentPass = ""
                                    newPass = ""
                                },
                                onFailure = {
                                    passErr = true
                                    passMsg = it.message
                                }
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Actualizar Contraseña", fontWeight = FontWeight.SemiBold)
                    }
                    passMsg?.let { Text(it, color = if (passErr) MonarkError else MonarkSuccess, style = MaterialTheme.typography.bodySmall) }
                }
            }

            Button(
                onClick = {
                    repo.logout()
                    onLogout()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cerrar Sesión", fontWeight = FontWeight.Bold)
            }
        }
    }
}
