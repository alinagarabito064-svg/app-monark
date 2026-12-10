package com.monark.app.ui.cliente

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.monark.app.data.model.Product
import com.monark.app.data.model.ProductVariant
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.components.StatusPill
import com.monark.app.ui.components.formatBs
import com.monark.app.ui.theme.MonarkAccent
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkPlatinum
import com.monark.app.ui.theme.MonarkRuby
import kotlinx.coroutines.launch

private val ClientPageBackground = Color(0xFFF6F7FA)

private data class PromoBannerModel(
    val tag: String,
    val title: String,
    val subtitle: String,
    val ctaLabel: String,
    val route: String,
    val gradient: List<Color>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ClientHomeScreen(
    onNavigate: (String) -> Unit,
    onSelectProduct: (Product) -> Unit
) {
    val context = LocalContext.current
    val repo = remember { MonarkRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    val customer by repo.currentCustomer.collectAsState()
    val cartItems by repo.cartItems.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var favoriteIds by remember { mutableStateOf(setOf<Int>()) }

    val unreadCount = state.notifications.count {
        it.targetCustomerId == customer?.id && !it.isRead
    }
    val cartCount = cartItems.sumOf { it.quantity }

    val featuredProducts = remember(state.products) {
        val offers = state.products.filter { it.isFlashOffer || it.promoDiscountPercent > 0 }
        (offers + state.products).distinctBy { it.id }.take(8)
    }
    val popularProducts = remember(state.products, featuredProducts) {
        val rest = state.products.filterNot { prod -> featuredProducts.any { it.id == prod.id } }
        (rest + state.products.reversed()).distinctBy { it.id }.take(8)
    }

    val banners = remember(state.promotions, customer, state.products) {
        val list = mutableListOf<PromoBannerModel>()
        if (customer != null && repo.isBirthdayMonth(customer!!)) {
            list.add(
                PromoBannerModel(
                    tag = "MES DE CUMPLEAÑOS",
                    title = "10% OFF en tu compra",
                    subtitle = "Disfruta tu beneficio único anual en sucursal u online",
                    ctaLabel = "Ver beneficio",
                    route = "benefits",
                    gradient = listOf(MonarkRuby, MonarkNavy)
                )
            )
        }
        state.promotions.filter { it.isApproved }.forEach { promo ->
            if (!promo.vipOnly || customer?.isVip == true) {
                list.add(
                    PromoBannerModel(
                        tag = "PROMOCIÓN ACTIVA",
                        title = "${promo.discountPercent}% OFF · ${promo.title}",
                        subtitle = promo.description,
                        ctaLabel = "Ver ofertas",
                        route = "offers",
                        gradient = listOf(MonarkNavyDark, MonarkNavy, Color(0xFF2B3F72))
                    )
                )
            }
        }
        list.add(
            PromoBannerModel(
                tag = if (customer?.isVip == true) "CLUB VIP MONARK" else "TARJETA MONARK",
                title = "${customer?.pointsBalance ?: 0} puntos acumulados",
                subtitle = "Canjea en tienda o revisa tu tarjeta digital con código QR",
                ctaLabel = "Mi Tarjeta QR",
                route = "digital_card",
                gradient = listOf(MonarkNavy, MonarkRuby)
            )
        )
        list
    }

    fun quickAddProduct(product: Product) {
        val variants = state.variants.filter { it.productId == product.id }
        val chosenVariant: ProductVariant? =
            variants.firstOrNull { it.totalStock() > 0 } ?: variants.firstOrNull()
        if (chosenVariant == null) {
            coroutineScope.launch { snackbarHostState.showSnackbar("Sin variantes disponibles para ${product.name}") }
            return
        }
        repo.addToCart(product, chosenVariant, 1)
        coroutineScope.launch { snackbarHostState.showSnackbar("Agregado al carrito: ${product.name}") }
    }

    Scaffold(
        containerColor = ClientPageBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 6.dp
            ) {
                NavigationBarItem(
                    selected = true,
                    onClick = { },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Inicio") },
                    label = { Text("Inicio") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { onNavigate("catalog") },
                    icon = { Icon(Icons.Default.Search, contentDescription = "Catálogo") },
                    label = { Text("Catálogo") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { onNavigate("cart") },
                    icon = {
                        BadgedBox(badge = {
                            if (cartCount > 0) Badge { Text("$cartCount") }
                        }) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Carrito")
                        }
                    },
                    label = { Text("Carrito") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { onNavigate("my_orders") },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = "Pedidos") },
                    label = { Text("Pedidos") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { onNavigate("profile") },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Perfil") },
                    label = { Text("Perfil") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cabecera moderna con avatar circular + saludo + notificaciones
            val displayName = customer?.name?.ifBlank { "Cliente" } ?: "Cliente Monark"
            val initials = remember(displayName) {
                displayName.trim().split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .joinToString("")
                    .ifBlank { "M" }
            }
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
                    Surface(
                        shape = CircleShape,
                        color = MonarkNavy,
                        border = BorderStroke(1.5.dp, MonarkGold),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = initials,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Hola,",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF7B808E)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MonarkNavyDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (customer?.isVip == true) {
                                StatusPill(text = "VIP", color = MonarkGold)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp
                    ) {
                        val isDarkState by repo.isDarkTheme.collectAsState()
                        val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
                        val currentDark = isDarkState ?: isSystemDark
                        IconButton(onClick = { repo.toggleDarkTheme() }) {
                            Text(if (currentDark) "☀️" else "🌙", fontSize = 18.sp)
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp
                    ) {
                        IconButton(onClick = { onNavigate("client_notifications") }) {
                            BadgedBox(badge = {
                                if (unreadCount > 0) Badge { Text("$unreadCount") }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notificaciones",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Barra de búsqueda redondeada tipo pill
            Surface(
                onClick = { onNavigate("catalog") },
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFECEEF4),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFF7B808E),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Buscar prendas, calzado, belleza...",
                        color = Color(0xFF7B808E),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Banner de Pedido Activo en Curso (si existe)
            val activeOrder = remember(state.orders, customer) {
                state.orders.firstOrNull { o ->
                    o.customerId == customer?.id &&
                        !o.status.contains("Entregado", true) &&
                        !o.status.contains("Cancelado", true) &&
                        !o.status.contains("Anulado", true)
                }
            }

            activeOrder?.let { order ->
                val estTime = order.estimatedDeliveryTime ?: com.monark.app.ui.components.calculateEstimatedDeliveryTime(order.deliveryType, order.deliveryDistanceKm)
                Surface(
                    onClick = { onNavigate("my_orders") },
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
                                Text("Pedido en Curso #${order.receiptNumber}", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            StatusPill(order.status, MonarkGold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "📍 ${order.deliveryAddress ?: "Recojo en sucursal"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonarkPlatinum,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "⏱️ Tiempo estimado: $estTime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonarkGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MonarkGold
                            ) {
                                Text(
                                    text = "Ver mapa y ruta ➔",
                                    color = MonarkNavy,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Carrusel de banners promocionales
            if (banners.isNotEmpty()) {
                val pagerState = rememberPagerState(pageCount = { banners.size })
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val b = banners[page]
                        Card(
                            onClick = { onNavigate(b.route) },
                            shape = RoundedCornerShape(20.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(b.gradient))
                                    .padding(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = b.tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonarkGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = b.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = b.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MonarkGold
                                    ) {
                                        Text(
                                            text = b.ctaLabel,
                                            color = MonarkNavyDark,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(banners.size) { idx ->
                            val selected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (selected) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MonarkNavy else MonarkNavy.copy(alpha = 0.25f))
                            )
                        }
                    }
                }
            }

            // Sección Destacados
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Destacados",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MonarkNavyDark
                )
                Text(
                    text = "Ver todo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MonarkRuby,
                    modifier = Modifier.clickable { onNavigate("catalog") }
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(featuredProducts, key = { "feat_${it.id}" }) { product ->
                    HomeProductMiniCard(
                        product = product,
                        isFavorite = product.id in favoriteIds,
                        onToggleFavorite = {
                            favoriteIds = if (product.id in favoriteIds) {
                                favoriteIds - product.id
                            } else {
                                favoriteIds + product.id
                            }
                        },
                        onClick = { onSelectProduct(product) },
                        onQuickAdd = { quickAddProduct(product) }
                    )
                }
            }

            // Sección Más Populares
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Más Populares",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MonarkNavyDark
                )
                Text(
                    text = "Ver todo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MonarkRuby,
                    modifier = Modifier.clickable { onNavigate("catalog") }
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(popularProducts, key = { "pop_${it.id}" }) { product ->
                    HomeProductMiniCard(
                        product = product,
                        isFavorite = product.id in favoriteIds,
                        onToggleFavorite = {
                            favoriteIds = if (product.id in favoriteIds) {
                                favoriteIds - product.id
                            } else {
                                favoriteIds + product.id
                            }
                        },
                        onClick = { onSelectProduct(product) },
                        onQuickAdd = { quickAddProduct(product) }
                    )
                }
            }

            // Mi Cuenta y Beneficios
            Text(
                text = "Mi Cuenta y Beneficios",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MonarkNavyDark
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClientQuickAccessCard("Mis Puntos", "${customer?.pointsBalance ?: 0} pts", Icons.Default.Favorite, Modifier.weight(1f)) {
                        onNavigate("points")
                    }
                    ClientQuickAccessCard("Nivel VIP", if (customer?.isVip == true) "VIP Activo" else "Ver progreso", Icons.Default.Star, Modifier.weight(1f)) {
                        onNavigate("vip_level")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClientQuickAccessCard("Mis Reservas", "Plazo 7 días", Icons.Default.DateRange, Modifier.weight(1f)) {
                        onNavigate("client_reservations")
                    }
                    ClientQuickAccessCard("Beneficios", "Cumple y VIP", Icons.Default.CheckCircle, Modifier.weight(1f)) {
                        onNavigate("benefits")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClientQuickAccessCard("Sucursales", "Tiendas y mapa", Icons.Default.LocationOn, Modifier.weight(1f)) {
                        onNavigate("branches")
                    }
                    ClientQuickAccessCard("Ofertas Flash", "Promociones", Icons.Default.Star, Modifier.weight(1f)) {
                        onNavigate("offers")
                    }
                }
                if (customer?.hasCredit == true) {
                    ClientQuickAccessCard(
                        title = "Mi Crédito",
                        subtitle = "Saldo: ${formatBs(customer?.creditBalanceBs ?: 0.0)}",
                        icon = Icons.Default.Info,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        onNavigate("client_credit")
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeProductMiniCard(
    product: Product,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val finalPrice = product.salePriceBs * (1.0 - product.promoDiscountPercent / 100.0)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.width(156.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                AsyncImage(
                    model = product.imageUrls.firstOrNull(),
                    contentDescription = product.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFECEEF4))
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
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MonarkNavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatBs(finalPrice),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MonarkNavy
                )
                Surface(
                    onClick = onQuickAdd,
                    shape = CircleShape,
                    color = MonarkNavy,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Agregar al carrito",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientQuickAccessCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFECEEF4),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MonarkNavy, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MonarkNavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF7B808E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
