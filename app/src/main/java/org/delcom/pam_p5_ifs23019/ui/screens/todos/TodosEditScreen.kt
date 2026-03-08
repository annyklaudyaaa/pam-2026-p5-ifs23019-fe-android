package org.delcom.pam_p5_ifs23019.ui.screens.todos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.delcom.pam_p5_ifs23019.helper.*
import org.delcom.pam_p5_ifs23019.helper.SuspendHelper.SnackBarType
import org.delcom.pam_p5_ifs23019.network.todos.data.ResponseTodoData
import org.delcom.pam_p5_ifs23019.ui.components.BottomNavComponent
import org.delcom.pam_p5_ifs23019.ui.components.LoadingUI
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarComponent
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.AuthViewModel
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoActionUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoUIState
import org.delcom.pam_p5_ifs23019.ui.viewmodels.TodoViewModel

@Composable
fun TodosEditScreen(
    navController: NavHostController,
    snackbarHost: SnackbarHostState,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel,
    todoId: String
) {
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val uiStateTodo by todoViewModel.uiState.collectAsState()

    var isLoading by remember { mutableStateOf(false) }
    var todo by remember { mutableStateOf<ResponseTodoData?>(null) }
    val authToken = remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if(uiStateAuth.auth !is AuthUIState.Success){
            RouteHelper.to(navController, ConstHelper.RouteNames.Home.path, true)
            return@LaunchedEffect
        }
        authToken.value = (uiStateAuth.auth as AuthUIState.Success).data.authToken

        // Load data awal
        todoViewModel.getTodoById(authToken.value!!, todoId)
    }

    // Sync data dari ViewModel ke State lokal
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

    fun onSave(title: String, description: String, isDone: Boolean, urgency: String) {
        if (authToken.value == null) return
        isLoading = true
        todoViewModel.putTodo(
            authToken = authToken.value!!,
            todoId = todoId,
            title = title,
            description = description,
            isDone = isDone,
            urgency = urgency
        )
    }

    LaunchedEffect(uiStateTodo.todoChange) {
        when (val state = uiStateTodo.todoChange) {
            is TodoActionUIState.Success -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.SUCCESS, state.message)
                todoViewModel.resetTodoChangeState()
                isLoading = false
                // Kembali ke halaman detail setelah sukses
                RouteHelper.back(navController)
            }
            is TodoActionUIState.Error -> {
                SuspendHelper.showSnackBar(snackbarHost, SnackBarType.ERROR, state.message)
                todoViewModel.resetTodoChangeState()
                isLoading = false
            }
            else -> {}
        }
    }

    if (isLoading || todo == null) {
        LoadingUI()
        return
    }

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        TopAppBarComponent(navController = navController, title = "Ubah Todo", showBackButton = true)
        Box(modifier = Modifier.weight(1f)) {
            TodosEditUI(todo = todo!!, onSave = ::onSave)
        }
        BottomNavComponent(navController = navController)
    }
}

@Composable
fun TodosEditUI(
    todo: ResponseTodoData,
    onSave: (String, String, Boolean, String) -> Unit
) {
    val alertState = remember { mutableStateOf(AlertState()) }
    var dataTitle by remember { mutableStateOf(todo.title) }
    var dataDescription by remember { mutableStateOf(todo.description) }
    var dataIsDone by remember { mutableStateOf(todo.isDone) }
    var dataUrgency by remember { mutableStateOf(todo.urgency) }

    val urgencyOptions = listOf("Low", "Medium", "High")

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Judul
        OutlinedTextField(
            value = dataTitle,
            onValueChange = { dataTitle = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
        )

        // Status Selesai
        Text(text = "Status Pekerjaan", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = dataIsDone, onClick = { dataIsDone = true })
            Text("Selesai")
            Spacer(modifier = Modifier.width(16.dp))
            RadioButton(selected = !dataIsDone, onClick = { dataIsDone = false })
            Text("Belum Selesai")
        }

        // Urgency
        Text(text = "Tingkat Urgensi", style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            urgencyOptions.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = (option == dataUrgency), onClick = { dataUrgency = option })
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

        // Deskripsi
        OutlinedTextField(
            value = dataDescription,
            onValueChange = { dataDescription = it },
            label = { Text("Deskripsi") },
            modifier = Modifier.fillMaxWidth().height(150.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            maxLines = 10
        )

        Spacer(modifier = Modifier.height(80.dp))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FloatingActionButton(
            onClick = {
                if (dataTitle.isEmpty() || dataDescription.isEmpty()) {
                    AlertHelper.show(alertState, AlertType.ERROR, "Semua data harus diisi!")
                    return@FloatingActionButton
                }
                onSave(dataTitle, dataDescription, dataIsDone, dataUrgency)
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Default.Save, contentDescription = "Simpan")
        }
    }

    // Alert Dialog
    if (alertState.value.isVisible) {
        AlertDialog(
            onDismissRequest = { AlertHelper.dismiss(alertState) },
            title = { Text(alertState.value.type.title) },
            text = { Text(alertState.value.message) },
            confirmButton = {
                TextButton(onClick = { AlertHelper.dismiss(alertState) }) { Text("OK") }
            }
        )
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Composable
fun PreviewTodosEditUI() {
}
