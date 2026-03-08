package org.delcom.pam_p5_ifs23019.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthViewModel
import org.delcom.pam_p5_ifs23019.ui.viewmodels.ProfileUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoActionUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoViewModel
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(
    navController: NavHostController,
    snackbarHost: SnackbarHostState,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel
) {
    val uiStateTodo by todoViewModel.uiState.collectAsState()
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val authToken = (uiStateAuth.auth as? AuthUIState.Success)?.data?.authToken ?: ""
    val currentProfile = (uiStateTodo.profile as? ProfileUIState.Success)?.data

    var name by remember { mutableStateOf(currentProfile?.name ?: "") }
    var about by remember { mutableStateOf(currentProfile?.about ?: "") }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    val isLoading = uiStateTodo.profileUpdate is TodoActionUIState.Loading

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val inputStream: InputStream? = context.contentResolver.openInputStream(it)
            val file = File(context.cacheDir, "profile_photo.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.copyTo(outputStream)
            inputStream?.close()
            outputStream.close()

            val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
            val multipartBody = MultipartBody.Part.createFormData("file", file.name, requestFile)

            if (authToken.isNotEmpty()) {
                todoViewModel.putUserMePhoto(authToken, multipartBody)
            }
        }
    }

    LaunchedEffect(uiStateTodo.profileUpdate) {
        when (val state = uiStateTodo.profileUpdate) {
            is TodoActionUIState.Success -> {
                coroutineScope.launch { snackbarHost.showSnackbar("Profil berhasil diperbarui!") }
                todoViewModel.resetProfileUpdateState()

                if (newPassword.isNotEmpty()) {
                    authViewModel.logout(authToken)
                    RouteHelper.to(navController, ConstHelper.RouteNames.AuthLogin.path, true)
                } else {
                    todoViewModel.getProfile(authToken)
                    navController.popBackStack()
                }
            }
            is TodoActionUIState.Error -> {
                coroutineScope.launch { snackbarHost.showSnackbar("Gagal: ${state.message}") }
                todoViewModel.resetProfileUpdateState()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Profil", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(paddingValues).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                AsyncImage(
                    model = ToolsHelper.getUserImage(currentProfile?.id ?: "", System.currentTimeMillis().toString()),
                    contentDescription = "Foto Profil",
                    placeholder = painterResource(R.drawable.img_placeholder),
                    error = painterResource(R.drawable.img_placeholder),
                    modifier = Modifier.size(120.dp).clip(CircleShape).border(4.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentScale = ContentScale.Crop
                )

                SmallFloatingActionButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                Text("Informasi Dasar", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(value = about, onValueChange = { about = it }, label = { Text("Tentang Saya") }, modifier = Modifier.fillMaxWidth(), minLines = 3)

                Spacer(modifier = Modifier.height(32.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(24.dp))

                Text("Ubah Password", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    label = { Text("Password Saat Ini") },
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation()
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("Password Baru (Kosongkan jika tidak diubah)") },
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation()
                )

                Spacer(modifier = Modifier.height(40.dp))

                Button(
                    onClick = {
                        if (authToken.isNotEmpty()) {
                            if (newPassword.isNotEmpty() && oldPassword.isEmpty()) {
                                coroutineScope.launch { snackbarHost.showSnackbar("Password saat ini harus diisi!") }
                            } else {
                                todoViewModel.updateProfile(authToken, name, currentProfile?.username ?: "", about)
                                if (newPassword.isNotEmpty()) {
                                    todoViewModel.updatePassword(authToken, oldPassword, newPassword)
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    enabled = !isLoading
                ) {
                    if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    else {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Perubahan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
