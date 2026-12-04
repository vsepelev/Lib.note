package com.college.libnote.ui

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.college.libnote.LibnoteViewModel
import com.college.libnote.SearchUiState
import com.college.libnote.domain.model.Book
import com.college.libnote.domain.model.ReadingStatus
import com.college.libnote.util.PublicBookTextLoader
import kotlinx.coroutines.launch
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
                    onBack = { navController.popBackStack() },
                    onOpenOtherBook = { otherId -> navController.navigate("detail/$otherId") },
                    onOpenReader = { id -> navController.navigate("reader/$id") }
                )
            }
            composable(
                route = "reader/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.StringType })
            ) {
                BookReaderScreen(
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
    val tags = listOf("Алгоритмы", "История", "Экономика", "Физика", "Пушкин")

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
                Text(s.message, textAlign = TextAlign.Center)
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SuggestionChip(onClick = {}, label = { Text(book.publishedYear) })
                    if (book.isPublicDomain) {
                        SuggestionChip(onClick = {}, label = { Text("Свободное чтение") })
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    viewModel: LibnoteViewModel,
    onBack: () -> Unit,
    onOpenOtherBook: (String) -> Unit,
    onOpenReader: (String) -> Unit
) {
    val state by viewModel.detailState.collectAsState()
    val context = LocalContext.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карточка книги") },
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
                    textAlign = TextAlign.Center
                )
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row {
                AsyncImage(
                    model = book.thumbnailUrl,
                    contentDescription = book.title,
                    modifier = Modifier.size(96.dp, 136.dp).clip(RoundedCornerShape(10.dp)).background(Color.LightGray),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(book.authors, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text("Год издания: ${book.publishedYear}", style = MaterialTheme.typography.bodySmall)
                    book.publisher?.let {
                        Text("Издательство: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    book.pageCount?.let {
                        Text("Страниц: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    book.isbn?.let {
                        Text("ISBN: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    book.averageRating?.let {
                        Text("Рейтинг Google Books: ★ $it / 5", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val canRead = book.isPublicDomain || book.viewability == "ALL_PAGES" || book.viewability == "PARTIAL"
            if (canRead) {
                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = { onOpenReader(book.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Читать книгу (Общественное достояние)")
                }
            }

            Spacer(Modifier.height(12.dp))
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Где найти или приобрести книгу", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = {
                            val q = java.net.URLEncoder.encode("${book.title} ${book.authors}", "UTF-8")
                            val yandexHost = listOf("yandex", "ru").joinToString(".")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://$yandexHost/search/?text=$q+книга")))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Найти книгу в библиотеках и магазинах")
                    }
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
            if (book.authorsList.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Об авторе: ${book.authors}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val topicsSummary = if (book.categories.isNotEmpty()) {
                            "Основные направления публикаций в каталоге: ${book.categories.take(3).joinToString(", ")}."
                        } else {
                            "Автор представлен в каталоге Google Books."
                        }
                        Text(topicsSummary, style = MaterialTheme.typography.bodySmall)
                        if (state.otherBooksByAuthor.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Другие книги автора:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(state.otherBooksByAuthor, key = { it.id }) { other ->
                                    Column(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .clickable { onOpenOtherBook(other.id) }
                                    ) {
                                        AsyncImage(
                                            model = other.thumbnailUrl,
                                            contentDescription = other.title,
                                            modifier = Modifier
                                                .size(96.dp, 130.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.LightGray),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            other.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Статус чтения", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReadingStatus.entries) { status ->
                    FilterChip(
                        selected = state.readingStatus == status,
                        onClick = { viewModel.onReadingStatusChanged(status) },
                        label = { Text(status.label) }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Моя заметка", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = state.noteText,
                onValueChange = viewModel::onNoteChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .onFocusEvent { focusState ->
                        if (focusState.isFocused) {
                            coroutineScope.launch {
                                bringIntoViewRequester.bringIntoView()
                            }
                        }
                    },
                placeholder = { Text("Например: Глава 4, алгоритмы сортировки графов...") },
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = viewModel::saveCurrentBook,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Сохранить на полку")
            }
            state.saveMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookReaderScreen(viewModel: LibnoteViewModel, onBack: () -> Unit) {
    val detailState by viewModel.detailState.collectAsState()
    val annotations by viewModel.activeBookAnnotations.collectAsState()
    val book = detailState.book

    var fullText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var fontSizeSp by remember { mutableIntStateOf(16) }

    // Состояния для диалога выбора конкретного фрагмента / удаления пометки
    var dialogParagraphText by remember { mutableStateOf<String?>(null) }
    var selectedQuoteDraft by remember { mutableStateOf("") }
    var noteCommentDraft by remember { mutableStateOf("") }
    var existingAnnotationForPara by remember {
        mutableStateOf<com.college.libnote.data.local.BookAnnotationEntity?>(null)
    }

    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var annotationSearchQuery by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(book?.id) {
        val currentBook = book ?: return@LaunchedEffect
        viewModel.setActiveReaderBook(currentBook.id)
        isLoading = true
        errorMessage = null
        val res = PublicBookTextLoader.fetchFullText(currentBook.title, currentBook.authors)
        res.fold(
            onSuccess = { text ->
                fullText = text
                isLoading = false
            },
            onFailure = { err ->
                errorMessage = err.message ?: "Текст произведения недоступен"
                isLoading = false
            }
        )
    }

    val pages = remember(fullText, fontSizeSp) {
        val text = fullText ?: return@remember emptyList()
        val charsPerPage = when {
            fontSizeSp <= 14 -> 1450
            fontSizeSp <= 16 -> 1150
            fontSizeSp <= 18 -> 920
            else -> 750
        }
        val result = mutableListOf<String>()
        var idx = 0
        while (idx < text.length) {
            var end = (idx + charsPerPage).coerceAtMost(text.length)
            if (end < text.length) {
                val lastBreak = text.lastIndexOf('\n', end)
                val lastSpace = text.lastIndexOf(' ', end)
                val splitAt = maxOf(lastBreak, lastSpace)
                if (splitAt > idx + charsPerPage / 2) {
                    end = splitAt + 1
                }
            }
            result.add(text.substring(idx, end).trim())
            idx = end
        }
        result
    }

    val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val currentPage = pagerState.currentPage
    val isCurrentPageBookmarked = annotations.any { it.isBookmark && it.pageIndex == currentPage }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = book?.title ?: "Чтение",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть")
                    }
                },
                actions = {
                    if (pages.isNotEmpty() && book != null) {
                        IconButton(
                            onClick = {
                                viewModel.toggleBookmark(book.id, currentPage, pages.size, isCurrentPageBookmarked)
                            }
                        ) {
                            Icon(
                                imageVector = if (isCurrentPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Закладка",
                                tint = if (isCurrentPageBookmarked) MaterialTheme.colorScheme.primary else LocalContentColor.current
                            )
                        }
                        IconButton(onClick = { showAnnotationsSheet = true }) {
                            Icon(Icons.Default.Bookmarks, contentDescription = "Мои закладки и пометки")
                        }
                        IconButton(onClick = { if (fontSizeSp > 12) fontSizeSp -= 2 }) {
                            Text("А-", fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { if (fontSizeSp < 24) fontSizeSp += 2 }) {
                            Text("А+", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { pad ->
        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("Загрузка книги...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                pages.isNotEmpty() -> {
                    val highlightBgColor = MaterialTheme.colorScheme.tertiaryContainer
                    val highlightTextColor = MaterialTheme.colorScheme.onTertiaryContainer

                    Column(modifier = Modifier.fillMaxSize()) {
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { pageIndex ->
                            val paragraphs = remember(pages[pageIndex]) {
                                pages[pageIndex].split("\n").filter { it.isNotBlank() }
                            }
                            val pageHighlights = annotations.filter { !it.isBookmark && it.pageIndex == pageIndex }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 12.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Нажмите на абзац, чтобы выбрать фразу для пометки или удалить существующую",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                paragraphs.forEach { para ->
                                    // Находим пометки, относящиеся к этому абзацу
                                    val matchingAnnotations = pageHighlights.filter {
                                        it.quoteText.isNotBlank() && para.contains(it.quoteText, ignoreCase = true)
                                    }

                                    // Подсвечиваем ТОЛЬКО выбранные фразы внутри абзаца, а не весь абзац
                                    val styledParagraph = remember(para, matchingAnnotations, highlightBgColor) {
                                        androidx.compose.ui.text.buildAnnotatedString {
                                            append(para)
                                            for (ann in matchingAnnotations) {
                                                val startIdx = para.indexOf(ann.quoteText, ignoreCase = true)
                                                if (startIdx >= 0) {
                                                    addStyle(
                                                        style = androidx.compose.ui.text.SpanStyle(
                                                            background = highlightBgColor,
                                                            color = highlightTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        start = startIdx,
                                                        end = startIdx + ann.quoteText.length
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = styledParagraph,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp + 8).sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                dialogParagraphText = para
                                                val firstExisting = matchingAnnotations.firstOrNull()
                                                existingAnnotationForPara = firstExisting
                                                if (firstExisting != null) {
                                                    selectedQuoteDraft = firstExisting.quoteText
                                                    noteCommentDraft = firstExisting.comment
                                                } else {
// По умолчанию предлагаем первое предложение абзаца
                                                    val firstSentence = para
                                                        .split(Regex("(?<=[.!?])\\s+"))
                                                        .firstOrNull { it.isNotBlank() }
                                                        ?: para.take(80)
                                                    selectedQuoteDraft = firstSentence.trim()
                                                    noteCommentDraft = ""
                                                }
                                            }
                                    )
                                }
                            }
                        }
                        Surface(tonalElevation = 3.dp) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Автор: ${book?.authors ?: "Не указан"} • Источник: Викитека / Project Gutenberg (Общественное достояние)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (pagerState.currentPage > 0) {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                                }
                                            }
                                        },
                                        enabled = pagerState.currentPage > 0
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Предыдущая страница")
                                    }
                                    Text(
                                        text = "Стр. ${pagerState.currentPage + 1} из ${pages.size}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    IconButton(
                                        onClick = {
                                            if (pagerState.currentPage < pages.lastIndex) {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                                }
                                            }
                                        },
                                        enabled = pagerState.currentPage < pages.lastIndex
                                    ) {
                                        Icon(Icons.Default.ArrowForward, contentDescription = "Следующая страница")
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = errorMessage ?: "Текст недоступен",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onBack) {
                            Text("Вернуться к карточке книги")
                        }
                    }
                }
            }
        }
    }
// Диалог выбора точного предложения/фрагмента и удаления существующей пометки
    if (dialogParagraphText != null && book != null) {
        val sentences = remember(dialogParagraphText) {
            dialogParagraphText!!
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        AlertDialog(
            onDismissRequest = { dialogParagraphText = null },
            title = {
                Text(
                    if (existingAnnotationForPara != null)
                        "Пометка на стр. ${currentPage + 1}"
                    else
                        "Выделить фрагмент (стр. ${currentPage + 1})"
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sentences.size > 1) {
                        Text("Выберите предложение из абзаца:", style = MaterialTheme.typography.labelMedium)
                        sentences.forEach { sentence ->
                            val isSelected = selectedQuoteDraft == sentence
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedQuoteDraft = sentence }
                            ) {
                                Text(
                                    text = sentence,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                    Text("Точный выделяемый текст:", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = selectedQuoteDraft,
                        onValueChange = { selectedQuoteDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    OutlinedTextField(
                        value = noteCommentDraft,
                        onValueChange = { noteCommentDraft = it },
                        label = { Text("Ваша заметка к фрагменту") },
                        placeholder = { Text("Например: Важный тезис...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
// Кнопка удаления пометки прямо из текста
                    existingAnnotationForPara?.let { existing ->
                        OutlinedButton(
                            onClick = {
                                viewModel.removeAnnotation(existing.id)
                                dialogParagraphText = null
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Убрать эту пометку из текста")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
// Если редактировали существующую — сначала удаляем старую версию
                        existingAnnotationForPara?.let { viewModel.removeAnnotation(it.id) }
                        viewModel.saveTextAnnotation(
                            bookId = book.id,
                            pageIndex = currentPage,
                            totalPages = pages.size,
                            quote = selectedQuoteDraft,
                            comment = noteCommentDraft
                        )
                        dialogParagraphText = null
                    },
                    enabled = selectedQuoteDraft.isNotBlank()
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogParagraphText = null }) {
                    Text("Отмена")
                }
            }
        )
    }
    if (showAnnotationsSheet) {
        ModalBottomSheet(onDismissRequest = { showAnnotationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Закладки и пометки в книге", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = annotationSearchQuery,
                    onValueChange = { annotationSearchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Поиск по пометкам, цитатам или номеру стр...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (annotationSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { annotationSearchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Очистить")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                val filteredAnnotations = remember(annotations, annotationSearchQuery) {
                    val q = annotationSearchQuery.trim().lowercase()
                    if (q.isEmpty()) annotations
                    else annotations.filter {
                        it.comment.lowercase().contains(q) ||
                                it.quoteText.lowercase().contains(q) ||
                                "стр ${it.pageIndex + 1}".contains(q) ||
                                (it.pageIndex + 1).toString() == q
                    }
                }
                if (filteredAnnotations.isEmpty()) {
                    Text(
                        "Закладок и пометок пока нет. Нажмите на флажок вверху или на любой абзац текста.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredAnnotations, key = { it.id }) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAnnotationsSheet = false
                                        val targetPage = item.pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                                        coroutineScope.launch {
                                            pagerState.scrollToPage(targetPage)
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.isBookmark) Icons.Default.Bookmark else Icons.Default.EditNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Страница ${item.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (item.comment.isNotBlank()) {
                                            Text(item.comment, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (item.quoteText.isNotBlank()) {
                                            Text(
                                                text = "«${item.quoteText}»",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removeAnnotation(item.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить")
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
fun ShelfScreen(viewModel: LibnoteViewModel, onBookClick: (String) -> Unit) {
    val savedBooks by viewModel.savedBooks.collectAsState()
    val shelfQuery by viewModel.shelfQuery.collectAsState()
    val statusFilter by viewModel.shelfStatusFilter.collectAsState()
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
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { viewModel.onShelfStatusFilterChange(null) },
                    label = { Text("Все") }
                )
            }
            items(ReadingStatus.entries) { status ->
                FilterChip(
                    selected = statusFilter == status,
                    onClick = { viewModel.onShelfStatusFilterChange(status) },
                    label = { Text(status.label) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (savedBooks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Книг в выбранной категории пока нет")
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
                                    item.readingStatus?.let { st ->
                                        Spacer(Modifier.height(4.dp))
                                        AssistChip(onClick = {}, label = { Text(st.label) })
                                    }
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
        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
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
                    "Актуальность кэша: 7 дней (168 часов). Сохранённые книги, статусы чтения и заметки доступны офлайн.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}