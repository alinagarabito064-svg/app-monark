package com.monark.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.monark.app.data.model.*
import com.monark.app.network.BancoMonarkClient
import com.monark.app.network.SupabaseConfig
import com.monark.app.network.SupabaseSyncService
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MonarkRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("monark_local_db", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(loadOrSeedState())
    val state: StateFlow<MonarkAppState> = _state.asStateFlow()

    private val _currentUser = MutableStateFlow<UserAccount?>(null)
    val currentUser: StateFlow<UserAccount?> = _currentUser.asStateFlow()

    private val _currentCustomer = MutableStateFlow<CustomerProfile?>(null)
    val currentCustomer: StateFlow<CustomerProfile?> = _currentCustomer.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _isDeviceOnline = MutableStateFlow(true)
    val isDeviceOnline: StateFlow<Boolean> = _isDeviceOnline.asStateFlow()

    private val _isDarkTheme = MutableStateFlow<Boolean?>(null) // null = sistema, false = claro, true = oscuro
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    fun setDarkThemeMode(isDark: Boolean?) {
        _isDarkTheme.value = isDark
    }

    fun toggleDarkTheme() {
        _isDarkTheme.value = when (_isDarkTheme.value) {
            true -> false
            false -> true
            null -> true
        }
    }

    @Volatile
    private var networkCallbackRegistered = false

    private val _lastActivityMs = MutableStateFlow(System.currentTimeMillis())
    val lastActivityMs: StateFlow<Long> = _lastActivityMs.asStateFlow()

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _selectedProduct = MutableStateFlow<Product?>(null)
    val selectedProduct: StateFlow<Product?> = _selectedProduct.asStateFlow()

    private val _failedPinAttempts = MutableStateFlow(0)
    val failedPinAttempts: StateFlow<Int> = _failedPinAttempts.asStateFlow()

    private val _supabaseSyncStatus = MutableStateFlow<String?>(null)
    val supabaseSyncStatus: StateFlow<String?> = _supabaseSyncStatus.asStateFlow()

    private val _isSyncingSupabase = MutableStateFlow(false)
    val isSyncingSupabase: StateFlow<Boolean> = _isSyncingSupabase.asStateFlow()

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val KEY_STATE_JSON = "monark_state_v3"
        const val INACTIVITY_TIMEOUT_MS = 15L * 60L * 1000L // RNF-08: 15 minutos

        @Volatile
        private var instance: MonarkRepository? = null

        fun getInstance(context: Context): MonarkRepository {
            return instance ?: synchronized(this) {
                instance ?: MonarkRepository(context).also { instance = it }
            }
        }
    }

    private fun loadOrSeedState(): MonarkAppState {
        val raw = prefs.getString(KEY_STATE_JSON, null)
        if (raw != null) {
            try {
                return json.decodeFromString<MonarkAppState>(raw)
            } catch (_: Exception) {
                // Fall back to fresh seed if schema changed
            }
        }
        return MonarkSeedData.createInitialState()
    }

    private fun saveState(newState: MonarkAppState) {
        _state.value = newState
        prefs.edit().putString(KEY_STATE_JSON, json.encodeToString(newState)).apply()
    }

    private fun mutateState(transform: (MonarkAppState) -> MonarkAppState) {
        val updated = transform(_state.value)
        saveState(updated)
    }

    fun recordUserActivity() {
        _lastActivityMs.value = System.currentTimeMillis()
    }

    fun isSessionExpired(): Boolean {
        val loggedIn = _currentUser.value != null || _currentCustomer.value != null
        if (!loggedIn) return false
        return System.currentTimeMillis() - _lastActivityMs.value >= INACTIVITY_TIMEOUT_MS
    }

    fun toggleOfflineMode(offline: Boolean) {
        _isOfflineMode.value = offline
    }

    fun startNetworkMonitoring(context: Context) {
        if (networkCallbackRegistered) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        try {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            _isDeviceOnline.value = connected
            if (!connected) _isOfflineMode.value = true

            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isDeviceOnline.value = true
                    _isOfflineMode.value = false
                    syncOfflineQueue()
                }

                override fun onLost(network: Network) {
                    _isDeviceOnline.value = false
                    _isOfflineMode.value = true
                }
            })
            networkCallbackRegistered = true
        } catch (_: Exception) {
            // Ignorar si el sistema restringe callback
        }
    }

    private fun nowFormatted(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

    private fun todayFormatted(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    private fun isSupabaseConfigured(): Boolean = SupabaseConfig.isConfigured()

    fun currentSupabaseAccessToken(): String? = try {
        SupabaseConfig.client.auth.currentSessionOrNull()?.accessToken
    } catch (_: Exception) {
        null
    }

    suspend fun syncWithSupabase(): Result<String> {
        if (!isSupabaseConfigured()) {
            val msg = "Supabase no está configurado"
            _supabaseSyncStatus.value = msg
            return Result.failure(Exception(msg))
        }
        if (_isOfflineMode.value) {
            val msg = "Modo offline activo: no se puede sincronizar con Monark_Correc"
            _supabaseSyncStatus.value = msg
            return Result.failure(Exception(msg))
        }
        _isSyncingSupabase.value = true
        return try {
            val token = currentSupabaseAccessToken()
            val catalog = SupabaseSyncService.fetchCatalogSnapshot(token)
                .getOrElse { err ->
                    val msg = err.message ?: "Error al sincronizar catálogo de Monark_Correc"
                    _supabaseSyncStatus.value = msg
                    return Result.failure(Exception(msg))
                }

            mutateState { s ->
                val syncedLocations = if (catalog.locations.isNotEmpty()) catalog.locations else s.locations
                val updatedUsers = s.users.map { u ->
                    val normalizedLoc = u.assignedLocationId?.let { BancoMonarkClient.toSupabaseBranchCode(it) }
                    u.copy(assignedLocationId = normalizedLoc)
                }
                val updatedCash = s.cashSessions.map { c ->
                    c.copy(locationId = BancoMonarkClient.toSupabaseBranchCode(c.locationId))
                }
                val nextProducts = if (catalog.products.isNotEmpty()) catalog.products else s.products
                val nextVariants = if (catalog.variants.isNotEmpty()) catalog.variants else s.variants
                val nextPromos = if (catalog.promotions.isNotEmpty()) catalog.promotions else s.promotions
                val nextBatches = if (catalog.batches.isNotEmpty()) {
                    catalog.batches
                } else {
                    s.batches.map { it.copy(locationId = BancoMonarkClient.toSupabaseBranchCode(it.locationId)) }
                }
                val nextTransfers = s.transfers.map { t ->
                    t.copy(
                        originLocationId = BancoMonarkClient.toSupabaseBranchCode(t.originLocationId),
                        destinationLocationId = BancoMonarkClient.toSupabaseBranchCode(t.destinationLocationId)
                    )
                }
                s.copy(
                    locations = syncedLocations,
                    users = updatedUsers,
                    cashSessions = updatedCash,
                    products = nextProducts,
                    variants = nextVariants,
                    promotions = nextPromos,
                    batches = nextBatches,
                    transfers = nextTransfers
                )
            }

            if (catalog.variants.isNotEmpty()) {
                val validVariantIds = catalog.variants.map { it.id }.toSet()
                val currentCart = _cartItems.value
                if (currentCart.any { it.variant.id !in validVariantIds }) {
                    _cartItems.value = emptyList()
                }
            }

            var syncedOrdersCount = 0
            val activeProducts = _state.value.products
            val activeVariants = _state.value.variants

            if (_currentCustomer.value != null && !token.isNullOrBlank()) {
                val custSnap = SupabaseSyncService.fetchCustomerSnapshot(token, activeProducts, activeVariants).getOrNull()
                if (custSnap != null) {
                    _currentCustomer.value = custSnap.profile
                    syncedOrdersCount = custSnap.orders.size
                    mutateState { s ->
                        val remoteOrderIds = custSnap.orders.map { it.id }.toSet()
                        val mergedOrders = custSnap.orders + s.orders.filterNot { it.id in remoteOrderIds }

                        val remoteResIds = custSnap.reservations.map { it.id }.toSet()
                        val mergedReservations = custSnap.reservations + s.reservations.filterNot { it.id in remoteResIds }

                        val remotePtsIds = custSnap.pointTransactions.map { it.id }.toSet()
                        val mergedPoints = custSnap.pointTransactions + s.pointTransactions.filterNot { it.id in remotePtsIds }

                        val withoutMatch = s.customers.filterNot {
                            it.id == custSnap.profile.id ||
                                (it.email.isNotBlank() && it.email.equals(custSnap.profile.email, ignoreCase = true))
                        }
                        s.copy(
                            customers = listOf(custSnap.profile) + withoutMatch,
                            orders = mergedOrders,
                            reservations = mergedReservations,
                            pointTransactions = mergedPoints
                        )
                    }
                }
            }

            if (_currentUser.value != null && !token.isNullOrBlank()) {
                val staffSnap = SupabaseSyncService.fetchStaffOperationalSnapshot(token, activeProducts, activeVariants).getOrNull()
                if (staffSnap != null) {
                    syncedOrdersCount = staffSnap.orders.size
                    mutateState { s ->
                        val remoteOrderIds = staffSnap.orders.map { it.id }.toSet()
                        val mergedOrders = staffSnap.orders + s.orders.filterNot { it.id in remoteOrderIds }

                        val remoteResIds = staffSnap.reservations.map { it.id }.toSet()
                        val mergedReservations = staffSnap.reservations + s.reservations.filterNot { it.id in remoteResIds }

                        val remoteCustEmails = staffSnap.customers.mapNotNull {
                            it.email.takeIf { e -> e.isNotBlank() }?.lowercase()
                        }.toSet()
                        val remoteCustIds = staffSnap.customers.map { it.id }.toSet()
                        val mergedCustomers = staffSnap.customers + s.customers.filterNot {
                            it.id in remoteCustIds || (it.email.isNotBlank() && it.email.lowercase() in remoteCustEmails)
                        }

                        val remoteAlertIds = staffSnap.notifications.map { it.id }.toSet()
                        val mergedNotifs = staffSnap.notifications + s.notifications.filterNot { it.id in remoteAlertIds }

                        s.copy(
                            orders = mergedOrders,
                            reservations = mergedReservations,
                            customers = mergedCustomers,
                            notifications = mergedNotifs
                        )
                    }
                }
            }

            val finalProducts = _state.value.products.size
            val finalLocs = _state.value.locations.size
            val summary = "Sincronizado con Monark_Correc · $finalLocs sucursales · $finalProducts productos · $syncedOrdersCount pedidos"
            _supabaseSyncStatus.value = summary
            Result.success(summary)
        } finally {
            _isSyncingSupabase.value = false
        }
    }

    // =====================================================
    // AUTENTICACIÓN (RNF-07)
    // =====================================================

    fun loginStaffByPin(pin: String): Result<UserAccount> {
        val match = _state.value.users.firstOrNull { it.pin == pin.trim() && it.isActive }
        if (match == null) {
            val attempts = _failedPinAttempts.value + 1
            _failedPinAttempts.value = attempts
            if (attempts >= 3) {
                val alert = AppNotification(
                    id = "NOT_ACC_${System.currentTimeMillis()}",
                    title = "Comportamiento inusual de accesos",
                    message = "Se detectaron $attempts intentos fallidos seguidos con PIN en la app móvil.",
                    type = "ACCESO_INUSUAL",
                    locationId = null,
                    targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_GENERAL),
                    createdAt = nowFormatted()
                )
                val log = AuditLogEntry(
                    id = "AUD_${System.currentTimeMillis()}",
                    userName = "Desconocido",
                    roleLabel = "Sin sesión",
                    action = "ACCESO_INUSUAL",
                    details = "$attempts intentos fallidos de PIN",
                    createdAt = nowFormatted()
                )
                mutateState { s ->
                    s.copy(
                        notifications = listOf(alert) + s.notifications,
                        auditLogs = listOf(log) + s.auditLogs
                    )
                }
                return Result.failure(Exception("PIN incorrecto ($attempts intentos fallidos). Se notificó a Dueñas y Gerencia General."))
            }
            return Result.failure(Exception("PIN incorrecto o usuario inactivo (intento $attempts/3)"))
        }
        _failedPinAttempts.value = 0
        _currentUser.value = match
        _currentCustomer.value = null
        recordUserActivity()
        return Result.success(match)
    }

    suspend fun loginStaffSupabase(email: String, password: String): Result<UserAccount> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return Result.failure(Exception("Ingresa el correo y contraseña del personal"))
        }
        if (!isSupabaseConfigured() || _isOfflineMode.value) {
            return Result.failure(Exception("Se requiere conexión a Monark_Correc para iniciar con cuenta Supabase"))
        }
        return try {
            SupabaseConfig.client.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            val token = currentSupabaseAccessToken()
                ?: return Result.failure(Exception("No se obtuvo token de sesión en Supabase"))
            val staffRes = SupabaseSyncService.fetchStaffProfile(token)
            val staffUser = staffRes.getOrElse { err ->
                runCatching { SupabaseConfig.client.auth.signOut() }
                return Result.failure(err)
            }
            _failedPinAttempts.value = 0
            _currentUser.value = staffUser
            _currentCustomer.value = null
            recordUserActivity()
            syncWithSupabase()
            Result.success(staffUser)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Error al autenticar personal en Monark_Correc"))
        }
    }

    private fun sendLoginEmailNotification(email: String, customerId: String? = null) {
        val cleanEmail = email.trim().lowercase()
        val notifId = "NOT_EMAIL_${System.currentTimeMillis()}"
        val emailNotif = AppNotification(
            id = notifId,
            title = "Notificación de inicio de sesión",
            message = "Se ha enviado un correo a $cleanEmail: \"Iniciaste sesión en MONARK\"",
            type = "CORREO_NOTIFICACION",
            targetCustomerId = customerId,
            createdAt = nowFormatted()
        )
        val audit = AuditLogEntry(
            id = "AUD_${System.currentTimeMillis()}",
            userName = cleanEmail,
            roleLabel = "Cliente",
            action = "NOTIFICACION_CORREO",
            details = "Correo enviado a $cleanEmail: Iniciaste sesión en MONARK",
            createdAt = nowFormatted()
        )
        mutateState { s ->
            s.copy(
                notifications = listOf(emailNotif) + s.notifications,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
    }

    suspend fun loginCustomer(email: String, password: String): Result<CustomerProfile> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return Result.failure(Exception("Ingresa correo y contraseña"))
        }
        val existingLocal = _state.value.customers.firstOrNull {
            it.email.lowercase() == cleanEmail
        }

        if (isSupabaseConfigured() && !_isOfflineMode.value) {
            var supabaseAuthed = false
            var supabaseError: String? = null
            try {
                SupabaseConfig.client.auth.signInWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                }
                supabaseAuthed = true
            } catch (e: Exception) {
                supabaseError = e.message
            }

            if (supabaseAuthed) {
                val provisional = existingLocal ?: run {
                    val nextNum = _state.value.customers.size + 1
                    val derivedName = cleanEmail.substringBefore("@")
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                    val created = CustomerProfile(
                        id = "CLI_${nextNum.toString().padStart(2, '0')}",
                        name = derivedName,
                        email = cleanEmail,
                        password = "",
                        phone = "+591 70000000",
                        birthDate = "1995-01-01",
                        isVip = false,
                        digitalCardCode = "MONARK-CLI-${nextNum.toString().padStart(3, '0')}"
                    )
                    mutateState { s -> s.copy(customers = s.customers + created) }
                    created
                }
                _currentCustomer.value = provisional
                _currentUser.value = null
                recordUserActivity()
                sendLoginEmailNotification(cleanEmail, provisional.id)
                syncWithSupabase()
                val hydrated = _currentCustomer.value ?: provisional
                return Result.success(hydrated)
            }

            // Si falla Supabase, permitir las cuentas demo locales con contraseña coincidente
            if (existingLocal != null && existingLocal.password.isNotBlank() && existingLocal.password == password) {
                _currentCustomer.value = existingLocal
                _currentUser.value = null
                recordUserActivity()
                sendLoginEmailNotification(cleanEmail, existingLocal.id)
                syncWithSupabase()
                return Result.success(existingLocal)
            }

            return Result.failure(Exception(supabaseError ?: "Error al autenticar en Supabase"))
        }

        val existing = existingLocal
            ?: return Result.failure(Exception("Correo no registrado. Regístrate para acumular puntos."))
        if (existing.password != password) {
            return Result.failure(Exception("Contraseña incorrecta (prueba: 1234)"))
        }
        _currentCustomer.value = existing
        _currentUser.value = null
        recordUserActivity()
        sendLoginEmailNotification(cleanEmail, existing.id)
        return Result.success(existing)
    }

    suspend fun registerCustomer(
        name: String = "",
        email: String,
        phone: String = "",
        birthDate: String = "",
        password: String,
        ciNit: String = "",
        avatarUrl: String? = null
    ): Result<CustomerProfile> {
        val cleanEmail = email.trim().lowercase()
        val derivedName = name.trim().ifBlank {
            cleanEmail.substringBefore("@")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
        val resolvedCi = ciNit.trim().ifBlank { "CI-${System.currentTimeMillis().toString().takeLast(7)}" }

        if (cleanEmail.isBlank() || password.length < 4) {
            return Result.failure(Exception("Completa correo y contraseña (mín. 4 caracteres)"))
        }
        if (_state.value.customers.any { it.email.lowercase() == cleanEmail }) {
            return Result.failure(Exception("Ya existe una cuenta registrada con ese correo"))
        }
        if (isSupabaseConfigured() && !_isOfflineMode.value) {
            try {
                SupabaseConfig.client.auth.signUpWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                    this.data = buildJsonObject {
                        put("tipo", "CLIENTE")
                        put("ci", resolvedCi)
                        put("nombre", derivedName)
                        if (phone.isNotBlank()) put("telefono", phone.trim())
                        if (birthDate.isNotBlank()) put("fecha_nacimiento", birthDate.trim())
                        if (!avatarUrl.isNullOrBlank()) put("avatar_url", avatarUrl)
                    }
                }
            } catch (_: Exception) {
                // Sin bloqueo por error de Supabase para permitir registro fluido
            }
            // Registro directo sin requerir confirmación por correo previa
        }
        val nextNum = _state.value.customers.size + 1
        val newCustomer = CustomerProfile(
            id = "CLI_${nextNum.toString().padStart(2, '0')}",
            name = derivedName,
            email = cleanEmail,
            password = password,
            phone = phone.ifBlank { "+591 70000000" },
            birthDate = birthDate.ifBlank { "1995-01-01" },
            avatarUrl = avatarUrl,
            isVip = false,
            digitalCardCode = "MONARK-CI-$resolvedCi"
        )
        mutateState { s -> s.copy(customers = s.customers + newCustomer) }
        _currentCustomer.value = newCustomer
        _currentUser.value = null
        recordUserActivity()
        sendLoginEmailNotification(cleanEmail, newCustomer.id)
        if (currentSupabaseAccessToken() != null) {
            syncWithSupabase()
        }
        return Result.success(_currentCustomer.value ?: newCustomer)
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val clean = email.trim()
        if (!clean.contains("@")) {
            return Result.failure(Exception("Ingresa un correo válido"))
        }
        if (!isSupabaseConfigured() || _isOfflineMode.value) {
            return Result.success(Unit)
        }
        return try {
            SupabaseConfig.client.auth.resetPasswordForEmail(clean)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "No se pudo enviar el correo de recuperación"))
        }
    }

    fun logout() {
        _currentUser.value = null
        _currentCustomer.value = null
        _cartItems.value = emptyList()
        if (isSupabaseConfigured()) {
            repoScope.launch {
                runCatching { SupabaseConfig.client.auth.signOut() }
            }
        }
    }

    fun updateStaffPin(newPin: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            return Result.failure(Exception("El PIN debe tener exactamente 4 dígitos numéricos"))
        }
        if (_state.value.users.any { it.id != user.id && it.pin == newPin }) {
            return Result.failure(Exception("Ese PIN ya está en uso por otro usuario"))
        }
        mutateState { s ->
            s.copy(
                users = s.users.map { if (it.id == user.id) it.copy(pin = newPin) else it },
                auditLogs = listOf(
                    AuditLogEntry("AUD_${System.currentTimeMillis()}", user.name, user.role.label, "CAMBIO_PIN", "Actualización de PIN personal", user.assignedLocationId, createdAt = nowFormatted())
                ) + s.auditLogs
            )
        }
        _currentUser.value = user.copy(pin = newPin)
        return Result.success(Unit)
    }

    fun updateCustomerProfile(name: String, phone: String, birthDate: String, contactPref: String) {
        val cust = _currentCustomer.value ?: return
        val updated = cust.copy(
            name = name.trim().ifBlank { cust.name },
            phone = phone.trim().ifBlank { cust.phone },
            birthDate = birthDate.trim().ifBlank { cust.birthDate },
            contactPref = contactPref
        )
        mutateState { s ->
            s.copy(customers = s.customers.map { if (it.id == cust.id) updated else it })
        }
        _currentCustomer.value = updated
    }

    fun changeCustomerPassword(currentPass: String, newPass: String): Result<Unit> {
        val cust = _currentCustomer.value ?: return Result.failure(Exception("Sin sesión"))
        if (cust.password != currentPass) {
            return Result.failure(Exception("La contraseña actual no coincide"))
        }
        if (newPass.length < 4) {
            return Result.failure(Exception("La nueva contraseña debe tener al menos 4 caracteres"))
        }
        val updated = cust.copy(password = newPass)
        mutateState { s ->
            s.copy(customers = s.customers.map { if (it.id == cust.id) updated else it })
        }
        _currentCustomer.value = updated
        return Result.success(Unit)
    }

    // =====================================================
    // CATÁLOGO Y CARRITO
    // =====================================================

    fun selectProduct(product: Product) {
        _selectedProduct.value = product
    }

    fun addToCart(product: Product, variant: ProductVariant, qty: Int = 1) {
        _cartItems.update { list ->
            val existing = list.find { it.variant.id == variant.id }
            if (existing != null) {
                list.map {
                    if (it.variant.id == variant.id) it.copy(quantity = it.quantity + qty) else it
                }
            } else {
                list + CartItem(product, variant, qty)
            }
        }
    }

    fun updateCartQuantity(variantId: String, qty: Int) {
        if (qty <= 0) {
            removeFromCart(variantId)
            return
        }
        _cartItems.update { list ->
            list.map { if (it.variant.id == variantId) it.copy(quantity = qty) else it }
        }
    }

    fun removeFromCart(variantId: String) {
        _cartItems.update { list -> list.filterNot { it.variant.id == variantId } }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun cartTotalBs(): Double = _cartItems.value.sumOf { item ->
        val discountFactor = if (item.product.promoDiscountPercent > 0) {
            1.0 - (item.product.promoDiscountPercent / 100.0)
        } else 1.0
        item.product.salePriceBs * discountFactor * item.quantity
    }

    fun findVariantByCode(code: String): Pair<Product, ProductVariant>? {
        val clean = code.trim()
        val variant = _state.value.variants.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true) || it.sku.equals(clean, ignoreCase = true)
        } ?: return null
        val product = _state.value.products.firstOrNull { it.id == variant.productId } ?: return null
        return product to variant
    }

    fun findCustomerByCardOrQuery(query: String): List<CustomerProfile> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return _state.value.customers
        return _state.value.customers.filter {
            it.digitalCardCode.lowercase().contains(q) ||
                it.name.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.phone.contains(q)
        }
    }

    // =====================================================
    // CHECKOUT ONLINE DEL CLIENTE (Recojo en sucursal o Envío con Mapa + QR Banco Monark)
    // =====================================================

    private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun isBirthdayMonth(customer: CustomerProfile): Boolean {
        val currentMonth = SimpleDateFormat("MM", Locale.getDefault()).format(Date())
        val parts = customer.birthDate.split("-")
        return parts.size >= 2 && parts[1] == currentMonth
    }

    fun canUseBirthdayDiscount(customer: CustomerProfile): Boolean =
        isBirthdayMonth(customer) && customer.lastBirthdayDiscountYear != currentYear()

    fun placeClientOnlineOrder(
        pickupLocationId: String,
        applyBirthdayDiscount: Boolean,
        deliveryType: DeliveryType = DeliveryType.RECOJO_SUCURSAL,
        deliveryAddress: String = "",
        deliveryLat: Double? = null,
        deliveryLng: Double? = null,
        qrId: String? = null,
        bankTransactionId: String? = null
    ): Result<SaleOrder> {
        val customer = _currentCustomer.value
            ?: return Result.failure(Exception("Debes iniciar sesión como cliente"))
        val items = _cartItems.value
        if (items.isEmpty()) return Result.failure(Exception("El carrito está vacío"))

        if (deliveryType == DeliveryType.ENVIO_DOMICILIO && (deliveryLat == null || deliveryLng == null)) {
            return Result.failure(Exception("Selecciona tu punto de entrega en el mapa"))
        }

        // Verificar stock en la sucursal de recojo / despacho
        for (item in items) {
            val available = item.variant.stockAt(pickupLocationId)
            if (available < item.quantity) {
                val locName = _state.value.locations.firstOrNull { it.id == pickupLocationId }?.name ?: pickupLocationId
                return Result.failure(
                    Exception("Stock insuficiente de ${item.product.name} (${item.variant.label()}) en $locName (disponible: $available)")
                )
            }
        }

        val subtotal = cartTotalBs()
        val applyingBday = applyBirthdayDiscount && canUseBirthdayDiscount(customer)
        val birthdayDiscount = if (applyingBday) subtotal * 0.10 else 0.0
        val afterDiscount = (subtotal - birthdayDiscount).coerceAtLeast(0.0)

        val branch = _state.value.locations.firstOrNull { it.id == pickupLocationId }
        val distanceKm = if (deliveryType == DeliveryType.ENVIO_DOMICILIO && branch != null && deliveryLat != null && deliveryLng != null) {
            com.monark.app.ui.components.haversineKm(branch.latitude, branch.longitude, deliveryLat, deliveryLng)
        } else 0.0
        val deliveryFee = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) {
            com.monark.app.ui.components.calculateDeliveryFeeBs(distanceKm, afterDiscount, customer.isVip)
        } else 0.0
        val finalTotal = afterDiscount + deliveryFee

        val orderItems = items.map {
            val unitDiscounted = if (it.product.promoDiscountPercent > 0) {
                it.product.salePriceBs * (1.0 - it.product.promoDiscountPercent / 100.0)
            } else it.product.salePriceBs
            SaleOrderItem(
                productId = it.product.id,
                variantId = it.variant.id,
                productName = it.product.name,
                variantLabel = it.variant.label(),
                sku = it.variant.sku,
                quantity = it.quantity,
                unitPriceBs = unitDiscounted
            )
        }

        val nextNum = _state.value.receiptCounter + 1
        val estTime = com.monark.app.ui.components.calculateEstimatedDeliveryTime(deliveryType, distanceKm)
        val order = SaleOrder(
            id = "ORD_$nextNum",
            receiptNumber = "NV-${nextNum.toString().padStart(6, '0')}",
            receiptType = ReceiptType.NOTA_VENTA,
            locationId = pickupLocationId,
            customerId = customer.id,
            customerName = customer.name,
            items = orderItems,
            subtotalBs = subtotal,
            discountBs = birthdayDiscount,
            deliveryType = deliveryType,
            deliveryAddress = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryAddress.trim().ifBlank { "Ubicación GPS en mapa" } else null,
            deliveryLat = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLat else null,
            deliveryLng = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) deliveryLng else null,
            deliveryDistanceKm = distanceKm,
            deliveryFeeBs = deliveryFee,
            estimatedDeliveryTime = estTime,
            totalBs = finalTotal,
            paymentMethod = PaymentMethod.QR_BANCO_MONARK,
            qrAmountBs = finalTotal,
            pickupLocationId = if (deliveryType == DeliveryType.RECOJO_SUCURSAL) pickupLocationId else null,
            qrId = qrId,
            bankTransactionId = bankTransactionId,
            status = if (deliveryType == DeliveryType.ENVIO_DOMICILIO) "Listo para envío" else "Listo para recojo",
            isOnlineOrder = true,
            createdAt = nowFormatted()
        )

        val earnedPoints = ((finalTotal / 10.0).toInt()) * (if (customer.isVip) 2 else 1)

        mutateState { s ->
            val updatedVariants = deductStock(s.variants, items.map { it.variant.id to it.quantity }, pickupLocationId)
            val updatedCustomers = s.customers.map { c ->
                if (c.id == customer.id) {
                    val newTotal12 = c.total12MonthsBs + finalTotal
                    val newPurchases = c.purchases6Months + 1
                    val nowVip = c.isVip || newTotal12 >= 3000.0 || newPurchases >= 8
                    c.copy(
                        pointsBalance = c.pointsBalance + earnedPoints,
                        total12MonthsBs = newTotal12,
                        purchases6Months = newPurchases,
                        isVip = nowVip,
                        lastBirthdayDiscountYear = if (applyingBday) currentYear() else c.lastBirthdayDiscountYear
                    )
                } else c
            }
            val newTx = if (earnedPoints > 0) {
                listOf(
                    PointTransaction(
                        id = "PT_${System.currentTimeMillis()}",
                        customerId = customer.id,
                        points = earnedPoints,
                        description = "Compra online ${order.receiptNumber}" + if (customer.isVip) " (Doble VIP)" else "",
                        type = "EARNED",
                        createdAt = todayFormatted(),
                        expiresAt = "2027-12-09"
                    )
                )
            } else emptyList()

            val extraAlerts = buildStockAndHighSaleAlerts(updatedVariants, order, s.locations)
            s.copy(
                variants = updatedVariants,
                customers = updatedCustomers,
                orders = listOf(order) + s.orders,
                pointTransactions = newTx + s.pointTransactions,
                notifications = extraAlerts + s.notifications,
                receiptCounter = nextNum
            )
        }

        // Refresh active customer reference
        _currentCustomer.value = _state.value.customers.firstOrNull { it.id == customer.id }
        clearCart()
        return Result.success(order)
    }

    // =====================================================
    // CAJA Y PUNTO DE VENTA (Cajero / Vendedor / Gerente / Dueña)
    // =====================================================

    fun getOpenSessionForCashier(cashierId: String): CashRegisterSession? =
        _state.value.cashSessions.firstOrNull { it.cashierId == cashierId && it.isOpen }

    fun openCashSession(openingAmountBs: Double): Result<CashRegisterSession> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (getOpenSessionForCashier(user.id) != null) {
            return Result.failure(Exception("Ya tienes una caja abierta. Regla 10.1: solo una caja por cajero."))
        }
        val locationId = user.assignedLocationId ?: "SUC_CENTRAL"
        val session = CashRegisterSession(
            id = "CAJA_${System.currentTimeMillis()}",
            cashierId = user.id,
            cashierName = user.name,
            locationId = locationId,
            openingAmountBs = openingAmountBs,
            openedAt = nowFormatted(),
            isOpen = true
        )
        mutateState { s -> s.copy(cashSessions = listOf(session) + s.cashSessions) }
        return Result.success(session)
    }

    fun registerCashMovement(sessionId: String, type: String, amountBs: Double, reason: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (amountBs <= 0 || reason.isBlank()) {
            return Result.failure(Exception("Ingresa monto válido y motivo obligatorio"))
        }
        val movement = CashMovement(
            id = "MOV_${System.currentTimeMillis()}",
            sessionId = sessionId,
            type = type,
            amountBs = amountBs,
            reason = reason.trim(),
            userName = user.name,
            createdAt = nowFormatted()
        )
        mutateState { s ->
            val updatedSessions = s.cashSessions.map { sess ->
                if (sess.id == sessionId) {
                    if (type == "INGRESO") sess.copy(cashInBs = sess.cashInBs + amountBs)
                    else sess.copy(cashOutBs = sess.cashOutBs + amountBs)
                } else sess
            }
            s.copy(
                cashSessions = updatedSessions,
                cashMovements = listOf(movement) + s.cashMovements
            )
        }
        return Result.success(Unit)
    }

    fun closeCashSession(sessionId: String, countedCashBs: Double): Result<CashRegisterSession> {
        val session = _state.value.cashSessions.firstOrNull { it.id == sessionId }
            ?: return Result.failure(Exception("Caja no encontrada"))
        val expected = session.expectedCashBs()
        val diff = countedCashBs - expected
        val closed = session.copy(
            countedCashBs = countedCashBs,
            differenceBs = diff,
            closedAt = nowFormatted(),
            isOpen = false
        )
        mutateState { s ->
            val alerts = mutableListOf<AppNotification>()
            alerts.add(
                AppNotification(
                    id = "NOT_CAJA_${System.currentTimeMillis()}",
                    title = "Cierre de caja completado",
                    message = "${session.cashierName} cerró caja con diferencia de ${"%.2f".format(diff)} Bs.",
                    type = "CAJA",
                    locationId = session.locationId,
                    targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL),
                    createdAt = nowFormatted()
                )
            )
            if (kotlin.math.abs(diff) > 100.0) {
                alerts.add(
                    AppNotification(
                        id = "NOT_CAJADIFF_${System.currentTimeMillis() + 1}",
                        title = "Alerta: Diferencia de caja > 100 Bs",
                        message = "Diferencia detectada de ${"%.2f".format(diff)} Bs en ${locationName(session.locationId)} (${session.cashierName}).",
                        type = "CAJA_DIFERENCIA",
                        locationId = session.locationId,
                        targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL),
                        createdAt = nowFormatted()
                    )
                )
            }
            s.copy(
                cashSessions = s.cashSessions.map { if (it.id == sessionId) closed else it },
                notifications = alerts + s.notifications
            )
        }
        return Result.success(closed)
    }

    fun processPosSale(
        locationId: String,
        items: List<CartItem>,
        customerId: String?,
        sellerId: String?,
        manualDiscountPercent: Int,
        pointsToRedeem: Int,
        paymentMethod: PaymentMethod,
        cashReceivedBs: Double,
        qrAmountBs: Double,
        receiptType: ReceiptType,
        qrId: String? = null,
        bankTransactionId: String? = null
    ): Result<SaleOrder> {
        val current = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (items.isEmpty()) return Result.failure(Exception("Agrega productos antes de cobrar"))

        // Caja abierta obligatoria para Cajero (RF-12)
        if (current.hasSubrole(Subrole.CAJERO) &&
            !current.canSeeAllLocations() &&
            !current.hasSubrole(Subrole.GERENTE_SUCURSAL) &&
            getOpenSessionForCashier(current.id) == null
        ) {
            return Result.failure(Exception("Debes abrir tu caja antes de registrar cobros (RF-12)."))
        }

        // En modo sin conexión (RNF-05) solo se permite efectivo porque QR Banco Monark requiere red
        if (_isOfflineMode.value && (paymentMethod == PaymentMethod.QR_BANCO_MONARK || paymentMethod == PaymentMethod.COMBINADO)) {
            return Result.failure(Exception("El cobro con QR Banco Monark requiere conexión a internet (RNF-05). Usa Efectivo sin conexión."))
        }

        // Validar descuento manual: si > 0 y no es gerente/dueña, verificar regla
        if (manualDiscountPercent > 25 && !current.hasSubrole(Subrole.DUENA)) {
            return Result.failure(Exception("Descuento > 25% requiere autorización de una Dueña (RN-07). Usa 'Solicitar autorización'."))
        }
        if (manualDiscountPercent in 1..25 &&
            !current.hasSubrole(Subrole.DUENA) &&
            !current.hasSubrole(Subrole.GERENTE_GENERAL) &&
            !current.hasSubrole(Subrole.GERENTE_SUCURSAL)
        ) {
            return Result.failure(Exception("Todo descuento manual requiere autorización del Gerente (RN-07). Usa 'Solicitar autorización'."))
        }

        // Verificar stock local (incluso si está offline, valida contra caché local) y lotes vencidos (RN-04)
        for (item in items) {
            val stock = item.variant.stockAt(locationId)
            if (stock < item.quantity) {
                return Result.failure(Exception("Stock insuficiente de ${item.product.name} (${item.variant.label()})"))
            }
            val variantBatches = _state.value.batches.filter { it.variantId == item.variant.id && it.locationId == locationId }
            if (variantBatches.isNotEmpty() && variantBatches.all { it.daysToExpire < 0 }) {
                return Result.failure(Exception("RN-04: ${item.product.name} pertenece a un lote vencido y no puede venderse."))
            }
        }

        val subtotal = items.sumOf {
            val promoFactor = if (it.product.promoDiscountPercent > 0) 1.0 - it.product.promoDiscountPercent / 100.0 else 1.0
            it.product.salePriceBs * promoFactor * it.quantity
        }
        val manualDiscountBs = subtotal * (manualDiscountPercent / 100.0)
        val afterManualDiscount = (subtotal - manualDiscountBs).coerceAtLeast(0.0)

        // Regla canje de puntos (10.1): 100 pts = 10 Bs, mínimo 100 pts, tope 20% de la venta
        val customer = customerId?.let { cid -> _state.value.customers.firstOrNull { it.id == cid } }
        var pointsDiscountBs = 0.0
        var actualPointsUsed = 0
        if (pointsToRedeem > 0) {
            if (customer == null) return Result.failure(Exception("Selecciona un cliente para canjear puntos"))
            if (pointsToRedeem < 100) return Result.failure(Exception("El canje mínimo es de 100 puntos"))
            if (pointsToRedeem > customer.pointsBalance) return Result.failure(Exception("Saldo insuficiente de puntos"))
            val maxAllowedDiscount = afterManualDiscount * 0.20
            val requestedDiscount = (pointsToRedeem / 100) * 10.0
            if (requestedDiscount > maxAllowedDiscount + 0.01) {
                return Result.failure(Exception("El canje tiene un tope del 20% del total de la venta (${"%.2f".format(maxAllowedDiscount)} Bs)"))
            }
            actualPointsUsed = (pointsToRedeem / 100) * 100
            pointsDiscountBs = (actualPointsUsed / 100) * 10.0
        }

        val finalTotal = (afterManualDiscount - pointsDiscountBs).coerceAtLeast(0.0)
        val cashPaid = when (paymentMethod) {
            PaymentMethod.EFECTIVO -> cashReceivedBs
            PaymentMethod.QR_BANCO_MONARK -> 0.0
            PaymentMethod.COMBINADO -> cashReceivedBs
        }
        val qrPaid = when (paymentMethod) {
            PaymentMethod.EFECTIVO -> 0.0
            PaymentMethod.QR_BANCO_MONARK -> finalTotal
            PaymentMethod.COMBINADO -> qrAmountBs
        }
        if (cashPaid + qrPaid + 0.01 < finalTotal) {
            return Result.failure(Exception("El monto cobrado (${"%.2f".format(cashPaid + qrPaid)} Bs) es menor al total (${"%.2f".format(finalTotal)} Bs)"))
        }
        val change = ((cashPaid + qrPaid) - finalTotal).coerceAtLeast(0.0)

        val seller = sellerId?.let { sid -> _state.value.users.firstOrNull { it.id == sid } }
            ?: if (current.hasSubrole(Subrole.VENDEDOR)) current else null

        val nextNum = _state.value.receiptCounter + 1
        val prefix = when (receiptType) {
            ReceiptType.TICKET -> "T"
            ReceiptType.NOTA_VENTA -> "NV"
            ReceiptType.FACTURA_INTERNA -> "FI"
        }
        val offline = _isOfflineMode.value
        val order = SaleOrder(
            id = "ORD_$nextNum",
            receiptNumber = "$prefix-${nextNum.toString().padStart(6, '0')}",
            receiptType = receiptType,
            locationId = locationId,
            customerId = customer?.id,
            customerName = customer?.name ?: "Público general",
            sellerId = seller?.id,
            sellerName = seller?.name,
            cashierId = current.id,
            items = items.map {
                val promoFactor = if (it.product.promoDiscountPercent > 0) 1.0 - it.product.promoDiscountPercent / 100.0 else 1.0
                SaleOrderItem(
                    productId = it.product.id,
                    variantId = it.variant.id,
                    productName = it.product.name,
                    variantLabel = it.variant.label(),
                    sku = it.variant.sku,
                    quantity = it.quantity,
                    unitPriceBs = it.product.salePriceBs * promoFactor
                )
            },
            subtotalBs = subtotal,
            discountBs = manualDiscountBs,
            pointsDiscountBs = pointsDiscountBs,
            pointsUsed = actualPointsUsed,
            totalBs = finalTotal,
            paymentMethod = paymentMethod,
            cashReceivedBs = cashPaid,
            qrAmountBs = qrPaid,
            changeBs = change,
            qrId = qrId,
            bankTransactionId = bankTransactionId,
            status = "Pagado",
            createdOffline = offline,
            createdAt = nowFormatted()
        )

        val earnedPoints = if (customer != null) {
            ((finalTotal / 10.0).toInt()) * (if (customer.isVip) 2 else 1)
        } else 0

        mutateState { s ->
            val updatedVariants = deductStock(s.variants, items.map { it.variant.id to it.quantity }, locationId)
            val updatedSessions = s.cashSessions.map { sess ->
                if (sess.cashierId == current.id && sess.isOpen) {
                    sess.copy(
                        cashSalesBs = sess.cashSalesBs + (cashPaid - change).coerceAtLeast(0.0),
                        qrSalesBs = sess.qrSalesBs + qrPaid
                    )
                } else sess
            }
            val updatedCustomers = if (customer != null) {
                s.customers.map { c ->
                    if (c.id == customer.id) {
                        val newTotal12 = c.total12MonthsBs + finalTotal
                        val newPurchases = c.purchases6Months + 1
                        val nowVip = c.isVip || newTotal12 >= 3000.0 || newPurchases >= 8
                        c.copy(
                            pointsBalance = (c.pointsBalance - actualPointsUsed + earnedPoints).coerceAtLeast(0),
                            total12MonthsBs = newTotal12,
                            purchases6Months = newPurchases,
                            isVip = nowVip
                        )
                    } else c
                }
            } else s.customers

            val newPointTx = mutableListOf<PointTransaction>()
            if (customer != null && actualPointsUsed > 0) {
                newPointTx.add(
                    PointTransaction(
                        id = "PT_SP_${System.currentTimeMillis()}",
                        customerId = customer.id,
                        points = actualPointsUsed,
                        description = "Canje en caja ${order.receiptNumber}",
                        type = "SPENT",
                        createdAt = todayFormatted()
                    )
                )
            }
            if (customer != null && earnedPoints > 0) {
                newPointTx.add(
                    PointTransaction(
                        id = "PT_EA_${System.currentTimeMillis() + 1}",
                        customerId = customer.id,
                        points = earnedPoints,
                        description = "Compra ${order.receiptNumber}" + if (customer.isVip) " (Doble VIP)" else "",
                        type = "EARNED",
                        createdAt = todayFormatted(),
                        expiresAt = "2027-12-09"
                    )
                )
            }

            val pendingOffline = if (offline) {
                listOf(PendingOfflineOperation("OFF_${System.currentTimeMillis()}", order, nowFormatted()))
            } else emptyList()

            val alerts = mutableListOf<AppNotification>()
            if (!offline) {
                alerts.addAll(buildStockAndHighSaleAlerts(updatedVariants, order, s.locations))
                if (customer?.isVip == true) {
                    alerts.add(
                        AppNotification(
                            id = "NOT_VIP_${System.currentTimeMillis()}",
                            title = "Compra de cliente VIP",
                            message = "${customer.name} (VIP) realizó compra ${order.receiptNumber} por ${"%.2f".format(order.totalBs)} Bs.",
                            type = "VIP",
                            locationId = locationId,
                            targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL),
                            createdAt = nowFormatted()
                        )
                    )
                }
                // Alerta de meta cercana (>= 80%) o alcanzada (>= 100%) para Vendedor (Sección 6.3 / 9)
                if (seller != null && seller.monthlyGoalBs > 0) {
                    val prevAchieved = s.orders.filter { it.sellerId == seller.id && it.status != "Anulado" }.sumOf { it.totalBs }
                    val newAchieved = prevAchieved + finalTotal
                    val prevPct = (prevAchieved / seller.monthlyGoalBs) * 100.0
                    val newPct = (newAchieved / seller.monthlyGoalBs) * 100.0
                    if (prevPct < 100.0 && newPct >= 100.0) {
                        alerts.add(
                            AppNotification(
                                id = "NOT_GOAL100_${System.currentTimeMillis()}",
                                title = "¡Meta mensual alcanzada!",
                                message = "${seller.name} superó el 100% de su meta mensual (${"%.0f".format(seller.monthlyGoalBs)} Bs).",
                                type = "META",
                                locationId = locationId,
                                targetSubroles = listOf(Subrole.VENDEDOR),
                                createdAt = nowFormatted()
                            )
                        )
                    } else if (prevPct < 80.0 && newPct >= 80.0) {
                        alerts.add(
                            AppNotification(
                                id = "NOT_GOAL80_${System.currentTimeMillis()}",
                                title = "Meta mensual cercana (${newPct.toInt()}%)",
                                message = "${seller.name} alcanzó el ${newPct.toInt()}% de su meta mensual.",
                                type = "META",
                                locationId = locationId,
                                targetSubroles = listOf(Subrole.VENDEDOR),
                                createdAt = nowFormatted()
                            )
                        )
                    }
                }
            }

            s.copy(
                variants = updatedVariants,
                cashSessions = updatedSessions,
                customers = updatedCustomers,
                orders = listOf(order) + s.orders,
                pointTransactions = newPointTx + s.pointTransactions,
                offlineQueue = pendingOffline + s.offlineQueue,
                notifications = alerts + s.notifications,
                receiptCounter = nextNum
            )
        }
        return Result.success(order)
    }

    fun requestAuthorization(
        type: AuthorizationType,
        locationId: String,
        description: String,
        discountPercent: Int = 0,
        amountBs: Double = 0.0,
        referenceId: String = "",
        targetStockQty: Int? = null
    ): Result<AuthorizationRequest> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (description.isBlank()) return Result.failure(Exception("Ingresa el motivo de la solicitud"))
        val req = AuthorizationRequest(
            id = "AUT_${System.currentTimeMillis()}",
            type = type,
            locationId = locationId,
            requestedById = user.id,
            requestedByName = user.name,
            description = description.trim(),
            discountPercent = discountPercent,
            amountBs = amountBs,
            referenceId = referenceId,
            targetStockQty = targetStockQty,
            requiresOwner = discountPercent > 25,
            createdAt = nowFormatted()
        )
        mutateState { s -> s.copy(authorizations = listOf(req) + s.authorizations) }
        return Result.success(req)
    }

    fun requestOrderAnnulment(orderId: String, reason: String): Result<AuthorizationRequest> {
        val order = _state.value.orders.firstOrNull { it.id == orderId }
            ?: return Result.failure(Exception("Comprobante no encontrado"))
        if (order.status == "Anulado") {
            return Result.failure(Exception("Esta venta ya fue anulada"))
        }
        if (reason.isBlank()) {
            return Result.failure(Exception("Ingresa el motivo de anulación o devolución"))
        }
        return requestAuthorization(
            type = AuthorizationType.ANULACION_VENTA,
            locationId = order.locationId,
            description = "Anulación ${order.receiptNumber} (${"%.2f".format(order.totalBs)} Bs): ${reason.trim()}",
            amountBs = order.totalBs,
            referenceId = order.id
        )
    }

    fun decideAuthorization(authId: String, approve: Boolean, reason: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (reason.isBlank()) return Result.failure(Exception("El motivo de aprobación o rechazo es obligatorio"))
        val req = _state.value.authorizations.firstOrNull { it.id == authId }
            ?: return Result.failure(Exception("Solicitud no encontrada"))
        if (req.requiresOwner && approve && !user.hasSubrole(Subrole.DUENA)) {
            return Result.failure(Exception("Descuentos > 25% solo los puede autorizar una Dueña (RN-07)"))
        }
        mutateState { s ->
            val updatedAuths = s.authorizations.map {
                if (it.id == authId) {
                    it.copy(
                        status = if (approve) AuthorizationStatus.APROBADA else AuthorizationStatus.RECHAZADA,
                        decisionReason = reason.trim(),
                        decidedByName = user.name
                    )
                } else it
            }

            var updatedVariants = s.variants
            var updatedOrders = s.orders
            var updatedCounts = s.physicalCounts
            var updatedPromotions = s.promotions
            var updatedTransfers = s.transfers

            if (approve) {
                when (req.type) {
                    AuthorizationType.AJUSTE_INVENTARIO -> {
                        val targetQty = req.targetStockQty
                        if (req.referenceId.isNotBlank() && targetQty != null) {
                            updatedVariants = updatedVariants.map { v ->
                                if (v.id == req.referenceId) {
                                    v.copy(stockByLocation = v.stockByLocation + (req.locationId to targetQty.coerceAtLeast(0)))
                                } else v
                            }
                            updatedCounts = updatedCounts.map { c ->
                                if (c.variantId == req.referenceId && c.locationId == req.locationId && c.status.contains("Pendiente")) {
                                    c.copy(status = "Ajuste aprobado por ${user.name}")
                                } else c
                            }
                        }
                    }
                    AuthorizationType.ANULACION_VENTA -> {
                        val targetOrder = s.orders.firstOrNull { it.id == req.referenceId }
                        if (targetOrder != null && targetOrder.status != "Anulado") {
                            updatedOrders = s.orders.map { o ->
                                if (o.id == targetOrder.id) o.copy(status = "Anulado") else o
                            }
                            // Restaurar stock de los productos vendidos en esa venta
                            for (item in targetOrder.items) {
                                updatedVariants = updatedVariants.map { v ->
                                    if (v.id == item.variantId) {
                                        val next = v.stockAt(targetOrder.locationId) + item.quantity
                                        v.copy(stockByLocation = v.stockByLocation + (targetOrder.locationId to next))
                                    } else v
                                }
                            }
                        }
                    }
                    AuthorizationType.PROMOCION -> {
                        if (req.referenceId.isNotBlank()) {
                            updatedPromotions = updatedPromotions.map { p ->
                                if (p.id == req.referenceId) p.copy(isApproved = true) else p
                            }
                        }
                    }
                    AuthorizationType.TRASLADO -> {
                        if (req.referenceId.isNotBlank()) {
                            updatedTransfers = updatedTransfers.map { tr ->
                                if (tr.id == req.referenceId && tr.status == TransferStatus.PREPARANDO) {
                                    tr.copy(status = TransferStatus.EN_TRANSITO)
                                } else tr
                            }
                        }
                    }
                    AuthorizationType.DESCUENTO_MANUAL -> {
                        // El descuento queda habilitado y auditado
                    }
                }
            }

            val notif = AppNotification(
                id = "NOT_AUT_${System.currentTimeMillis()}",
                title = "Solicitud ${if (approve) "aprobada" else "rechazada"}",
                message = "${req.type.label}: ${req.description}. Motivo: ${reason.trim()}",
                type = "AUTORIZACION",
                locationId = req.locationId,
                targetSubroles = listOf(Subrole.CAJERO, Subrole.VENDEDOR, Subrole.ALMACENERO),
                createdAt = nowFormatted()
            )
            val audit = AuditLogEntry(
                id = "AUD_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.subroles.joinToString("+") { it.label },
                action = if (approve) "APROBAR_${req.type.name}" else "RECHAZAR_${req.type.name}",
                details = "${req.description} · Motivo: ${reason.trim()}",
                locationId = req.locationId,
                createdAt = nowFormatted()
            )
            s.copy(
                variants = updatedVariants,
                orders = updatedOrders,
                physicalCounts = updatedCounts,
                promotions = updatedPromotions,
                transfers = updatedTransfers,
                authorizations = updatedAuths,
                notifications = listOf(notif) + s.notifications,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(Unit)
    }

    // =====================================================
    // VENDEDOR: RESERVAS Y CLIENTES
    // =====================================================

    fun createReservation(
        customerId: String,
        locationId: String,
        variantId: String,
        depositBs: Double
    ): Result<Reservation> {
        val customer = _state.value.customers.firstOrNull { it.id == customerId }
            ?: return Result.failure(Exception("Cliente no encontrado"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        if (variant.stockAt(locationId) < 1) {
            return Result.failure(Exception("Sin stock disponible en esta sucursal para reservar"))
        }
        if (depositBs <= 0 || depositBs >= product.salePriceBs) {
            return Result.failure(Exception("El abono debe ser mayor a 0 y menor al precio total (${product.salePriceBs} Bs)"))
        }
        val reservation = Reservation(
            id = "RES_${System.currentTimeMillis().toString().takeLast(4)}",
            customerId = customer.id,
            customerName = customer.name,
            locationId = locationId,
            variantId = variant.id,
            productName = product.name,
            variantLabel = variant.label(),
            totalBs = product.salePriceBs,
            depositBs = depositBs,
            remainingBs = product.salePriceBs - depositBs,
            expiresAt = "2026-12-16", // +7 días (RF-14)
            daysRemaining = 7,
            status = "Activa",
            productImageUrl = product.imageUrls.firstOrNull().orEmpty(),
            sellerId = _currentUser.value?.takeIf { it.hasSubrole(Subrole.VENDEDOR) }?.id
        )
        mutateState { s ->
            val updatedVariants = deductStock(s.variants, listOf(variant.id to 1), locationId)
            s.copy(
                variants = updatedVariants,
                reservations = listOf(reservation) + s.reservations
            )
        }
        return Result.success(reservation)
    }

    fun createClientReservation(locationId: String, variantId: String, depositBs: Double): Result<Reservation> {
        val customer = _currentCustomer.value ?: return Result.failure(Exception("Inicia sesión como cliente"))
        return createReservation(customer.id, locationId, variantId, depositBs)
    }

    fun completeReservation(
        reservationId: String,
        paymentMethod: PaymentMethod,
        qrId: String? = null,
        bankTransactionId: String? = null
    ): Result<SaleOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión de personal"))
        val res = _state.value.reservations.firstOrNull { it.id == reservationId }
            ?: return Result.failure(Exception("Reserva no encontrada"))
        if (res.status != "Activa") {
            return Result.failure(Exception("Esta reserva ya fue ${res.status.lowercase()}"))
        }
        val variant = _state.value.variants.firstOrNull { it.id == res.variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        val customer = _state.value.customers.firstOrNull { it.id == res.customerId }
        val nextNum = _state.value.receiptCounter + 1
        val order = SaleOrder(
            id = "ORD_$nextNum",
            receiptNumber = "T-${nextNum.toString().padStart(6, '0')}",
            receiptType = ReceiptType.TICKET,
            locationId = res.locationId,
            customerId = res.customerId,
            customerName = res.customerName,
            sellerId = if (user.hasSubrole(Subrole.VENDEDOR)) user.id else null,
            sellerName = if (user.hasSubrole(Subrole.VENDEDOR)) user.name else null,
            cashierId = user.id,
            items = listOf(
                SaleOrderItem(product.id, variant.id, res.productName, res.variantLabel, variant.sku, 1, res.totalBs)
            ),
            subtotalBs = res.totalBs,
            discountBs = 0.0,
            totalBs = res.totalBs,
            paymentMethod = paymentMethod,
            cashReceivedBs = if (paymentMethod == PaymentMethod.EFECTIVO) res.remainingBs else 0.0,
            qrAmountBs = if (paymentMethod != PaymentMethod.EFECTIVO) res.remainingBs else 0.0,
            qrId = qrId,
            bankTransactionId = bankTransactionId,
            status = "Pagado",
            createdAt = nowFormatted()
        )
        val earnedPoints = if (customer != null) {
            ((res.totalBs / 10.0).toInt()) * (if (customer.isVip) 2 else 1)
        } else 0

        mutateState { s ->
            val updatedReservations = s.reservations.map {
                if (it.id == reservationId) it.copy(status = "Completada", remainingBs = 0.0) else it
            }
            val updatedCustomers = if (customer != null) {
                s.customers.map { c ->
                    if (c.id == customer.id) c.copy(pointsBalance = c.pointsBalance + earnedPoints) else c
                }
            } else s.customers
            val newTx = if (customer != null && earnedPoints > 0) {
                listOf(PointTransaction("PT_RES_${System.currentTimeMillis()}", customer.id, earnedPoints, "Reserva completada ${order.receiptNumber}", "EARNED", todayFormatted(), "2027-12-09"))
            } else emptyList()
            s.copy(
                reservations = updatedReservations,
                orders = listOf(order) + s.orders,
                customers = updatedCustomers,
                pointTransactions = newTx + s.pointTransactions,
                receiptCounter = nextNum
            )
        }
        return Result.success(order)
    }

    fun requestStockNotification(variantId: String, locationId: String): Result<Unit> {
        val customer = _currentCustomer.value ?: return Result.failure(Exception("Inicia sesión para recibir aviso"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        val already = _state.value.stockWatchlist.any {
            it.customerId == customer.id && it.variantId == variantId && it.locationId == locationId
        }
        if (already) return Result.success(Unit)
        val item = StockWatchItem(
            id = "WATCH_${System.currentTimeMillis()}",
            customerId = customer.id,
            variantId = variantId,
            productName = product.name,
            variantLabel = variant.label(),
            locationId = locationId,
            createdAt = nowFormatted()
        )
        mutateState { s -> s.copy(stockWatchlist = listOf(item) + s.stockWatchlist) }
        return Result.success(Unit)
    }

    fun registerCustomerByStaff(name: String, email: String, phone: String, birthDate: String): Result<CustomerProfile> {
        if (name.isBlank() || email.isBlank()) {
            return Result.failure(Exception("Nombre y correo son obligatorios"))
        }
        val nextNum = _state.value.customers.size + 1
        val newCustomer = CustomerProfile(
            id = "CLI_${nextNum.toString().padStart(2, '0')}",
            name = name.trim(),
            email = email.trim().lowercase(),
            phone = phone.ifBlank { "+591 70000000" },
            birthDate = birthDate.ifBlank { "1995-01-01" },
            digitalCardCode = "MONARK-CLI-${nextNum.toString().padStart(3, '0')}"
        )
        mutateState { s -> s.copy(customers = listOf(newCustomer) + s.customers) }
        return Result.success(newCustomer)
    }

    // =====================================================
    // ALMACENERO / INVENTARIO / TRASLADOS
    // =====================================================

    fun updateVariantThresholds(variantId: String, minStock: Int, criticalStock: Int): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA)) return Result.failure(Exception("Solo las Dueñas pueden editar umbrales mínimos"))
        if (minStock < 1 || criticalStock < 0 || criticalStock >= minStock) {
            return Result.failure(Exception("El stock crítico debe ser menor al mínimo y positivo"))
        }
        mutateState { s ->
            s.copy(
                variants = s.variants.map {
                    if (it.id == variantId) it.copy(minStock = minStock, criticalStock = criticalStock) else it
                }
            )
        }
        return Result.success(Unit)
    }

    fun updateProductPrice(productId: Int, newSalePriceBs: Double): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA)) return Result.failure(Exception("Solo el Administrador (Dueña) puede modificar precios"))
        if (newSalePriceBs <= 0) return Result.failure(Exception("El precio debe ser mayor a 0 Bs"))
        val prod = _state.value.products.firstOrNull { it.id == productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        mutateState { s ->
            val audit = AuditLogEntry(
                id = "AUD_PRC_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.role.label,
                action = "MODIFICAR_PRECIO",
                details = "${prod.name}: ${"%.2f".format(prod.salePriceBs)} Bs → ${"%.2f".format(newSalePriceBs)} Bs",
                createdAt = nowFormatted()
            )
            s.copy(
                products = s.products.map { if (it.id == productId) it.copy(salePriceBs = newSalePriceBs) else it },
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(Unit)
    }

    fun createPromotion(
        title: String,
        description: String,
        discountPercent: Int,
        department: Department?,
        vipOnly: Boolean,
        validUntil: String,
        locationId: String?
    ): Result<Promotion> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (title.isBlank() || discountPercent !in 1..80) {
            return Result.failure(Exception("Ingresa título y descuento entre 1% y 80%"))
        }
        val approvedDirectly = user.hasSubrole(Subrole.DUENA)
        val promo = Promotion(
            id = "PROMO_${System.currentTimeMillis().toString().takeLast(4)}",
            title = title.trim(),
            description = description.trim().ifBlank { "$discountPercent% de descuento" },
            discountPercent = discountPercent,
            departmentFilter = department,
            vipOnly = vipOnly,
            validUntil = validUntil.ifBlank { "2026-12-31" },
            isApproved = approvedDirectly,
            locationId = locationId
        )
        mutateState { s ->
            val authReq = if (!approvedDirectly) {
                listOf(
                    AuthorizationRequest(
                        id = "AUT_PRM_${System.currentTimeMillis()}",
                        type = AuthorizationType.PROMOCION,
                        locationId = locationId ?: user.assignedLocationId ?: "SUC_CENTRAL",
                        requestedById = user.id,
                        requestedByName = user.name,
                        description = "Aprobar promoción: ${promo.title} (${promo.discountPercent}%)",
                        discountPercent = discountPercent,
                        referenceId = promo.id,
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()
            val audit = AuditLogEntry(
                id = "AUD_PRM_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.subroles.joinToString("+") { it.label },
                action = if (approvedDirectly) "CREAR_PROMOCION" else "SOLICITAR_PROMOCION",
                details = "${promo.title} (${promo.discountPercent}%)",
                locationId = locationId,
                createdAt = nowFormatted()
            )
            s.copy(
                promotions = listOf(promo) + s.promotions,
                authorizations = authReq + s.authorizations,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(promo)
    }

    fun approvePromotion(promoId: String, approve: Boolean): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA) &&
            !user.hasSubrole(Subrole.GERENTE_GENERAL) &&
            !user.hasSubrole(Subrole.GERENTE_SUCURSAL)
        ) {
            return Result.failure(Exception("No tienes permiso para autorizar promociones"))
        }
        val promo = _state.value.promotions.firstOrNull { it.id == promoId }
            ?: return Result.failure(Exception("Promoción no encontrada"))
        mutateState { s ->
            val updatedPromos = if (approve) {
                s.promotions.map { if (it.id == promoId) it.copy(isApproved = true) else it }
            } else {
                s.promotions.filterNot { it.id == promoId }
            }
            val updatedAuths = s.authorizations.map { a ->
                if (a.type == AuthorizationType.PROMOCION && a.referenceId == promoId && a.status == AuthorizationStatus.PENDIENTE) {
                    a.copy(
                        status = if (approve) AuthorizationStatus.APROBADA else AuthorizationStatus.RECHAZADA,
                        decisionReason = if (approve) "Promoción autorizada" else "Promoción rechazada",
                        decidedByName = user.name
                    )
                } else a
            }
            val audit = AuditLogEntry(
                id = "AUD_APRM_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.subroles.joinToString("+") { it.label },
                action = if (approve) "APROBAR_PROMOCION" else "RECHAZAR_PROMOCION",
                details = promo.title,
                locationId = promo.locationId,
                createdAt = nowFormatted()
            )
            s.copy(
                promotions = updatedPromos,
                authorizations = updatedAuths,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(Unit)
    }

    fun deletePromotion(promoId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA)) return Result.failure(Exception("Solo el Administrador puede eliminar promociones"))
        mutateState { s ->
            s.copy(promotions = s.promotions.filterNot { it.id == promoId })
        }
        return Result.success(Unit)
    }

    fun approveTransfer(transferId: String): Result<Transfer> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA) &&
            !user.hasSubrole(Subrole.GERENTE_GENERAL) &&
            !user.hasSubrole(Subrole.GERENTE_SUCURSAL)
        ) {
            return Result.failure(Exception("Solo Gerente o Dueña puede autorizar traslados"))
        }
        val transfer = _state.value.transfers.firstOrNull { it.id == transferId }
            ?: return Result.failure(Exception("Traslado no encontrado"))
        if (transfer.status != TransferStatus.PREPARANDO) {
            return Result.failure(Exception("El traslado ya está en estado ${transfer.status.label}"))
        }
        val updated = transfer.copy(status = TransferStatus.EN_TRANSITO)
        mutateState { s ->
            val updatedAuths = s.authorizations.map { a ->
                if (a.type == AuthorizationType.TRASLADO && a.referenceId == transferId && a.status == AuthorizationStatus.PENDIENTE) {
                    a.copy(
                        status = AuthorizationStatus.APROBADA,
                        decisionReason = "Traslado autorizado para despacho",
                        decidedByName = user.name
                    )
                } else a
            }
            val audit = AuditLogEntry(
                id = "AUD_TR_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.subroles.joinToString("+") { it.label },
                action = "AUTORIZAR_TRASLADO",
                details = "${transfer.id}: ${locationName(transfer.originLocationId)} → ${locationName(transfer.destinationLocationId)}",
                locationId = transfer.destinationLocationId,
                createdAt = nowFormatted()
            )
            s.copy(
                transfers = s.transfers.map { if (it.id == transferId) updated else it },
                authorizations = updatedAuths,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(updated)
    }

    fun submitPhysicalCount(locationId: String, variantId: String, countedQty: Int): Result<PhysicalCountRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        val systemQty = variant.stockAt(locationId)
        val diff = countedQty - systemQty
        val record = PhysicalCountRecord(
            id = "CNT_${System.currentTimeMillis()}",
            locationId = locationId,
            variantId = variant.id,
            productName = product.name,
            variantLabel = variant.label(),
            systemQty = systemQty,
            countedQty = countedQty,
            difference = diff,
            status = if (diff == 0) "Sin diferencia" else "Pendiente autorización gerente",
            countedByName = user.name,
            createdAt = nowFormatted()
        )
        mutateState { s ->
            val newAuth = if (diff != 0) {
                listOf(
                    AuthorizationRequest(
                        id = "AUT_CNT_${System.currentTimeMillis()}",
                        type = AuthorizationType.AJUSTE_INVENTARIO,
                        locationId = locationId,
                        requestedById = user.id,
                        requestedByName = user.name,
                        description = "Conteo físico ${variant.sku}: sistema=$systemQty, contado=$countedQty (dif=$diff)",
                        referenceId = variant.id,
                        targetStockQty = countedQty,
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()
            s.copy(
                physicalCounts = listOf(record) + s.physicalCounts,
                authorizations = newAuth + s.authorizations
            )
        }
        return Result.success(record)
    }

    fun createTransfer(originId: String, destId: String, variantId: String, qty: Int): Result<Transfer> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (originId == destId) return Result.failure(Exception("Origen y destino deben ser distintos"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        if (qty <= 0 || variant.stockAt(originId) < qty) {
            return Result.failure(Exception("Stock insuficiente en origen (${variant.stockAt(originId)} disp.)"))
        }
        val originBatches = _state.value.batches.filter { it.variantId == variant.id && it.locationId == originId }
        if (originBatches.isNotEmpty() && originBatches.all { it.daysToExpire < 0 }) {
            return Result.failure(Exception("RN-04: Los lotes vencidos no pueden trasladarse."))
        }
        val autoApproved = user.hasSubrole(Subrole.DUENA) ||
            user.hasSubrole(Subrole.GERENTE_GENERAL) ||
            user.hasSubrole(Subrole.GERENTE_SUCURSAL)
        val newId = "TR_${(_state.value.transfers.size + 1).toString().padStart(3, '0')}"
        val transfer = Transfer(
            id = newId,
            originLocationId = originId,
            destinationLocationId = destId,
            status = if (autoApproved) TransferStatus.EN_TRANSITO else TransferStatus.PREPARANDO,
            createdByName = user.name,
            items = listOf(TransferItem(variant.id, product.name, variant.label(), sentQty = qty)),
            createdAt = nowFormatted()
        )
        mutateState { s ->
            val newAuth = if (!autoApproved) {
                listOf(
                    AuthorizationRequest(
                        id = "AUT_TR_${System.currentTimeMillis()}",
                        type = AuthorizationType.TRASLADO,
                        locationId = destId,
                        requestedById = user.id,
                        requestedByName = user.name,
                        description = "Autorizar traslado $newId: ${locationName(originId)} → ${locationName(destId)} ($qty u.)",
                        referenceId = newId,
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()
            s.copy(
                transfers = listOf(transfer) + s.transfers,
                authorizations = newAuth + s.authorizations
            )
        }
        return Result.success(transfer)
    }

    fun confirmTransferReception(transferId: String, receivedQtys: Map<String, Int>): Result<Transfer> {
        val transfer = _state.value.transfers.firstOrNull { it.id == transferId }
            ?: return Result.failure(Exception("Traslado no encontrado"))
        if (transfer.status == TransferStatus.RECIBIDO || transfer.status == TransferStatus.CON_FALTANTES) {
            return Result.failure(Exception("Este traslado ya fue recibido"))
        }
        var hasMissing = false
        val updatedItems = transfer.items.map { item ->
            val rec = (receivedQtys[item.variantId] ?: item.sentQty).coerceIn(0, item.sentQty)
            if (rec < item.sentQty) hasMissing = true
            item.copy(receivedQty = rec)
        }
        val updatedTransfer = transfer.copy(
            status = if (hasMissing) TransferStatus.CON_FALTANTES else TransferStatus.RECIBIDO,
            items = updatedItems,
            receivedAt = nowFormatted()
        )
        mutateState { s ->
            var variantsAcc = s.variants
            val restockAlerts = mutableListOf<AppNotification>()
            val remainingWatchlist = s.stockWatchlist.toMutableList()

            for (item in updatedItems) {
                variantsAcc = variantsAcc.map { v ->
                    if (v.id == item.variantId) {
                        val originQty = (v.stockAt(transfer.originLocationId) - item.sentQty).coerceAtLeast(0)
                        val destQty = v.stockAt(transfer.destinationLocationId) + item.receivedQty
                        v.copy(
                            stockByLocation = v.stockByLocation +
                                (transfer.originLocationId to originQty) +
                                (transfer.destinationLocationId to destQty)
                        )
                    } else v
                }
                if (item.receivedQty > 0) {
                    val matched = remainingWatchlist.filter {
                        it.variantId == item.variantId && it.locationId == transfer.destinationLocationId
                    }
                    matched.forEach { w ->
                        restockAlerts.add(
                            AppNotification(
                                id = "NOT_WL_${System.currentTimeMillis()}_${w.customerId}",
                                title = "¡Producto buscado disponible!",
                                message = "${w.productName} (${w.variantLabel}) ya tiene stock en ${locationName(w.locationId)}.",
                                type = "STOCK_DISPONIBLE",
                                locationId = w.locationId,
                                targetCustomerId = w.customerId,
                                createdAt = nowFormatted()
                            )
                        )
                    }
                    remainingWatchlist.removeAll(matched)
                }
            }
            val missingAlert = if (hasMissing) {
                listOf(
                    AppNotification(
                        id = "NOT_TR_${System.currentTimeMillis()}",
                        title = "Faltante en traslado ${transfer.id}",
                        message = "Se registraron diferencias al recibir traslado en ${locationName(transfer.destinationLocationId)}. Los faltantes pasaron a merma.",
                        type = "TRASLADO_FALTANTE",
                        locationId = transfer.destinationLocationId,
                        targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_GENERAL, Subrole.GERENTE_SUCURSAL, Subrole.ALMACENERO),
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()
            s.copy(
                variants = variantsAcc,
                transfers = s.transfers.map { if (it.id == transferId) updatedTransfer else it },
                stockWatchlist = remainingWatchlist,
                notifications = restockAlerts + missingAlert + s.notifications
            )
        }
        return Result.success(updatedTransfer)
    }

    fun registerGoodsReceipt(
        locationId: String,
        hasPo: Boolean,
        poRef: String,
        supplier: String,
        variantId: String,
        expectedQty: Int,
        receivedQty: Int,
        defectiveQty: Int,
        notes: String
    ): Result<GoodsReceipt> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        val receipt = GoodsReceipt(
            id = "REC_${System.currentTimeMillis().toString().takeLast(4)}",
            purchaseOrderRef = if (hasPo) poRef.ifBlank { "OC-2026-01" } else null,
            hasPurchaseOrder = hasPo,
            locationId = locationId,
            supplierName = supplier.ifBlank { "Proveedor General" },
            items = listOf(
                GoodsReceiptItem(variant.id, product.name, variant.label(), expectedQty, receivedQty, defectiveQty)
            ),
            notes = notes,
            receivedByName = user.name,
            createdAt = nowFormatted()
        )
        mutateState { s ->
            val goodUnits = (receivedQty - defectiveQty).coerceAtLeast(0)
            val updatedVariants = s.variants.map { v ->
                if (v.id == variant.id) {
                    v.copy(stockByLocation = v.stockByLocation + (locationId to (v.stockAt(locationId) + goodUnits)))
                } else v
            }
            val newDefectives = if (defectiveQty > 0) {
                listOf(
                    DefectiveRecord(
                        id = "DEF_${System.currentTimeMillis()}",
                        variantId = variant.id,
                        productName = product.name,
                        variantLabel = variant.label(),
                        locationId = locationId,
                        quantity = defectiveQty,
                        reason = "Detectado en recepción (${receipt.id})",
                        reportedByName = user.name,
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()

            val restockAlerts = mutableListOf<AppNotification>()
            val remainingWatchlist = s.stockWatchlist.toMutableList()
            if (goodUnits > 0) {
                val matched = remainingWatchlist.filter { it.variantId == variant.id && it.locationId == locationId }
                matched.forEach { w ->
                    restockAlerts.add(
                        AppNotification(
                            id = "NOT_WL_${System.currentTimeMillis()}_${w.customerId}",
                            title = "¡Producto buscado disponible!",
                            message = "${w.productName} (${w.variantLabel}) ya tiene stock en ${locationName(w.locationId)}.",
                            type = "STOCK_DISPONIBLE",
                            locationId = w.locationId,
                            targetCustomerId = w.customerId,
                            createdAt = nowFormatted()
                        )
                    )
                }
                remainingWatchlist.removeAll(matched)
            }

            s.copy(
                variants = updatedVariants,
                goodsReceipts = listOf(receipt) + s.goodsReceipts,
                defectives = newDefectives + s.defectives,
                stockWatchlist = remainingWatchlist,
                notifications = restockAlerts + s.notifications
            )
        }
        return Result.success(receipt)
    }

    fun separateDefectiveStock(locationId: String, variantId: String, qty: Int, reason: String): Result<DefectiveRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        val variant = _state.value.variants.firstOrNull { it.id == variantId }
            ?: return Result.failure(Exception("Variante no encontrada"))
        val product = _state.value.products.firstOrNull { it.id == variant.productId }
            ?: return Result.failure(Exception("Producto no encontrado"))
        if (qty <= 0 || variant.stockAt(locationId) < qty || reason.isBlank()) {
            return Result.failure(Exception("Verifica cantidad disponible y motivo"))
        }
        val rec = DefectiveRecord(
            id = "DEF_${System.currentTimeMillis().toString().takeLast(4)}",
            variantId = variant.id,
            productName = product.name,
            variantLabel = variant.label(),
            locationId = locationId,
            quantity = qty,
            reason = reason.trim(),
            reportedByName = user.name,
            createdAt = nowFormatted()
        )
        mutateState { s ->
            val updatedVariants = deductStock(s.variants, listOf(variant.id to qty), locationId)
            s.copy(
                variants = updatedVariants,
                defectives = listOf(rec) + s.defectives
            )
        }
        return Result.success(rec)
    }

    fun resolveDefective(defectiveId: String, resolution: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        if (!user.hasSubrole(Subrole.DUENA) && !user.hasSubrole(Subrole.GERENTE_GENERAL) && !user.hasSubrole(Subrole.GERENTE_SUCURSAL)) {
            return Result.failure(Exception("Solo Gerente o Dueña puede decidir sobre mercadería defectuosa (RN-05)"))
        }
        val rec = _state.value.defectives.firstOrNull { it.id == defectiveId }
            ?: return Result.failure(Exception("Registro no encontrado"))
        mutateState { s ->
            var updatedVariants = s.variants
            if (resolution == "Reingreso al stock") {
                updatedVariants = updatedVariants.map { v ->
                    if (v.id == rec.variantId) {
                        v.copy(stockByLocation = v.stockByLocation + (rec.locationId to (v.stockAt(rec.locationId) + rec.quantity)))
                    } else v
                }
            }
            s.copy(
                variants = updatedVariants,
                defectives = s.defectives.map { if (it.id == defectiveId) it.copy(status = resolution) else it },
                auditLogs = listOf(
                    AuditLogEntry("AUD_${System.currentTimeMillis()}", user.name, user.role.label, "DEFECTUOSA_$resolution", "${rec.productName} (${rec.quantity} u.): $resolution", rec.locationId, createdAt = nowFormatted())
                ) + s.auditLogs
            )
        }
        return Result.success(Unit)
    }

    // =====================================================
    // SINCRONIZACIÓN OFFLINE (RNF-05, RNF-06)
    // =====================================================

    fun syncOfflineQueue(): Pair<Int, Int> {
        if (_isOfflineMode.value) return 0 to 0
        var syncedCount = 0
        var conflictCount = 0
        mutateState { s ->
            val conflictAlerts = mutableListOf<AppNotification>()
            val seenItemLocPairs = mutableSetOf<Pair<String, String>>()
            val updatedQueue = s.offlineQueue.map { op ->
                if (op.status == SyncStatus.PENDIENTE) {
                    // Detectar conflicto si la unidad quedó en 0 y compitió con otra venta offline previa o stock agotado (RN-06)
                    val hasConflict = op.saleOrder.items.any { item ->
                        val key = item.variantId to op.saleOrder.locationId
                        val v = s.variants.firstOrNull { it.id == item.variantId }
                        val currentStock = v?.stockAt(op.saleOrder.locationId) ?: 0
                        val duplicateCompetition = !seenItemLocPairs.add(key) && currentStock <= 0
                        currentStock < 0 || duplicateCompetition
                    }
                    if (hasConflict) {
                        conflictCount++
                        conflictAlerts.add(
                            AppNotification(
                                id = "NOT_CONF_${System.currentTimeMillis()}",
                                title = "Conflicto de venta sin conexión (RN-06)",
                                message = "Comprobante ${op.saleOrder.receiptNumber} compitió por la última unidad en ${locationName(op.saleOrder.locationId)}. Prevaleció la primera venta.",
                                type = "CONFLICTO_OFFLINE",
                                locationId = op.saleOrder.locationId,
                                targetSubroles = listOf(Subrole.GERENTE_SUCURSAL, Subrole.DUENA),
                                createdAt = nowFormatted()
                            )
                        )
                        op.copy(
                            status = SyncStatus.CONFLICTO,
                            conflictNote = "Otra venta previa consumió la última unidad"
                        )
                    } else {
                        syncedCount++
                        op.copy(status = SyncStatus.SINCRONIZADO)
                    }
                } else op
            }
            s.copy(
                offlineQueue = updatedQueue,
                notifications = conflictAlerts + s.notifications
            )
        }
        return syncedCount to conflictCount
    }

    fun markNotificationRead(notificationId: String) {
        mutateState { s ->
            s.copy(
                notifications = s.notifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                }
            )
        }
    }

    fun markAllNotificationsReadForStaff() {
        val user = _currentUser.value ?: return
        mutateState { s ->
            s.copy(
                notifications = s.notifications.map { n ->
                    val belongs = n.targetCustomerId == null &&
                        (n.targetSubroles.isEmpty() || n.targetSubroles.any { user.hasSubrole(it) }) &&
                        (user.canSeeAllLocations() || n.locationId == null || n.locationId == user.assignedLocationId)
                    if (belongs) n.copy(isRead = true) else n
                }
            )
        }
    }

    fun markAllNotificationsReadForCustomer() {
        val customer = _currentCustomer.value ?: return
        mutateState { s ->
            s.copy(
                notifications = s.notifications.map { n ->
                    if (n.targetCustomerId == customer.id) n.copy(isRead = true) else n
                }
            )
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: String): Result<SaleOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Sin sesión"))
        val existing = _state.value.orders.firstOrNull { it.id == orderId }
            ?: return Result.failure(Exception("Pedido no encontrado"))
        val updatedOrder = existing.copy(status = newStatus)
        mutateState { s ->
            val customerNotif = if (existing.customerId != null) {
                listOf(
                    AppNotification(
                        id = "NOT_ORD_${System.currentTimeMillis()}",
                        title = "Pedido ${existing.receiptNumber}: $newStatus",
                        message = "Actualizado por ${user.name}.",
                        type = "ENVIO",
                        locationId = existing.locationId,
                        targetCustomerId = existing.customerId,
                        createdAt = nowFormatted()
                    )
                )
            } else emptyList()
            val audit = AuditLogEntry(
                id = "AUD_ORD_${System.currentTimeMillis()}",
                userName = user.name,
                roleLabel = user.subroles.joinToString("+") { it.label },
                action = "ACTUALIZAR_PEDIDO",
                details = "${existing.receiptNumber} → $newStatus",
                locationId = existing.locationId,
                createdAt = nowFormatted()
            )
            s.copy(
                orders = s.orders.map { if (it.id == orderId) updatedOrder else it },
                notifications = customerNotif + s.notifications,
                auditLogs = listOf(audit) + s.auditLogs
            )
        }
        return Result.success(updatedOrder)
    }

    suspend fun updateOrderStatusAndSync(orderId: String, newStatus: String): Result<SaleOrder> {
        val token = currentSupabaseAccessToken()
        if (orderId.startsWith("ORD_SB_") && !token.isNullOrBlank()) {
            val numericId = orderId.removePrefix("ORD_SB_").toLongOrNull()
            val mappedEstado = when (newStatus.lowercase()) {
                "en preparación" -> "PREPARANDO"
                "en camino" -> "EN_CAMINO"
                "listo para recojo" -> "LISTO_RETIRO"
                "entregado" -> "ENTREGADO"
                else -> null
            }
            if (numericId != null && mappedEstado != null) {
                val res = SupabaseSyncService.advanceOrderStatus(token, numericId, mappedEstado)
                if (res.isFailure) {
                    return Result.failure(res.exceptionOrNull() ?: Exception("No se pudo actualizar el pedido en Monark_Correc"))
                }
            }
        }
        return updateOrderStatus(orderId, newStatus)
    }

    // =====================================================
    // HELPERS
    // =====================================================

    fun locationName(locationId: String?): String {
        if (locationId.isNullOrBlank()) return "Todas las ubicaciones"
        val exact = _state.value.locations.firstOrNull { it.id == locationId }
        if (exact != null) return exact.name
        val normalized = BancoMonarkClient.toSupabaseBranchCode(locationId)
        return _state.value.locations.firstOrNull {
            BancoMonarkClient.toSupabaseBranchCode(it.id) == normalized
        }?.name ?: locationId
    }

    private fun deductStock(
        variants: List<ProductVariant>,
        deductions: List<Pair<String, Int>>,
        locationId: String
    ): List<ProductVariant> {
        val map = deductions.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        return variants.map { v ->
            val qty = map[v.id] ?: 0
            if (qty > 0) {
                val nextStock = (v.stockAt(locationId) - qty).coerceAtLeast(0)
                v.copy(stockByLocation = v.stockByLocation + (locationId to nextStock))
            } else v
        }
    }

    private fun buildStockAndHighSaleAlerts(
        variants: List<ProductVariant>,
        order: SaleOrder,
        locations: List<StoreLocation>
    ): List<AppNotification> {
        val list = mutableListOf<AppNotification>()
        val locName = locations.firstOrNull { it.id == order.locationId }?.name ?: order.locationId
        if (order.totalBs >= 1500.0) {
            list.add(
                AppNotification(
                    id = "NOT_HIGH_${System.currentTimeMillis()}",
                    title = "Venta alta registrada (>= 1.500 Bs)",
                    message = "${order.receiptNumber} por ${"%.2f".format(order.totalBs)} Bs en $locName.",
                    type = "VENTA_ALTA",
                    locationId = order.locationId,
                    targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL),
                    createdAt = nowFormatted()
                )
            )
        }
        order.items.forEach { item ->
            val v = variants.firstOrNull { it.id == item.variantId }
            val qty = v?.stockAt(order.locationId) ?: 0
            if (qty <= 1) {
                list.add(
                    AppNotification(
                        id = "NOT_STK_${item.variantId}_${System.currentTimeMillis()}",
                        title = "Stock crítico en $locName",
                        message = "${item.productName} (${item.variantLabel}) quedó con $qty unidad(es).",
                        type = "STOCK",
                        locationId = order.locationId,
                        targetSubroles = listOf(Subrole.DUENA, Subrole.GERENTE_GENERAL, Subrole.GERENTE_SUCURSAL, Subrole.ALMACENERO),
                        createdAt = nowFormatted()
                    )
                )
            }
        }
        return list
    }
}
