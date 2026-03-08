package org.delcom.pam_p5_ifs23019.ui.screens.todos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import org.delcom.pam_p5_ifs23019.helper.AlertHelper
import org.delcom.pam_p5_ifs23019.helper.AlertState
import org.delcom.pam_p5_ifs23019.helper.AlertType
import org.delcom.pam_p5_ifs23019.helper.ConstHelper
import org.delcom.pam_p5_ifs23019.helper.RouteHelper
import org.delcom.pam_p5_ifs23019.helper.SuspendHelper
import org.delcom.pam_p5_ifs23019.helper.SuspendHelper.SnackBarType
import org.delcom.pam_p5_ifs23019.helper.ToolsHelper
import org.delcom.pam_p5_ifs23019.network.todos.data.ResponseTodoData
import org.delcom.pam_p5_ifs23019.ui.components.BottomNavComponent
import org.delcom.pam_p5_ifs23019.ui.components.LoadingUI
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarComponent
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthViewModel
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoActionUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoViewModel

@Composable
fun TodosAddScreen(
    navController: NavHostController,
    snackbarHost: SnackbarHostState,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel
) {
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val uiStateTodo by todoViewModel.uiState.collectAsState()

    var isLoading by remember { mutableStateOf(false) }
    var tmpTodo by remember { mutableStateOf<ResponseTodoData?>(null) }
    val authToken = remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    var coverUri by remember { mutableStateOf<Uri?>(null) }

    // Launcher untuk memilih gambar dari galeri
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        coverUri = uri
    }

    LaunchedEffect(Unit) {
        // Cek login, jika tidak ada auth maka lempar ke Home/Login
        if(uiStateAuth.auth !is AuthUIState.Success){
            RouteHelper.to(navController, ConstHelper.RouteNames.Home.path, true)
            return@LaunchedEffect
        }

        authToken.value = (uiStateAuth.auth as AuthUIState.Success).data.authToken
        // Pastikan state awal adalah Idle
        todoViewModel.resetTodoAddState()
    }

    // Fungsi untuk memicu proses simpan
    fun onSave(title: String, description: String, urgency: String) {
        if(authToken.value == null) return

        isLoading = true
        tmpTodo = ResponseTodoData(title = title, description = description, urgency = urgency)

        // Ubah Uri menjadi MultipartBody.Part (file)
        val filePart = coverUri?.let { uri ->
            ToolsHelper.uriToMultipart(context, uri, "cover")
        }

        todoViewModel.postTodo(
            authToken = authToken.value!!,
            title = title,
            description = description,
            urgency = urgency,
            coverFile = filePart
        )
    }

    // Listener untuk perubahan status simpan di ViewModel
    LaunchedEffect(uiStateTodo.todoAdd) {
        when (val state = uiStateTodo.todoAdd) {
            is TodoActionUIState.Success -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.SUCCESS, state.message)
                todoViewModel.resetTodoAddState() // Penting: Reset state agar tidak terpanggil berulang
                isLoading = false
                RouteHelper.to(navController, ConstHelper.RouteNames.Todos.path, true)
            }
            is TodoActionUIState.Error -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.ERROR, state.message)
                todoViewModel.resetTodoAddState() // Reset agar user bisa mencoba lagi
                isLoading = false
            }
            else -> {}
        }
    }

    if (isLoading) {
        LoadingUI()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBarComponent(
            navController = navController,
            title = "Tambah Todo",
            showBackButton = true,
        )
        Box(modifier = Modifier.weight(1f)) {
            TodosAddUI(
                tmpTodo = tmpTodo,
                coverUri = coverUri,
                onChangeCover = { galleryLauncher.launch("image/*") },
                onSave = ::onSave
            )
        }
        BottomNavComponent(navController = navController)
    }
}

@Composable
fun TodosAddUI(
    tmpTodo: ResponseTodoData?,
    coverUri: Uri?,
    onChangeCover: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val alertState = remember { mutableStateOf(AlertState()) }

    var dataTitle by remember { mutableStateOf(tmpTodo?.title ?: "") }
    var dataDescription by remember { mutableStateOf(tmpTodo?.description ?: "") }
    val urgencyOptions = listOf("Low", "Medium", "High")
    var dataUrgency by remember { mutableStateOf(tmpTodo?.urgency ?: "Low") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Cover Image (Opsional)",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.titleMedium
        )

        // Kotak Upload Gambar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF0F0F0))
                .clickable { onChangeCover() },
            contentAlignment = Alignment.Center
        ) {
            if (coverUri != null) {
                AsyncImage(
                    model = coverUri,
                    contentDescription = "Cover Todo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Ketuk untuk memilih cover", color = Color.Gray)
                }
            }
        }

        // Field Judul
        OutlinedTextField(
            value = dataTitle,
            onValueChange = { dataTitle = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
        )

        // Field Deskripsi
        OutlinedTextField(
            value = dataDescription,
            onValueChange = { dataDescription = it },
            label = { Text("Description") },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            maxLines = 5
        )

        Text(
            text = "Tingkat Urgensi",
            style = MaterialTheme.typography.titleMedium
        )

        // Radio Button Urgensi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            urgencyOptions.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = (option == dataUrgency),
                        onClick = { dataUrgency = option }
                    )
                    Text(
                        text = option,
                        color = when(option) {
                            "High" -> Color.Red
                            "Medium" -> Color(0xFFFFA500)
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    // Tombol Simpan (FAB)
    Box(modifier = Modifier.fillMaxSize()) {
        FloatingActionButton(
            onClick = {
                if(dataTitle.isEmpty() || dataDescription.isEmpty()) {
                    AlertHelper.show(alertState, AlertType.ERROR, "Semua field harus diisi!")
                    return@FloatingActionButton
                }
                onSave(dataTitle, dataDescription, dataUrgency)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Default.Save, contentDescription = "Simpan")
        }
    }

    // Alert Dialog untuk validasi
    if (alertState.value.isVisible) {
        AlertDialog(
            onDismissRequest = { AlertHelper.dismiss(alertState) },
            title = { Text(alertState.value.type.title) },
            text = { Text(alertState.value.message) },
            confirmButton = {
                TextButton(onClick = { AlertHelper.dismiss(alertState) }) {
                    Text("OK")
                }
            }
        )
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Composable
fun PreviewTodosAddUI() {
//    DelcomTheme {
//        TodosAddUI(
//            todos = DummyData.getTodosAddData(),
//            onOpen = {}
//        )
//    }
}
