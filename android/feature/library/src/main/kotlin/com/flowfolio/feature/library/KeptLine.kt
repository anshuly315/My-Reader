package com.flowfolio.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.data.AnnotationRepository
import com.flowfolio.core.data.LibraryRepository
import com.flowfolio.core.data.ReadingQuotes
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.designsystem.stitched
import com.flowfolio.core.model.Annotation
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.LibrarySort
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** One line for the day: something the reader highlighted ([book] is where), or a line about reading by [from]. */
data class KeptLine(val text: String, val from: String, val book: Book? = null)

/**
 * The line for [day]: one of the reader's own highlights when some are short enough to stand alone, else a line about
 * reading. The same all day, and another tomorrow.
 */
internal fun keptLine(marks: List<Annotation>, books: List<Book>, day: Long): KeptLine {
    val byId = books.associateBy { it.id }
    val own = marks.mapNotNull { mark ->
        val book = byId[mark.bookId]
        val text = mark.text.replace(Regex("\\s+"), " ").trim()
        if (book != null && text.length in LINE_LENGTH &&
            ' ' in text
        ) {
            mark.id to KeptLine(text, book.title, book)
        } else {
            null
        }
    }.sortedBy { it.first }
    if (own.isNotEmpty()) return own[day.mod(own.size)].second
    val quote = ReadingQuotes.all[day.mod(ReadingQuotes.all.size)]
    return KeptLine(quote.quote, quote.author)
}

@HiltViewModel
class KeptLineViewModel @Inject constructor(annotations: AnnotationRepository, library: LibraryRepository) :
    ViewModel() {
    val line: StateFlow<KeptLine?> = combine(
        annotations.observeAll(),
        library.observeBooks(LibrarySort.RECENT)
    ) { marks, books -> keptLine(marks, books, LocalDate.now().toEpochDay()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}

/** The day's line on a stitched card, with the quill beside it; the reader's own opens their notes on that book. */
@Composable
internal fun KeptLineCard(
    onBook: (Book) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: KeptLineViewModel = hiltViewModel()
) {
    val line by viewModel.line.collectAsStateWithLifecycle()
    line?.let { KeptLineContent(it, onBook, modifier) }
}

@Composable
internal fun KeptLineContent(line: KeptLine, onBook: (Book) -> Unit, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(22.dp)
    val book = line.book
    val opens = if (book == null) Modifier else Modifier.clickable(role = Role.Button) { onBook(book) }
    Box(modifier.fillMaxWidth().card(shape).stitched().clip(shape).then(opens)) {
        SceneArt(
            Scene.EMPTY_NOTEBOOK,
            Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 10.dp),
            width = 124.dp
        )
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp), Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(if (book == null) R.string.home_line else R.string.home_line_own).uppercase(),
                style = FlowFolioType.eyebrow.copy(color = p.accent)
            )
            Text(
                stringResource(R.string.home_line_quoted, line.text),
                style = FlowFolioType.prose.copy(
                    fontStyle = FontStyle.Italic,
                    fontSize = 17.sp,
                    lineHeight = 25.sp,
                    color = p.ink
                ),
                maxLines = 7,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                line.from,
                style = FlowFolioType.sub.copy(color = p.ink2),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 112.dp, bottom = 18.dp)
            )
        }
    }
}

/** Shorter than this is a word, longer is a page. */
private val LINE_LENGTH = 24..230
