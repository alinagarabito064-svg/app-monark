package com.monark.app.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.monark.app.R
import com.monark.app.data.model.Role
import com.monark.app.ui.components.PasswordTextField
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkNavyDark
import com.monark.app.ui.theme.MonarkPlatinum
import com.monark.app.ui.theme.MonarkRuby

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: (Role) -> Unit,
    viewModel: AuthViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Cliente, 1 = Personal
    var email by remember { mutableStateOf("camila@cliente.bo") }
    var password by remember { mutableStateOf("1234") }
    var staffLoginMode by remember { mutableIntStateOf(0) } // 0 = PIN rápido, 1 = Cuenta Supabase
    var staffEmail by remember { mutableStateOf("propietaria@monark.test") }
    var staffPassword by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var showForgotDialog by remember { mutableStateOf(false) }
    var recoveryEmail by remember { mutableStateOf("") }
    var recoverySent by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var isSendingRecovery by remember { mutableStateOf(false) }
    val authState by viewModel.authState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F7FA))
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cabecera Premium de marca MONARK
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(MonarkNavyDark, MonarkNavy, Color(0xFF231728))
                    )
                )
                .padding(vertical = 20.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val repo = remember { com.monark.app.data.repository.MonarkRepository.getInstance(context) }
            val isDarkState by repo.isDarkTheme.collectAsState()
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val currentDark = isDarkState ?: isSystemDark

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.15f),
                    modifier = Modifier.size(38.dp)
                ) {
                    IconButton(onClick = { repo.toggleDarkTheme() }) {
                        Text(if (currentDark) "☀️" else "🌙", fontSize = 16.sp)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(2.dp, MonarkGold),
                    shadowElevation = 8.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.monark_logo),
                        contentDescription = "MONARK Multitienda de Moda",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .height(98.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = MonarkGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MULTITIENDA DE MODA PREMIUM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MonarkGold,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.Star, contentDescription = null, tint = MonarkGold, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Fidelidad · Catálogo · Inventario & POS",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonarkPlatinum,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Custom Luxury Segmented Selector
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF0F2F6),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedTab == 0) MonarkNavy else Color.Transparent,
                                shadowElevation = if (selectedTab == 0) 3.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable {
                                        selectedTab = 0
                                        viewModel.resetState()
                                    }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = if (selectedTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Cliente",
                                        color = if (selectedTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedTab == 1) MonarkNavy else Color.Transparent,
                                shadowElevation = if (selectedTab == 1) 3.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable {
                                        selectedTab = 1
                                        viewModel.resetState()
                                    }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (selectedTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Personal (PIN)",
                                        color = if (selectedTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Correo electrónico") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = MonarkNavy) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PasswordTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Contraseña",
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MonarkNavy) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(onClick = {
                                recoveryEmail = email
                                recoverySent = false
                                showForgotDialog = true
                            }) {
                                Text(
                                    text = "¿Olvidaste tu contraseña?",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MonarkRuby,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.loginCustomer(email, password) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy),
                            enabled = authState !is AuthState.Loading && email.isNotBlank() && password.isNotBlank()
                        ) {
                            if (authState is AuthState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Ingresar como Cliente", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onNavigateToRegister,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.5.dp, MonarkGold)
                        ) {
                            Text("¿No tienes cuenta? Regístrate gratis", fontWeight = FontWeight.Bold, color = MonarkNavy)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF9F8F6),
                            border = BorderStroke(1.dp, Color(0xFFEBE6DD)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "💡 Cuentas de prueba rápida para demo:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MonarkNavy,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Camila" to "camila@cliente.bo",
                                        "Valeria" to "valeria@cliente.bo",
                                        "Rodrigo" to "rodrigo@cliente.bo"
                                    ).forEach { (name, mail) ->
                                        FilterChip(
                                            selected = email == mail,
                                            onClick = {
                                                email = mail
                                                password = "1234"
                                            },
                                            label = { Text("$name (1234)", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Personal Tab
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = staffLoginMode == 0,
                                onClick = {
                                    staffLoginMode = 0
                                    viewModel.resetState()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("PIN rápido")
                            }
                            SegmentedButton(
                                selected = staffLoginMode == 1,
                                onClick = {
                                    staffLoginMode = 1
                                    viewModel.resetState()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("Cuenta Supabase")
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (staffLoginMode == 0) {
                            Text(
                                text = "Acceso Rápido en Tienda (PIN)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MonarkNavy
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // 4-digit PIN Indicator
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(4) { idx ->
                                    val filled = idx < pin.length
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (filled) MonarkNavy else Color.Transparent)
                                            .border(
                                                width = 2.dp,
                                                color = if (filled) MonarkGold else MonarkNavy.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                                label = { Text("PIN de 4 dígitos") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MonarkNavy) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { viewModel.loginStaffPin(pin) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(25.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy),
                                enabled = pin.length == 4 && authState !is AuthState.Loading
                            ) {
                                Text("Ingresar con PIN", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "PINs por Subrol de prueba:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                viewModel.staffUsers.forEach { staff ->
                                    val roleLabel = staff.subroles.joinToString("+") { it.label }
                                    AssistChip(
                                        onClick = {
                                            pin = staff.pin
                                            viewModel.loginStaffPin(staff.pin)
                                        },
                                        label = { Text("${staff.pin} · $roleLabel", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Acceso Personal Conectado",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MonarkNavy
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = staffEmail,
                                onValueChange = { staffEmail = it },
                                label = { Text("Correo del personal") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = MonarkNavy) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            PasswordTextField(
                                value = staffPassword,
                                onValueChange = { staffPassword = it },
                                label = "Contraseña",
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MonarkNavy) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { viewModel.loginStaffSupabase(staffEmail, staffPassword) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(25.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MonarkNavy),
                                enabled = staffEmail.isNotBlank() && staffPassword.isNotBlank() && authState !is AuthState.Loading
                            ) {
                                if (authState is AuthState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Text("Ingresar con Supabase", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (authState is AuthState.Error) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (authState as AuthState.Error).message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MonarkRuby.copy(alpha = 0.10f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MonarkRuby.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MonarkRuby, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Por seguridad (RNF-08), la sesión se cierra tras 15 min de inactividad.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonarkRuby,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MonarkNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Recuperar contraseña", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ingresa tu correo registrado para recibir el enlace de recuperación.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = recoveryEmail,
                        onValueChange = { recoveryEmail = it },
                        label = { Text("Correo electrónico") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (recoverySent) {
                        Surface(
                            color = MonarkNavy.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "📩 Si el correo existe en MONARK, recibirás las instrucciones en tu bandeja.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonarkNavy,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    recoveryError?.let { err ->
                        Text(
                            err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSendingRecovery = true
                        recoveryError = null
                        viewModel.sendPasswordReset(recoveryEmail) { res ->
                            isSendingRecovery = false
                            res.onSuccess {
                                recoverySent = true
                            }.onFailure { err ->
                                recoveryError = err.message
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    enabled = recoveryEmail.contains("@") && !isSendingRecovery
                ) { Text(if (isSendingRecovery) "Enviando..." else "Enviar enlace") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Cerrar") }
            }
        )
    }

    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            val role = (authState as AuthState.Success).role
            viewModel.resetState()
            onLoginSuccess(role)
        }
    }
}
