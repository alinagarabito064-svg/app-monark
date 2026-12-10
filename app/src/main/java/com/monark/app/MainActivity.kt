package com.monark.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.monark.app.data.model.Role
import com.monark.app.data.repository.MonarkRepository
import com.monark.app.ui.auth.LoginScreen
import com.monark.app.ui.auth.RegisterScreen
import com.monark.app.ui.auth.SplashScreen
import com.monark.app.ui.catalog.ProductDetailScreen
import com.monark.app.ui.cliente.*
import com.monark.app.ui.offers.FlashOffersScreen
import com.monark.app.ui.scanner.ScannerScreen
import com.monark.app.ui.staff.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.monark.app.ui.theme.MonarkTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = MonarkRepository.getInstance(applicationContext)
        repo.startNetworkMonitoring(applicationContext)

        setContent {
            val darkThemeMode by repo.isDarkTheme.collectAsState()
            val useDarkTheme = darkThemeMode ?: isSystemInDarkTheme()

            MonarkTheme(darkTheme = useDarkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val navController = rememberNavController()
                    val selectedProduct by repo.selectedProduct.collectAsState()
                    val currentUser by repo.currentUser.collectAsState()
                    val currentCustomer by repo.currentCustomer.collectAsState()

                    var pendingScannedCode by remember { mutableStateOf<String?>(null) }
                    var showSessionExpiredDialog by remember { mutableStateOf(false) }

                    // Sincronizar catálogo, fotos reales de Supabase Storage y sucursales al abrir la app
                    LaunchedEffect(Unit) {
                        repo.syncWithSupabase()
                    }

                    // RNF-08: Cierre automático tras 15 minutos de inactividad
                    LaunchedEffect(currentUser, currentCustomer) {
                        while (currentUser != null || currentCustomer != null) {
                            delay(15_000L)
                            if (repo.isSessionExpired()) {
                                repo.logout()
                                showSessionExpiredDialog = true
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                                break
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent()
                                        repo.recordUserActivity()
                                    }
                                }
                            }
                    ) {
                        NavHost(navController = navController, startDestination = "splash") {
                            composable("splash") {
                                SplashScreen(
                                    onContinue = {
                                        navController.navigate("login") {
                                            popUpTo("splash") { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("login") {
                                LoginScreen(
                                    onNavigateToRegister = { navController.navigate("register") },
                                    onLoginSuccess = { role ->
                                        val dest = if (role == Role.CLIENTE) "client_home" else "staff_home"
                                        navController.navigate(dest) {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("register") {
                                RegisterScreen(
                                    onNavigateToLogin = { navController.popBackStack() },
                                    onRegisterSuccess = {
                                        navController.navigate("client_home") {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    }
                                )
                            }

                            // =================================================
                            // ROL CLIENTE
                            // =================================================
                            composable("client_home") {
                                ClientHomeScreen(
                                    onNavigate = { route -> navController.navigate(route) },
                                    onSelectProduct = { product ->
                                        repo.selectProduct(product)
                                        navController.navigate("product_detail")
                                    }
                                )
                            }
                            composable("catalog") {
                                ClientCatalogScreen(
                                    onBack = { navController.popBackStack() },
                                    onNavigateToCart = { navController.navigate("cart") },
                                    onProductClick = { product ->
                                        repo.selectProduct(product)
                                        navController.navigate("product_detail")
                                    }
                                )
                            }
                            composable("offers") {
                                FlashOffersScreen(
                                    onProductClick = { product ->
                                        repo.selectProduct(product)
                                        navController.navigate("product_detail")
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("product_detail") {
                                selectedProduct?.let { prod ->
                                    ProductDetailScreen(
                                        product = prod,
                                        onBack = { navController.popBackStack() },
                                        onAddToCart = { p, variant ->
                                            repo.addToCart(p, variant)
                                            navController.navigate("cart")
                                        }
                                    )
                                }
                            }
                            composable("cart") {
                                ClientCartScreen(
                                    onBack = { navController.popBackStack() },
                                    onCheckout = { navController.navigate("checkout") }
                                )
                            }
                            composable("checkout") {
                                ClientCheckoutScreen(
                                    onBack = { navController.popBackStack() },
                                    onOrderCompleted = {
                                        navController.navigate("client_home") {
                                            popUpTo("client_home") { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("my_orders") {
                                ClientOrdersScreen(onBack = { navController.popBackStack() })
                            }
                            composable("points") {
                                ClientPointsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("vip_level") {
                                ClientVipLevelScreen(onBack = { navController.popBackStack() })
                            }
                            composable("benefits") {
                                ClientBenefitsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("digital_card") {
                                DigitalCardScreen(onBack = { navController.popBackStack() })
                            }
                            composable("client_reservations") {
                                ClientReservationsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("client_credit") {
                                ClientCreditScreen(onBack = { navController.popBackStack() })
                            }
                            composable("branches") {
                                BranchesScreen(onBack = { navController.popBackStack() })
                            }
                            composable("client_notifications") {
                                ClientNotificationsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("profile") {
                                ClientProfileScreen(
                                    onBack = { navController.popBackStack() },
                                    onLogout = {
                                        navController.navigate("login") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            // =================================================
                            // ROL PERSONAL (DUEÑA, GERENTES, CAJERO, VENDEDOR, ALMACENERO)
                            // =================================================
                            composable("staff_home") {
                                StaffHomeScreen(
                                    onNavigate = { route -> navController.navigate(route) }
                                )
                            }
                            composable("staff_cash_register") {
                                CashRegisterScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_pos") {
                                StaffPosScreen(
                                    scannedCode = pendingScannedCode,
                                    onConsumeScannedCode = { pendingScannedCode = null },
                                    onOpenScanner = { navController.navigate("scanner") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("staff_stock") {
                                StaffStockScreen(
                                    scannedCode = pendingScannedCode,
                                    onConsumeScannedCode = { pendingScannedCode = null },
                                    onOpenScanner = { navController.navigate("scanner") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("staff_reservations") {
                                StaffReservationsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_customers") {
                                StaffCustomersScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_commissions") {
                                StaffCommissionsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_goals") {
                                StaffGoalsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_my_sales") {
                                StaffMySalesScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_deliveries") {
                                StaffDeliveryOrdersScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_physical_count") {
                                PhysicalCountScreen(
                                    scannedCode = pendingScannedCode,
                                    onConsumeScannedCode = { pendingScannedCode = null },
                                    onOpenScanner = { navController.navigate("scanner") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("staff_transfers") {
                                TransfersScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_receiving") {
                                GoodsReceivingScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_batches") {
                                BatchesExpirationScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_defective") {
                                DefectiveMerchandiseScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_authorizations") {
                                StaffAuthorizationsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_reports") {
                                StaffReportsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_promotions") {
                                StaffPromotionsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_notifications") {
                                StaffNotificationsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("staff_sync") {
                                OfflineSyncScreen(
                                    scannedCode = pendingScannedCode,
                                    onConsumeScannedCode = { pendingScannedCode = null },
                                    onOpenScanner = { navController.navigate("scanner") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("staff_profile") {
                                StaffProfileScreen(
                                    onBack = { navController.popBackStack() },
                                    onLogout = {
                                        navController.navigate("login") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("scanner") {
                                ScannerScreen(
                                    onCodeScanned = { code ->
                                        pendingScannedCode = code
                                        navController.popBackStack()
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    if (showSessionExpiredDialog) {
                        AlertDialog(
                            onDismissRequest = { showSessionExpiredDialog = false },
                            title = { Text("Sesión cerrada") },
                            text = { Text("Por seguridad (RNF-08), tu sesión se cerró automáticamente tras 15 minutos de inactividad.") },
                            confirmButton = {
                                TextButton(onClick = { showSessionExpiredDialog = false }) {
                                    Text("Aceptar")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
