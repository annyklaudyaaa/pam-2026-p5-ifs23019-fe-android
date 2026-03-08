package org.delcom.pam_p5_ifs23019.ui.screens.todos

import android.annotation.SuppressLint
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.LowPriority
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import org.delcom.pam_p5_ifs23019.R
import org.delcom.pam_p5_ifs23019.helper.ConstHelper
import org.delcom.pam_p5_ifs23019.helper.RouteHelper
import org.delcom.pam_p5_ifs23019.helper.ToolsHelper
import org.delcom.pam_p5_ifs23019.network.todos.data.ResponseTodoData
import org.delcom.pam_p5_ifs23019.ui.components.BottomNavComponent
import org.delcom.pam_p5_ifs23019.ui.components.LoadingUI
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarComponent
import org.delcom.pam_p5_ifs23019.ui.components.TopAppBarMenuItem
import org.delcom.pam_p5_ifs23019.ui.viewmodels.*

@SuppressLint("UnrememberedMutableState")
@Composable
fun TodosScreen(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    todoViewModel: TodoViewModel
) {
    val uiStateAuth by authViewModel.uiState.collectAsState()
    val uiStateTodo by todoViewModel.uiState.collectAsState()

    var searchQuery by remember { mutableStateOf(TextFieldValue("")) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Semua", "Selesai", "Belum")

    // --- FITUR BARU: STATE FILTER URGENSI ---
    var selectedUrgency by remember { mutableStateOf<String?>(null) }
    val urgencyOptions = listOf("High", "Medium", "Low")

    val listState = rememberLazyListState()
    val authToken = (uiStateAuth.auth as? AuthUIState.Success)?.data?.authToken

    // --- FUNGSI FETCH DATA (Mendukung Filter Urgensi) ---
    fun fetchTodosData(isRefresh: Boolean = true) {
        if (authToken == null) return

        val filterIsDone = when (selectedTab) {
            1 -> true
            2 -> false
            else -> null
        }

        todoViewModel.getAllTodos(
            authToken = authToken,
            search = searchQuery.text,
            isDone = filterIsDone,
            urgency = selectedUrgency, // Mengirim filter urgensi ke API
            isRefresh = isRefresh
        )
    }

    // 1. Initial Load
    LaunchedEffect(Unit) {
        if (uiStateAuth.auth !is AuthUIState.Success) {
            RouteHelper.to(navController, ConstHelper.RouteNames.Home.path, true)
            return@LaunchedEffect
        }
        fetchTodosData(isRefresh = true)
    }

    // 2. Tab & Urgency Change Listener
    LaunchedEffect(selectedTab, selectedUrgency) {
        fetchTodosData(isRefresh = true)
        listState.scrollToItem(0) // Scroll ke atas saat filter berubah
    }

    // 3. Deteksi Scroll Paginasi
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) false
            else {
                val lastVisibleItem = visibleItems.last()
                lastVisibleItem.index >= layoutInfo.totalItemsCount - 2
            }
        }
    }

    LaunchedEffect(isAtBottom) {
        if (isAtBottom && uiStateTodo.todos is TodosUIState.Success) {
            val state = uiStateTodo.todos as TodosUIState.Success
            if (!state.isLastPage && uiStateTodo.todos !is TodosUIState.Loading) {
                authToken?.let { token -> todoViewModel.loadNextPage(token) }
            }
        }
    }

    // Logout Effect
    LaunchedEffect(uiStateAuth.authLogout) {
        if (uiStateAuth.authLogout is AuthLogoutUIState.Success) {
            RouteHelper.to(navController, ConstHelper.RouteNames.AuthLogin.path, true)
        }
    }

    val menuItems = listOf(
        TopAppBarMenuItem(text = "Profile", icon = Icons.Filled.Person, route = ConstHelper.RouteNames.Profile.path),
        TopAppBarMenuItem(text = "Logout", icon = Icons.AutoMirrored.Filled.Logout, onClick = { authToken?.let { authViewModel.logout(it) } })
    )

    Scaffold(
        topBar = {
            TopAppBarComponent(
                navController = navController,
                title = "Daftar Todos",
                showBackButton = false,
                showMenu = true,
                customMenuItems = menuItems,
                withSearch = true,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onSearchAction = { fetchTodosData(isRefresh = true) }
            )
        },
        bottomBar = { BottomNavComponent(navController = navController) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { RouteHelper.to(navController, ConstHelper.RouteNames.TodosAdd.path) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            // 1. Tab Status (Semua, Selesai, Belum)
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }

            // 2. --- FITUR BARU: UI FILTER CHIPS URGENSI ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                urgencyOptions.forEach { level ->
                    FilterChip(
                        selected = selectedUrgency == level,
                        onClick = {
                            // Toggle: jika level yang sama diklik, batalkan filter (null)
                            selectedUrgency = if (selectedUrgency == level) null else level
                        },
                        label = { Text(level) },
                        leadingIcon = if (selectedUrgency == level) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            // 3. List Data
            Box(modifier = Modifier.weight(1f)) {
                when (val state = uiStateTodo.todos) {
                    is TodosUIState.Loading -> if ((state as? TodosUIState.Success)?.data.isNullOrEmpty()) LoadingUI()
                    is TodosUIState.Error -> Text("Gagal memuat data", modifier = Modifier.align(Alignment.Center))
                    is TodosUIState.Success -> {
                        TodosListUI(
                            todos = state.data,
                            isLastPage = state.isLastPage,
                            listState = listState,
                            onOpen = { id -> RouteHelper.to(navController, "todos/$id") }
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun TodosListUI(
    todos: List<ResponseTodoData>,
    isLastPage: Boolean,
    listState: LazyListState,
    onOpen: (String) -> Unit
) {
    // --- LOGIKA SORTING (DIURUTKAN) ---
    // Kita mengurutkan list berdasarkan bobot nilai urgensi
    val sortedTodos = remember(todos) {
        todos.sortedBy { todo ->
            when (todo.urgency) {
                "High" -> 0   // Paling atas
                "Medium" -> 1
                "Low" -> 2
                else -> 3     // Jika tidak ada urgensi
            }
        }
    }

    if (sortedTodos.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Tidak ada todo ditemukan", color = Color.Gray)
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp)
        ) {
            // Gunakan 'sortedTodos' bukan 'todos' mentah
            items(sortedTodos, key = { it.id }) { todo ->
                TodoItemUI(todo, onOpen)
            }

            if (!isLastPage) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun TodoItemUI(todo: ResponseTodoData, onOpen: (String) -> Unit) {
    // 1. Tentukan warna dan ikon berdasarkan level urgensi
    val urgencyColor = when (todo.urgency) {
        "High" -> Color(0xFFE53935)   // Merah Tegas
        "Medium" -> Color(0xFFFB8C00) // Oranye Terang
        else -> Color(0xFF43A047)     // Hijau Segar
    }

    val urgencyIcon = when (todo.urgency) {
        "High" -> Icons.Filled.PriorityHigh
        "Medium" -> Icons.Filled.Info
        else -> Icons.Filled.LowPriority
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)) // Bayangan lebih halus
            .clickable { onOpen(todo.id) },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min), // Garis samping mengikuti tinggi kartu
            verticalAlignment = Alignment.CenterVertically
        ) {
            // --- INDIKATOR WARNA SAMPING (Agar tidak card biasa) ---
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(8.dp)
                    .background(urgencyColor)
            )

            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Foto Todo dengan Border halus
                AsyncImage(
                    model = ToolsHelper.getTodoImage(todo.id, todo.updatedAt),
                    contentDescription = null,
                    placeholder = painterResource(R.drawable.img_placeholder),
                    error = painterResource(R.drawable.img_placeholder),
                    modifier = Modifier
                        .size(70.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color.LightGray.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = todo.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF2D2D2D),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = todo.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Badge Status Selesai
                        StatusBadgeUI(isDone = todo.isDone)

                        Spacer(modifier = Modifier.width(8.dp))

                        // --- BADGE URGENSI DENGAN IKON ---
                        Surface(
                            color = urgencyColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, urgencyColor.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = urgencyIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = urgencyColor
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = todo.urgency,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = urgencyColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Ikon panah untuk menandakan bisa diklik
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color.LightGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun StatusBadgeUI(isDone: Boolean) {
    val color = if (isDone) Color(0xFFC8E6C9) else Color(0xFFFFCCBC)
    val text = if (isDone) "Selesai" else "Belum"
    Surface(color = color, shape = RoundedCornerShape(50)) {
        Text(text, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.Black)
    }
}

@Composable
fun UrgencyBadgeUI(urgency: String) {
    val color = when (urgency) {
        "High" -> Color(0xFFEF5350) // Merah untuk High
        "Medium" -> Color(0xFFFFB74D) // Oranye untuk Medium
        else -> Color(0xFF81C784) // Hijau untuk Low
    }
    Surface(color = color, shape = RoundedCornerShape(50)) {
        Text(urgency, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
