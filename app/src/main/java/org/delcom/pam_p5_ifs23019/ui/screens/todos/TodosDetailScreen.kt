package org.delcom.pam_p5_ifs23019.ui.screens.todos

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import org.delcom.pam_p5_ifs23019.R
import org.delcom.pam_p5_ifs23019.helper.*
import org.delcom.pam_p5_ifs23019.helper.SuspendHelper.SnackBarType
import org.delcom.pam_p5_ifs23019.network.todos.data.ResponseTodoData
import org.delcom.pam_p5_ifs23019.ui.components.*
import org.delcom.pam_p5_ifs23019.ui.theme.DelcomTheme
import org.delcom.pam_p5_ifs23019.ui.viewmodels.*

@Composable
fun TodosDetailScreen(
    navController: NavHostController,
    snackbarHost: SnackbarHostState,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel,
    todoId: String
) {
    val uiStateTodo by todoViewModel.uiState.collectAsState()
    val uiStateAuth by authViewModel.uiState.collectAsState()

    var isLoading by remember { mutableStateOf(false) }
    var isConfirmDelete by remember { mutableStateOf(false) }
    var todo by remember { mutableStateOf<ResponseTodoData?>(null) }
    val authToken = remember { mutableStateOf<String?>(null) }

    // 1. Initial Load Data
    LaunchedEffect(Unit) {
        if (uiStateAuth.auth !is AuthUIState.Success) {
            RouteHelper.to(navController, ConstHelper.RouteNames.Home.path, true)
            return@LaunchedEffect
        }
        authToken.value = (uiStateAuth.auth as AuthUIState.Success).data.authToken

        // Reset action states dan ambil data
        todoViewModel.getTodoById(authToken.value!!, todoId)
    }

    // 2. Sync UI State dengan Data Todo
    LaunchedEffect(uiStateTodo.todo) {
        when (val state = uiStateTodo.todo) {
            is TodoUIState.Loading -> isLoading = true
            is TodoUIState.Success -> {
                todo = state.data
                isLoading = false
            }
            is TodoUIState.Error -> {
                isLoading = false
                RouteHelper.back(navController)
            }
            else -> {}
        }
    }

    // 3. Handle Delete Action
    fun onDelete() {
        if (authToken.value == null) return
        isLoading = true
        todoViewModel.deleteTodo(authToken.value!!, todoId)
    }

    LaunchedEffect(uiStateTodo.todoDelete) {
        when (val state = uiStateTodo.todoDelete) {
            is TodoActionUIState.Success -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.SUCCESS, state.message)
                RouteHelper.to(navController, ConstHelper.RouteNames.Todos.path, true)
                isLoading = false
            }
            is TodoActionUIState.Error -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.ERROR, state.message)
                isLoading = false
            }
            else -> {}
        }
    }

    // 4. Handle Change Cover Action
    fun onChangeCover(context: Context, fileUri: Uri) {
        if (authToken.value == null) return
        isLoading = true
        // Gunakan key "cover" agar sinkron dengan Backend
        val filePart = ToolsHelper.uriToMultipart(context, fileUri, "cover")
        todoViewModel.putTodoCover(authToken.value!!, todoId, filePart)
    }

    LaunchedEffect(uiStateTodo.todoChangeCover) {
        when (val state = uiStateTodo.todoChangeCover) {
            is TodoActionUIState.Success -> {
                // Update timestamp agar AsyncImage me-refresh gambar baru
                todo = todo?.copy(updatedAt = System.currentTimeMillis().toString())
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.SUCCESS, state.message)
                isLoading = false
            }
            is TodoActionUIState.Error -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.ERROR, state.message)
                isLoading = false
            }
            else -> {}
        }
    }

    if (isLoading || todo == null) {
        LoadingUI()
        return
    }

    val detailMenuItems = listOf(
        TopAppBarMenuItem(
            text = "Ubah Data",
            icon = Icons.Filled.Edit,
            onClick = {
                RouteHelper.to(navController, ConstHelper.RouteNames.TodosEdit.path.replace("{todoId}", todoId))
            }
        ),
        TopAppBarMenuItem(
            text = "Hapus Data",
            icon = Icons.Filled.Delete,
            onClick = { isConfirmDelete = true }
        ),
    )

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        TopAppBarComponent(
            navController = navController,
            title = "Detail Todo",
            showBackButton = true,
            customMenuItems = detailMenuItems
        )
        Box(modifier = Modifier.weight(1f)) {
            TodosDetailUI(todo = todo!!, onChangeCover = ::onChangeCover)

            BottomDialog(
                type = BottomDialogType.ERROR,
                show = isConfirmDelete,
                onDismiss = { isConfirmDelete = false },
                title = "Hapus Todo?",
                message = "Data yang dihapus tidak dapat dikembalikan.",
                confirmText = "Hapus",
                onConfirm = {
                    isConfirmDelete = false
                    onDelete()
                },
                destructiveAction = true
            )
        }
        BottomNavComponent(navController = navController)
    }
}

@Composable
fun TodosDetailUI(
    todo: ResponseTodoData,
    onChangeCover: (context: Context, file: Uri) -> Unit,
) {
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> selectedImageUri = uri }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            // Image Section
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = selectedImageUri ?: ToolsHelper.getTodoImage(todo.id, todo.updatedAt),
                    contentDescription = "Cover",
                    placeholder = painterResource(R.drawable.img_placeholder),
                    error = painterResource(R.drawable.img_placeholder),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (selectedImageUri == null) "Ketuk untuk mengubah cover" else "Gambar terpilih",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (selectedImageUri != null) {
                Button(
                    onClick = {
                        onChangeCover(context, selectedImageUri!!)
                        selectedImageUri = null // Reset setelah upload
                    },
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth(0.5f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Simpan Cover")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Info Section
        Text(text = todo.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Spacer(modifier = Modifier.height(8.dp))

        // Badges (Status & Urgency)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Status Badge
            Surface(
                color = if (todo.isDone) Color(0xFFC8E6C9) else Color(0xFFFFCCBC),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (todo.isDone) "Selesai" else "Proses",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Urgency Badge
            val (bgColor, txtColor) = when(todo.urgency) {
                "High" -> Color(0xFFEF5350) to Color.White
                "Medium" -> Color(0xFFFFB74D) to Color.Black
                else -> Color(0xFF81C784) to Color.Black
            }
            Surface(color = bgColor, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = "Prioritas: ${todo.urgency}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = txtColor
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Description Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Text(
                text = todo.description,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Composable
fun PreviewTodosDetailUI() {
    DelcomTheme {
//        TodosDetailUI(
//            todo = DummyData.getTodosData()[0]
//        )
    }
}
