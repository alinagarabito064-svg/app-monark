package com.monark.app.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.monark.app.data.model.Role
import com.monark.app.data.repository.MonarkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MonarkRepository.getInstance(application)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    val staffUsers = repo.state.value.users

    fun loginCustomer(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val res = repo.loginCustomer(email, password)
            _authState.value = res.fold(
                onSuccess = { AuthState.Success(Role.CLIENTE) },
                onFailure = { AuthState.Error(it.message ?: "Error al iniciar sesión") }
            )
        }
    }

    fun loginStaffPin(pin: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val res = repo.loginStaffByPin(pin)
            if (res.isSuccess) {
                repo.syncWithSupabase()
            }
            _authState.value = res.fold(
                onSuccess = { user -> AuthState.Success(user.role) },
                onFailure = { AuthState.Error(it.message ?: "PIN incorrecto") }
            )
        }
    }

    fun loginStaffSupabase(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val res = repo.loginStaffSupabase(email, password)
            _authState.value = res.fold(
                onSuccess = { user -> AuthState.Success(user.role) },
                onFailure = { AuthState.Error(it.message ?: "Error al autenticar personal") }
            )
        }
    }

    fun registerCustomer(
        name: String = "",
        ciNit: String = "",
        email: String,
        phone: String = "",
        birthDate: String = "",
        password: String,
        avatarUrl: String? = null
    ) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val res = repo.registerCustomer(
                name = name,
                email = email,
                phone = phone,
                birthDate = birthDate,
                password = password,
                ciNit = ciNit,
                avatarUrl = avatarUrl
            )
            _authState.value = res.fold(
                onSuccess = { AuthState.Success(Role.CLIENTE) },
                onFailure = { AuthState.Error(it.message ?: "Error al registrarse") }
            )
        }
    }

    fun sendPasswordReset(email: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.sendPasswordReset(email))
        }
    }

    fun resetState() {
        _authState.value = AuthState.Idle
    }
}

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val role: Role) : AuthState()
    data class Error(val message: String) : AuthState()
}
