package com.college.libnote.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.college.libnote.LibnoteViewModel
import com.college.libnote.SearchUiState
import com.college.libnote.domain.model.Book
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LibnoteApp(viewModel: LibnoteViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in listOf("search", "shelf", "about")

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == "search",
                        onClick = { navController.navigate("search") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Поиск") },
                        label = { Text("Поиск") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "shelf",
                        onClick = { navController.navigate("shelf") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.BookmarkBorder, contentDescription = "Моя полка") },
                        label = { Text("Моя полка") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "about",
                        onClick = { navController.navigate("about") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Info, contentDescription = "О приложении") },
                        label = { Text("О приложении") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "search",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("search") {
                SearchScreen(
                    viewModel = viewModel,
                    onBookClick = { bookId -> navController.navigate("detail/$bookId") }
                )
            }
            composable("shelf") {
                ShelfScreen(
                    viewModel = viewModel,
                    onBookClick = { bookId -> navController.navigate("detail/$bookId") }
                )
            }
            composable("about") {
                AboutScreen(viewModel = viewModel)
            }
            composable(
                route = "detail/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.StringType })
            ) { backStack ->
                val bookId = backStack.arguments?.getString("bookId") ?: return@composable
                LaunchedEffect(bookId) { viewModel.loadBookDetail(bookId) }
                DetailScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
fun SearchScreen(viewModel: LibnoteViewModel, onBookClick: (String) -> Unit) {
    val query by viewModel.searchQuery.collectAsState()
    val state by viewModel.searchState.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val tags = listOf("Алгоритмы", "История", "Экономика", "Физика")

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Libnote", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusText = when {
                    !isOnline -> "Офлайн-режим"
                    state is SearchUiState.Success && (state as SearchUiState.Success).isStale -> "Кэш устарел (>7 дн.)"
                    else -> "Онлайн"
                }
                AssistChip(onClick = {}, label = { Text(statusText) })
                IconButton(onClick = viewModel::toggleTheme) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Сменить тему"
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск книг, авторов, тем...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                Row {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Очистить")
                        }
                    }
                    IconButton(onClick = { viewModel.onChipOrSubmitSearch(query) }) {
                        Icon(Icons.Default.Search, contentDescription = "Найти")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tags) { tag ->
                FilterChip(
                    selected = query.equals(tag, ignoreCase = true),
                    onClick = { viewModel.onChipOrSubmitSearch(tag) },
                    label = { Text(tag) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (val s = state) {
            SearchUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            SearchUiState.Empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (query.isBlank()) "Введите название книги или выберите тему выше"
                    else "По вашему запросу книги не найдены"
                )
            }
            SearchUiState.NoCacheOffline -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Нет подключения к сети и сохранённого кэша для этого запроса")
            }
            is SearchUiState.Error -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(s.message)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.onChipOrSubmitSearch(query) }) { Text("Повторить") }
            }
            is SearchUiState.Success -> {
                val dateStr = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(s.lastUpdatedMillis))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (s.isFromCache) "Из кэша • обновлено $dateStr" else "Актуально • $dateStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (s.isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("${s.books.size} книг", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(s.books, key = { it.id }) { book ->
                        BookListCard(book = book, onClick = { onBookClick(book.id) })
                    }
                }
            }
        }
    }
}
@Composable
private fun BookListCard(book: Book, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = book.thumbnailUrl,
                contentDescription = book.title,
                modifier = Modifier.size(56.dp, 76.dp).clip(RoundedCornerShape(8.dp)).background(Color.LightGray),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(book.authors, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                SuggestionChip(onClick = {}, label = { Text(book.publishedYear) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(viewModel: LibnoteViewModel, onBack: () -> Unit) {
    val state by viewModel.detailState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Книга") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { pad ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val book = state.book ?: run {
            Box(Modifier.fillMaxSize().padding(pad).padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Книга недоступна или её показ ограничен в соответствии с законодательством РФ.",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            return@Scaffold
        }


        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row {
                AsyncImage(
                    model = book.thumbnailUrl,
                    contentDescription = book.title,
                    modifier = Modifier.size(96.dp, 132.dp).clip(RoundedCornerShape(10.dp)).background(Color.LightGray),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(book.authors, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    AssistChip(onClick = {}, label = { Text("Издание: ${book.publishedYear}") })
                }
            }

            if (book.categories.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Темы", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(book.categories) { cat ->
                        SuggestionChip(onClick = {}, label = { Text(cat) })
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Аннотация", style = MaterialTheme.typography.labelLarge)
                if (viewModel.canTranslateCurrentBook()) {
                    TextButton(
                        onClick = viewModel::translateBookDescription,
                        enabled = !state.isTranslating
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when {
                                state.isTranslating -> "Перевод..."
                                state.translatedDescription != null -> "Показать оригинал"
                                else -> "Перевести на русский"
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.translatedDescription ?: book.description,
                style = MaterialTheme.typography.bodyMedium
            )
            state.translateError?.let { err ->
                Spacer(Modifier.height(4.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))
            Text("Моя заметка", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = state.noteText,
                onValueChange = viewModel::onNoteChanged,
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                placeholder = { Text("Например: Глава 4, алгоритмы сортировки графов...") },
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = viewModel::saveCurrentBook,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Сохранить книгу и заметку")
            }

            state.saveMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ShelfScreen(viewModel: LibnoteViewModel, onBookClick: (String) -> Unit) {
    val savedBooks by viewModel.savedBooks.collectAsState()
    val shelfQuery by viewModel.shelfQuery.collectAsState()
    val isRefreshing by viewModel.isRefreshingShelf.collectAsState()
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Моя полка", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(
                onClick = { viewModel.refreshShelfMetadata { statusBanner = it } },
                enabled = !isRefreshing
            ) {
                Text(if (isRefreshing) "Обновление..." else "Обновить данные")
            }
        }

        statusBanner?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
        }

        OutlinedTextField(
            value = shelfQuery,
            onValueChange = viewModel::onShelfQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск по сохранённым книгам и заметкам...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (shelfQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onShelfQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Очистить")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(12.dp))

        if (savedBooks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("На полке пока нет сохранённых книг")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(savedBooks, key = { it.book.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onBookClick(item.book.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = item.book.thumbnailUrl,
                                    contentDescription = item.book.title,
                                    modifier = Modifier.size(48.dp, 64.dp).clip(RoundedCornerShape(6.dp)).background(Color.LightGray),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.book.title, fontWeight = FontWeight.Bold, maxLines = 2)
                                    Text(item.book.authors, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { viewModel.deleteFromShelf(item.book.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить")
                                }
                            }
                            if (item.userNote.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(8.dp)) {
                                        Text("МОЯ ЗАМЕТКА", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Text(item.userNote, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(viewModel: LibnoteViewModel) {
    val context = LocalContext.current
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Libnote", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Литература всегда под рукой", style = MaterialTheme.typography.bodyMedium)

        Spacer(Modifier.height(20.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Тёмная тема оформления", fontWeight = FontWeight.Medium)
                Switch(checked = isDarkTheme, onCheckedChange = { viewModel.toggleTheme() })
            }
        }

        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Навигатор литературы для колледжа", fontWeight = FontWeight.SemiBold)
                Text("Источник данных: Google Books API (v1)", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = {
                        val docsHost = listOf("developers", "google", "com").joinToString(".")
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://$docsHost/books/docs/v1/using"))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Открыть документацию API")
                }
                Text(
                    "Актуальность кэша: 7 дней (168 часов). Сохранённые книги и заметки доступны офлайн.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "В приложении действует локальная фильтрация поисковых запросов и каталога в соответствии с требованиями законодательства РФ.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}