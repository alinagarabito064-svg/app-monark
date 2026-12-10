package com.monark.app.network

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.jan.supabase.gotrue.auth
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

enum class BancoMonarkQrStatus {
    LOADING,
    PENDING,
    PAID,
    EXPIRED,
    ERROR
}

data class BancoMonarkConnectionResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String
)

@Serializable
data class BancaConsultaResult(
    val codigo: String = "",
    val id_pago: Long = 0L,
    val id_pedido: Long = 0L,
    val metodo: String = "QR",
    val monto: Double = 0.0,
    val estado: String = "PENDIENTE",
    val vence_en: String = "",
    val comercio: String = "MONARK Multitienda de Moda",
    val cliente: String = ""
)

@Serializable
data class BancaResolverResult(
    val estado: String = "",
    val id_venta: Long? = null,
    val motivo: String? = null
)

@Serializable
data class SupabaseBranchDto(
    val codigo_sucursal: String,
    val nombre_sucursal: String,
    val tipo: String = "SUCURSAL",
    val estado: String = "ACTIVO"
)

@Serializable
private data class BancaConsultarBody(
    val p_codigo: String
)

@Serializable
private data class BancaResolverBody(
    val p_codigo: String,
    val p_aprobado: Boolean,
    val p_motivo: String? = null,
    val p_marca: String? = null,
    val p_ult4: String? = null
)

@Serializable
private data class CrearPedidoItemBody(
    val sku: String,
    val cantidad: Int
)

@Serializable
private data class CrearPedidoBody(
    val p_sucursal: String,
    val p_items: List<CrearPedidoItemBody>,
    val p_entrega: String,
    val p_direccion: String? = null,
    val p_referencia: String? = null,
    val p_telefono: String? = null,
    val p_puntos_canje: Int = 0
)

@Serializable
private data class CrearPedidoResponse(
    val id_pedido: Long = 0L,
    val total: Double = 0.0,
    val vence_pago_en: String = ""
)

@Serializable
private data class IniciarPagoBody(
    val p_pedido: Long,
    val p_metodo: String = "QR"
)

@Serializable
private data class IniciarPagoResponse(
    val id_pago: Long = 0L,
    val codigo: String = "",
    val monto: Double = 0.0,
    val vence_en: String = ""
)

@Serializable
private data class CancelarPedidoBody(
    val p_pedido: Long
)

@Serializable
private data class SupabaseErrorBody(
    val code: String? = null,
    val message: String? = null,
    val details: String? = null,
    val hint: String? = null
)

@Serializable
data class BancoMonarkQrRequest(
    val qrId: String,
    val reference: String,
    val branchId: String,
    val amountBs: Double,
    val currency: String = "BOB",
    val payload: String,
    val isRemote: Boolean,
    val merchantName: String = "MONARK",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = createdAtMillis + 5 * 60 * 1000L,
    val fallbackNotice: String? = null,
    val supabaseOrderId: Long? = null,
    val supabasePaymentId: Long? = null
)

@Serializable
private data class BancoMonarkLocalPayload(
    val bank: String = "BANCO_MONARK",
    val merchant: String,
    val qrId: String,
    val reference: String,
    val branchId: String,
    val amountBs: Double,
    val currency: String = "BOB"
)

@Serializable
data class BancoMonarkCreateBody(
    val reference: String,
    val branchId: String,
    val amountBs: Double,
    val currency: String = "BOB",
    val merchant: String = "MONARK"
)

@Serializable
data class BancoMonarkCreateResponse(
    val qrId: String,
    val payload: String = "",
    val qrPayload: String = ""
)

@Serializable
data class BancoMonarkStatusResponse(
    val qrId: String = "",
    val status: String = "PENDIENTE",
    val transactionId: String? = null
)

object BancoMonarkClient {
    private const val PREFS_NAME = "monark_bank_prefs"
    private const val KEY_BASE_URL = "banco_monark_url"
    private const val KEY_MERCHANT_NAME = "banco_monark_merchant"
    private const val KEY_API_KEY = "banco_monark_api_key"
    private const val DEFAULT_MERCHANT_NAME = "MONARK"
    private const val QR_VALIDITY_MILLIS = 5 * 60 * 1000L
    private const val SUPABASE_QR_VALIDITY_MILLIS = 10 * 60 * 1000L

    private val uuidRegex = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val ult4Regex = Regex("^\\d{4}$")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val httpClient by lazy {
        HttpClient(Android) {
            engine {
                connectTimeout = 5000
                socketTimeout = 7000
            }
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBaseUrl(context: Context): String {
        return prefs(context).getString(KEY_BASE_URL, "")?.trim().orEmpty()
    }

    fun setBaseUrl(context: Context, url: String) {
        val cleaned = url.trim().trimEnd('/')
        prefs(context).edit().putString(KEY_BASE_URL, cleaned).apply()
    }

    fun getMerchantName(context: Context): String {
        val stored = prefs(context).getString(KEY_MERCHANT_NAME, DEFAULT_MERCHANT_NAME)?.trim().orEmpty()
        return stored.ifBlank { DEFAULT_MERCHANT_NAME }
    }

    fun setMerchantName(context: Context, name: String) {
        val cleaned = name.trim().ifBlank { DEFAULT_MERCHANT_NAME }
        prefs(context).edit().putString(KEY_MERCHANT_NAME, cleaned).apply()
    }

    fun getApiKey(context: Context): String {
        return prefs(context).getString(KEY_API_KEY, "")?.trim().orEmpty()
    }

    fun setApiKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_API_KEY, key.trim()).apply()
    }

    fun extractPaymentUuid(raw: String): String? =
        uuidRegex.find(raw.trim())?.value?.lowercase()

    fun toSupabaseBranchCode(branchId: String): String = when (branchId.trim().uppercase()) {
        "SUC_CENTRAL" -> "SUC01"
        "SUC_NORTE" -> "SUC02"
        "SUC_SUR" -> "SUC03"
        "DEP_CENTRAL" -> "DEP01"
        else -> branchId.trim()
    }

    private fun resolveBearerToken(explicitToken: String?): String {
        val explicit = explicitToken?.takeIf { it.isNotBlank() }
        if (explicit != null) return explicit
        val sessionToken = runCatching {
            SupabaseConfig.client.auth.currentSessionOrNull()?.accessToken
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return sessionToken ?: SupabaseConfig.SUPABASE_KEY
    }

    private fun parseSupabaseError(body: String, httpStatus: Int): String {
        val parsed = try {
            json.decodeFromString<SupabaseErrorBody>(body)
        } catch (_: Exception) {
            null
        }
        val msg = parsed?.message?.takeIf { it.isNotBlank() }
            ?: parsed?.details?.takeIf { it.isNotBlank() }
            ?: "Error HTTP $httpStatus al comunicarse con Supabase"
        if (parsed?.code == "42501" || msg.contains("permission denied for function", ignoreCase = true)) {
            return "Monark_Correc requiere iniciar sesión con una cuenta Supabase (Personal o Cliente) para consultar o resolver pagos en pago_banca."
        }
        return msg
    }

    fun buildLocalQr(
        amountBs: Double,
        reference: String,
        branchId: String,
        merchantName: String = DEFAULT_MERCHANT_NAME,
        fallbackNotice: String? = null
    ): BancoMonarkQrRequest {
        val now = System.currentTimeMillis()
        val qrId = "BMQR-${now.toString().takeLast(6)}"
        val roundedAmount = String.format(Locale.US, "%.2f", amountBs).toDoubleOrNull() ?: amountBs
        val resolvedMerchant = merchantName.trim().ifBlank { DEFAULT_MERCHANT_NAME }
        val payload = json.encodeToString(
            BancoMonarkLocalPayload(
                merchant = resolvedMerchant,
                qrId = qrId,
                reference = reference,
                branchId = branchId,
                amountBs = roundedAmount
            )
        )
        return BancoMonarkQrRequest(
            qrId = qrId,
            reference = reference,
            branchId = branchId,
            amountBs = amountBs,
            payload = payload,
            isRemote = false,
            merchantName = resolvedMerchant,
            createdAtMillis = now,
            expiresAtMillis = now + QR_VALIDITY_MILLIS,
            fallbackNotice = fallbackNotice
        )
    }

    suspend fun consultBancaPayment(
        rawCodeOrPayload: String,
        accessToken: String? = null
    ): Result<BancaConsultaResult> =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured()) {
                return@withContext Result.failure(Exception("Supabase no está configurado"))
            }
            val uuid = extractPaymentUuid(rawCodeOrPayload)
                ?: return@withContext Result.failure(
                    Exception("Código UUID inválido. Pega el UUID del pago QR o el texto del QR.")
                )
            try {
                val bearer = resolveBearerToken(accessToken)
                val response = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/banca_consultar") {
                    header("apikey", SupabaseConfig.SUPABASE_KEY)
                    header(HttpHeaders.Authorization, "Bearer $bearer")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BancaConsultarBody(uuid)))
                }
                val text = response.bodyAsText().trim()
                if (!response.status.isSuccess()) {
                    return@withContext Result.failure(Exception(parseSupabaseError(text, response.status.value)))
                }
                if (text.isBlank() || text == "null") {
                    return@withContext Result.failure(
                        Exception("No se encontró ningún pago en pago_banca con ese código.")
                    )
                }
                val parsed = json.decodeFromString<BancaConsultaResult>(text)
                Result.success(parsed.copy(codigo = uuid))
            } catch (e: Exception) {
                Result.failure(Exception(e.localizedMessage ?: "Error al consultar pago_banca"))
            }
        }

    suspend fun resolveBancaPayment(
        codigoUuid: String,
        aprobado: Boolean,
        motivo: String? = null,
        marca: String? = null,
        ult4: String? = null,
        accessToken: String? = null
    ): Result<BancaResolverResult> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured()) {
            return@withContext Result.failure(Exception("Supabase no está configurado"))
        }
        val uuid = extractPaymentUuid(codigoUuid)
            ?: return@withContext Result.failure(Exception("Código UUID inválido para resolver pago"))
        val cleanUlt4 = ult4?.trim()?.takeIf { it.isNotBlank() }
        if (cleanUlt4 != null && !ult4Regex.matches(cleanUlt4)) {
            return@withContext Result.failure(Exception("Los últimos 4 dígitos deben ser exactamente 4 números"))
        }
        val cleanMarca = marca?.trim()?.takeIf { it.isNotBlank() }
        val cleanMotivo = motivo?.trim()?.takeIf { it.isNotBlank() }
        try {
            val bearer = resolveBearerToken(accessToken)
            val response = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/banca_resolver") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $bearer")
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        BancaResolverBody(
                            p_codigo = uuid,
                            p_aprobado = aprobado,
                            p_motivo = cleanMotivo,
                            p_marca = cleanMarca,
                            p_ult4 = cleanUlt4
                        )
                    )
                )
            }
            val text = response.bodyAsText().trim()
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseSupabaseError(text, response.status.value)))
            }
            val parsed = json.decodeFromString<BancaResolverResult>(text)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error al resolver pago en Supabase"))
        }
    }

    suspend fun createSupabaseOrderAndQr(
        accessToken: String,
        branchId: String,
        items: List<Pair<String, Int>>,
        deliveryType: String,
        address: String?,
        phone: String?,
        pointsToRedeem: Int = 0
    ): Result<BancoMonarkQrRequest> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured()) {
            return@withContext Result.failure(Exception("Supabase no configurado"))
        }
        if (accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Sesión de Supabase no activa"))
        }
        val mappedBranch = toSupabaseBranchCode(branchId)
        try {
            val orderResp = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/crear_pedido") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        CrearPedidoBody(
                            p_sucursal = mappedBranch,
                            p_items = items.map { CrearPedidoItemBody(it.first, it.second) },
                            p_entrega = deliveryType,
                            p_direccion = address?.trim()?.takeIf { it.isNotBlank() },
                            p_referencia = address?.trim()?.takeIf { it.isNotBlank() },
                            p_telefono = phone?.trim()?.takeIf { it.isNotBlank() },
                            p_puntos_canje = pointsToRedeem
                        )
                    )
                )
            }
            val orderBody = orderResp.bodyAsText().trim()
            if (!orderResp.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseSupabaseError(orderBody, orderResp.status.value)))
            }
            val createdOrder = json.decodeFromString<CrearPedidoResponse>(orderBody)
            if (createdOrder.id_pedido <= 0L) {
                return@withContext Result.failure(Exception("No se pudo crear el pedido en Monark_Correc"))
            }

            initiateSupabasePayment(
                accessToken = accessToken,
                orderId = createdOrder.id_pedido,
                branchId = mappedBranch,
                amountBs = createdOrder.total,
                metodo = "QR"
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error creando pedido y QR en Supabase"))
        }
    }

    suspend fun initiateSupabasePayment(
        accessToken: String,
        orderId: Long,
        branchId: String,
        amountBs: Double,
        metodo: String = "QR"
    ): Result<BancoMonarkQrRequest> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured()) {
            return@withContext Result.failure(Exception("Supabase no configurado"))
        }
        if (accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Sesión de Supabase no activa"))
        }
        val mappedBranch = toSupabaseBranchCode(branchId)
        try {
            val payResp = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/iniciar_pago") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(IniciarPagoBody(p_pedido = orderId, p_metodo = metodo)))
            }
            val payBody = payResp.bodyAsText().trim()
            if (!payResp.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseSupabaseError(payBody, payResp.status.value)))
            }
            val initiated = json.decodeFromString<IniciarPagoResponse>(payBody)
            if (initiated.codigo.isBlank()) {
                return@withContext Result.failure(Exception("No se recibió código UUID de pago_banca"))
            }
            val now = System.currentTimeMillis()
            Result.success(
                BancoMonarkQrRequest(
                    qrId = initiated.codigo,
                    reference = "PED-$orderId",
                    branchId = mappedBranch,
                    amountBs = if (initiated.monto > 0.0) initiated.monto else amountBs,
                    payload = initiated.codigo,
                    isRemote = true,
                    merchantName = "MONARK Multitienda de Moda",
                    createdAtMillis = now,
                    expiresAtMillis = now + SUPABASE_QR_VALIDITY_MILLIS,
                    fallbackNotice = null,
                    supabaseOrderId = orderId,
                    supabasePaymentId = initiated.id_pago
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error iniciando pago QR en Supabase"))
        }
    }

    suspend fun cancelSupabaseOrder(
        accessToken: String,
        orderId: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Sesión de Supabase no activa"))
        }
        try {
            val resp = httpClient.post("${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/cancelar_mi_pedido") {
                header("apikey", SupabaseConfig.SUPABASE_KEY)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(CancelarPedidoBody(p_pedido = orderId)))
            }
            val text = resp.bodyAsText().trim()
            if (!resp.status.isSuccess()) {
                return@withContext Result.failure(Exception(parseSupabaseError(text, resp.status.value)))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Error cancelando pedido en Supabase"))
        }
    }

    suspend fun fetchSupabaseBranches(): Result<List<SupabaseBranchDto>> =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured()) {
                return@withContext Result.failure(Exception("Supabase no configurado"))
            }
            try {
                val response = httpClient.get(
                    "${SupabaseConfig.SUPABASE_URL}/rest/v1/sucursal?select=codigo_sucursal,nombre_sucursal,tipo,estado&order=codigo_sucursal.asc"
                ) {
                    header("apikey", SupabaseConfig.SUPABASE_KEY)
                    header(HttpHeaders.Authorization, "Bearer ${SupabaseConfig.SUPABASE_KEY}")
                }
                val text = response.bodyAsText().trim()
                if (!response.status.isSuccess()) {
                    return@withContext Result.failure(Exception(parseSupabaseError(text, response.status.value)))
                }
                val branches = json.decodeFromString<List<SupabaseBranchDto>>(text)
                Result.success(branches)
            } catch (e: Exception) {
                Result.failure(Exception(e.localizedMessage ?: "Error consultando sucursales"))
            }
        }

    suspend fun createDynamicQr(
        context: Context,
        amountBs: Double,
        reference: String,
        branchId: String
    ): BancoMonarkQrRequest = withContext(Dispatchers.IO) {
        val baseUrl = getBaseUrl(context)
        val merchantName = getMerchantName(context)
        val apiKey = getApiKey(context)
        if (baseUrl.isBlank()) {
            return@withContext buildLocalQr(amountBs, reference, branchId, merchantName)
        }
        try {
            val response = httpClient.post("$baseUrl/api/qr/crear") {
                contentType(ContentType.Application.Json)
                if (apiKey.isNotBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $apiKey")
                }
                setBody(
                    json.encodeToString(
                        BancoMonarkCreateBody(
                            reference = reference,
                            branchId = branchId,
                            amountBs = amountBs,
                            merchant = merchantName
                        )
                    )
                )
            }
            if (!response.status.isSuccess()) {
                return@withContext buildLocalQr(
                    amountBs = amountBs,
                    reference = reference,
                    branchId = branchId,
                    merchantName = merchantName,
                    fallbackNotice = "Sin respuesta del servidor API; usando QR local estándar"
                )
            }
            val responseText = response.bodyAsText()
            val parsed = json.decodeFromString<BancoMonarkCreateResponse>(responseText)
            val now = System.currentTimeMillis()
            val resolvedPayload = parsed.payload.ifBlank { parsed.qrPayload }.ifBlank {
                buildLocalQr(amountBs, reference, branchId, merchantName).payload
            }
            BancoMonarkQrRequest(
                qrId = parsed.qrId,
                reference = reference,
                branchId = branchId,
                amountBs = amountBs,
                payload = resolvedPayload,
                isRemote = true,
                merchantName = merchantName,
                createdAtMillis = now,
                expiresAtMillis = now + QR_VALIDITY_MILLIS,
                fallbackNotice = null
            )
        } catch (_: Exception) {
            buildLocalQr(
                amountBs = amountBs,
                reference = reference,
                branchId = branchId,
                merchantName = merchantName,
                fallbackNotice = "Sin respuesta del servidor API; usando QR local estándar"
            )
        }
    }

    private val localPaidQrIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun markLocalQrPaid(qrId: String) {
        if (qrId.isNotBlank()) {
            localPaidQrIds.add(qrId.trim())
        }
    }

    fun isLocalQrPaid(qrId: String): Boolean {
        return localPaidQrIds.contains(qrId.trim())
    }

    suspend fun checkQrStatus(
        context: Context,
        qrId: String,
        accessToken: String? = null
    ): BancoMonarkStatusResponse? =
        withContext(Dispatchers.IO) {
            val cleanId = qrId.trim()
            if (localPaidQrIds.contains(cleanId)) {
                return@withContext BancoMonarkStatusResponse(
                    qrId = cleanId,
                    status = "PAGADO",
                    transactionId = "TX_CONFIRMED_${cleanId.takeLast(6)}"
                )
            }

            if (extractPaymentUuid(cleanId) != null && SupabaseConfig.isConfigured()) {
                val res = consultBancaPayment(cleanId, accessToken).getOrNull()
                if (res != null) {
                    val mappedStatus = when (res.estado.uppercase()) {
                        "APROBADO", "PAGADO" -> "PAGADO"
                        "EXPIRADO" -> "EXPIRADO"
                        "RECHAZADO" -> "RECHAZADO"
                        else -> "PENDIENTE"
                    }
                    return@withContext BancoMonarkStatusResponse(
                        qrId = cleanId,
                        status = mappedStatus,
                        transactionId = if (res.id_pago > 0L) "PB-${res.id_pago}" else null
                    )
                }
            }

            val baseUrl = getBaseUrl(context)
            val apiKey = getApiKey(context)
            if (baseUrl.isBlank()) return@withContext null
            try {
                val response = httpClient.get("$baseUrl/api/qr/$qrId/estado") {
                    if (apiKey.isNotBlank()) {
                        header(HttpHeaders.Authorization, "Bearer $apiKey")
                    }
                }
                if (!response.status.isSuccess()) return@withContext null
                json.decodeFromString<BancoMonarkStatusResponse>(response.bodyAsText())
            } catch (_: Exception) {
                null
            }
        }

    suspend fun testConnection(context: Context): BancoMonarkConnectionResult =
        withContext(Dispatchers.IO) {
            val baseUrl = getBaseUrl(context)
            if (baseUrl.isBlank()) {
                if (SupabaseConfig.isConfigured()) {
                    val startMs = System.currentTimeMillis()
                    val res = fetchSupabaseBranches()
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    return@withContext res.fold(
                        onSuccess = { branches ->
                            BancoMonarkConnectionResult(
                                success = true,
                                latencyMs = elapsed,
                                message = "Conectado a Supabase Monark_Correc (${branches.size} sucursales) · ${elapsed} ms"
                            )
                        },
                        onFailure = { err ->
                            BancoMonarkConnectionResult(
                                success = false,
                                latencyMs = elapsed,
                                message = "Error conectando a Monark_Correc: ${err.message}"
                            )
                        }
                    )
                }
                return@withContext BancoMonarkConnectionResult(
                    success = false,
                    latencyMs = 0L,
                    message = "No hay URL configurada (Modo QR local activo)"
                )
            }
            val apiKey = getApiKey(context)
            val startMs = System.currentTimeMillis()
            val endpoints = listOf("$baseUrl/api/health", "$baseUrl/health", baseUrl)
            var lastFailure = "No se pudo conectar al servidor"
            for (endpoint in endpoints) {
                try {
                    val response = httpClient.get(endpoint) {
                        if (apiKey.isNotBlank()) {
                            header(HttpHeaders.Authorization, "Bearer $apiKey")
                        }
                    }
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    if (response.status.isSuccess()) {
                        return@withContext BancoMonarkConnectionResult(
                            success = true,
                            latencyMs = elapsed,
                            message = "Conexión exitosa (${response.status.value} ${response.status.description}) · ${elapsed} ms"
                        )
                    }
                    if (response.status == HttpStatusCode.NotFound && endpoint != endpoints.last()) {
                        lastFailure = "HTTP ${response.status.value} en $endpoint"
                        continue
                    }
                    return@withContext BancoMonarkConnectionResult(
                        success = false,
                        latencyMs = elapsed,
                        message = "Respuesta HTTP ${response.status.value} (${response.status.description}) · ${elapsed} ms"
                    )
                } catch (e: Exception) {
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    val detail = e.localizedMessage?.take(90) ?: e.javaClass.simpleName
                    return@withContext BancoMonarkConnectionResult(
                        success = false,
                        latencyMs = elapsed,
                        message = "Error de red: $detail"
                    )
                }
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            BancoMonarkConnectionResult(
                success = false,
                latencyMs = elapsed,
                message = lastFailure
            )
        }

    fun buildDeepLink(qr: BancoMonarkQrRequest): String {
        val amountStr = String.format(Locale.US, "%.2f", qr.amountBs)
        return "bancomonark://pay?qrId=${Uri.encode(qr.qrId)}&amount=$amountStr&merchant=${Uri.encode(qr.merchantName)}&reference=${Uri.encode(qr.reference)}&branchId=${Uri.encode(qr.branchId)}"
    }

    fun openBancoMonarkApp(context: Context, qr: BancoMonarkQrRequest): Boolean {
        val uri = Uri.parse(buildDeepLink(qr))
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun shareQrDetails(context: Context, qr: BancoMonarkQrRequest) {
        val amountStr = String.format(Locale.US, "%.2f Bs", qr.amountBs)
        val deepLink = buildDeepLink(qr)
        val shareText = buildString {
            appendLine("Pago QR · Banco Monark")
            appendLine("Comercio: ${qr.merchantName}")
            appendLine("Monto: $amountStr (${qr.currency})")
            appendLine("Ref QR: ${qr.qrId}")
            appendLine("Referencia: ${qr.reference}")
            appendLine("Sucursal: ${qr.branchId}")
            appendLine("Enlace directo: $deepLink")
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "QR Banco Monark · ${qr.qrId}")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartir QR Banco Monark"))
    }
}
