package org.delcom.pam_p5_ifs23019.ui.viewmodels

import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MultipartBody
import org.delcom.pam_p5_ifs23019.network.todos.data.*
import org.delcom.pam_p5_ifs23019.network.todos.service.ITodoRepository
import javax.inject.Inject

// --- UI States ---

sealed interface ProfileUIState {
    data class Success(val data: ResponseUserData) : ProfileUIState
    data class Error(val message: String) : ProfileUIState
    object Loading : ProfileUIState
}

sealed interface TodoStatsUIState {
    data class Success(val total: Long, val finished: Long, val unfinished: Long) : TodoStatsUIState
    data class Error(val message: String) : TodoStatsUIState
    object Loading : TodoStatsUIState
}

sealed interface TodosUIState {
    data class Success(
        val data: List<ResponseTodoData>,
        val total: Int,
        val page: Int,
        val perPage: Int,
        val totalPages: Int,
        val isLastPage: Boolean
    ) : TodosUIState
    data class Error(val message: String) : TodosUIState
    object Loading : TodosUIState
}

sealed interface TodoUIState {
    data class Success(val data: ResponseTodoData) : TodoUIState
    data class Error(val message: String) : TodoUIState
    object Loading : TodoUIState
}

sealed interface TodoActionUIState {
    data class Success(val message: String) : TodoActionUIState
    data class Error(val message: String) : TodoActionUIState
    object Loading : TodoActionUIState
    object Idle : TodoActionUIState
}

data class UIStateTodo(
    val profile: ProfileUIState = ProfileUIState.Loading,
    val todoStats: TodoStatsUIState = TodoStatsUIState.Loading, // Untuk Home Screen
    val todos: TodosUIState = TodosUIState.Loading,
    var todo: TodoUIState = TodoUIState.Loading,
    var todoAdd: TodoActionUIState = TodoActionUIState.Idle,
    var todoChange: TodoActionUIState = TodoActionUIState.Idle,
    var todoDelete: TodoActionUIState = TodoActionUIState.Idle,
    var todoChangeCover: TodoActionUIState = TodoActionUIState.Idle,
    var profileUpdate: TodoActionUIState = TodoActionUIState.Idle
)

@HiltViewModel
@Keep
class TodoViewModel @Inject constructor(
    private val repository: ITodoRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UIStateTodo())
    val uiState = _uiState.asStateFlow()

    private var currentSearch: String? = null
    private var currentIsDone: Boolean? = null
    private var currentUrgency: String? = null

    // ----------------------------------
    // Profile & Stats
    // ----------------------------------

    // 1. Perbaiki getProfile
    fun getProfile(authToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(profile = ProfileUIState.Loading) }
            // TAMBAHKAN "Bearer "
            val result = runCatching { repository.getUserMe("Bearer $authToken") }.fold(
                onSuccess = {
                    if (it.status == "success") ProfileUIState.Success(it.data!!.user)
                    else ProfileUIState.Error(it.message)
                },
                onFailure = { ProfileUIState.Error(it.message ?: "Gagal memuat profil") }
            )
            _uiState.update { it.copy(profile = result) }
        }
    }

    // Fungsi Statistik untuk Dashboard Home
    fun getTodoStats(authToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(todoStats = TodoStatsUIState.Loading) }
            val result = runCatching { repository.getTodoStats(authToken) }.fold(
                onSuccess = {
                    if (it.status == "success" && it.data != null) {
                        TodoStatsUIState.Success(it.data.total, it.data.finished, it.data.unfinished)
                    } else {
                        TodoStatsUIState.Error(it.message)
                    }
                },
                onFailure = { TodoStatsUIState.Error(it.message ?: "Gagal memuat statistik") }
            )
            _uiState.update { it.copy(todoStats = result) }
        }
    }

    // 2. Perbaiki updateProfile
    fun updateProfile(authToken: String, name: String, username: String, about: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(profileUpdate = TodoActionUIState.Loading) }
            val result = runCatching {
                // TAMBAHKAN "Bearer "
                repository.putUserMe("Bearer $authToken", RequestUserChange(name, username, about))
            }.fold(
                onSuccess = { TodoActionUIState.Success(it.message) },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal update profil") }
            )
            _uiState.update { it.copy(profileUpdate = result) }
        }
    }

    // 3. Perbaiki updatePassword
    fun updatePassword(authToken: String, passwordLama: String, passwordBaru: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(profileUpdate = TodoActionUIState.Loading) }
            val result = runCatching {
                repository.putUserMePassword(
                    "Bearer $authToken",
                    RequestUserChangePassword(newPassword = passwordBaru, password = passwordLama)
                )
            }.fold(
                onSuccess = { TodoActionUIState.Success("Password berhasil diperbarui!") },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal") }
            )
            _uiState.update { it.copy(profileUpdate = result) }
        }
    }

    // 4. Perbaiki putUserMePhoto (Penyebab error 401 upload fotomu tadi)
    fun putUserMePhoto(authToken: String, file: MultipartBody.Part) {
        viewModelScope.launch {
            _uiState.update { it.copy(profileUpdate = TodoActionUIState.Loading) }
            val result = runCatching {
                // TAMBAHKAN "Bearer "
                repository.putUserMePhoto("Bearer $authToken", file)
            }.fold(
                onSuccess = {
                    getProfile(authToken)
                    TodoActionUIState.Success(it.message)
                },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal upload foto") }
            )
            _uiState.update { it.copy(profileUpdate = result) }
        }
    }

    // ----------------------------------
    // Todos List & Pagination
    // ----------------------------------

    fun getAllTodos(
        authToken: String,
        search: String? = null,
        isDone: Boolean? = null,
        urgency: String? = null,
        isRefresh: Boolean = false
    ) {
        if (isRefresh) {
            currentSearch = search
            currentIsDone = isDone
            currentUrgency = urgency
        }

        viewModelScope.launch {
            if (isRefresh) _uiState.update { it.copy(todos = TodosUIState.Loading) }

            val currentState = _uiState.value
            val currentPage = if (isRefresh) 1 else {
                (currentState.todos as? TodosUIState.Success)?.page?.plus(1) ?: 1
            }

            val result = runCatching {
                repository.getTodos(authToken, currentSearch, currentPage, 10, currentIsDone, currentUrgency)
            }.fold(
                onSuccess = { response ->
                    if (response.status == "success") {
                        val newData = response.data!!
                        val currentList = if (isRefresh) emptyList() else {
                            (currentState.todos as? TodosUIState.Success)?.data ?: emptyList()
                        }
                        TodosUIState.Success(
                            data = currentList + newData.todos,
                            total = newData.total,
                            page = newData.page,
                            perPage = newData.perPage,
                            totalPages = newData.totalPages,
                            isLastPage = newData.isLastPage
                        )
                    } else TodosUIState.Error(response.message)
                },
                onFailure = { TodosUIState.Error(it.message ?: "Unknown error") }
            )
            _uiState.update { it.copy(todos = result) }
        }
    }

    fun loadNextPage(authToken: String) {
        val currentState = uiState.value.todos
        if (currentState is TodosUIState.Success && !currentState.isLastPage) {
            getAllTodos(authToken, isRefresh = false)
        }
    }

    // ----------------------------------
    // Todo CRUD
    // ----------------------------------

    fun postTodo(
        authToken: String,
        title: String,
        description: String,
        urgency: String,
        coverFile: MultipartBody.Part?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(todoAdd = TodoActionUIState.Loading) }

            // 1. Buat Todo-nya dulu
            val createResult = runCatching {
                repository.postTodo(authToken, RequestTodo(title, description, false, urgency))
            }

            createResult.onSuccess { response ->
                if (response.status == "success") {
                    val newId = response.data?.todoId

                    // 2. Jika ada file, upload menggunakan ID baru
                    if (coverFile != null && newId != null) {
                        repository.putTodoCover(authToken, newId, coverFile)
                    }
                    _uiState.update { it.copy(todoAdd = TodoActionUIState.Success(response.message)) }
                } else {
                    _uiState.update { it.copy(todoAdd = TodoActionUIState.Error(response.message)) }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(todoAdd = TodoActionUIState.Error(e.message ?: "Gagal menyimpan")) }
            }
        }
    }

    fun getTodoById(authToken: String, todoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(todo = TodoUIState.Loading) }
            val result = runCatching { repository.getTodoById(authToken, todoId) }.fold(
                onSuccess = {
                    if (it.status == "success") TodoUIState.Success(it.data!!.todo)
                    else TodoUIState.Error(it.message)
                },
                onFailure = { TodoUIState.Error(it.message ?: "Unknown error") }
            )
            _uiState.update { it.copy(todo = result) }
        }
    }

    fun putTodo(authToken: String, todoId: String, title: String, description: String, isDone: Boolean, urgency: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(todoChange = TodoActionUIState.Loading) }
            val result = runCatching {
                repository.putTodo(authToken, todoId, RequestTodo(title, description, isDone, urgency))
            }.fold(
                onSuccess = { TodoActionUIState.Success(it.message) },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal update") }
            )
            _uiState.update { it.copy(todoChange = result) }
        }
    }

    fun putTodoCover(authToken: String, todoId: String, file: MultipartBody.Part) {
        viewModelScope.launch {
            _uiState.update { it.copy(todoChangeCover = TodoActionUIState.Loading) }
            val result = runCatching { repository.putTodoCover(authToken, todoId, file) }.fold(
                onSuccess = { TodoActionUIState.Success(it.message) },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal ganti cover") }
            )
            _uiState.update { it.copy(todoChangeCover = result) }
        }
    }

    fun deleteTodo(authToken: String, todoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(todoDelete = TodoActionUIState.Loading) }
            val result = runCatching { repository.deleteTodo(authToken, todoId) }.fold(
                onSuccess = { TodoActionUIState.Success(it.message) },
                onFailure = { TodoActionUIState.Error(it.message ?: "Gagal hapus") }
            )
            _uiState.update { it.copy(todoDelete = result) }
        }
    }

    // ----------------------------------
    // Resets
    // ----------------------------------
    fun resetTodoAddState() = _uiState.update { it.copy(todoAdd = TodoActionUIState.Idle) }
    fun resetTodoChangeState() = _uiState.update { it.copy(todoChange = TodoActionUIState.Idle) }
    fun resetTodoDeleteState() = _uiState.update { it.copy(todoDelete = TodoActionUIState.Idle) }
    fun resetTodoChangeCoverState() = _uiState.update { it.copy(todoChangeCover = TodoActionUIState.Idle) }
    fun resetProfileUpdateState() = _uiState.update { it.copy(profileUpdate = TodoActionUIState.Idle) }
}
