package com.monark.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class Role(val label: String) {
    ADMINISTRADOR("Administrador"),
    GERENTE("Gerente"),
    EMPLEADO("Empleado"),
    CLIENTE("Cliente")
}

@Serializable
enum class Subrole(val label: String, val role: Role) {
    DUENA("Dueña", Role.ADMINISTRADOR),
    GERENTE_GENERAL("Gerente general", Role.GERENTE),
    GERENTE_SUCURSAL("Gerente de sucursal", Role.GERENTE),
    CAJERO("Cajero", Role.EMPLEADO),
    VENDEDOR("Vendedor", Role.EMPLEADO),
    ALMACENERO("Almacenero", Role.EMPLEADO),
    CLIENTE_REGISTRADO("Cliente registrado", Role.CLIENTE)
}

@Serializable
enum class LocationType {
    SUCURSAL,
    DEPOSITO
}

@Serializable
data class StoreLocation(
    val id: String,
    val name: String,
    val type: LocationType,
    val address: String,
    val schedule: String,
    val phone: String,
    val latitude: Double = -16.5000,
    val longitude: Double = -68.1335
)

@Serializable
data class UserAccount(
    val id: String,
    val name: String,
    val email: String,
    val pin: String,
    val password: String = "",
    val role: Role,
    val subroles: List<Subrole>,
    val assignedLocationId: String? = null,
    val monthlyGoalBs: Double = 0.0,
    val isActive: Boolean = true
) {
    fun hasSubrole(subrole: Subrole): Boolean = subroles.contains(subrole)
    fun isStaff(): Boolean = role != Role.CLIENTE
    fun canSeeCosts(): Boolean = hasSubrole(Subrole.DUENA)
    fun canSeeSalePrices(): Boolean = !hasSubrole(Subrole.ALMACENERO) || subroles.size > 1
    fun canSeeAllLocations(): Boolean =
        hasSubrole(Subrole.DUENA) || hasSubrole(Subrole.GERENTE_GENERAL)
}

@Serializable
data class CustomerProfile(
    val id: String,
    val name: String,
    val email: String,
    val password: String = "1234",
    val phone: String,
    val birthDate: String, // YYYY-MM-DD
    val isVip: Boolean = false,
    val total12MonthsBs: Double = 0.0,
    val purchases6Months: Int = 0,
    val hasCredit: Boolean = false,
    val creditBalanceBs: Double = 0.0,
    val creditDueDate: String? = null,
    val creditOverdueDays: Int = 0,
    val pointsBalance: Int = 0,
    val pointsExpiringSoon: Int = 0,
    val digitalCardCode: String,
    val contactPref: String = "WhatsApp",
    val lastBirthdayDiscountYear: Int? = null,
    val avatarUrl: String? = null
)

@Serializable
enum class Department(val label: String) {
    MUJER("Mujer"),
    HOMBRE("Hombre"),
    NINOS("Niños"),
    BEBES("Bebés"),
    BELLEZA("Belleza")
}

@Serializable
enum class ProductCategory(val label: String) {
    ROPA("Ropa"),
    CALZADO("Calzado"),
    MAQUILLAJE("Maquillaje")
}

@Serializable
data class Product(
    val id: Int,
    val name: String,
    val description: String,
    val department: Department,
    val category: ProductCategory,
    val subcategory: String,
    val salePriceBs: Double,
    val costPriceBs: Double,
    val imageUrls: List<String> = emptyList(),
    val isFlashOffer: Boolean = false,
    val promoDiscountPercent: Int = 0
)

@Serializable
data class ProductVariant(
    val id: String,
    val productId: Int,
    val sku: String,
    val barcode: String,
    val size: String,
    val color: String,
    val stockByLocation: Map<String, Int>,
    val minStock: Int = 5,
    val criticalStock: Int = 1
) {
    fun stockAt(locationId: String): Int = stockByLocation[locationId] ?: 0
    fun totalStock(): Int = stockByLocation.values.sum()
    fun label(): String = "$size · $color"
}

@Serializable
data class BatchLot(
    val id: String,
    val variantId: String,
    val productName: String,
    val lotCode: String,
    val locationId: String,
    val quantity: Int,
    val expirationDate: String,
    val daysToExpire: Int
)

@Serializable
data class Promotion(
    val id: String,
    val title: String,
    val description: String,
    val discountPercent: Int,
    val departmentFilter: Department? = null,
    val vipOnly: Boolean = false,
    val validUntil: String,
    val isApproved: Boolean = true,
    val locationId: String? = null
)

@Serializable
data class CartItem(
    val product: Product,
    val variant: ProductVariant,
    val quantity: Int = 1
)

@Serializable
enum class PaymentMethod(val label: String) {
    EFECTIVO("Efectivo"),
    QR_BANCO_MONARK("QR Banco Monark"),
    COMBINADO("Combinado (Efectivo + QR)")
}

@Serializable
enum class ReceiptType(val label: String) {
    TICKET("Ticket"),
    NOTA_VENTA("Nota de venta"),
    FACTURA_INTERNA("Factura interna")
}

@Serializable
data class SaleOrderItem(
    val productId: Int,
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val sku: String,
    val quantity: Int,
    val unitPriceBs: Double
)

@Serializable
enum class DeliveryType(val label: String) {
    RECOJO_SUCURSAL("Recojo en sucursal"),
    ENVIO_DOMICILIO("Envío a domicilio")
}

@Serializable
data class SaleOrder(
    val id: String,
    val receiptNumber: String,
    val receiptType: ReceiptType,
    val locationId: String,
    val customerId: String? = null,
    val customerName: String = "Público general",
    val sellerId: String? = null,
    val sellerName: String? = null,
    val cashierId: String? = null,
    val items: List<SaleOrderItem>,
    val subtotalBs: Double,
    val discountBs: Double = 0.0,
    val pointsDiscountBs: Double = 0.0,
    val pointsUsed: Int = 0,
    val deliveryType: DeliveryType = DeliveryType.RECOJO_SUCURSAL,
    val deliveryAddress: String? = null,
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val deliveryDistanceKm: Double = 0.0,
    val deliveryFeeBs: Double = 0.0,
    val estimatedDeliveryTime: String? = null,
    val totalBs: Double,
    val paymentMethod: PaymentMethod,
    val cashReceivedBs: Double = 0.0,
    val qrAmountBs: Double = 0.0,
    val changeBs: Double = 0.0,
    val pickupLocationId: String? = null,
    val qrId: String? = null,
    val bankTransactionId: String? = null,
    val status: String = "Pagado",
    val isOnlineOrder: Boolean = false,
    val createdOffline: Boolean = false,
    val createdAt: String
)

@Serializable
data class Reservation(
    val id: String,
    val customerId: String,
    val customerName: String,
    val locationId: String,
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val totalBs: Double,
    val depositBs: Double,
    val remainingBs: Double,
    val expiresAt: String,
    val daysRemaining: Int,
    val status: String = "Activa",
    val productImageUrl: String = "",
    val sellerId: String? = null
)

@Serializable
data class PointTransaction(
    val id: String,
    val customerId: String,
    val points: Int,
    val description: String,
    val type: String, // "EARNED", "SPENT", "EXPIRED"
    val createdAt: String,
    val expiresAt: String? = null
)

@Serializable
data class CashRegisterSession(
    val id: String,
    val cashierId: String,
    val cashierName: String,
    val locationId: String,
    val openingAmountBs: Double,
    val cashSalesBs: Double = 0.0,
    val qrSalesBs: Double = 0.0,
    val cashInBs: Double = 0.0,
    val cashOutBs: Double = 0.0,
    val countedCashBs: Double? = null,
    val differenceBs: Double? = null,
    val openedAt: String,
    val closedAt: String? = null,
    val isOpen: Boolean = true
) {
    fun expectedCashBs(): Double = openingAmountBs + cashSalesBs + cashInBs - cashOutBs
}

@Serializable
data class CashMovement(
    val id: String,
    val sessionId: String,
    val type: String, // "INGRESO" or "EGRESO"
    val amountBs: Double,
    val reason: String,
    val userName: String,
    val createdAt: String
)

@Serializable
enum class AuthorizationType(val label: String) {
    DESCUENTO_MANUAL("Descuento manual"),
    ANULACION_VENTA("Anulación de venta"),
    AJUSTE_INVENTARIO("Ajuste de inventario"),
    PROMOCION("Promoción"),
    TRASLADO("Traslado de mercadería")
}

@Serializable
enum class AuthorizationStatus(val label: String) {
    PENDIENTE("Pendiente"),
    APROBADA("Aprobada"),
    RECHAZADA("Rechazada")
}

@Serializable
data class AuthorizationRequest(
    val id: String,
    val type: AuthorizationType,
    val locationId: String,
    val requestedById: String,
    val requestedByName: String,
    val description: String,
    val discountPercent: Int = 0,
    val amountBs: Double = 0.0,
    val referenceId: String = "",
    val targetStockQty: Int? = null,
    val requiresOwner: Boolean = false,
    val status: AuthorizationStatus = AuthorizationStatus.PENDIENTE,
    val decisionReason: String? = null,
    val decidedByName: String? = null,
    val createdAt: String
)

@Serializable
enum class TransferStatus(val label: String) {
    PREPARANDO("Preparando"),
    EN_TRANSITO("En tránsito"),
    RECIBIDO("Recibido"),
    CON_FALTANTES("Recibido con faltantes")
}

@Serializable
data class TransferItem(
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val sentQty: Int,
    val receivedQty: Int = 0
)

@Serializable
data class Transfer(
    val id: String,
    val originLocationId: String,
    val destinationLocationId: String,
    val status: TransferStatus,
    val createdByName: String,
    val items: List<TransferItem>,
    val createdAt: String,
    val receivedAt: String? = null
)

@Serializable
data class GoodsReceiptItem(
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val expectedQty: Int,
    val receivedQty: Int,
    val defectiveQty: Int = 0
)

@Serializable
data class GoodsReceipt(
    val id: String,
    val purchaseOrderRef: String?,
    val hasPurchaseOrder: Boolean,
    val locationId: String,
    val supplierName: String,
    val items: List<GoodsReceiptItem>,
    val notes: String,
    val receivedByName: String,
    val createdAt: String
)

@Serializable
data class DefectiveRecord(
    val id: String,
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val locationId: String,
    val quantity: Int,
    val reason: String,
    val status: String = "Separado para revisión",
    val reportedByName: String,
    val createdAt: String
)

@Serializable
data class PhysicalCountRecord(
    val id: String,
    val locationId: String,
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val systemQty: Int,
    val countedQty: Int,
    val difference: Int,
    val status: String,
    val countedByName: String,
    val createdAt: String
)

@Serializable
data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val type: String,
    val locationId: String? = null,
    val targetSubroles: List<Subrole> = emptyList(),
    val targetCustomerId: String? = null,
    val isRead: Boolean = false,
    val createdAt: String
)

@Serializable
data class AuditLogEntry(
    val id: String,
    val userName: String,
    val roleLabel: String,
    val action: String,
    val details: String,
    val locationId: String? = null,
    val device: String = "App Móvil Android",
    val createdAt: String
)

@Serializable
data class StockWatchItem(
    val id: String,
    val customerId: String,
    val variantId: String,
    val productName: String,
    val variantLabel: String,
    val locationId: String,
    val createdAt: String
)

@Serializable
enum class SyncStatus(val label: String) {
    PENDIENTE("Pendiente de sincronizar"),
    SINCRONIZADO("Sincronizado"),
    CONFLICTO("Conflicto de stock (RN-06)")
}

@Serializable
data class PendingOfflineOperation(
    val id: String,
    val saleOrder: SaleOrder,
    val createdAt: String,
    val status: SyncStatus = SyncStatus.PENDIENTE,
    val conflictNote: String? = null
)

@Serializable
data class MonarkAppState(
    val locations: List<StoreLocation>,
    val users: List<UserAccount>,
    val customers: List<CustomerProfile>,
    val products: List<Product>,
    val variants: List<ProductVariant>,
    val batches: List<BatchLot>,
    val promotions: List<Promotion>,
    val orders: List<SaleOrder>,
    val reservations: List<Reservation>,
    val pointTransactions: List<PointTransaction>,
    val cashSessions: List<CashRegisterSession>,
    val cashMovements: List<CashMovement>,
    val authorizations: List<AuthorizationRequest>,
    val transfers: List<Transfer>,
    val goodsReceipts: List<GoodsReceipt>,
    val defectives: List<DefectiveRecord>,
    val physicalCounts: List<PhysicalCountRecord>,
    val notifications: List<AppNotification>,
    val offlineQueue: List<PendingOfflineOperation>,
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val stockWatchlist: List<StockWatchItem> = emptyList(),
    val receiptCounter: Int = 1005
)
