package com.monark.app.ui.cliente

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.monark.app.data.model.Department
import com.monark.app.data.model.Product
import com.monark.app.data.model.ProductCategory
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkRuby
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClientCatalogScreen(
    onBack: () -> Unit,
    onNavigateToCart: () -> Unit,
    onProductClick: (Product) -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val cartItems by repo.cartItems.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf<Department?>(null) }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var onlyFlashOffers by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var favoriteIds by remember { mutableStateOf(setOf<Int>()) }

    var draftDept by remember { mutableStateOf<Department?>(null) }
    var draftCat by remember { mutableStateOf<ProductCategory?>(null) }
    var draftOnlyFlash by remember { mutableStateOf(false) }

    val activeFilterCount = (if (selectedDept != null) 1 else 0) +
        (if (selectedCategory != null) 1 else 0) +
        (if (onlyFlashOffers) 1 else 0)

    val filtered = remember(state.products, query, selectedDept, selectedCategory, onlyFlashOffers) {
        state.products.filter { p ->
            val matchDept = selectedDept == null || p.department == selectedDept
            val matchCat = selectedCategory == null || p.category == selectedCategory
            val matchFlash = !onlyFlashOffers || p.isFlashOffer || p.promoDiscountPercent > 0
            val matchQuery = query.isBlank() ||
                p.name.contains(query, ignoreCase = true) ||
                p.subcategory.contains(query, ignoreCase = true)
            matchDept && matchCat && matchFlash && matchQuery
        }
    }

    fun quickAddProduct(product: Product) {
        val variants = state.variants.filter { it.productId == product.id }
        val chosen = variants.firstOrNull { it.totalStock() > 0 } ?: variants.firstOrNull()
        if (chosen == null) {
            coroutineScope.launch { snackbarHostState.showSnackbar("Sin variantes disponibles") }
            return
        }
        repo.addToCart(product, chosen, 1)
        coroutineScope.launch { snackbarHostState.showSnackbar("Agregado al carrito: ${product.name}") }
    }

    Scaffold(
        containerColor = Color(0xFFF6F7FA),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MonarkNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = { Text("Productos", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToCart) {
                        BadgedBox(badge = {
                            val qty = cartItems.sumOf { it.quantity }
                            if (qty > 0) Badge { Text("$qty") }
                        }) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Carrito", tint = MonarkGold)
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
        ) {
            // Barra pill de búsqueda + botón circular de Filtros
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar prenda, calzado o maquillaje...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF7B808E)) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color(0xFFECEEF4),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MonarkNavy.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.weight(1f)
                )

                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge { Text("$activeFilterCount") }
                        }
                    }
                ) {
                    Surface(
                        onClick = {
                            draftDept = selectedDept
                            draftCat = selectedCategory
                            draftOnlyFlash = onlyFlashOffers
                            showFilterSheet = true
                        },
                        shape = CircleShape,
                        color = if (activeFilterCount > 0) MonarkNavy else Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FilterSlidersIcon(
                                tint = if (activeFilterCount > 0) Color.White else MonarkNavy
                            )
                        }
                    }
                }
            }

            // Chips rápidos por Departamento
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedDept == null,
                    onClick = { selectedDept = null },
                    label = { Text("Todos") },
                    shape = RoundedCornerShape(18.dp)
                )
                Department.entries.forEach { dept ->
                    FilterChip(
                        selected = selectedDept == dept,
                        onClick = { selectedDept = if (selectedDept == dept) null else dept },
                        label = { Text(dept.label) },
                        shape = RoundedCornerShape(18.dp)
                    )
                }
            }

            // Contador de resultados
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filtered.size} productos encontrados",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF7B808E),
                    fontWeight = FontWeight.Medium
                )
                if (activeFilterCount > 0) {
                    TextButton(
                        onClick = {
                            selectedDept = null
                            selectedCategory = null
                            onlyFlashOffers = false
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Limpiar filtros", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No se encontraron productos con ese filtro", color = Color(0xFF7B808E))
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        CatalogProductCard(
                            product = product,
                            isFavorite = product.id in favoriteIds,
                            onToggleFavorite = {
                                favoriteIds = if (product.id in favoriteIds) {
                                    favoriteIds - product.id
                                } else {
                                    favoriteIds + product.id
                                }
                            },
                            onClick = { onProductClick(product) },
                            onQuickAdd = { quickAddProduct(product) }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Filtrar Productos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MonarkNavyDark
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Departamento",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavyDark
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = draftDept == null,
                            onClick = { draftDept = null },
                            label = { Text("Todos") },
                            shape = RoundedCornerShape(14.dp)
                        )
                        Department.entries.forEach { dept ->
                            FilterChip(
                                selected = draftDept == dept,
                                onClick = { draftDept = if (draftDept == dept) null else dept },
                                label = { Text(dept.label) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Categoría",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MonarkNavyDark
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = draftCat == null,
                            onClick = { draftCat = null },
                            label = { Text("Todas") },
                            shape = RoundedCornerShape(14.dp)
                        )
                        ProductCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = draftCat == cat,
                                onClick = { draftCat = if (draftCat == cat) null else cat },
                                label = { Text(cat.label) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Solo ofertas flash",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavyDark
                        )
                        Text(
                            text = "Mostrar únicamente productos con descuento",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7B808E)
                        )
                    }
                    Switch(
                        checked = draftOnlyFlash,
                        onCheckedChange = { draftOnlyFlash = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draftDept = null
                            draftCat = null
                            draftOnlyFlash = false
                            selectedDept = null
                            selectedCategory = null
                            onlyFlashOffers = false
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Limpiar")
                    }
                    Button(
                        onClick = {
                            selectedDept = draftDept
                            selectedCategory = draftCat
                            onlyFlashOffers = draftOnlyFlash
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                    ) {
                        Text("Aplicar filtros", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterSlidersIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()
        // Línea superior
        drawLine(tint, Offset(w * 0.14f, h * 0.30f), Offset(w * 0.86f, h * 0.30f), stroke, StrokeCap.Round)
        drawCircle(tint, radius = 2.6.dp.toPx(), center = Offset(w * 0.34f, h * 0.30f))
        // Línea inferior
        drawLine(tint, Offset(w * 0.14f, h * 0.70f), Offset(w * 0.86f, h * 0.70f), stroke, StrokeCap.Round)
        drawCircle(tint, radius = 2.6.dp.toPx(), center = Offset(w * 0.68f, h * 0.70f))
    }
}

@Composable
private fun CatalogProductCard(
    product: Product,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val finalPrice = product.salePriceBs * (1.0 - product.promoDiscountPercent / 100.0)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                AsyncImage(
                    model = product.imageUrls.firstOrNull(),
                    contentDescription = product.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFECEEF4)),
                    contentScale = ContentScale.Crop
                )
                if (product.promoDiscountPercent > 0) {
                    StatusPill(
                        text = "-${product.promoDiscountPercent}%",
                        color = MonarkAccent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
                Surface(
                    onClick = onToggleFavorite,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.90f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorito",
                            tint = if (isFavorite) MonarkRuby else Color(0xFF7B808E),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = product.department.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF7B808E)
            )
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MonarkNavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatBs(finalPrice),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MonarkNavy
                )
                Surface(
                    onClick = onQuickAdd,
                    shape = CircleShape,
                    color = MonarkNavy,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Agregar al carrito",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
