package com.monark.app.ui.staff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monark.app.data.model.AuthorizationRequest
import com.monark.app.data.model.AuthorizationStatus
import com.monark.app.data.model.PaymentMethod
import com.monark.app.data.model.Subrole
import com.monark.app.data.model.SyncStatus
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.network.BancaConsultaResult
import com.monark.app.network.BancoMonarkClient
import com.monark.app.network.BancoMonarkConnectionResult
import com.monark.app.network.BancoMonarkQrRequest
import com.monark.app.network.SupabaseConfig
import com.monark.app.ui.components.BancoMonarkFullscreenQrDialog
import com.monark.app.ui.components.BancoMonarkMonogram
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkNavyLight
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAuthorizationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var decisionTarget by remember { mutableStateOf<Pair<AuthorizationRequest, Boolean>?>(null) }
    var reasonText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val scoped = remember(state.authorizations, currentUser) {
        state.authorizations.filter { a ->
            currentUser.canSeeAllLocations() || a.locationId == currentUser.assignedLocationId
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Autorizaciones Pendientes") },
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
                text = "RN-07 / RN-08: Descuentos <= 25%, anulaciones y ajustes los aprueba Gerente o Dueña; > 25% solo Dueña.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(scoped, key = { it.id }) { req ->
                    val statusColor = when (req.status) {
                        AuthorizationStatus.PENDIENTE -> MonarkWarning
                        AuthorizationStatus.APROBADA -> MonarkSuccess
                        AuthorizationStatus.RECHAZADA -> MonarkError
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(req.type.label, fontWeight = FontWeight.Bold)
                                StatusPill(req.status.label, statusColor)
                            }
                            Text(req.description)
                            Text("Solicitado por: ${req.requestedByName} · ${repo.locationName(req.locationId)}", style = MaterialTheme.typography.bodySmall)
                            if (req.requiresOwner) {
                                StatusPill("Requiere aprobación de Dueña (> 25%)", MonarkError)
                            }
                            if (req.status == AuthorizationStatus.PENDIENTE) {
                                val canApprove = !req.requiresOwner || currentUser.hasSubrole(Subrole.DUENA)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            reasonText = ""
                                            decisionTarget = req to true
                                        },
                                        enabled = canApprove
                                    ) { Text("Aprobar") }
                                    OutlinedButton(
                                        onClick = {
                                            reasonText = ""
                                            decisionTarget = req to false
                                        }
                                    ) { Text("Rechazar") }
                                }
                            } else {
                                Text("Decisión (${req.decidedByName}): ${req.decisionReason}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    decisionTarget?.let { (req, approve) ->
        AlertDialog(
            onDismissRequest = { decisionTarget = null },
            title = { Text(if (approve) "Aprobar solicitud" else "Rechazar solicitud") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(req.description, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Motivo obligatorio") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repo.decideAuthorization(req.id, approve, reasonText).fold(
                            onSuccess = {
                                feedback = "Solicitud ${if (approve) "aprobada" else "rechazada"}"
                                decisionTarget = null
                            },
                            onFailure = { feedback = it.message }
                        )
                    },
                    enabled = reasonText.isNotBlank()
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { decisionTarget = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffNotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var typeFilter by remember { mutableStateOf<String?>(null) }
    var branchFilter by remember(currentUser) {
        mutableStateOf(if (currentUser.canSeeAllLocations()) null else currentUser.assignedLocationId)
    }

    val visible = remember(state.notifications, currentUser, typeFilter, branchFilter) {
        state.notifications.filter { n ->
            n.targetCustomerId == null &&
                (n.targetSubroles.isEmpty() || n.targetSubroles.any { currentUser.hasSubrole(it) }) &&
                (currentUser.canSeeAllLocations() || n.locationId == null || n.locationId == currentUser.assignedLocationId) &&
                (branchFilter == null || n.locationId == branchFilter || n.locationId == null) &&
                (typeFilter == null || n.type.contains(typeFilter!!, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Centro de Notificaciones") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = { repo.markAllNotificationsReadForStaff() }) {
                        Text("Leer todo")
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("Todas") })
                FilterChip(selected = typeFilter == "STOCK", onClick = { typeFilter = "STOCK" }, label = { Text("Stock") })
                FilterChip(selected = typeFilter == "CAJA", onClick = { typeFilter = "CAJA" }, label = { Text("Caja") })
                FilterChip(selected = typeFilter == "VENTA", onClick = { typeFilter = "VENTA" }, label = { Text("Ventas") })
                FilterChip(selected = typeFilter == "LOTE", onClick = { typeFilter = "LOTE" }, label = { Text("Lotes") })
                FilterChip(selected = typeFilter == "VIP", onClick = { typeFilter = "VIP" }, label = { Text("VIP") })
                FilterChip(selected = typeFilter == "CREDITO", onClick = { typeFilter = "CREDITO" }, label = { Text("Créditos") })
                FilterChip(selected = typeFilter == "TRASLADO", onClick = { typeFilter = "TRASLADO" }, label = { Text("Traslados") })
                FilterChip(selected = typeFilter == "PROVEEDOR", onClick = { typeFilter = "PROVEEDOR" }, label = { Text("Proveedores") })
                FilterChip(selected = typeFilter == "ACCESO", onClick = { typeFilter = "ACCESO" }, label = { Text("Accesos") })
                FilterChip(selected = typeFilter == "AUTORIZACION", onClick = { typeFilter = "AUTORIZACION" }, label = { Text("Autoriz.") })
            }

            if (currentUser.canSeeAllLocations()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = branchFilter == null, onClick = { branchFilter = null }, label = { Text("Todas las sucursales") })
                    state.locations.forEach { loc ->
                        FilterChip(selected = branchFilter == loc.id, onClick = { branchFilter = loc.id }, label = { Text(loc.name) })
                    }
                }
            }

            if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No tienes alertas en esta categoría")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visible, key = { it.id }) { n ->
                        Card(
                            onClick = { repo.markNotificationRead(n.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(n.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    if (!n.isRead) StatusPill("Nueva", MonarkWarning)
                                }
                                Text(n.message, style = MaterialTheme.typography.bodySmall)
                                Text("${n.createdAt} · ${repo.locationName(n.locationId)}", style = MaterialTheme.typography.labelSmall)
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
fun OfflineSyncScreen(
    scannedCode: String? = null,
    onConsumeScannedCode: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val isOffline by repo.isOfflineMode.collectAsState()
    val isDeviceOnline by repo.isDeviceOnline.collectAsState()
    val syncStatus by repo.supabaseSyncStatus.collectAsState()
    val isSyncing by repo.isSyncingSupabase.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val hasSupabaseSession = !repo.currentSupabaseAccessToken().isNullOrBlank()

    var selectedTab by remember { mutableIntStateOf(0) }
    var bankUrlText by remember { mutableStateOf(BancoMonarkClient.getBaseUrl(context)) }
    var merchantText by remember { mutableStateOf(BancoMonarkClient.getMerchantName(context)) }
    var apiKeyText by remember { mutableStateOf(BancoMonarkClient.getApiKey(context)) }
    var savedBaseUrl by remember { mutableStateOf(BancoMonarkClient.getBaseUrl(context)) }

    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionResult by remember { mutableStateOf<BancoMonarkConnectionResult?>(null) }
    var isCreatingPreviewQr by remember { mutableStateOf(false) }
    var previewQr by remember { mutableStateOf<BancoMonarkQrRequest?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    var bancaCodeInput by remember { mutableStateOf("") }
    var isConsultingBanca by remember { mutableStateOf(false) }
    var isResolvingBanca by remember { mutableStateOf(false) }
    var consultedPayment by remember { mutableStateOf<BancaConsultaResult?>(null) }
    var cardBrandInput by remember { mutableStateOf("VISA") }
    var cardLast4Input by remember { mutableStateOf("") }
    var rejectReasonInput by remember { mutableStateOf("") }
    var bancaStatusMessage by remember { mutableStateOf<String?>(null) }
    var bancaStatusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            selectedTab = 0
            val extracted = BancoMonarkClient.extractPaymentUuid(scannedCode) ?: scannedCode.trim()
            bancaCodeInput = extracted
            onConsumeScannedCode()
            isConsultingBanca = true
            bancaStatusMessage = null
            val res = BancoMonarkClient.consultBancaPayment(
                rawCodeOrPayload = scannedCode,
                accessToken = repo.currentSupabaseAccessToken()
            )
            isConsultingBanca = false
            res.fold(
                onSuccess = {
                    consultedPayment = it
                    bancaStatusIsError = false
                },
                onFailure = { err ->
                    consultedPayment = null
                    bancaStatusIsError = true
                    bancaStatusMessage = err.message
                }
            )
        }
    }

    val qrOrders = remember(state.orders) {
        state.orders.filter {
            it.paymentMethod == PaymentMethod.QR_BANCO_MONARK || it.paymentMethod == PaymentMethod.COMBINADO
        }.asReversed()
    }
    val qrVolumeBs = remember(qrOrders) {
        qrOrders.sumOf { order ->
            when {
                order.qrAmountBs > 0.0 -> order.qrAmountBs
                order.paymentMethod == PaymentMethod.QR_BANCO_MONARK -> order.totalBs
                else -> 0.0
            }
        }
    }
    val pendingOfflineCount = remember(state.offlineQueue) {
        state.offlineQueue.count { it.status == SyncStatus.PENDIENTE }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Banco Monark y Red", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenScanner) {
                        Text("Escanear QR")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Dashboard Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(MonarkNavyDark, MonarkNavy, Color(0xFF253252))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    BancoMonarkMonogram(size = 42.dp)
                                    Column {
                                        Text(
                                            text = "BANCO MONARK",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.titleMedium,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = if (SupabaseConfig.isConfigured()) {
                                                "Supabase: Monark_Correc · QR Simple"
                                            } else {
                                                "Pasarela QR & Sincronización"
                                            },
                                            color = MonarkGold,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    color = if (isOffline) MonarkWarning else MonarkSuccess,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (isOffline) "Modo Offline" else "En línea",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroMetricTile(
                                    label = "Cobros QR",
                                    value = "${qrOrders.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                HeroMetricTile(
                                    label = "Volumen QR",
                                    value = formatBs(qrVolumeBs),
                                    modifier = Modifier.weight(1.25f)
                                )
                                HeroMetricTile(
                                    label = "Cola Offline",
                                    value = "$pendingOfflineCount",
                                    modifier = Modifier.weight(0.95f)
                                )
                            }
                        }
                    }
                }
            }

            // Selector segmentado
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Banco Monark")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Red y Cola Offline")
                    }
                }
            }

            if (selectedTab == 0) {
                // Banca Móvil · Consultar y Aprobar Pago (pago_banca)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MonarkGold.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Banca Móvil · Consultar y Aprobar Pago",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MonarkNavy,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    text = "pago_banca",
                                    color = MonarkNavy
                                )
                            }

                            Text(
                                text = "Consulta o resuelve en tiempo real los cobros QR o con tarjeta generados en Monark_Correc.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            Surface(
                                color = (if (hasSupabaseSession) MonarkSuccess else MonarkWarning).copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (hasSupabaseSession) {
                                        "Sesión Supabase activa: listo para consultar y resolver pago_banca"
                                    } else {
                                        "Modo PIN local: inicia sesión con \"Cuenta Supabase\" en Personal para consultar/aprobar pago_banca"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasSupabaseSession) MonarkSuccess else MonarkNavyDark,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    coroutineScope.launch { repo.syncWithSupabase() }
                                },
                                enabled = !isSyncing && !isOffline,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sincronizando Monark_Correc...")
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sincronizar catálogo y pedidos ahora")
                                }
                            }

                            syncStatus?.let { statusMsg ->
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonarkNavy
                                )
                            }

                            OutlinedTextField(
                                value = bancaCodeInput,
                                onValueChange = { bancaCodeInput = it },
                                label = { Text("Código UUID o texto del QR") },
                                placeholder = { Text("ej. 550e8400-e29b-41d4-a716-446655440000") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenScanner,
                                    enabled = !isConsultingBanca && !isResolvingBanca,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Escanear QR", maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        isConsultingBanca = true
                                        bancaStatusMessage = null
                                        coroutineScope.launch {
                                            val res = BancoMonarkClient.consultBancaPayment(
                                                rawCodeOrPayload = bancaCodeInput,
                                                accessToken = repo.currentSupabaseAccessToken()
                                            )
                                            isConsultingBanca = false
                                            res.fold(
                                                onSuccess = {
                                                    consultedPayment = it
                                                    bancaStatusIsError = false
                                                },
                                                onFailure = { err ->
                                                    consultedPayment = null
                                                    bancaStatusIsError = true
                                                    bancaStatusMessage = err.message
                                                }
                                            )
                                        }
                                    },
                                    enabled = !isConsultingBanca && !isResolvingBanca && bancaCodeInput.isNotBlank(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy)
                                ) {
                                    if (isConsultingBanca) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Consultando...")
                                    } else {
                                        Text("Consultar")
                                    }
                                }
                            }

                            consultedPayment?.let { pay ->
                                val stateColor = when (pay.estado.uppercase()) {
                                    "APROBADO" -> MonarkSuccess
                                    "PENDIENTE" -> MonarkWarning
                                    else -> MonarkError
                                }
                                Surface(
                                    color = MonarkNavyLight,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, stateColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                BancoMonarkMonogram(size = 32.dp)
                                                Column {
                                                    Text(
                                                        text = pay.comercio,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MonarkNavyDark,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Pedido #${pay.id_pedido} · Pago #${pay.id_pago}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                            StatusPill(text = pay.estado, color = stateColor)
                                        }

                                        HorizontalDivider(color = MonarkNavy.copy(alpha = 0.10f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Cliente: ${pay.cliente.ifBlank { "Cliente Monark" }}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MonarkNavyDark
                                                )
                                                Text(
                                                    text = "Método: ${pay.metodo}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            Text(
                                                text = formatBs(pay.monto),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MonarkNavy
                                            )
                                        }

                                        if (pay.estado.equals("PENDIENTE", ignoreCase = true)) {
                                            if (pay.metodo.equals("TARJETA", ignoreCase = true)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = cardBrandInput,
                                                        onValueChange = { cardBrandInput = it },
                                                        label = { Text("Marca (ej. VISA)") },
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = cardLast4Input,
                                                        onValueChange = {
                                                            if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                                                                cardLast4Input = it
                                                            }
                                                        },
                                                        label = { Text("Últimos 4") },
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = rejectReasonInput,
                                                onValueChange = { rejectReasonInput = it },
                                                label = { Text("Motivo (solo si se rechaza)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        isResolvingBanca = true
                                                        bancaStatusMessage = null
                                                        coroutineScope.launch {
                                                            val res = BancoMonarkClient.resolveBancaPayment(
                                                                codigoUuid = pay.codigo,
                                                                aprobado = true,
                                                                marca = if (pay.metodo.equals("TARJETA", true)) cardBrandInput else null,
                                                                ult4 = if (pay.metodo.equals("TARJETA", true)) cardLast4Input else null,
                                                                accessToken = repo.currentSupabaseAccessToken()
                                                            )
                                                            res.fold(
                                                                onSuccess = { resolved ->
                                                                    val refreshed = BancoMonarkClient.consultBancaPayment(
                                                                        pay.codigo,
                                                                        repo.currentSupabaseAccessToken()
                                                                    ).getOrNull()
                                                                    if (refreshed != null) consultedPayment = refreshed
                                                                    isResolvingBanca = false
                                                                    bancaStatusIsError = !resolved.estado.equals("APROBADO", true)
                                                                    bancaStatusMessage = if (resolved.id_venta != null) {
                                                                        coroutineScope.launch { repo.syncWithSupabase() }
                                                                        "Pago ${resolved.estado} · Venta #${resolved.id_venta} creada en Monark_Correc"
                                                                    } else {
                                                                        resolved.motivo ?: "Resultado: ${resolved.estado}"
                                                                    }
                                                                },
                                                                onFailure = { err ->
                                                                    isResolvingBanca = false
                                                                    bancaStatusIsError = true
                                                                    bancaStatusMessage = err.message
                                                                }
                                                            )
                                                        }
                                                    },
                                                    enabled = !isResolvingBanca,
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MonarkSuccess)
                                                ) {
                                                    Text("Aprobar Pago", fontWeight = FontWeight.Bold)
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        isResolvingBanca = true
                                                        bancaStatusMessage = null
                                                        coroutineScope.launch {
                                                            val res = BancoMonarkClient.resolveBancaPayment(
                                                                codigoUuid = pay.codigo,
                                                                aprobado = false,
                                                                motivo = rejectReasonInput.ifBlank { "Rechazado por operador" },
                                                                marca = if (pay.metodo.equals("TARJETA", true)) cardBrandInput else null,
                                                                ult4 = if (pay.metodo.equals("TARJETA", true)) cardLast4Input else null,
                                                                accessToken = repo.currentSupabaseAccessToken()
                                                            )
                                                            res.fold(
                                                                onSuccess = { resolved ->
                                                                    val refreshed = BancoMonarkClient.consultBancaPayment(
                                                                        pay.codigo,
                                                                        repo.currentSupabaseAccessToken()
                                                                    ).getOrNull()
                                                                    if (refreshed != null) consultedPayment = refreshed
                                                                    isResolvingBanca = false
                                                                    bancaStatusIsError = true
                                                                    bancaStatusMessage = resolved.motivo ?: "Pago ${resolved.estado}"
                                                                },
                                                                onFailure = { err ->
                                                                    isResolvingBanca = false
                                                                    bancaStatusIsError = true
                                                                    bancaStatusMessage = err.message
                                                                }
                                                            )
                                                        }
                                                    },
                                                    enabled = !isResolvingBanca,
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, MonarkError)
                                                ) {
                                                    Text("Rechazar", color = MonarkError, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            bancaStatusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    color = if (bancaStatusIsError) MonarkError else MonarkSuccess,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Configuración de Pasarela API
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MonarkNavy.copy(alpha = 0.10f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Configuración de Pasarela API",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MonarkNavy
                                )
                                StatusPill(
                                    text = when {
                                        savedBaseUrl.isNotBlank() -> "API Remota"
                                        SupabaseConfig.isConfigured() -> "Supabase Monark_Correc"
                                        else -> "Modo QR Local"
                                    },
                                    color = if (savedBaseUrl.isNotBlank() || SupabaseConfig.isConfigured()) MonarkSuccess else MonarkNavy
                                )
                            }

                            Text(
                                text = when {
                                    savedBaseUrl.isNotBlank() -> "Conectado a: $savedBaseUrl"
                                    SupabaseConfig.isConfigured() ->
                                        "Conectado directamente a Monark_Correc (pago_banca). Opcionalmente puedes indicar una API REST externa."
                                    else ->
                                        "Usando payload QR estándar local + deep link bancomonark://pay. Configura una URL para polling automático."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            OutlinedTextField(
                                value = bankUrlText,
                                onValueChange = { bankUrlText = it },
                                label = { Text("URL base Banco Monark (opcional)") },
                                placeholder = { Text("http://192.168.1.10:8080") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = bankUrlText.isBlank(),
                                    onClick = { bankUrlText = "" },
                                    label = { Text("Modo Local") }
                                )
                                FilterChip(
                                    selected = bankUrlText.trim() == "http://10.0.2.2:8080",
                                    onClick = { bankUrlText = "http://10.0.2.2:8080" },
                                    label = { Text("Emulador (10.0.2.2)") }
                                )
                                FilterChip(
                                    selected = bankUrlText.trim() == "http://192.168.1.10:8080",
                                    onClick = { bankUrlText = "http://192.168.1.10:8080" },
                                    label = { Text("Red LAN (192.168.1.10)") }
                                )
                            }

                            OutlinedTextField(
                                value = merchantText,
                                onValueChange = { merchantText = it },
                                label = { Text("Nombre de Comercio") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = apiKeyText,
                                onValueChange = { apiKeyText = it },
                                label = { Text("API Key / Token (opcional)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        BancoMonarkClient.setBaseUrl(context, bankUrlText)
                                        BancoMonarkClient.setMerchantName(context, merchantText)
                                        BancoMonarkClient.setApiKey(context, apiKeyText)
                                        savedBaseUrl = BancoMonarkClient.getBaseUrl(context)
                                        merchantText = BancoMonarkClient.getMerchantName(context)
                                        connectionResult = null
                                        feedback = if (savedBaseUrl.isBlank()) {
                                            "Configuración guardada en Modo QR local"
                                        } else {
                                            "Configuración de Banco Monark guardada"
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy)
                                ) {
                                    Text("Guardar")
                                }

                                OutlinedButton(
                                    onClick = {
                                        BancoMonarkClient.setBaseUrl(context, bankUrlText)
                                        BancoMonarkClient.setMerchantName(context, merchantText)
                                        BancoMonarkClient.setApiKey(context, apiKeyText)
                                        savedBaseUrl = BancoMonarkClient.getBaseUrl(context)
                                        isTestingConnection = true
                                        connectionResult = null
                                        coroutineScope.launch {
                                            connectionResult = BancoMonarkClient.testConnection(context)
                                            isTestingConnection = false
                                        }
                                    },
                                    enabled = !isTestingConnection,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (isTestingConnection) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Probando...")
                                    } else {
                                        Text("Probar conexión")
                                    }
                                }
                            }

                            connectionResult?.let { result ->
                                val color = if (result.success) MonarkSuccess else MonarkError
                                Surface(
                                    color = color.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (result.success) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = color,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = result.message,
                                            color = color,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    isCreatingPreviewQr = true
                                    coroutineScope.launch {
                                        previewQr = BancoMonarkClient.createDynamicQr(
                                            context = context,
                                            amountBs = 1.00,
                                            reference = "TEST-${System.currentTimeMillis().toString().takeLast(4)}",
                                            branchId = "SUC_TEST"
                                        )
                                        isCreatingPreviewQr = false
                                    }
                                },
                                enabled = !isCreatingPreviewQr,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isCreatingPreviewQr) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Vista previa QR de prueba (Bs 1.00)")
                            }

                            feedback?.let {
                                Text(it, color = MonarkNavy, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Últimos movimientos QR Banco Monark
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Últimos movimientos QR Banco Monark",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavy
                        )
                        Text(
                            text = "${qrOrders.take(10).size} de ${qrOrders.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                if (qrOrders.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MonarkNavyLight)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MonarkNavy)
                                Text(
                                    text = "Aún no hay cobros QR registrados",
                                    fontWeight = FontWeight.Bold,
                                    color = MonarkNavy
                                )
                                Text(
                                    text = "Los pagos realizados en POS, Checkout Online o Reservas con QR Banco Monark aparecerán aquí.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                } else {
                    items(qrOrders.take(10), key = { it.id }) { order ->
                        val qrAmt = if (order.qrAmountBs > 0.0) order.qrAmountBs else order.totalBs
                        val isCombined = order.paymentMethod == PaymentMethod.COMBINADO
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, MonarkNavy.copy(alpha = 0.08f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        BancoMonarkMonogram(size = 28.dp)
                                        Column {
                                            Text(
                                                text = "${order.receiptNumber} · ${order.customerName}",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${repo.locationName(order.pickupLocationId ?: order.locationId)} · ${order.createdAt}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatBs(qrAmt),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MonarkNavy,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        StatusPill(
                                            text = if (isCombined) "Combinado" else "Pagado",
                                            color = if (isCombined) MonarkNavy else MonarkSuccess
                                        )
                                    }
                                }

                                val refText = order.bankTransactionId ?: order.qrId
                                if (!refText.isNullOrBlank()) {
                                    Surface(
                                        color = MonarkNavyLight,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (!order.bankTransactionId.isNullOrBlank() && !order.qrId.isNullOrBlank()) {
                                                "QR: ${order.qrId} · Tx: ${order.bankTransactionId}"
                                            } else {
                                                "Ref Banco Monark: $refText"
                                            },
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonarkNavyDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Pestaña 1: Red y Cola Offline
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MonarkNavy.copy(alpha = 0.10f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Red del dispositivo", fontWeight = FontWeight.Bold)
                                StatusPill(
                                    text = if (isDeviceOnline) "Internet detectado" else "Sin internet",
                                    color = if (isDeviceOnline) MonarkSuccess else MonarkError
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Modo sin conexión (RNF-05 / RNF-06)", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (isOffline) {
                                            "Sin internet: ventas en efectivo y stock usan caché local."
                                        } else {
                                            "Conectado: operaciones en línea."
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Switch(
                                    checked = isOffline,
                                    onCheckedChange = { offline ->
                                        repo.toggleOfflineMode(offline)
                                        if (!offline) {
                                            val (synced, conflicts) = repo.syncOfflineQueue()
                                            if (synced > 0 || conflicts > 0) {
                                                feedback = "Sincronizado: $synced ok, $conflicts conflicto(s) (RN-06)"
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            if (isOffline) {
                                feedback = "Desactiva el modo sin conexión para sincronizar."
                            } else {
                                val (synced, conflicts) = repo.syncOfflineQueue()
                                feedback = "Sincronización completada: $synced enviada(s), $conflicts conflicto(s)."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sincronizar Cola Pendiente")
                    }
                }

                feedback?.let { msg ->
                    item {
                        Text(msg, color = MonarkNavy, fontWeight = FontWeight.SemiBold)
                    }
                }

                item {
                    Text(
                        text = "Cola de operaciones (${state.offlineQueue.size})",
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavy
                    )
                }

                if (state.offlineQueue.isEmpty()) {
                    item {
                        Text("No hay operaciones offline registradas.", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    items(state.offlineQueue, key = { it.id }) { op ->
                        val color = when (op.status) {
                            SyncStatus.PENDIENTE -> MonarkWarning
                            SyncStatus.SINCRONIZADO -> MonarkSuccess
                            SyncStatus.CONFLICTO -> MonarkError
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(op.saleOrder.receiptNumber, fontWeight = FontWeight.Bold)
                                    StatusPill(op.status.label, color)
                                }
                                Text("Monto: ${op.saleOrder.totalBs} Bs · ${op.createdAt}", style = MaterialTheme.typography.bodySmall)
                                op.conflictNote?.let {
                                    Text(it, color = MonarkError, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewQr?.let { qr ->
        BancoMonarkFullscreenQrDialog(
            qr = qr,
            branchLabel = "Vista previa de pasarela",
            onDismiss = { previewQr = null },
            onOpenBankApp = {
                val opened = BancoMonarkClient.openBancoMonarkApp(context, qr)
                if (!opened) {
                    feedback = "App Banco Monark no instalada en este dispositivo."
                }
            }
        )
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = MonarkGold,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffProfileScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var newPin by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mi Perfil y PIN") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(currentUser.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(currentUser.email, style = MaterialTheme.typography.bodyMedium)
                    Text("Rol: ${currentUser.role.label}", style = MaterialTheme.typography.bodySmall)
                    Text("Subroles: ${currentUser.subroles.joinToString(" + ") { it.label }}", style = MaterialTheme.typography.bodySmall)
                    Text("Ubicación asignada: ${repo.locationName(currentUser.assignedLocationId)}", style = MaterialTheme.typography.bodySmall)
                }
            }

            Text("Cambiar PIN de acceso rápido (4 dígitos)", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = newPin,
                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPin = it },
                label = { Text("Nuevo PIN") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    repo.updateStaffPin(newPin).fold(
                        onSuccess = {
                            isError = false
                            feedback = "PIN actualizado correctamente"
                            newPin = ""
                        },
                        onFailure = {
                            isError = true
                            feedback = it.message
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Actualizar PIN")
            }

            feedback?.let {
                Text(it, color = if (isError) MonarkError else MonarkSuccess, fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    repo.logout()
                    onLogout()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cerrar Sesión")
            }
        }
    }
}
