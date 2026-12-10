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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.monark.app.data.model.DefectiveRecord
import com.monark.app.data.model.Product
import com.monark.app.data.model.ProductVariant
import com.monark.app.data.model.Subrole
import com.monark.app.data.model.Transfer
import com.monark.app.data.model.TransferStatus
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkError
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkSuccess
import com.monark.app.ui.theme.MonarkWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffStockScreen(
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var query by remember { mutableStateOf("") }
    var editThresholdVariant by remember { mutableStateOf<ProductVariant?>(null) }
    var editProductPrice by remember { mutableStateOf<Product?>(null) }
    var salePriceInput by remember { mutableStateOf("") }
    var minStockInput by remember { mutableStateOf("") }
    var critStockInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            query = scannedCode
            onConsumeScannedCode()
        }
    }

    val itemsList = remember(state.variants, state.products, query) {
        state.variants.mapNotNull { v ->
            val p = state.products.firstOrNull { it.id == v.productId } ?: return@mapNotNull null
            if (query.isBlank() ||
                p.name.contains(query, true) ||
                v.sku.contains(query, true) ||
                v.barcode.contains(query, true)
            ) {
                p to v
            } else null
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Stock y Escáner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenScanner) { Text("Escanear") }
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
            if (!currentUser.canSeeSalePrices()) {
                StatusPill("RN-02: Vista Almacenero (sin precios ni costos)", MonarkNavy)
            } else if (!currentUser.canSeeCosts()) {
                StatusPill("RN-02: Costos y márgenes ocultos", MonarkNavy)
            }
            feedback?.let { Text(it, color = MonarkSuccess, fontWeight = FontWeight.SemiBold) }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar por nombre, SKU o código de barras") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(itemsList, key = { it.second.id }) { (prod, variant) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${prod.name} (${variant.label()})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (currentUser.canSeeSalePrices()) {
                                    Text(formatBs(prod.salePriceBs), fontWeight = FontWeight.Bold, color = MonarkNavy)
                                }
                            }
                            Text("SKU: ${variant.sku} · Cód: ${variant.barcode}", style = MaterialTheme.typography.bodySmall)
                            if (currentUser.canSeeCosts()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Costo (Dueña): ${formatBs(prod.costPriceBs)} · Mín: ${variant.minStock} / Crít: ${variant.criticalStock}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    TextButton(onClick = {
                                        editThresholdVariant = variant
                                        editProductPrice = prod
                                        salePriceInput = prod.salePriceBs.toString()
                                        minStockInput = variant.minStock.toString()
                                        critStockInput = variant.criticalStock.toString()
                                    }) {
                                        Text("Editar")
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            state.locations.forEach { loc ->
                                val q = variant.stockAt(loc.id)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(loc.name, style = MaterialTheme.typography.bodySmall)
                                    val color = when {
                                        q <= variant.criticalStock -> MonarkError
                                        q <= variant.minStock -> MonarkWarning
                                        else -> MonarkSuccess
                                    }
                                    Text("$q unid.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = color)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editThresholdVariant?.let { v ->
        AlertDialog(
            onDismissRequest = { editThresholdVariant = null },
            title = { Text("Editar producto y mínimos (${v.sku})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    editProductPrice?.let { prod ->
                        OutlinedTextField(
                            value = salePriceInput,
                            onValueChange = { salePriceInput = it },
                            label = { Text("Precio de venta (Bs) · ${prod.name}") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = minStockInput,
                        onValueChange = { if (it.all { c -> c.isDigit() }) minStockInput = it },
                        label = { Text("Stock mínimo (por defecto 5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = critStockInput,
                        onValueChange = { if (it.all { c -> c.isDigit() }) critStockInput = it },
                        label = { Text("Stock crítico (por defecto 1)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val priceVal = salePriceInput.toDoubleOrNull()
                    if (editProductPrice != null && priceVal != null && priceVal != editProductPrice!!.salePriceBs) {
                        repo.updateProductPrice(editProductPrice!!.id, priceVal)
                    }
                    repo.updateVariantThresholds(
                        v.id,
                        minStockInput.toIntOrNull() ?: 5,
                        critStockInput.toIntOrNull() ?: 1
                    ).fold(
                        onSuccess = {
                            feedback = "Datos actualizados para ${v.sku}"
                            editThresholdVariant = null
                        },
                        onFailure = { feedback = it.message; editThresholdVariant = null }
                    )
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editThresholdVariant = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhysicalCountScreen(
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    var locationId by remember(currentUser) {
        mutableStateOf(currentUser.assignedLocationId ?: "DEP_CENTRAL")
    }
    var selectedVariantId by remember(state.variants) { mutableStateOf(state.variants.firstOrNull()?.id ?: "") }
    var countedText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            repo.findVariantByCode(scannedCode)?.let { (_, v) ->
                selectedVariantId = v.id
                feedback = "Escaneado: ${v.sku}"
            }
            onConsumeScannedCode()
        }
    }

    val selectedVariant = state.variants.firstOrNull { it.id == selectedVariantId }
    val selectedProd = selectedVariant?.let { v -> state.products.firstOrNull { it.id == v.productId } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Inventario Físico") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenScanner) { Text("Escanear") }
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
            if (currentUser.canSeeAllLocations()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.locations.forEach { loc ->
                        FilterChip(selected = locationId == loc.id, onClick = { locationId = loc.id }, label = { Text(loc.name) })
                    }
                }
            } else {
                Text("Ubicación: ${repo.locationName(locationId)}", fontWeight = FontWeight.Bold)
            }

            Text("Selecciona variante:", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.variants.take(12).forEach { v ->
                    FilterChip(
                        selected = selectedVariantId == v.id,
                        onClick = { selectedVariantId = v.id },
                        label = { Text("${v.sku} (${v.stockAt(locationId)})") }
                    )
                }
            }

            selectedVariant?.let { v ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("${selectedProd?.name ?: ""} (${v.label()})", fontWeight = FontWeight.Bold)
                        Text("Stock en sistema: ${v.stockAt(locationId)} unidades")
                    }
                }
            }

            OutlinedTextField(
                value = countedText,
                onValueChange = { if (it.all { c -> c.isDigit() }) countedText = it },
                label = { Text("Cantidad contada físicamente") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val qty = countedText.toIntOrNull()
                    if (qty == null) {
                        feedback = "Ingresa una cantidad numérica"
                    } else {
                        repo.submitPhysicalCount(locationId, selectedVariantId, qty).fold(
                            onSuccess = { rec ->
                                feedback = if (rec.difference == 0) {
                                    "Conteo exacto sin diferencias."
                                } else {
                                    "Diferencia (${rec.difference}) enviada a autorización del Gerente."
                                }
                                countedText = ""
                            },
                            onFailure = { feedback = it.message }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar Conteo")
            }

            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            if (state.physicalCounts.isNotEmpty()) {
                Text("Conteos recientes", fontWeight = FontWeight.Bold)
                state.physicalCounts.forEach { c ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${c.productName} (${c.variantLabel})", fontWeight = FontWeight.Bold)
                            Text("Sistema: ${c.systemQty} · Contado: ${c.countedQty} · Dif: ${c.difference}", style = MaterialTheme.typography.bodySmall)
                            Text("${c.status} · ${c.createdAt}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransfersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()
    val currentUser = user ?: return

    val canAuthorize = currentUser.hasSubrole(Subrole.DUENA) ||
        currentUser.hasSubrole(Subrole.GERENTE_GENERAL) ||
        currentUser.hasSubrole(Subrole.GERENTE_SUCURSAL)

    val visibleTransfers = remember(state.transfers, currentUser) {
        if (currentUser.canSeeAllLocations() || currentUser.hasSubrole(Subrole.ALMACENERO)) {
            state.transfers
        } else {
            state.transfers.filter {
                it.originLocationId == currentUser.assignedLocationId ||
                    it.destinationLocationId == currentUser.assignedLocationId
            }
        }
    }

    var showCreate by remember { mutableStateOf(false) }
    var originId by remember { mutableStateOf("DEP_CENTRAL") }
    var destId by remember { mutableStateOf("SUC_CENTRAL") }
    var variantId by remember(state.variants) { mutableStateOf(state.variants.firstOrNull()?.id ?: "") }
    var qtyText by remember { mutableStateOf("3") }
    var receiveTarget by remember { mutableStateOf<Transfer?>(null) }
    var receivedQtyText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Traslados (RF-07)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreate = !showCreate }) {
                        Icon(Icons.Default.Add, contentDescription = "Nuevo traslado")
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
                text = "El stock se mueve SOLO cuando la tienda destino confirma la recepción; los faltantes quedan como merma (RN-14).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )

            if (showCreate) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Crear Traslado", fontWeight = FontWeight.Bold)
                        Text("Origen:", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.locations.forEach { l ->
                                FilterChip(selected = originId == l.id, onClick = { originId = l.id }, label = { Text(l.name) })
                            }
                        }
                        Text("Destino:", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.locations.forEach { l ->
                                FilterChip(selected = destId == l.id, onClick = { destId = l.id }, label = { Text(l.name) })
                            }
                        }
                        Text("Producto:", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.variants.take(8).forEach { v ->
                                FilterChip(selected = variantId == v.id, onClick = { variantId = v.id }, label = { Text("${v.sku} (${v.stockAt(originId)})") })
                            }
                        }
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) qtyText = it },
                            label = { Text("Cantidad a enviar") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                repo.createTransfer(originId, destId, variantId, qtyText.toIntOrNull() ?: 0).fold(
                                    onSuccess = {
                                        feedback = "Traslado ${it.id} enviado a ${repo.locationName(destId)}"
                                        showCreate = false
                                    },
                                    onFailure = { feedback = it.message }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Despachar Traslado") }
                    }
                }
            }

            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleTransfers, key = { it.id }) { tr ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${tr.id}: ${repo.locationName(tr.originLocationId)} → ${repo.locationName(tr.destinationLocationId)}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = tr.status.label,
                                    color = when (tr.status) {
                                        TransferStatus.RECIBIDO -> MonarkSuccess
                                        TransferStatus.CON_FALTANTES -> MonarkError
                                        else -> MonarkWarning
                                    }
                                )
                            }
                            tr.items.forEach { it ->
                                Text("• ${it.productName} (${it.variantLabel}): enviado ${it.sentQty}, recibido ${it.receivedQty}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (tr.status == TransferStatus.PREPARANDO && canAuthorize) {
                                    Button(onClick = {
                                        repo.approveTransfer(tr.id).fold(
                                            onSuccess = { feedback = "Traslado ${tr.id} autorizado y en tránsito" },
                                            onFailure = { feedback = it.message }
                                        )
                                    }) {
                                        Text("Autorizar Traslado")
                                    }
                                }
                                if (tr.status == TransferStatus.EN_TRANSITO) {
                                    OutlinedButton(onClick = {
                                        receiveTarget = tr
                                        receivedQtyText = tr.items.firstOrNull()?.sentQty?.toString() ?: ""
                                    }) {
                                        Text("Confirmar Recepción en Destino")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    receiveTarget?.let { tr ->
        val firstItem = tr.items.firstOrNull()
        AlertDialog(
            onDismissRequest = { receiveTarget = null },
            title = { Text("Confirmar recepción ${tr.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    firstItem?.let { item ->
                        Text("${item.productName} (${item.variantLabel}) · Enviado: ${item.sentQty}")
                        OutlinedTextField(
                            value = receivedQtyText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) receivedQtyText = it },
                            label = { Text("Cantidad recibida") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("Si recibes menos que lo enviado, la diferencia queda como merma.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val map = if (firstItem != null) {
                        mapOf(firstItem.variantId to (receivedQtyText.toIntOrNull() ?: firstItem.sentQty))
                    } else emptyMap()
                    repo.confirmTransferReception(tr.id, map).fold(
                        onSuccess = {
                            feedback = "Recepción confirmada (${it.status.label})"
                            receiveTarget = null
                        },
                        onFailure = {
                            feedback = it.message
                            receiveTarget = null
                        }
                    )
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { receiveTarget = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoodsReceivingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()

    val locationId = user?.assignedLocationId ?: "DEP_CENTRAL"
    var hasPo by remember { mutableStateOf(true) }
    var poRef by remember { mutableStateOf("OC-2026-08") }
    var supplier by remember { mutableStateOf("Textiles Andinos S.R.L.") }
    var variantId by remember(state.variants) { mutableStateOf(state.variants.firstOrNull()?.id ?: "") }
    var expectedQty by remember { mutableStateOf("10") }
    var receivedQty by remember { mutableStateOf("10") }
    var defectiveQty by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Recepción de Mercadería") },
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusPill("RN-02: Sin costos de compra visibles para Almacenero", MonarkNavy)
            Text("Ubicación: ${repo.locationName(locationId)}", fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = hasPo, onClick = { hasPo = true }, label = { Text("Con Orden de Compra") })
                FilterChip(selected = !hasPo, onClick = { hasPo = false }, label = { Text("Sin Orden") })
            }
            if (hasPo) {
                OutlinedTextField(value = poRef, onValueChange = { poRef = it }, label = { Text("Nro. Orden de Compra") }, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Proveedor") }, modifier = Modifier.fillMaxWidth())

            Text("Variante:", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.variants.take(10).forEach { v ->
                    FilterChip(selected = variantId == v.id, onClick = { variantId = v.id }, label = { Text(v.sku) })
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = expectedQty, onValueChange = { expectedQty = it }, label = { Text("Esperado") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(value = receivedQty, onValueChange = { receivedQty = it }, label = { Text("Recibido") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(value = defectiveQty, onValueChange = { defectiveQty = it }, label = { Text("Defect.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Observaciones / Reclamo faltantes") }, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    repo.registerGoodsReceipt(
                        locationId, hasPo, poRef, supplier, variantId,
                        expectedQty.toIntOrNull() ?: 0,
                        receivedQty.toIntOrNull() ?: 0,
                        defectiveQty.toIntOrNull() ?: 0,
                        notes
                    ).fold(
                        onSuccess = {
                            feedback = "Ingreso ${it.id} registrado en stock."
                            notes = ""
                        },
                        onFailure = { feedback = it.message }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar Ingreso de Mercadería")
            }

            feedback?.let { Text(it, color = MonarkSuccess, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchesExpirationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val sorted = remember(state.batches) { state.batches.sortedBy { it.daysToExpire } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Lotes y Vencimientos (FEFO)") },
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
            Text("Ordenados por vencimiento más próximo (RF-06). Despachar primero los resaltados (<= 30 días).", style = MaterialTheme.typography.bodySmall)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sorted, key = { it.id }) { batch ->
                    val isNear = batch.daysToExpire <= 30
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(batch.productName, fontWeight = FontWeight.Bold)
                                Text("Lote ${batch.lotCode} · ${repo.locationName(batch.locationId)}", style = MaterialTheme.typography.bodySmall)
                                Text("Vence: ${batch.expirationDate} · ${batch.quantity} unid.", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill("${batch.daysToExpire} días", if (isNear) MonarkError else MonarkSuccess)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefectiveMerchandiseScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val user by repo.currentUser.collectAsState()

    val locationId = user?.assignedLocationId ?: "DEP_CENTRAL"
    var variantId by remember(state.variants) { mutableStateOf(state.variants.firstOrNull()?.id ?: "") }
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var resolveTarget by remember { mutableStateOf<DefectiveRecord?>(null) }

    val canResolve = user?.hasSubrole(Subrole.DUENA) == true ||
        user?.hasSubrole(Subrole.GERENTE_GENERAL) == true ||
        user?.hasSubrole(Subrole.GERENTE_SUCURSAL) == true

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mercadería Defectuosa") },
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
            Text("Separa productos defectuosos del stock vendible hasta revisión de gerencia (RN-05).", style = MaterialTheme.typography.bodySmall)

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.variants.take(10).forEach { v ->
                    FilterChip(selected = variantId == v.id, onClick = { variantId = v.id }, label = { Text("${v.sku} (${v.stockAt(locationId)})") })
                }
            }
            OutlinedTextField(
                value = qtyText,
                onValueChange = { if (it.all { c -> c.isDigit() }) qtyText = it },
                label = { Text("Cantidad defectuosa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Motivo (ej. costura dañada, envase roto)") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    repo.separateDefectiveStock(locationId, variantId, qtyText.toIntOrNull() ?: 0, reason).fold(
                        onSuccess = {
                            feedback = "Separado del stock vendible (${it.id})"
                            reason = ""
                        },
                        onFailure = { feedback = it.message }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Separar del Stock Vendible")
            }

            feedback?.let { Text(it, color = MonarkNavy, fontWeight = FontWeight.SemiBold) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.defectives, key = { it.id }) { d ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${d.productName} (${d.variantLabel}) · ${d.quantity} unid.", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusPill(
                                    d.status,
                                    if (d.status == "Separado para revisión") MonarkWarning else MonarkSuccess
                                )
                            }
                            Text("Motivo: ${d.reason}", style = MaterialTheme.typography.bodySmall)
                            Text("${repo.locationName(d.locationId)} · ${d.createdAt}", style = MaterialTheme.typography.labelSmall)
                            if (canResolve && d.status == "Separado para revisión") {
                                OutlinedButton(onClick = { resolveTarget = d }) {
                                    Text("Decidir destino (RN-05)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    resolveTarget?.let { rec ->
        AlertDialog(
            onDismissRequest = { resolveTarget = null },
            title = { Text("Resolver mercadería defectuosa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${rec.productName} (${rec.quantity} u.) - ${rec.reason}", style = MaterialTheme.typography.bodySmall)
                    listOf("Reingreso al stock", "Devolver al proveedor", "Dar de baja").forEach { option ->
                        OutlinedButton(
                            onClick = {
                                repo.resolveDefective(rec.id, option).fold(
                                    onSuccess = {
                                        feedback = "Resuelto: $option"
                                        resolveTarget = null
                                    },
                                    onFailure = { feedback = it.message; resolveTarget = null }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(option)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { resolveTarget = null }) { Text("Cancelar") }
            }
        )
    }
}
