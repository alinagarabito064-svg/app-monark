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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.monark.app.data.model.AuthorizationStatus
import com.monark.app.data.model.AuthorizationType
import com.monark.app.data.model.Department
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.Subrole
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffReportsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    val isOwner = currentUser.hasSubrole(Subrole.DUENA)
    val isGeneralManager = currentUser.hasSubrole(Subrole.GERENTE_GENERAL)
    val canSeeAllBranches = isOwner || isGeneralManager
    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }

    var selectedBranchId by remember(currentUser) {
        mutableStateOf(if (canSeeAllBranches) null else (currentUser.assignedLocationId ?: "SUC_CENTRAL"))
    }

    val scopedOrders = remember(state.orders, selectedBranchId) {
        state.orders.filter { o ->
            selectedBranchId == null || o.locationId == selectedBranchId
        }
    }
    val paidOrders = remember(scopedOrders) { scopedOrders.filter { it.status != "Anulado" } }
    val annulledOrders = remember(scopedOrders) { scopedOrders.filter { it.status == "Anulado" } }

    val totalRevenue = paidOrders.sumOf { it.totalBs }
    val estimatedCost = remember(paidOrders, state.products) {
        paidOrders.sumOf { order ->
            order.items.sumOf { item ->
                val prod = state.products.firstOrNull { it.id == item.productId }
                (prod?.costPriceBs ?: 0.0) * item.quantity
            }
        }
    }
    val grossProfit = (totalRevenue - estimatedCost).coerceAtLeast(0.0)
    val marginPct = if (totalRevenue > 0) (grossProfit / totalRevenue) * 100.0 else 0.0

    val scopedEmployees = remember(state.users, selectedBranchId) {
        state.users.filter { u ->
            u.isStaff() && !u.hasSubrole(Subrole.DUENA) &&
                (selectedBranchId == null || u.assignedLocationId == selectedBranchId)
        }
    }
    val scopedSessions = remember(state.cashSessions, selectedBranchId) {
        state.cashSessions.filter { s -> selectedBranchId == null || s.locationId == selectedBranchId }
    }
    val criticalVariants = remember(state.variants, selectedBranchId) {
        state.variants.filter { v ->
            if (selectedBranchId != null) v.stockAt(selectedBranchId!!) <= v.criticalStock
            else v.stockByLocation.values.any { it <= v.criticalStock }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when {
                            isOwner -> "Reportes Ejecutivos (Dueña)"
                            isGeneralManager -> "Reportes de Sucursales"
                            else -> "Reportes · ${repo.locationName(selectedBranchId)}"
                        }
                    )
                },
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
            if (canSeeAllBranches) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBranchId == null,
                        onClick = { selectedBranchId = null },
                        label = { Text("Todas las sucursales") }
                    )
                    branches.forEach { b ->
                        FilterChip(
                            selected = selectedBranchId == b.id,
                            onClick = { selectedBranchId = b.id },
                            label = { Text(b.name) }
                        )
                    }
                }
            } else {
                StatusPill("Alcance: Solo ${repo.locationName(selectedBranchId)}", MonarkNavy)
            }

            // Resumen de Ventas
            Card(colors = CardDefaults.cardColors(containerColor = MonarkNavy)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ventas totales (${paidOrders.size} operaciones)",
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = formatBs(totalRevenue),
                        color = MonarkGold,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isOwner) {
                        HorizontalDivider(color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Costo estimado:", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                            Text(formatBs(estimatedCost), color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Utilidad bruta (solo Dueña):", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${formatBs(grossProfit)} (${String.format(Locale.US, "%.1f", marginPct)}%)",
                                color = MonarkGold,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text(
                            text = "RN-01 / RN-02: Costos y márgenes globales restringidos a Administración.",
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Comparativo por sucursal (solo Dueña y Gerente General)
            if (canSeeAllBranches) {
                Text("Comparativo por sucursal (REP-05)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                branches.forEach { b ->
                    val bOrders = state.orders.filter { it.locationId == b.id && it.status != "Anulado" }
                    val bTotal = bOrders.sumOf { it.totalBs }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(b.name, fontWeight = FontWeight.Bold)
                                Text("${bOrders.size} ventas registradas", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(formatBs(bTotal), fontWeight = FontWeight.Bold, color = MonarkSuccess)
                        }
                    }
                }
            }

            // Empleados y desempeño (Gerente de Sucursal ve los de su sucursal; Dueña/G. General según filtro)
            Text(
                text = if (canSeeAllBranches) "Equipo y comisiones (REP-07)" else "Empleados de ${repo.locationName(selectedBranchId)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            scopedEmployees.forEach { emp ->
                val empSales = state.orders.filter { it.sellerId == emp.id && it.status != "Anulado" }
                val empTotal = empSales.sumOf { it.totalBs }
                val empCommission = empTotal * 0.03
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(emp.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(emp.subroles.joinToString("+") { it.label }, MonarkNavy)
                        }
                        if (emp.hasSubrole(Subrole.VENDEDOR)) {
                            Text(
                                text = "Ventas: ${formatBs(empTotal)} (${empSales.size}) · Comisión 3%: ${formatBs(empCommission)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (emp.monthlyGoalBs > 0) {
                                val pct = ((empTotal / emp.monthlyGoalBs) * 100).toInt()
                                Text("Meta: ${formatBs(emp.monthlyGoalBs)} ($pct%)", style = MaterialTheme.typography.labelSmall, color = MonarkSuccess)
                            }
                        } else {
                            Text("Ubicación: ${repo.locationName(emp.assignedLocationId)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Arqueos y Cajas (REP-10)
            Text("Cajas y arqueos (REP-10)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (scopedSessions.isEmpty()) {
                Text("Sin sesiones de caja en este alcance.", style = MaterialTheme.typography.bodySmall)
            } else {
                scopedSessions.forEach { sess ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sess.cashierName, fontWeight = FontWeight.Bold)
                                StatusPill(if (sess.isOpen) "Abierta" else "Cerrada", if (sess.isOpen) MonarkSuccess else MonarkNavy)
                            }
                            Text("${repo.locationName(sess.locationId)} · Esperado: ${formatBs(sess.expectedCashBs())} · QR: ${formatBs(sess.qrSalesBs)}", style = MaterialTheme.typography.bodySmall)
                            sess.differenceBs?.let { diff ->
                                Text("Diferencia de cierre: ${formatBs(diff)}", color = if (kotlin.math.abs(diff) > 100.0) MonarkError else MonarkSuccess, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Devoluciones / Anulaciones y Stock crítico
            Text("Devoluciones, anulaciones y stock crítico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ventas anuladas en alcance: ${annulledOrders.size}", fontWeight = FontWeight.SemiBold)
                    Text("Variantes con stock crítico (<= 1 u.): ${criticalVariants.size}", fontWeight = FontWeight.SemiBold, color = if (criticalVariants.isNotEmpty()) MonarkError else MonarkSuccess)
                    val pendingReturns = state.authorizations.count {
                        it.type == AuthorizationType.ANULACION_VENTA && it.status == AuthorizationStatus.PENDIENTE &&
                            (selectedBranchId == null || it.locationId == selectedBranchId)
                    }
                    Text("Solicitudes de devolución/anulación pendientes: $pendingReturns", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPromotionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    val isOwner = currentUser.hasSubrole(Subrole.DUENA)
    val canApprove = isOwner || currentUser.hasSubrole(Subrole.GERENTE_GENERAL) || currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL)
    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }

    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("15") }
    var validUntil by remember { mutableStateOf("2026-12-31") }
    var vipOnly by remember { mutableStateOf(false) }
    var selectedDept by remember { mutableStateOf<Department?>(null) }
    var selectedLocId by remember(currentUser) {
        mutableStateOf(if (currentUser.canSeeAllLocations()) null else currentUser.assignedLocationId)
    }
    var feedback by remember { mutableStateOf<String?>(null) }

    val visiblePromotions = remember(state.promotions, currentUser) {
        state.promotions.filter { p ->
            currentUser.canSeeAllLocations() || p.locationId == null || p.locationId == currentUser.assignedLocationId
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Promociones (RF-10)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (canApprove) {
                        IconButton(onClick = { showCreate = !showCreate }) {
                            Icon(Icons.Default.Add, contentDescription = "Nueva promoción")
                        }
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
            if (showCreate && canApprove) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isOwner) "Crear Promoción" else "Proponer Promoción", fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { if (it.all { c -> c.isDigit() }) discountText = it },
                                label = { Text("Descuento (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = validUntil,
                                onValueChange = { validUntil = it },
                                label = { Text("Válido hasta") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = selectedDept == null, onClick = { selectedDept = null }, label = { Text("Todos dept.") })
                            Department.entries.forEach { d ->
                                FilterChip(selected = selectedDept == d, onClick = { selectedDept = d }, label = { Text(d.label) })
                            }
                        }
                        if (currentUser.canSeeAllLocations()) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = selectedLocId == null, onClick = { selectedLocId = null }, label = { Text("Todas las tiendas") })
                                branches.forEach { b ->
                                    FilterChip(selected = selectedLocId == b.id, onClick = { selectedLocId = b.id }, label = { Text(b.name) })
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = vipOnly, onCheckedChange = { vipOnly = it })
                            Text("Solo clientes VIP")
                        }
                        Button(
                            onClick = {
                                repo.createPromotion(
                                    title = title,
                                    description = description,
                                    discountPercent = discountText.toIntOrNull() ?: 0,
                                    department = selectedDept,
                                    vipOnly = vipOnly,
                                    validUntil = validUntil,
                                    locationId = selectedLocId
                                ).fold(
                                    onSuccess = {
                                        feedback = if (it.isApproved) "Promoción '${it.title}' activada" else "Promoción enviada a aprobación"
                                        title = ""; description = ""; showCreate = false
                                    },
                                    onFailure = { feedback = it.message }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isOwner) "Publicar Promoción" else "Enviar a Aprobación")
                        }
                    }
                }
            }

            feedback?.let { Text(it, color = MonarkSuccess, fontWeight = FontWeight.SemiBold) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visiblePromotions, key = { it.id }) { promo ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(promo.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = if (promo.isApproved) "-${promo.discountPercent}% Activa" else "Pendiente (${promo.discountPercent}%)",
                                    color = if (promo.isApproved) MonarkSuccess else MonarkWarning
                                )
                            }
                            Text(promo.description, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Vence: ${promo.validUntil} · ${if (promo.vipOnly) "Solo VIP" else "General"} · ${promo.locationId?.let { repo.locationName(it) } ?: "Todas"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!promo.isApproved && canApprove) {
                                    Button(onClick = {
                                        repo.approvePromotion(promo.id, true).onSuccess {
                                            feedback = "Promoción '${promo.title}' autorizada"
                                        }
                                    }) { Text("Autorizar") }
                                    OutlinedButton(onClick = {
                                        repo.approvePromotion(promo.id, false).onSuccess {
                                            feedback = "Promoción rechazada"
                                        }
                                    }) { Text("Rechazar") }
                                }
                                if (isOwner) {
                                    IconButton(onClick = {
                                        repo.deletePromotion(promo.id)
                                        feedback = "Promoción eliminada"
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MonarkError)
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
