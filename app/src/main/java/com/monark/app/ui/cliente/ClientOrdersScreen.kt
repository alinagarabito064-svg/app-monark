package com.monark.app.ui.cliente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import coil.compose.AsyncImage
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.SaleOrder
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.MonarkOsmMapView
import com.monark.app.ui.components.ReceiptDialog
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.components.openExternalMapDirections
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientOrdersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    var selectedOrder by remember { mutableStateOf<SaleOrder?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Activos, 1 = Completados, 2 = Cancelados

    val myOrders = remember(state.orders, customer) {
        state.orders.filter { it.customerId == customer?.id }
    }
    val filteredOrders = remember(myOrders, selectedTab) {
        when (selectedTab) {
            0 -> myOrders.filter { o ->
                !o.status.contains("Entregado", true) &&
                    !o.status.contains("Cancelado", true) &&
                    !o.status.contains("Anulado", true) &&
                    (o.isOnlineOrder || !o.status.equals("Pagado", true))
            }
            1 -> myOrders.filter { o ->
                o.status.contains("Entregado", true) ||
                    (!o.isOnlineOrder && o.status.equals("Pagado", true))
            }
            else -> myOrders.filter { o ->
                o.status.contains("Cancelado", true) || o.status.contains("Anulado", true)
            }
        }
    }

    val branches = remember(state.locations) { state.locations.filter { it.type == LocationType.SUCURSAL } }
    var trackedDeliveryOrder by remember(myOrders) {
        mutableStateOf(myOrders.firstOrNull { it.deliveryLat != null && it.deliveryLng != null })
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
                title = { Text("Pedidos", fontWeight = FontWeight.Bold, color = Color.White) },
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
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFFF6F7FA),
                contentColor = MonarkNavy
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Activos", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Completados", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Cancelados", fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal) }
                )
            }

            if (myOrders.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Aún no registras compras en Monark", color = Color(0xFF7B808E))
                }
            } else if (filteredOrders.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "No tienes pedidos activos en curso"
                            1 -> "No tienes pedidos completados aún"
                            else -> "No tienes pedidos cancelados"
                        },
                        color = Color(0xFF7B808E)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedTab == 0) {
                        trackedDeliveryOrder?.let { delivery ->
                            if (delivery.deliveryLat != null && delivery.deliveryLng != null) {
                                item {
                                    val origin = branches.firstOrNull { it.id == delivery.locationId }
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.White,
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Seguimiento en mapa · ${delivery.receiptNumber} (${delivery.status})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MonarkNavy
                                            )
                                            MonarkOsmMapView(
                                                branches = branches,
                                                focusedBranch = origin,
                                                deliveryLat = delivery.deliveryLat,
                                                deliveryLng = delivery.deliveryLng,
                                                allowPinSelection = false,
                                                height = 195.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(filteredOrders, key = { it.id }) { order ->
                        val firstItem = order.items.firstOrNull()
                        val productImage = firstItem?.let { item ->
                            state.products.firstOrNull { it.id == item.productId }?.imageUrls?.firstOrNull()
                        }
                        val statusColor = when {
                            order.status.contains("Cancelado", true) || order.status.contains("Anulado", true) -> MonarkError
                            order.status.contains("recojo", true) || order.status.contains("envío", true) ||
                                order.status.contains("camino", true) || order.status.contains("Pendiente", true) ||
                                order.status.contains("preparación", true) -> MonarkWarning
                            else -> MonarkSuccess
                        }

                        Surface(
                            onClick = {
                                if (order.deliveryLat != null && order.deliveryLng != null) {
                                    trackedDeliveryOrder = order
                                }
                                selectedOrder = order
                            },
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
                                    model = productImage,
                                    contentDescription = firstItem?.productName ?: order.receiptNumber,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFECEEF4))
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = order.receiptNumber,
                                            fontWeight = FontWeight.Bold,
                                            color = MonarkNavyDark
                                        )
                                        StatusPill(text = order.status, color = statusColor)
                                    }
                                    Text(
                                        text = firstItem?.productName ?: order.receiptType.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MonarkNavyDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${repo.locationName(order.pickupLocationId ?: order.locationId)} · ${order.createdAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF7B808E),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (order.deliveryType == DeliveryType.ENVIO_DOMICILIO && !order.deliveryAddress.isNullOrBlank()) {
                                        Text(
                                            text = order.deliveryAddress,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF7B808E),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = formatBs(order.totalBs),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MonarkNavy
                                        )
                                        if (order.deliveryLat != null && order.deliveryLng != null) {
                                            FilledTonalButton(
                                                onClick = {
                                                    trackedDeliveryOrder = order
                                                    openExternalMapDirections(
                                                        context,
                                                        order.deliveryLat,
                                                        order.deliveryLng,
                                                        order.deliveryAddress ?: "Entrega ${order.receiptNumber}"
                                                    )
                                                },
                                                shape = RoundedCornerShape(20.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Seguir pedido", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = { selectedOrder = order },
                                                shape = RoundedCornerShape(20.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("Ver recibo", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
    }

    selectedOrder?.let { order ->
        ReceiptDialog(
            order = order,
            locationName = repo.locationName(order.pickupLocationId ?: order.locationId),
            onDismiss = { selectedOrder = null }
        )
    }
}
