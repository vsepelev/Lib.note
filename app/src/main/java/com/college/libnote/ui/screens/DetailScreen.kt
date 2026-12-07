package com.college.libnote.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import coil.compose.AsyncImage
import com.college.libnote.LibnoteViewModel
import com.college.libnote.domain.model.ReadingStatus
import kotlinx.coroutines.launch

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
