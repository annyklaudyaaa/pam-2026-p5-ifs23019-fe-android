package org.delcom.pam_p5_ifs23019.ui.viewmodels

import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.delcom.pam_p5_ifs23019.network.todos.data.*
import org.delcom.pam_p5_ifs23019.network.todos.service.ITodoRepository
import org.delcom.pam_p5_ifs23019.prefs.AuthTokenPref
import javax.inject.Inject

sealed interface AuthUIState {
    data class Success(val data: ResponseAuthLogin) : AuthUIState
    data class Error(val message: String) : AuthUIState
    object Loading : AuthUIState
    object Idle : AuthUIState
}

sealed interface AuthActionUIState {
    data class Success(val message: String) : AuthActionUIState
    data class Error(val message: String) : AuthActionUIState
    object Loading : AuthActionUIState
    object Idle : AuthActionUIState
}

sealed interface AuthLogoutUIState {
    data class Success(val message: String) : AuthLogoutUIState
    data class Error(val message: String) : AuthLogoutUIState
    object Loading : AuthLogoutUIState
    object Idle : AuthLogoutUIState
}

data class UIStateAuth(
    val auth: AuthUIState = AuthUIState.Idle,
    var authRegister: AuthActionUIState = AuthActionUIState.Idle,
    var authLogout: AuthLogoutUIState = AuthLogoutUIState.Idle,
    var authRefreshToken: AuthActionUIState = AuthActionUIState.Idle,
)

@HiltViewModel
@Keep
class AuthViewModel @Inject constructor(
    private val repository: ITodoRepository,
    private val authTokenPref: AuthTokenPref
) : ViewModel() {
    private val _uiState = MutableStateFlow(UIStateAuth())
    val uiState = _uiState.asStateFlow()

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(auth = AuthUIState.Loading) }

            val result = runCatching {
                repository.postLogin(RequestAuthLogin(username, password))
            }.fold(
                onSuccess = { response ->
                    if (response.status == "success" && response.data != null) {
                        authTokenPref.saveAuthToken(response.data.authToken)
                        authTokenPref.saveRefreshToken(response.data.refreshToken)
                        AuthUIState.Success(response.data)
                    } else {
                        AuthUIState.Error(response.message)
                    }
                },
                onFailure = {
                    AuthUIState.Error(it.message ?: "Gagal Login")
                }
            )
            _uiState.update { it.copy(auth = result) }
        }
    }

    fun register(request: RequestAuthRegister) {
        viewModelScope.launch {
            _uiState.update { it.copy(authRegister = AuthActionUIState.Loading) }

            val result = runCatching {
                repository.postRegister(request)
            }.fold(
                onSuccess = { response ->
                    if (response.status == "success") {
                        AuthActionUIState.Success(response.message)
                    } else {
                        AuthActionUIState.Error(response.message)
                    }
                },
                onFailure = {
                    AuthActionUIState.Error(it.message ?: "Gagal Register")
                }
            )
            _uiState.update { it.copy(authRegister = result) }
        }
    }

    fun logout(authToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLogout = AuthLogoutUIState.Loading) }

            val result = runCatching {
                repository.postLogout(RequestAuthLogout(authToken))
            }.fold(
                onSuccess = { response ->
                    authTokenPref.clearAuthToken()
                    authTokenPref.clearRefreshToken()
                    AuthLogoutUIState.Success(response.message)
                },
                onFailure = {
                    authTokenPref.clearAuthToken()
                    authTokenPref.clearRefreshToken()
                    AuthLogoutUIState.Error(it.message ?: "Gagal Logout")
                }
            )
            _uiState.update { it.copy(authLogout = result, auth = AuthUIState.Idle) }
        }
    }

    fun refreshToken(authToken: String, refreshToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authRefreshToken = AuthActionUIState.Loading) }

            val result = runCatching {
                repository.postRefreshToken(RequestAuthRefreshToken(authToken, refreshToken))
            }.fold(
                onSuccess = { response ->
                    if (response.status == "success" && response.data != null) {
                        // 1. Simpan ke database lokal (Preferences)
                        authTokenPref.saveAuthToken(response.data.authToken)
                        authTokenPref.saveRefreshToken(response.data.refreshToken)

                        // 2. PERBAIKAN: Update state 'auth' utama agar UI memakai token baru
                        _uiState.update { it.copy(auth = AuthUIState.Success(response.data)) }

                        AuthActionUIState.Success(response.message)
                    } else {
                        AuthActionUIState.Error(response.message)
                    }
                },
                onFailure = {
                    AuthActionUIState.Error(it.message ?: "Gagal Refresh Token")
                }
            )
            _uiState.update { it.copy(authRefreshToken = result) }
        }
    }

    fun loadTokenFromPreferences() {
        viewModelScope.launch {
            val authToken = authTokenPref.getAuthToken()
            val refreshToken = authTokenPref.getRefreshToken()

            // Jika token ada, anggap login berhasil (Success)
            if (!authToken.isNullOrEmpty() && !refreshToken.isNullOrEmpty()) {
                _uiState.update {
                    it.copy(auth = AuthUIState.Success(ResponseAuthLogin(authToken, refreshToken)))
                }
            } else {
                // Jika kosong, ubah ke Idle agar HomeScreen tahu harus pindah ke Login
                _uiState.update { it.copy(auth = AuthUIState.Idle) }
            }
        }
    }

    fun resetStates() {
        _uiState.update { UIStateAuth() }
    }
}