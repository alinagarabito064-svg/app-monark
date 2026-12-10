package com.monark.app.ui.catalog

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.Product
import com.monark.app.data.model.ProductVariant
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    onBack: () -> Unit,
    onAddToCart: (Product, ProductVariant) -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val currentCustomer by repo.currentCustomer.collectAsState()

    val variants = remember(state.variants, product.id) {
        state.variants.filter { it.productId == product.id }
    }
    var selectedVariant by remember(variants) { mutableStateOf(variants.firstOrNull()) }
    val branches = remember(state.locations) {
        state.locations.filter { it.type == LocationType.SUCURSAL }
    }

    var showReserveDialog by remember { mutableStateOf(false) }
    var reserveBranchId by remember(branches) { mutableStateOf(branches.firstOrNull()?.id ?: "SUC_CENTRAL") }
    var depositText by remember(product) { mutableStateOf((product.salePriceBs * 0.30).toInt().toString()) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val finalPrice = product.salePriceBs * (1.0 - product.promoDiscountPercent / 100.0)

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = { Text(product.name, fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentCustomer != null) {
                        OutlinedButton(
                            onClick = { showReserveDialog = true },
                            enabled = selectedVariant != null && (branches.any { (selectedVariant?.stockAt(it.id) ?: 0) > 0 }),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reservar (7d)")
                        }
                    }
                    Button(
                        onClick = { selectedVariant?.let { onAddToCart(product, it) } },
                        enabled = selectedVariant != null && (branches.any { (selectedVariant?.stockAt(it.id) ?: 0) > 0 }),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text("Añadir al Carrito")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            val photos = remember(product.imageUrls) {
                product.imageUrls.ifEmpty { listOf("") }
            }
            val pagerState = rememberPagerState(pageCount = { photos.size })
            Box {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) { page ->
                    AsyncImage(
                        model = photos[page],
                        contentDescription = "${product.name} (${page + 1})",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                if (photos.size > 1) {
                    StatusPill(
                        text = "${pagerState.currentPage + 1}/${photos.size}",
                        color = MonarkNavy,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${product.department.label} · ${product.category.label} · ${product.subcategory}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (product.promoDiscountPercent > 0) {
                        Text(
                            text = formatBs(product.salePriceBs),
                            style = MaterialTheme.typography.titleMedium.copy(textDecoration = TextDecoration.LineThrough),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatBs(finalPrice),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MonarkAccent,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill("-${product.promoDiscountPercent}%", MonarkAccent)
                    } else {
                        Text(
                            text = formatBs(product.salePriceBs),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MonarkNavy,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 22.sp
                )

                HorizontalDivider()

                Text("Selecciona talla y color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    variants.forEach { variant ->
                        FilterChip(
                            selected = selectedVariant?.id == variant.id,
                            onClick = { selectedVariant = variant },
                            label = { Text(variant.label()) }
                        )
                    }
                }

                feedback?.let {
                    Text(it, color = MonarkSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }

                selectedVariant?.let { v ->
                    Text("SKU: ${v.sku}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Disponibilidad por sucursal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    branches.forEach { branch ->
                        val qty = v.stockAt(branch.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(branch.name, style = MaterialTheme.typography.bodyMedium)
                            val color = when {
                                qty <= 0 -> MaterialTheme.colorScheme.error
                                qty <= 5 -> MonarkWarning
                                else -> MonarkSuccess
                            }
                            if (qty > 0) {
                                Text("$qty disp.", color = color, fontWeight = FontWeight.SemiBold)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Agotado", color = color, fontWeight = FontWeight.SemiBold)
                                    if (currentCustomer != null) {
                                        TextButton(onClick = {
                                            repo.requestStockNotification(v.id, branch.id).fold(
                                                onSuccess = { feedback = "Te avisaremos en Notificaciones cuando llegue a ${branch.name}." },
                                                onFailure = { feedback = it.message }
                                            )
                                        }) {
                                            Text("Avisarme")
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

    if (showReserveDialog && selectedVariant != null) {
        val v = selectedVariant!!
        AlertDialog(
            onDismissRequest = { showReserveDialog = false },
            title = { Text("Reservar en sucursal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${product.name} (${v.label()}) · ${formatBs(product.salePriceBs)}", style = MaterialTheme.typography.bodySmall)
                    Text("Bloquea el producto 7 días pagando un abono inicial (RF-14):", style = MaterialTheme.typography.bodySmall)
                    branches.forEach { branch ->
                        val qty = v.stockAt(branch.id)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = reserveBranchId == branch.id,
                                onClick = { if (qty > 0) reserveBranchId = branch.id },
                                enabled = qty > 0
                            )
                            Text("${branch.name} ($qty disp.)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it },
                        label = { Text("Abono inicial (Bs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val dep = depositText.toDoubleOrNull() ?: 0.0
                    repo.createClientReservation(reserveBranchId, v.id, dep).fold(
                        onSuccess = {
                            feedback = "Reserva ${it.id} registrada en ${repo.locationName(reserveBranchId)}. Vence en 7 días."
                            showReserveDialog = false
                        },
                        onFailure = {
                            feedback = it.message
                            showReserveDialog = false
                        }
                    )
                }) { Text("Confirmar Reserva") }
            },
            dismissButton = {
                TextButton(onClick = { showReserveDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
