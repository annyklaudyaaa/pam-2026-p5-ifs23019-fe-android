package org.delcom.pam_p5_ifs23019.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.delcom.pam_p5_ifs23019.helper.ConstHelper
import org.delcom.pam_p5_ifs23019.helper.RouteHelper
import org.delcom.pam_p5_ifs23019.ui.components.*
import org.delcom.pam_p5_ifs23019.ui.viewmodels.*

@Composable
fun HomeScreen(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel
) {
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val uiStateTodo by todoViewModel.uiState.collectAsState()

    var isLoading by remember { mutableStateOf(false) }
    var isFreshToken by remember { mutableStateOf(false) }
    var authToken by remember { mutableStateOf<String?>(null) }

    // 1. Inisialisasi awal saat masuk ke halaman Home
    LaunchedEffect(Unit) {
        isLoading = true
        isFreshToken = true
        authViewModel.loadTokenFromPreferences()
    }

    // 2. Fungsi Logout yang aman
    fun onLogout() {
        isLoading = false
        navController.navigate(ConstHelper.RouteNames.AuthLogin.path) {
            popUpTo(0) // Hapus semua history navigasi
        }
    }

    // 3. MONITORING STATE: Di sinilah logika navigasi dan pengambilan data berada
    // Tambahkan uiStateAuth.authRefreshToken sebagai kunci agar perubahan refresh token terpantau
    LaunchedEffect(uiStateAuth.auth, uiStateAuth.authRefreshToken) {
        val currentAuth = uiStateAuth.auth

        when (currentAuth) {
            is AuthUIState.Success -> {
                val dataToken = currentAuth.data
                if (isFreshToken) {
                    // Jika baru buka aplikasi, segarkan token dulu di background
                    authViewModel.refreshToken(dataToken.authToken, dataToken.refreshToken)
                    isFreshToken = false
                } else {
                    // Cek apakah refresh token sudah berhasil
                    when (uiStateAuth.authRefreshToken) {
                        is AuthActionUIState.Success -> {
                            authToken = dataToken.authToken
                            todoViewModel.getTodoStats(dataToken.authToken)
                            isLoading = false
                        }
                        is AuthActionUIState.Error -> {
                            // Jika refresh gagal, baru logout
                            onLogout()
                        }
                        else -> { /* Tunggu proses refresh selesai */ }
                    }
                }
            }
            is AuthUIState.Idle -> {
                // PENTING: Jika tidak ada token (user belum login), arahkan ke Login
                if (!isLoading) return@LaunchedEffect
                onLogout()
            }
            is AuthUIState.Error -> {
                // Jika terjadi error saat load token, arahkan ke Login
                if (!isLoading) return@LaunchedEffect
                onLogout()
            }
            else -> {}
        }
    }

    // Handle logout dari API
    LaunchedEffect(uiStateAuth.authLogout) {
        if (uiStateAuth.authLogout is AuthLogoutUIState.Success) {
            onLogout()
        }
    }

    // UI RENDERING
    if (isLoading || authToken == null) {
        LoadingUI()
    } else {
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            TopAppBarComponent(
                navController = navController,
                title = "Home",
                showBackButton = false,
                customMenuItems = listOf(
                    TopAppBarMenuItem("Profile", Icons.Filled.Person, ConstHelper.RouteNames.Profile.path),
                    TopAppBarMenuItem("Logout", Icons.AutoMirrored.Filled.Logout, onClick = {
                        authViewModel.logout(authToken ?: "")
                    })
                )
            )

            Box(modifier = Modifier.weight(1f)) {
                when (val statsState = uiStateTodo.todoStats) {
                    is TodoStatsUIState.Success -> {
                        HomeUI(
                            total = statsState.total.toInt(),
                            done = statsState.finished.toInt(),
                            pending = statsState.unfinished.toInt()
                        )
                    }
                    is TodoStatsUIState.Loading -> LoadingUI()
                    is TodoStatsUIState.Error -> {
                        // Jika stats gagal, tampilkan pesan tapi jangan logout paksa
                        Text(
                            text = "Gagal memuat statistik",
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> HomeUI()
                }
            }
            BottomNavComponent(navController)
        }
    }
}

@Composable
fun HomeUI(
    total: Int = 0,
    done: Int = 0,
    pending: Int = 0
) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Text(
                text = "📋 My Todos",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatusCard("Total", total.toString(), Icons.AutoMirrored.Filled.List)
            StatusCard("Selesai", done.toString(), Icons.Default.CheckCircle)
            StatusCard("Belum", pending.toString(), Icons.Default.Schedule)
        }
    }
}