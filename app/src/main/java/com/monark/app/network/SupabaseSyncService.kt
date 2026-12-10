package com.monark.app.network

import com.monark.app.data.model.AppNotification
import com.monark.app.data.model.BatchLot
import com.monark.app.data.model.CustomerProfile
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.Department
import com.monark.app.data.model.LocationType
import com.monark.app.data.model.PaymentMethod
import com.monark.app.data.model.PointTransaction
import com.monark.app.data.model.Product
import com.monark.app.data.model.ProductCategory
import com.monark.app.data.model.ProductVariant
import com.monark.app.data.model.Promotion
import com.monark.app.data.model.ReceiptType
import com.monark.app.data.model.Reservation
import com.monark.app.data.model.Role
import com.monark.app.data.model.SaleOrder
import com.monark.app.data.model.SaleOrderItem
import com.monark.app.data.model.StoreLocation
import com.monark.app.data.model.Subrole
import com.monark.app.data.model.UserAccount
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SbSucursal(
    val codigo_sucursal: String,
    val nombre_sucursal: String,
    val tipo: String = "SUCURSAL",
    val ciudad: String? = null,
    val direccion: String? = null,
    val telefono: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val estado: String = "ACTIVO"
)

@Serializable
data class SbDepartamento(
    val id_departamento: Int,
    val nombre: String
)

@Serializable
data class SbCategoria(
    val id_categoria: Int,
    val nombre: String,
    val es_cosmetico: Boolean = false,
    val id_departamento: Int = 0
)

@Serializable
data class SbSubcategoria(
    val id_subcategoria: Int,
    val nombre: String,
    val id_categoria: Int = 0
)

@Serializable
data class SbMarca(
    val id_marca: Int,
    val nombre: String
)

@Serializable
data class SbProducto(
    val sku: String,
    val nombre_producto: String,
    val descripcion: String? = null,
    val talla: String? = null,
    val color: String? = null,
    val precio_venta: Double = 0.0,
    val costo: Double = 0.0,
    val estado: String = "ACTIVO",
    val id_subcategoria: Int = 0,
    val id_marca: Int = 0,
    val codigo_barras: String? = null
)

@Serializable
data class SbProductoFoto(
    val sku: String,
    val nro_foto: Int = 1,
    val url_foto: String
)

@Serializable
data class SbInventario(
    val sku: String,
    val codigo_sucursal: String,
    val cantidad_disponible: Int = 0,
    val cantidad_en_revision: Int = 0,
    val stock_minimo: Int = 0,
    val stock_maximo: Int? = null
)

@Serializable
data class SbLote(
    val id_lote: Long,
    val sku: String,
    val codigo_sucursal: String,
    val nro_lote: String,
    val fecha_vencimiento: String,
    val cantidad: Int = 0,
    val porcentaje_promo: Double? = null
)

@Serializable
data class SbPromocion(
    val id_promocion: Long,
    val nombre: String,
    val tipo: String = "PORCENTAJE",
    val valor: Double = 0.0,
    val cantidad_minima: Int? = null,
    val fecha_inicio: String = "",
    val fecha_fin: String = "",
    val activa: Boolean = true,
    val condiciones: String? = null,
    val codigo_sucursal: String? = null
)

@Serializable
data class SbPromocionAlcance(
    val id: Long,
    val id_promocion: Long,
    val sku: String? = null,
    val id_categoria: Int? = null,
    val id_marca: Int? = null,
    val codigo_sucursal: String? = null
)

@Serializable
data class SbClienteResumen(
    val id_cliente: Long = 0L,
    val nombre: String = "",
    val ci: String? = null,
    val correo: String? = null,
    val telefono: String? = null,
    val fecha_nacimiento: String? = null,
    val preferencias: String? = null,
    val puntos: Int = 0,
    val es_vip: Boolean = false,
    val saldo_a_favor: Double = 0.0,
    val monto_comprado: Double = 0.0,
    val compras_6m: Int = 0,
    val puntos_por_vencer: Int = 0
)

@Serializable
data class SbStaffPerfil(
    val ci: String = "",
    val nombre: String = "",
    val correo: String = "",
    val rol: String = "CAJERO",
    val tiene_pin: Boolean = false,
    val sucursales: List<String> = emptyList()
)

@Serializable
data class SbUsuarioSucursal(
    val ci_usuario: String,
    val codigo_sucursal: String
)

@Serializable
data class SbPedidoDetalle(
    val id_pedido: Long = 0L,
    val sku: String,
    val cantidad: Int = 1,
    val precio_unitario: Double = 0.0,
    val descuento: Double = 0.0
)

@Serializable
data class SbPedido(
    val id_pedido: Long,
    val id_cliente: Long = 0L,
    val codigo_sucursal: String = "SUC01",
    val entrega: String = "RETIRO",
    val direccion: String? = null,
    val referencia: String? = null,
    val telefono: String? = null,
    val subtotal: Double = 0.0,
    val descuento: Double = 0.0,
    val costo_envio: Double = 0.0,
    val total: Double = 0.0,
    val puntos_canje: Int = 0,
    val estado: String = "PENDIENTE_PAGO",
    val metodo_pago: String? = null,
    val id_venta: Long? = null,
    val creado_en: String = "",
    val pedido_detalle: List<SbPedidoDetalle> = emptyList()
)

@Serializable
data class SbReserva(
    val id_reserva: Long,
    val id_cliente: Long = 0L,
    val sku: String,
    val codigo_sucursal: String,
    val cantidad: Int = 1,
    val precio_total: Double = 0.0,
    val abono: Double = 0.0,
    val fecha: String = "",
    val vence_en: String = "",
    val estado: String = "VIGENTE",
    val ci_vendedor: String? = null
)

@Serializable
data class SbPuntosMovimiento(
    val id: Long,
    val id_cliente: Long,
    val puntos: Int,
    val fecha: String = "",
    val vence_en: String? = null,
    val referencia: String? = null,
    val vencido: Boolean = false
)

@Serializable
data class SbClienteRow(
    val id_cliente: Long,
    val ci_nit: String? = null,
    val nombre: String,
    val telefono: String? = null,
    val correo: String? = null,
    val fecha_nacimiento: String? = null,
    val puntos: Int = 0,
    val es_vip: Boolean = false,
    val saldo_a_favor: Double = 0.0
)

@Serializable
data class SbAlertaRow(
    val id: Long,
    val fecha: String = "",
    val tipo: String = "",
    val codigo_sucursal: String? = null,
    val mensaje: String = "",
    val leida: Boolean = false
)

@Serializable
private data class SbSyncErrorBody(
    val message: String? = null,
    val details: String? = null,
    val hint: String? = null
)

@Serializable
private data class AvanzarPedidoBody(
    val p_pedido: Long,
    val p_estado: String,
    val p_nota: String? = null
)

@Serializable
private data class CrearMiReservaBody(
    val p_sku: String,
    val p_sucursal: String,
    val p_cantidad: Int
)

data class CatalogSnapshot(
    val locations: List<StoreLocation>,
    val products: List<Product>,
    val variants: List<ProductVariant>,
    val promotions: List<Promotion>,
    val batches: List<BatchLot>
)

data class CustomerSnapshot(
    val profile: CustomerProfile,
    val orders: List<SaleOrder>,
    val reservations: List<Reservation>,
    val pointTransactions: List<PointTransaction>
)

data class StaffSnapshot(
    val orders: List<SaleOrder>,
    val reservations: List<Reservation>,
    val customers: List<CustomerProfile>,
    val notifications: List<AppNotification>
)

object SupabaseSyncService {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val httpClient by lazy {
        HttpClient(Android) {
            engine {
                connectTimeout = 7000
                socketTimeout = 10000
            }
        }
    }

    private fun parseError(body: String, code: Int): String {
        val parsed = runCatching { json.decodeFromString<SbSyncErrorBody>(body) }.getOrNull()
        return parsed?.message?.takeIf { it.isNotBlank() }
            ?: parsed?.details?.takeIf { it.isNotBlank() }
            ?: "Error HTTP $code en Monark_Correc"
    }

    private suspend inline fun <reified T> getList(
        path: String,
        accessToken: String?
    ): Result<List<T>> = withContext(Dispatchers.IO) {
        try {
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: SupabaseConfig.SUPABASE_KEY
            val response = httpClient.get("${SupabaseConfig.SUPABASE_URL}/rest/v1/$path") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $bearer")
            }
            val body = response.bodyAsText().trim()
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseError(body, response.status.value)))
            }
            val list = if (body.isBlank() || body == "null") {
                emptyList()
            } else {
                json.decodeFromString<List<T>>(body)
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error leyendo $path"))
        }
    }

    private suspend fun postRpcText(
        rpcName: String,
        bodyJson: String,
        accessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/$rpcName") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(bodyJson)
            }
            val text = response.bodyAsText().trim()
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseError(text, response.status.value)))
            }
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error en RPC $rpcName"))
        }
    }

    private fun defaultBranchCoordinates(code: String): Pair<Double, Double> = when (code.trim().uppercase()) {
        "SUC01" -> -17.7833 to -63.1821
        "SUC02" -> -17.7520 to -63.1750
        "SUC03" -> -17.8105 to -63.1890
        "DEP01" -> -17.7680 to -63.1420
        else -> -17.7833 to -63.1821
    }

    private fun mapDepartment(depName: String, catName: String, isCosmetic: Boolean): Department {
        if (isCosmetic || catName.contains("maquillaje", true) || depName.contains("belleza", true) || depName.contains("cosm", true)) {
            return Department.BELLEZA
        }
        return when {
            depName.contains("hombre", true) || depName.contains("caballero", true) -> Department.HOMBRE
            depName.contains("niñ", true) || depName.contains("nin", true) || depName.contains("infantil", true) -> Department.NINOS
            depName.contains("beb", true) -> Department.BEBES
            else -> Department.MUJER
        }
    }

    private fun mapCategory(depName: String, catName: String, isCosmetic: Boolean): ProductCategory {
        if (isCosmetic || catName.contains("maquillaje", true) || catName.contains("labial", true)) {
            return ProductCategory.MAQUILLAJE
        }
        if (catName.contains("calzado", true) || catName.contains("zap", true) || depName.contains("calzado", true)) {
            return ProductCategory.CALZADO
        }
        return ProductCategory.ROPA
    }

    private fun mapOrderStatus(estado: String): String = when (estado.uppercase()) {
        "PENDIENTE_PAGO" -> "Pendiente de pago"
        "PAGADO" -> "Pagado"
        "PREPARANDO" -> "En preparación"
        "EN_CAMINO" -> "En camino"
        "LISTO_RETIRO" -> "Listo para recojo"
        "ENTREGADO" -> "Entregado"
        "CANCELADO" -> "Cancelado"
        else -> estado
    }

    private fun mapReservationStatus(estado: String): String = when (estado.uppercase()) {
        "VIGENTE" -> "Activa"
        "COMPLETADA" -> "Completada"
        "VENCIDA" -> "Vencida"
        "CANCELADA" -> "Cancelada"
        else -> estado
    }

    private fun formatShortTimestamp(raw: String): String {
        val cleaned = raw.replace("T", " ").trim()
        return if (cleaned.length >= 16) cleaned.substring(0, 16) else cleaned
    }

    suspend fun fetchCatalogSnapshot(accessToken: String?): Result<CatalogSnapshot> {
        val sucursales = getList<SbSucursal>(
            "sucursal?select=*&estado=eq.ACTIVO&order=codigo_sucursal.asc",
            accessToken
        ).getOrElse { return Result.failure(it) }

        val departamentos = getList<SbDepartamento>("departamento?select=*", accessToken)
            .getOrDefault(emptyList())
            .associateBy { it.id_departamento }
        val categorias = getList<SbCategoria>("categoria?select=*", accessToken)
            .getOrDefault(emptyList())
            .associateBy { it.id_categoria }
        val subcategorias = getList<SbSubcategoria>("subcategoria?select=*", accessToken)
            .getOrDefault(emptyList())
            .associateBy { it.id_subcategoria }
        val fotos = getList<SbProductoFoto>(
            "producto_foto?select=*&order=nro_foto.asc",
            accessToken
        ).getOrDefault(emptyList())
            .groupBy { it.sku.trim().uppercase() }
        val inventarios = getList<SbInventario>("inventario?select=*", accessToken)
            .getOrDefault(emptyList())
            .groupBy { it.sku }
        val promociones = getList<SbPromocion>("promocion?select=*&activa=eq.true", accessToken)
            .getOrDefault(emptyList())
        val alcances = getList<SbPromocionAlcance>("promocion_alcance?select=*", accessToken)
            .getOrDefault(emptyList())

        val sbProducts = getList<SbProducto>(
            "producto?select=*&estado=eq.ACTIVO&order=sku.asc",
            accessToken
        ).getOrDefault(emptyList())

        val sbLotes = getList<SbLote>(
            "lote?select=*&cantidad=gt.0&order=fecha_vencimiento.asc",
            accessToken
        ).getOrDefault(emptyList())

        val locations = sucursales.map { s ->
            val fallbackCoords = defaultBranchCoordinates(s.codigo_sucursal)
            val lat = s.latitud ?: fallbackCoords.first
            val lng = s.longitud ?: fallbackCoords.second
            val citySuffix = s.ciudad?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            StoreLocation(
                id = s.codigo_sucursal,
                name = s.nombre_sucursal,
                type = if (s.tipo.equals("DEPOSITO", true)) LocationType.DEPOSITO else LocationType.SUCURSAL,
                address = s.direccion?.takeIf { it.isNotBlank() } ?: "${s.nombre_sucursal}$citySuffix",
                schedule = if (s.tipo.equals("DEPOSITO", true)) "Lun-Vie 08:00 - 18:00 · Sáb 08:30 - 13:00" else "Lun-Sáb 09:00 - 20:30 · Dom 10:00 - 15:00",
                phone = s.telefono?.takeIf { it.isNotBlank() } ?: "+591 70000000",
                latitude = lat,
                longitude = lng
            )
        }

        val promoById = promociones.associateBy { it.id_promocion }
        val products = mutableListOf<Product>()
        val variants = mutableListOf<ProductVariant>()
        val prodNameBySku = mutableMapOf<String, String>()

        sbProducts.forEachIndexed { index, p ->
            val sub = subcategorias[p.id_subcategoria]
            val cat = sub?.let { categorias[it.id_categoria] }
            val dep = cat?.let { departamentos[it.id_departamento] }
            val depName = dep?.nombre.orEmpty()
            val catName = cat?.nombre.orEmpty()
            val isCosmetic = cat?.es_cosmetico == true

            val matchingPromo = alcances.firstOrNull { alc ->
                alc.sku == p.sku ||
                    (alc.id_categoria != null && alc.id_categoria == cat?.id_categoria) ||
                    (alc.id_marca != null && alc.id_marca == p.id_marca)
            }?.let { promoById[it.id_promocion] }

            val promoPct = if (matchingPromo != null && matchingPromo.tipo.uppercase() in listOf("PORCENTAJE", "CANTIDAD")) {
                matchingPromo.valor.toInt().coerceIn(0, 90)
            } else {
                0
            }

            val productId = 1000 + index
            val fetchedUrls = resolveSkuPhotoUrls(p.sku, fotos)
            val imageUrls = if (fetchedUrls.isNotEmpty()) fetchedUrls else resolveFallbackImageUrls(p.nombre_producto, catName, depName)
            products.add(
                Product(
                    id = productId,
                    name = p.nombre_producto,
                    description = p.descripcion?.takeIf { it.isNotBlank() }
                        ?: "${p.nombre_producto} · SKU ${p.sku}",
                    department = mapDepartment(depName, catName, isCosmetic),
                    category = mapCategory(depName, catName, isCosmetic),
                    subcategory = sub?.nombre ?: catName.ifBlank { "General" },
                    salePriceBs = p.precio_venta,
                    costPriceBs = p.costo,
                    imageUrls = imageUrls,
                    isFlashOffer = promoPct > 0,
                    promoDiscountPercent = promoPct
                )
            )
            prodNameBySku[p.sku] = p.nombre_producto

            val invList = inventarios[p.sku].orEmpty()
            val stockMap = invList.associate { it.codigo_sucursal to it.cantidad_disponible }
            val minStock = invList.maxOfOrNull { it.stock_minimo }?.takeIf { it > 0 } ?: 5
            variants.add(
                ProductVariant(
                    id = p.sku,
                    productId = productId,
                    sku = p.sku,
                    barcode = p.codigo_barras?.takeIf { it.isNotBlank() } ?: p.sku,
                    size = p.talla?.takeIf { it.isNotBlank() } ?: "Único",
                    color = p.color?.takeIf { it.isNotBlank() } ?: "Estándar",
                    stockByLocation = stockMap,
                    minStock = minStock,
                    criticalStock = 1
                )
            )
        }

        val mappedPromos = promociones.map { pr ->
            Promotion(
                id = "SB_PROMO_${pr.id_promocion}",
                title = pr.nombre,
                description = pr.condiciones?.takeIf { it.isNotBlank() }
                    ?: "Promoción ${pr.tipo} (${pr.valor.toInt()}%)",
                discountPercent = pr.valor.toInt().coerceIn(0, 90),
                departmentFilter = null,
                vipOnly = false,
                validUntil = pr.fecha_fin.ifBlank { "2099-01-01" },
                isApproved = pr.activa,
                locationId = pr.codigo_sucursal
            )
        }

        val mappedBatches = sbLotes.map { lot ->
            BatchLot(
                id = "SB_LOT_${lot.id_lote}",
                variantId = lot.sku,
                productName = prodNameBySku[lot.sku] ?: lot.sku,
                lotCode = lot.nro_lote,
                locationId = lot.codigo_sucursal,
                quantity = lot.cantidad,
                expirationDate = lot.fecha_vencimiento,
                daysToExpire = 30
            )
        }

        return Result.success(
            CatalogSnapshot(
                locations = locations,
                products = products,
                variants = variants,
                promotions = mappedPromos,
                batches = mappedBatches
            )
        )
    }

    private fun toSaleOrders(
        sbOrders: List<SbPedido>,
        products: List<Product>,
        variants: List<ProductVariant>,
        customerNameLookup: Map<Long, String>
    ): List<SaleOrder> {
        val varBySku = variants.associateBy { it.sku }
        val prodById = products.associateBy { it.id }
        return sbOrders.map { ped ->
            val items = ped.pedido_detalle.map { det ->
                val variant = varBySku[det.sku]
                val product = variant?.let { prodById[it.productId] }
                SaleOrderItem(
                    productId = product?.id ?: 0,
                    variantId = variant?.id ?: det.sku,
                    productName = product?.name ?: det.sku,
                    variantLabel = variant?.label() ?: det.sku,
                    sku = det.sku,
                    quantity = det.cantidad,
                    unitPriceBs = det.precio_unitario
                )
            }
            val deliveryType = if (ped.entrega.equals("DOMICILIO", true)) {
                DeliveryType.ENVIO_DOMICILIO
            } else {
                DeliveryType.RECOJO_SUCURSAL
            }
            val coords = defaultBranchCoordinates(ped.codigo_sucursal)
            SaleOrder(
                id = "ORD_SB_${ped.id_pedido}",
                receiptNumber = "PED-${ped.id_pedido}",
                receiptType = ReceiptType.NOTA_VENTA,
                locationId = ped.codigo_sucursal,
                customerId = "SB_CLI_${ped.id_cliente}",
                customerName = customerNameLookup[ped.id_cliente] ?: "Cliente #${ped.id_cliente}",
                items = items,
                subtotalBs = ped.subtotal,
                discountBs = ped.descuento,
                pointsUsed = ped.puntos_canje,
                deliveryType = deliveryType,
                deliveryAddress = ped.direccion,
                deliveryLat = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) coords.first + 0.008 else null,
                deliveryLng = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) coords.second + 0.006 else null,
                deliveryFeeBs = ped.costo_envio,
                totalBs = ped.total,
                paymentMethod = PaymentMethod.QR_BANCO_MONARK,
                qrAmountBs = ped.total,
                pickupLocationId = ped.codigo_sucursal,
                bankTransactionId = ped.id_venta?.let { "VTA-$it" },
                status = mapOrderStatus(ped.estado),
                isOnlineOrder = true,
                createdOffline = false,
                createdAt = formatShortTimestamp(ped.creado_en)
            )
        }
    }

    private fun toReservations(
        sbRes: List<SbReserva>,
        products: List<Product>,
        variants: List<ProductVariant>,
        customerNameLookup: Map<Long, String>
    ): List<Reservation> {
        val varBySku = variants.associateBy { it.sku }
        val prodById = products.associateBy { it.id }
        return sbRes.map { r ->
            val variant = varBySku[r.sku]
            val product = variant?.let { prodById[it.productId] }
            Reservation(
                id = "RES_SB_${r.id_reserva}",
                customerId = "SB_CLI_${r.id_cliente}",
                customerName = customerNameLookup[r.id_cliente] ?: "Cliente #${r.id_cliente}",
                locationId = r.codigo_sucursal,
                variantId = variant?.id ?: r.sku,
                productName = product?.name ?: r.sku,
                variantLabel = variant?.label() ?: r.sku,
                totalBs = r.precio_total,
                depositBs = r.abono,
                remainingBs = (r.precio_total - r.abono).coerceAtLeast(0.0),
                expiresAt = r.vence_en.take(10),
                daysRemaining = 7,
                status = mapReservationStatus(r.estado),
                productImageUrl = product?.imageUrls?.firstOrNull().orEmpty(),
                sellerId = r.ci_vendedor
            )
        }
    }

    suspend fun fetchCustomerSnapshot(
        accessToken: String,
        products: List<Product>,
        variants: List<ProductVariant>
    ): Result<CustomerSnapshot> {
        val resumenText = postRpcText("mi_resumen", "{}", accessToken)
            .getOrElse { return Result.failure(it) }
        if (resumenText.isBlank() || resumenText == "null") {
            return Result.failure(Exception("El usuario no tiene perfil registrado en la tabla cliente"))
        }
        val res = json.decodeFromString<SbClienteResumen>(resumenText)
        val profile = CustomerProfile(
            id = "SB_CLI_${res.id_cliente}",
            name = res.nombre.ifBlank { res.correo ?: "Cliente Monark" },
            email = res.correo.orEmpty(),
            password = "",
            phone = res.telefono?.takeIf { it.isNotBlank() } ?: "+591 70000000",
            birthDate = res.fecha_nacimiento?.takeIf { it.isNotBlank() } ?: "1995-01-01",
            isVip = res.es_vip,
            total12MonthsBs = res.monto_comprado,
            purchases6Months = res.compras_6m,
            pointsBalance = res.puntos,
            pointsExpiringSoon = res.puntos_por_vencer,
            digitalCardCode = "MONARK-CI-${res.ci ?: res.id_cliente}",
            contactPref = res.preferencias?.takeIf { it.isNotBlank() } ?: "WhatsApp"
        )

        val customerNames = mapOf(res.id_cliente to profile.name)
        val orders = getList<SbPedido>(
            "pedido?select=*,pedido_detalle(*)&order=id_pedido.desc&limit=40",
            accessToken
        ).getOrDefault(emptyList())
            .let { toSaleOrders(it, products, variants, customerNames) }

        val reservations = getList<SbReserva>(
            "reserva?select=*&order=id_reserva.desc&limit=30",
            accessToken
        ).getOrDefault(emptyList())
            .let { toReservations(it, products, variants, customerNames) }

        val pointsMovs = getList<SbPuntosMovimiento>(
            "puntos_movimiento?select=*&order=fecha.desc&limit=40",
            accessToken
        ).getOrDefault(emptyList()).map { pm ->
            PointTransaction(
                id = "SB_PTS_${pm.id}",
                customerId = profile.id,
                points = kotlin.math.abs(pm.puntos),
                description = pm.referencia ?: "Movimiento de puntos",
                type = when {
                    pm.vencido -> "EXPIRED"
                    pm.puntos >= 0 -> "EARNED"
                    else -> "SPENT"
                },
                createdAt = formatShortTimestamp(pm.fecha),
                expiresAt = pm.vence_en
            )
        }

        return Result.success(
            CustomerSnapshot(
                profile = profile,
                orders = orders,
                reservations = reservations,
                pointTransactions = pointsMovs
            )
        )
    }

    suspend fun fetchStaffProfile(accessToken: String): Result<UserAccount> {
        val text = postRpcText("mi_perfil", "{}", accessToken)
            .getOrElse { return Result.failure(it) }
        if (text.isBlank() || text == "null") {
            return Result.failure(Exception("Este correo no corresponde a un usuario del personal activo en Monark_Correc"))
        }
        val staff = json.decodeFromString<SbStaffPerfil>(text)
        if (staff.ci.isBlank()) {
            return Result.failure(Exception("Perfil de personal no encontrado en Monark_Correc"))
        }

        val branchCode = getList<SbUsuarioSucursal>(
            "usuario_sucursal?select=ci_usuario,codigo_sucursal&ci_usuario=eq.${staff.ci}",
            accessToken
        ).getOrDefault(emptyList()).firstOrNull()?.codigo_sucursal

        val (role, subrole) = when (staff.rol.uppercase()) {
            "DUENA", "SOPORTE" -> Role.ADMINISTRADOR to Subrole.DUENA
            "GERENTE_GENERAL" -> Role.GERENTE to Subrole.GERENTE_GENERAL
            "GERENTE_SUCURSAL" -> Role.GERENTE to Subrole.GERENTE_SUCURSAL
            "ALMACENERO" -> Role.EMPLEADO to Subrole.ALMACENERO
            else -> {
                val isSeller = staff.correo.lowercase().startsWith("vendedor") ||
                    staff.nombre.contains("vendedor", ignoreCase = true)
                Role.EMPLEADO to if (isSeller) Subrole.VENDEDOR else Subrole.CAJERO
            }
        }

        val assignedBranch = if (subrole == Subrole.DUENA || subrole == Subrole.GERENTE_GENERAL) {
            null
        } else {
            branchCode
        }

        return Result.success(
            UserAccount(
                id = "SB_USR_${staff.ci}",
                name = staff.nombre,
                email = staff.correo,
                pin = "",
                role = role,
                subroles = listOf(subrole),
                assignedLocationId = assignedBranch,
                monthlyGoalBs = if (subrole == Subrole.VENDEDOR) 15000.0 else 0.0,
                isActive = true
            )
        )
    }

    suspend fun fetchStaffOperationalSnapshot(
        accessToken: String,
        products: List<Product>,
        variants: List<ProductVariant>
    ): Result<StaffSnapshot> {
        val sbClients = getList<SbClienteRow>(
            "cliente?select=id_cliente,ci_nit,nombre,telefono,correo,fecha_nacimiento,puntos,es_vip,saldo_a_favor&order=id_cliente.asc&limit=50",
            accessToken
        ).getOrDefault(emptyList())

        val customerNames = sbClients.associate { it.id_cliente to it.nombre }
        val customers = sbClients.map { c ->
            CustomerProfile(
                id = "SB_CLI_${c.id_cliente}",
                name = c.nombre,
                email = c.correo.orEmpty(),
                password = "",
                phone = c.telefono?.takeIf { it.isNotBlank() } ?: "+591 70000000",
                birthDate = c.fecha_nacimiento?.takeIf { it.isNotBlank() } ?: "1995-01-01",
                isVip = c.es_vip,
                pointsBalance = c.puntos,
                digitalCardCode = "MONARK-CI-${c.ci_nit ?: c.id_cliente}"
            )
        }

        val orders = getList<SbPedido>(
            "pedido?select=*,pedido_detalle(*)&order=id_pedido.desc&limit=50",
            accessToken
        ).getOrDefault(emptyList())
            .let { toSaleOrders(it, products, variants, customerNames) }

        val reservations = getList<SbReserva>(
            "reserva?select=*&order=id_reserva.desc&limit=40",
            accessToken
        ).getOrDefault(emptyList())
            .let { toReservations(it, products, variants, customerNames) }

        val notifications = getList<SbAlertaRow>(
            "alerta?select=*&order=fecha.desc&limit=30",
            accessToken
        ).getOrDefault(emptyList()).map { al ->
            AppNotification(
                id = "SB_AL_${al.id}",
                title = "Alerta · ${al.tipo}",
                message = al.mensaje,
                type = al.tipo,
                locationId = al.codigo_sucursal,
                targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_GENERAL, Subrole.GERENTE_SUCURSAL),
                isRead = al.leida,
                createdAt = formatShortTimestamp(al.fecha)
            )
        }

        return Result.success(
            StaffSnapshot(
                orders = orders,
                reservations = reservations,
                customers = customers,
                notifications = notifications
            )
        )
    }

    suspend fun advanceOrderStatus(
        accessToken: String,
        orderId: Long,
        newEstado: String,
        nota: String? = null
    ): Result<Unit> {
        val body = json.encodeToString(AvanzarPedidoBody(orderId, newEstado, nota))
        return postRpcText("avanzar_pedido", body, accessToken).map { }
    }

    suspend fun createClientReservation(
        accessToken: String,
        sku: String,
        branchCode: String,
        quantity: Int
    ): Result<Long> {
        val body = json.encodeToString(
            CrearMiReservaBody(
                p_sku = sku,
                p_sucursal = BancoMonarkClient.toSupabaseBranchCode(branchCode),
                p_cantidad = quantity
            )
        )
        return postRpcText("crear_mi_reserva", body, accessToken).mapCatching { text ->
            text.toLongOrNull() ?: throw Exception("Respuesta inválida al crear reserva: $text")
        }
    }

    private fun resolveSkuPhotoUrls(
        sku: String,
        fotosBySku: Map<String, List<SbProductoFoto>>
    ): List<String> {
        val normalized = sku.trim().uppercase()
        fun extract(key: String): List<String> =
            fotosBySku[key]
                ?.sortedBy { it.nro_foto }
                ?.map { it.url_foto.trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                .orEmpty()

        val exact = extract(normalized)
        if (exact.isNotEmpty()) return exact

        // Si es una variante (ej. BLU-001-M-GRI), heredar fotos del SKU padre (BLU-001-M o BLU-001)
        val parts = normalized.split("-")
        for (len in (parts.size - 1) downTo 2) {
            val candidate = parts.take(len).joinToString("-")
            val inherited = extract(candidate)
            if (inherited.isNotEmpty()) return inherited
        }
        return emptyList()
    }

    fun resolveFallbackImageUrls(productName: String, categoryName: String, depName: String): List<String> {
        val name = productName.lowercase()
        val cat = categoryName.lowercase()
        val dep = depName.lowercase()

        return when {
            name.contains("blazer") || name.contains("sastre") || name.contains("saco") ->
                listOf("https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=600", "https://images.unsplash.com/photo-1548624313-0396c75e4b1a?w=600")
            name.contains("vestido") || cat.contains("vestido") ->
                listOf("https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?w=600", "https://images.unsplash.com/photo-1595777457583-95e059d581b8?w=600")
            name.contains("tacón") || name.contains("tacon") || name.contains("stiletto") || cat.contains("tacón") || cat.contains("tacon") ->
                listOf("https://images.unsplash.com/photo-1543163521-1bf539c55dd2?w=600")
            name.contains("jean") || name.contains("pantalón") || name.contains("pantalon") || name.contains("denim") ->
                listOf("https://images.unsplash.com/photo-1541099649105-f69ad21f3246?w=600", "https://images.unsplash.com/photo-1473966968600-fa801b869a1a?w=600")
            name.contains("camisa") || name.contains("oxford") || cat.contains("camisa") ->
                listOf("https://images.unsplash.com/photo-1602810318383-e386cc2a3ccf?w=600")
            name.contains("bomber") || name.contains("chaqueta") || name.contains("chamarra") || name.contains("abrito") ->
                listOf("https://images.unsplash.com/photo-1551028719-00167b16eac5?w=600")
            name.contains("zapatilla") || name.contains("tenis") || name.contains("deportiv") || cat.contains("deportiv") ->
                listOf("https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600", "https://images.unsplash.com/photo-1606107557195-0e29a4b5b4aa?w=600")
            dep.contains("niño") || dep.contains("nino") || name.contains("kid") || name.contains("infantil") ->
                listOf("https://images.unsplash.com/photo-1519238263530-99bdd11df2ea?w=600")
            dep.contains("bebé") || dep.contains("bebe") || name.contains("body") || name.contains("maternidad") ->
                listOf("https://images.unsplash.com/photo-1522771930-78848d9293e8?w=600", "https://images.unsplash.com/photo-1515488042361-ee00e0ddd4e4?w=600")
            dep.contains("belleza") || name.contains("labial") || name.contains("maquillaje") || name.contains("sombra") || name.contains("base") || name.contains("pestaña") ->
                listOf("https://images.unsplash.com/photo-1586495777744-4413f21062fa?w=600", "https://images.unsplash.com/photo-1512496015851-a90fb38ba796?w=600")
            else ->
                listOf("https://images.unsplash.com/photo-1489987707025-afc232f7ea0f?w=600")
        }
    }
}
