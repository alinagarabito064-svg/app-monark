package com.monark.app.ui.staff

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.monark.app.R
import com.monark.app.data.model.AuthorizationStatus
import com.monark.app.data.model.Subrole
import com.monark.app.data.model.SyncStatus
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.OfflineBanner
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffHomeScreen(
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val isOffline by repo.isOfflineMode.collectAsState()

    val currentUser = user ?: return
    val isOwner = currentUser.hasSubrole(Subrole.DUENA)
    val isGeneralManager = currentUser.hasSubrole(Subrole.GERENTE_GENERAL)
    val isBranchManager = currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL)
    val isManagerOrOwner = isOwner || isGeneralManager || isBranchManager
    val isCashier = currentUser.hasSubrole(Subrole.CAJERO)
    val isSeller = currentUser.hasSubrole(Subrole.VENDEDOR)
    val isWarehouse = currentUser.hasSubrole(Subrole.ALMACENERO)

    var selectedLocationFilter by remember(currentUser) {
        mutableStateOf(if (currentUser.canSeeAllLocations()) null else currentUser.assignedLocationId)
    }
    var showRealtimeDetails by remember { mutableStateOf(false) }

    val pendingSyncCount = state.offlineQueue.count { it.status == SyncStatus.PENDIENTE }
    val unreadNotifs = state.notifications.count { n ->
        !n.isRead && n.targetCustomerId == null &&
            (n.targetSubroles.isEmpty() || n.targetSubroles.any { currentUser.hasSubrole(it) }) &&
            (currentUser.canSeeAllLocations() || n.locationId == null || n.locationId == currentUser.assignedLocationId)
    }
    val pendingAuths = state.authorizations.count { a ->
        a.status == AuthorizationStatus.PENDIENTE &&
            (currentUser.canSeeAllLocations() || a.locationId == currentUser.assignedLocationId)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.monark_logo),
                            contentDescription = "MONARK",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(34.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("· Personal", fontWeight = FontWeight.Bold, color = MonarkNavy)
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigate("staff_notifications") }) {
                        BadgedBox(badge = {
                            if (unreadNotifs > 0) Badge { Text("$unreadNotifs") }
                        }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notificaciones")
                        }
                    }
                    IconButton(onClick = { onNavigate("staff_profile") }) {
                        Icon(Icons.Default.Person, contentDescription = "Mi Perfil")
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
        ) {
            OfflineBanner(
                isOffline = isOffline,
                pendingCount = pendingSyncCount,
                onClick = { onNavigate("staff_sync") }
            )

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Tarjeta de identidad y combinación de subroles (Sección 2.2 / 6.5)
                Card(colors = CardDefaults.cardColors(containerColor = MonarkNavy)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(currentUser.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Rol: ${currentUser.role.label} · Subrol(es): ${currentUser.subroles.joinToString(" + ") { it.label }}",
                            color = MonarkGold,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Alcance: ${repo.locationName(currentUser.assignedLocationId)}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                // Panel en tiempo real (Dueña, Gerente general, Gerente de sucursal) - REP-01
                if (isManagerOrOwner) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Panel en tiempo real (REP-01)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showRealtimeDetails = !showRealtimeDetails }) {
                            Text(if (showRealtimeDetails) "Ocultar detalle" else "Ver detalle")
                        }
                    }

                    if (currentUser.canSeeAllLocations()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedLocationFilter == null,
                                onClick = { selectedLocationFilter = null },
                                label = { Text("Todas") }
                            )
                            state.locations.forEach { loc ->
                                FilterChip(
                                    selected = selectedLocationFilter == loc.id,
                                    onClick = { selectedLocationFilter = loc.id },
                                    label = { Text(loc.name) }
                                )
                            }
                        }
                    }

                    val scopedOrders = state.orders.filter { o ->
                        o.status != "Anulado" && (selectedLocationFilter == null || o.locationId == selectedLocationFilter)
                    }
                    val totalSalesBs = scopedOrders.sumOf { it.totalBs }
                    val openSessionsList = state.cashSessions.filter { s ->
                        s.isOpen && (selectedLocationFilter == null || s.locationId == selectedLocationFilter)
                    }
                    val criticalVariants = state.variants.filter { v ->
                        if (selectedLocationFilter != null) {
                            v.stockAt(selectedLocationFilter!!) <= v.criticalStock
                        } else {
                            v.stockByLocation.values.any { it <= v.criticalStock }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Ventas del día (${scopedOrders.size})", formatBs(totalSalesBs), MonarkSuccess, Modifier.weight(1f))
                        KpiCard("Stock crítico", "${criticalVariants.size} var.", if (criticalVariants.isNotEmpty()) MonarkError else MonarkSuccess, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Cajas abiertas", "${openSessionsList.size}", MonarkNavy, Modifier.weight(1f))
                        KpiCard("Autorizaciones", "$pendingAuths pend.", if (pendingAuths > 0) MonarkWarning else MonarkNavy, Modifier.weight(1f))
                    }

                    if (showRealtimeDetails) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Estado de cajas abiertas", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                if (openSessionsList.isEmpty()) {
                                    Text("No hay cajas abiertas en este alcance.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    openSessionsList.forEach { sess ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${sess.cashierName} (${repo.locationName(sess.locationId)})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text(formatBs(sess.expectedCashBs()), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MonarkSuccess)
                                        }
                                    }
                                }
                                HorizontalDivider()
                                Text("Variantes en stock crítico (<= 1 u.)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                if (criticalVariants.isEmpty()) {
                                    Text("Sin variantes en estado crítico.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    criticalVariants.take(5).forEach { v ->
                                        val prod = state.products.firstOrNull { it.id == v.productId }
                                        val qty = if (selectedLocationFilter != null) v.stockAt(selectedLocationFilter!!) else v.stockByLocation.values.minOrNull() ?: 0
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${prod?.name ?: v.sku} (${v.label()})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text("$qty u.", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MonarkError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Módulos por permisos estrictos de cada rol
                Text("Módulos habilitados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                if (isOwner) {
                    StaffActionRow(
                        title = "Reportes Ejecutivos y Utilidad",
                        subtitle = "Ventas, costos, márgenes, sucursales y cajas",
                        icon = Icons.AutoMirrored.Filled.List
                    ) { onNavigate("staff_reports") }

                    StaffActionRow(
                        title = "Autorizaciones pendientes ($pendingAuths)",
                        subtitle = "Aprobar descuentos > 25%, anulaciones, ajustes y promos",
                        icon = Icons.Default.CheckCircle,
                        badgeColor = if (pendingAuths > 0) MonarkWarning else null
                    ) { onNavigate("staff_authorizations") }

                    StaffActionRow(
                        title = "Promociones y Ofertas",
                        subtitle = "Crear, autorizar o eliminar promociones",
                        icon = Icons.Default.Star
                    ) { onNavigate("staff_promotions") }

                    StaffActionRow(
                        title = "Stock, Precios y Mínimos",
                        subtitle = "Modificar precios de venta, costos y umbrales mínimos",
                        icon = Icons.Default.Edit
                    ) { onNavigate("staff_stock") }

                    StaffActionRow(
                        title = "Conexión y Banco Monark",
                        subtitle = "Pasarela QR, movimientos y estado de red",
                        icon = Icons.Default.Info,
                        badgeColor = if (isOffline || pendingSyncCount > 0) MonarkWarning else MonarkSuccess
                    ) { onNavigate("staff_sync") }
                } else if (isGeneralManager) {
                    StaffActionRow(
                        title = "Reportes de Sucursales",
                        subtitle = "Comparativo de todas las sucursales, cajas y devoluciones",
                        icon = Icons.AutoMirrored.Filled.List
                    ) { onNavigate("staff_reports") }

                    StaffActionRow(
                        title = "Autorizaciones ($pendingAuths)",
                        subtitle = "Traslados, devoluciones/anulaciones, promociones y descuentos",
                        icon = Icons.Default.CheckCircle,
                        badgeColor = if (pendingAuths > 0) MonarkWarning else null
                    ) { onNavigate("staff_authorizations") }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StaffSmallCard("Traslados", "Autorizar y supervisar", Icons.Default.Refresh, Modifier.weight(1f)) {
                            onNavigate("staff_transfers")
                        }
                        StaffSmallCard("Promociones", "Autorizar promos", Icons.Default.Star, Modifier.weight(1f)) {
                            onNavigate("staff_promotions")
                        }
                    }

                    StaffActionRow(
                        title = "Stock de Sucursales",
                        subtitle = "Consulta de inventario en todas las ubicaciones (sin costos)",
                        icon = Icons.Default.Search
                    ) { onNavigate("staff_stock") }

                    StaffActionRow(
                        title = "Conexión y Banco Monark",
                        subtitle = if (isOffline) "Sin conexión · Pasarela QR y $pendingSyncCount pendiente(s)" else "Pasarela QR, movimientos y $pendingSyncCount en cola",
                        icon = Icons.Default.Info,
                        badgeColor = if (isOffline || pendingSyncCount > 0) MonarkWarning else MonarkSuccess
                    ) { onNavigate("staff_sync") }
                } else if (isBranchManager) {
                    StaffActionRow(
                        title = "Reportes de Mi Sucursal y Empleados",
                        subtitle = "Ventas, equipo de sucursal, cajas y devoluciones",
                        icon = Icons.AutoMirrored.Filled.List
                    ) { onNavigate("staff_reports") }

                    StaffActionRow(
                        title = "Autorizaciones ($pendingAuths)",
                        subtitle = "Aprobar descuentos <= 25%, promociones y traslados",
                        icon = Icons.Default.CheckCircle,
                        badgeColor = if (pendingAuths > 0) MonarkWarning else null
                    ) { onNavigate("staff_authorizations") }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StaffSmallCard("Traslados", "Autorizar en sucursal", Icons.Default.Refresh, Modifier.weight(1f)) {
                            onNavigate("staff_transfers")
                        }
                        StaffSmallCard("Promociones", "Aprobar o proponer", Icons.Default.Star, Modifier.weight(1f)) {
                            onNavigate("staff_promotions")
                        }
                    }

                    val pendingOnlineCount = state.orders.count {
                        it.isOnlineOrder && it.status != "Entregado" && it.status != "Anulado" &&
                            it.locationId == currentUser.assignedLocationId
                    }
                    StaffActionRow(
                        title = "Pedidos Online y Envíos (Mapa) ($pendingOnlineCount)",
                        subtitle = "Ver ruta en mapa, actualizar a En camino / Entregado",
                        icon = Icons.Default.LocationOn,
                        badgeColor = if (pendingOnlineCount > 0) MonarkAccent else null
                    ) { onNavigate("staff_deliveries") }

                    StaffActionRow(
                        title = "Stock de Mi Sucursal",
                        subtitle = "Disponibilidad por variante y escáner (sin costos)",
                        icon = Icons.Default.Search
                    ) { onNavigate("staff_stock") }

                    StaffActionRow(
                        title = "Conexión y Banco Monark",
                        subtitle = if (isOffline) "Sin conexión · Pasarela QR y $pendingSyncCount pendiente(s)" else "Pasarela QR, movimientos y $pendingSyncCount en cola",
                        icon = Icons.Default.Info,
                        badgeColor = if (isOffline || pendingSyncCount > 0) MonarkWarning else MonarkSuccess
                    ) { onNavigate("staff_sync") }
                } else {
                    if (isCashier) {
                        val openSession = repo.getOpenSessionForCashier(currentUser.id)
                        StaffActionRow(
                            title = if (openSession != null) "Caja Abierta · Movimientos y Cierre" else "Apertura de Caja",
                            subtitle = if (openSession != null) "Esperado: ${formatBs(openSession.expectedCashBs())}" else "Abrir turno con monto inicial",
                            icon = Icons.Default.Lock,
                            badgeColor = if (openSession != null) MonarkSuccess else MonarkAccent
                        ) { onNavigate("staff_cash_register") }

                        StaffActionRow(
                            title = "Punto de Venta y Cobro",
                            subtitle = "Escáner, carrito, QR Banco Monark / Efectivo y comprobante",
                            icon = Icons.Default.ShoppingCart
                        ) { onNavigate("staff_pos") }
                    }

                    if (isSeller) {
                        StaffActionRow(
                            title = "Venta desde la App (Piso de venta)",
                            subtitle = "Escáner, carrito y cobro de mis ventas (sin otros empleados)",
                            icon = Icons.Default.ShoppingCart
                        ) { onNavigate("staff_pos") }
                    }

                    StaffActionRow(
                        title = "Consulta de Stock y Escáner",
                        subtitle = if (currentUser.canSeeSalePrices()) "Buscar SKU, cámara y stock en sucursales" else "Stock por ubicación (sin precios de venta RN-02)",
                        icon = Icons.Default.Search
                    ) { onNavigate("staff_stock") }

                    if (isSeller) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StaffSmallCard("Mis Reservas", "Con imagen y 7 días", Icons.Default.DateRange, Modifier.weight(1f)) {
                                onNavigate("staff_reservations")
                            }
                            StaffSmallCard("Clientes", "Alta y búsqueda", Icons.Default.Person, Modifier.weight(1f)) {
                                onNavigate("staff_customers")
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StaffSmallCard("Mis Comisiones", "3% ventas pagadas", Icons.Default.Star, Modifier.weight(1f)) {
                                onNavigate("staff_commissions")
                            }
                            StaffSmallCard("Mis Metas", "Avance mensual", Icons.Default.Check, Modifier.weight(1f)) {
                                onNavigate("staff_goals")
                            }
                        }
                        StaffActionRow(
                            title = "Mis Ventas",
                            subtitle = "Solo mis ventas y solicitud de cambio/anulación",
                            icon = Icons.AutoMirrored.Filled.List
                        ) { onNavigate("staff_my_sales") }
                    }

                    if (isCashier) {
                        StaffActionRow(
                            title = "Mis Ventas del Turno y Anulaciones",
                            subtitle = "Historial del turno, reenvío y solicitud de anulación",
                            icon = Icons.AutoMirrored.Filled.List
                        ) { onNavigate("staff_my_sales") }

                        val pendingOnlineCount = state.orders.count {
                            it.isOnlineOrder && it.status != "Entregado" && it.status != "Anulado" &&
                                it.locationId == currentUser.assignedLocationId
                        }
                        StaffActionRow(
                            title = "Pedidos Online y Envíos (Mapa) ($pendingOnlineCount)",
                            subtitle = "Ver ruta en mapa, actualizar a En camino / Entregado",
                            icon = Icons.Default.LocationOn,
                            badgeColor = if (pendingOnlineCount > 0) MonarkAccent else null
                        ) { onNavigate("staff_deliveries") }
                    }

                    if (isWarehouse) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StaffSmallCard("Inventario Físico", "Conteo y diferencias", Icons.Default.Edit, Modifier.weight(1f)) {
                                onNavigate("staff_physical_count")
                            }
                            StaffSmallCard("Traslados", "Envío y recepción", Icons.Default.Refresh, Modifier.weight(1f)) {
                                onNavigate("staff_transfers")
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StaffSmallCard("Lotes y Vencim.", "Despacho FEFO", Icons.Default.Warning, Modifier.weight(1f)) {
                                onNavigate("staff_batches")
                            }
                            StaffSmallCard("Defectuosa", "Separar y resolver", Icons.Default.Delete, Modifier.weight(1f)) {
                                onNavigate("staff_defective")
                            }
                        }
                        StaffActionRow(
                            title = "Recepción de Mercadería",
                            subtitle = "Con o sin orden de compra · faltantes y defectuosos",
                            icon = Icons.Default.Add
                        ) { onNavigate("staff_receiving") }
                    }

                    if (isCashier || isSeller) {
                        StaffActionRow(
                            title = "Conexión y Sincronización (RNF-05)",
                            subtitle = if (isOffline) "Trabajando SIN CONEXIÓN · $pendingSyncCount pendiente(s)" else "En línea · $pendingSyncCount en cola",
                            icon = Icons.Default.Info,
                            badgeColor = if (isOffline || pendingSyncCount > 0) MonarkWarning else MonarkSuccess
                        ) { onNavigate("staff_sync") }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun StaffActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeColor: Color? = null,
    onClick: () -> Unit
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MonarkNavy, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badgeColor != null) {
                StatusPill("●", badgeColor)
            }
        }
    }
}

@Composable
private fun StaffSmallCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(onClick = onClick, modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = MonarkNavy)
            Spacer(modifier = Modifier.height(6.dp))
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
