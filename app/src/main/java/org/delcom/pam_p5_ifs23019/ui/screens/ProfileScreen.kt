package org.delcom.pam_p5_ifs23019.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.delcom.pam_p5_ifs23019.R
import org.delcom.pam_p5_ifs23019.helper.ConstHelper
import org.delcom.pam_p5_ifs23019.helper.RouteHelper
import org.delcom.pam_p5_ifs23019.helper.ToolsHelper
import org.delcom.pam_p5_ifs23019.network.todos.data.ResponseUserData
import org.delcom.pam_p5_ifs23019.ui.components.BottomNavComponent
import org.delcom.pam_p5_ifs23019.ui.components.LoadingUI
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarComponent
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarMenuItem
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthLogoutUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthViewModel
import org.delcom.pam_p5_ifs23019.ui.viewmodels.ProfileUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoActionUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoViewModel
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

@Composable
fun ProfileScreen(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel
) {
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val uiStateTodo by todoViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var profile by remember { mutableStateOf<ResponseUserData?>(null) }
    var authToken by remember { mutableStateOf<String?>(null) }

    // 1. Initial Load: Ambil Token & Data Profile
    LaunchedEffect(Unit) {
        if (uiStateAuth.auth is AuthUIState.Success) {
            authToken = (uiStateAuth.auth as AuthUIState.Success).data.authToken
            todoViewModel.getProfile(authToken!!)
        } else {
            RouteHelper.to(navController, ConstHelper.RouteNames.AuthLogin.path, true)
        }
    }

    // 2. Sync State Profile dari ViewModel
    LaunchedEffect(uiStateTodo.profile) {
        when (val state = uiStateTodo.profile) {
            is ProfileUIState.Success -> {
                profile = state.data
            }
            is ProfileUIState.Error -> {
                // JIKA ERROR (Password baru bikin token lama mati), LEMPAR KE LOGIN
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Sesi berakhir, silakan login kembali")
                }
                RouteHelper.to(navController, ConstHelper.RouteNames.AuthLogin.path, true)
            }
            else -> {}
        }
    }

    // 3. Handle Logout
    LaunchedEffect(uiStateAuth.authLogout) {
        if (uiStateAuth.authLogout is AuthLogoutUIState.Success) {
            RouteHelper.to(navController, ConstHelper.RouteNames.AuthLogin.path, true)
        }
    }

    // 4. Handle Notifikasi Sukses/Gagal Upload Foto
    LaunchedEffect(uiStateTodo.profileUpdate) {
        if (uiStateTodo.profileUpdate is TodoActionUIState.Success) {
            coroutineScope.launch { snackbarHostState.showSnackbar("Berhasil diperbarui!") }
            todoViewModel.resetProfileUpdateState()
        } else if (uiStateTodo.profileUpdate is TodoActionUIState.Error) {
            val err = (uiStateTodo.profileUpdate as TodoActionUIState.Error).message
            coroutineScope.launch { snackbarHostState.showSnackbar("Gagal: $err") }
            todoViewModel.resetProfileUpdateState()
        }
    }

    // --- LAUNCHER GALERI HP ---
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Proses mengubah gambar dari galeri menjadi file Multipart
            val inputStream: InputStream? = context.contentResolver.openInputStream(it)
            val file = File(context.cacheDir, "profile_photo.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.copyTo(outputStream)
            inputStream?.close()
            outputStream.close()

            val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
            val multipartBody = MultipartBody.Part.createFormData("file", file.name, requestFile)

            // Kirim ke server!
            authToken?.let { token ->
                todoViewModel.putUserMePhoto(token, multipartBody)
            }
        }
    }

    // Loading State
    if (uiStateTodo.profile is ProfileUIState.Loading || profile == null) {
        LoadingUI()
        return
    }

    val menuItems = listOf(
        TopAppBarMenuItem(
            text = "Logout",
            icon = Icons.AutoMirrored.Filled.Logout,
            onClick = { authToken?.let { authViewModel.logout(it) } }
        )
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { BottomNavComponent(navController = navController) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
        ) {
            TopAppBarComponent(
                navController = navController,
                title = "Profil Saya",
                showBackButton = false,
                customMenuItems = menuItems
            )

            Box(modifier = Modifier.weight(1f)) {
                ProfileUI(
                    profile = profile!!,
                    onEditClick = { navController.navigate("profile_edit") },
                    onPhotoEditClick = {
                        // BUKA GALERI SAAT TOMBOL PENSIL DITEKAN!
                        galleryLauncher.launch("image/*")
                    }
                )
            }
        }
    }
}

@Composable
fun ProfileUI(
    profile: ResponseUserData,
    onEditClick: () -> Unit,
    onPhotoEditClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Foto Profil
        Box(contentAlignment = Alignment.BottomEnd) {
            AsyncImage(
                // Gunakan endpoint /images/users/ disertai ID user kamu
                model = "${ConstHelper.BASE_URL}images/users/${profile.id}?t=${System.currentTimeMillis()}",
                contentDescription = "Foto Profil",
                placeholder = painterResource(R.drawable.img_placeholder),
                error = painterResource(R.drawable.img_placeholder),
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .border(4.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentScale = ContentScale.Crop
            )

            // Tombol Edit Foto Kecil
            SmallFloatingActionButton(
                onClick = onPhotoEditClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Ubah Foto", modifier = Modifier.size(18.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(text = profile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(text = "@${profile.username}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)

        Spacer(modifier = Modifier.height(32.dp))

        // Card Info "Tentang Saya"
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Tentang Saya", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = profile.about ?: "Belum ada informasi tambahan.",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = onEditClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.Edit, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Edit Profil & Password")
        }
    }
}