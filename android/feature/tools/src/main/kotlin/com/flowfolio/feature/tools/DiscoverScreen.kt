@file:Suppress("LongMethod", "MagicNumber", "TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.CatalogFolder
import com.flowfolio.core.catalog.UrlHttp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.DialogAction
import com.flowfolio.core.designsystem.DialogField
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.FlowFolioDialog
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import com.flowfolio.core.designsystem.chromeStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Free books: pick a catalog, search or browse it, and add a book (with its author and details) to the library. */
@Composable
fun DiscoverScreen(onBack: () -> Unit, viewModel: DiscoverViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back = { if (!viewModel.up()) onBack() }
    BackHandler(onBack = back)
    val p = FlowFolio.palette
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val chrome = LocalChromePadding.current
    Box(Modifier.fillMaxSize().chromeStart()) {
        Column(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()).padding(horizontal = 18.dp)) {
            ToolsHeader(
                stringResource(R.string.discover_title),
                state.path.lastOrNull()?.title ?: stringResource(R.string.discover_sub),
                stringResource(R.string.tools_back),
                back
            )
            Sources(state, viewModel)
            if (state.canSearch) {
                ToolField(stringResource(R.string.discover_search), state.query, viewModel::query)
                FlowFolioButton(
                    stringResource(R.string.discover_go),
                    viewModel::search,
                    style = ButtonStyle.PRIMARY,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            state.message?.takeUnless { state.nothing }?.let {
                Text(
                    it,
                    style = FlowFolioType.rowDetail.copy(color = p.accent),
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = chrome.calculateBottomPadding() + 24.dp)
            ) {
                if (state.canSearch && state.path.isEmpty()) {
                    item(key = "categories") {
                        CategoryRow(state.query) {
                            viewModel.query(it)
                            viewModel.search()
                        }
                    }
                }
                if (state.nothing) {
                    item(key = "nothing") { NothingToShow(state.message.orEmpty(), state.offline) }
                }
                items(state.folders, key = { "folder " + it.url }) { f -> FolderRow(f) { viewModel.open(f) } }
                items(state.books, key = { it.key }) { b ->
                    BookRow(b, b.key in state.busy, state.busy[b.key], b.key in state.added) { viewModel.add(b) }
                }
                if (state.loading) {
                    item {
                        Text(
                            stringResource(R.string.discover_loading),
                            style = FlowFolioType.rowDetail.copy(color = p.ink2)
                        )
                    }
                } else if (state.nextPage != null) {
                    item {
                        FlowFolioButton(
                            stringResource(R.string.discover_more),
                            viewModel::more,
                            style = ButtonStyle.SOFT,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
    state.adding?.let { AddCatalogDialog(it, viewModel) }
}

/** No books to show: the catalog is out of reach, or it found none. */
@Composable
private fun NothingToShow(message: String, offline: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SceneArt(if (offline) Scene.OFFLINE else Scene.NO_RESULTS)
        Text(
            message,
            style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

/** The catalogs as chips, the reader's own after the built-in ones, with a line about the open one. */
@Composable
private fun Sources(state: DiscoverState, viewModel: DiscoverViewModel) {
    var removing by remember(state.sourceId) { mutableStateOf(false) }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.sources.forEach { s -> FlowFolioChip(s.name, state.sourceId == s.id, { viewModel.pick(s.id) }) }
        FlowFolioChip(stringResource(R.string.discover_add_catalog), false, viewModel::startAdding, glyph = Glyph.Add)
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(
            state.source?.about.orEmpty(),
            style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (state.removable) {
            FlowFolioButton(
                stringResource(R.string.discover_remove),
                { removing = true },
                style = ButtonStyle.GHOST,
                small = true
            )
        }
    }
    if (removing) {
        FlowFolioDialog(
            onDismissRequest = { removing = false },
            title = stringResource(R.string.discover_remove_title, state.source?.name.orEmpty()),
            body = stringResource(R.string.discover_remove_body),
            glyph = Glyph.Trash,
            destructive = true,
            actions = listOf(
                DialogAction(stringResource(R.string.discover_cancel)) { removing = false },
                DialogAction(stringResource(R.string.discover_remove), ButtonStyle.DANGER) {
                    removing = false
                    viewModel.removeCatalog()
                }
            )
        )
    }
}

@Composable
private fun AddCatalogDialog(adding: AddCatalog, viewModel: DiscoverViewModel) {
    val p = FlowFolio.palette
    FlowFolioDialog(
        onDismissRequest = viewModel::stopAdding,
        title = stringResource(R.string.discover_add_catalog),
        body = stringResource(R.string.discover_add_catalog_body),
        glyph = Glyph.Library,
        field = DialogField(adding.address, viewModel::address, stringResource(R.string.discover_address_hint)),
        actions = listOf(
            DialogAction(stringResource(R.string.discover_cancel), onClick = viewModel::stopAdding),
            DialogAction(
                stringResource(if (adding.checking) R.string.discover_checking else R.string.discover_save),
                ButtonStyle.PRIMARY,
                enabled = !adding.checking && adding.address.isNotBlank(),
                onClick = viewModel::saveCatalog
            )
        )
    ) {
        adding.error?.let {
            Text(
                it,
                style = FlowFolioType.rowDetail.copy(color = p.danger),
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun FolderRow(folder: CatalogFolder, onOpen: () -> Unit) {
    val p = FlowFolio.palette
    FlowFolioCard(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen),
        padding = PaddingValues(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            val category = Category.of(folder.title)
            if (category == null) {
                FlowFolioGlyph(Glyph.Folder, null, color = p.ink2)
            } else {
                Image(painterResource(category.picture), contentDescription = null, Modifier.size(44.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(folder.title, style = FlowFolioType.rowLabel.copy(color = p.ink), maxLines = 2)
                if (folder.detail.isNotEmpty()) {
                    Text(
                        folder.detail,
                        style = FlowFolioType.rowDetail.copy(color = p.ink2),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BookRow(book: CatalogBook, busy: Boolean, percent: Int?, added: Boolean, onAdd: () -> Unit) {
    val p = FlowFolio.palette
    FlowFolioCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RemoteCover(book.coverUrl, Modifier.width(72.dp).height(104.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f)) {
                Text(book.title, style = FlowFolioType.rowLabel.copy(color = p.ink), maxLines = 3)
                val by = book.authors.joinToString(", ").ifEmpty { stringResource(R.string.discover_unknown_author) }
                Text(
                    by + if (book.authorYears.isNotEmpty()) "  (${book.authorYears})" else "",
                    style = FlowFolioType.rowDetail.copy(color = p.ink2),
                    maxLines = 2
                )
                val facts = listOfNotNull(
                    book.languages.firstOrNull()?.uppercase(),
                    book.preferred?.format,
                    book.downloads.takeIf { it > 0 }?.let { stringResource(R.string.discover_downloads, it) }
                ).joinToString("  ·  ")
                if (facts.isNotEmpty()) Text(facts, style = FlowFolioType.rowDetail.copy(color = p.ink3))
                androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                if (book.available) {
                    FlowFolioButton(
                        when {
                            added -> stringResource(R.string.discover_in_library)
                            busy && percent != null -> stringResource(R.string.discover_adding_percent, percent)
                            busy -> stringResource(R.string.discover_adding)
                            else -> stringResource(R.string.discover_add)
                        },
                        onAdd,
                        style = if (added) ButtonStyle.SOFT else ButtonStyle.PRIMARY
                    )
                } else {
                    Text(
                        stringResource(R.string.discover_unavailable),
                        style = FlowFolioType.rowDetail.copy(color = p.ink3)
                    )
                }
            }
        }
    }
}

private val covers = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 60
}

/** A cover from a web address, shown when it arrives; a quiet block stands in until then. */
@Composable
private fun RemoteCover(url: String?, modifier: Modifier) {
    val p = FlowFolio.palette
    var image by remember(url) { mutableStateOf(url?.let { synchronized(covers) { covers[it] } }) }
    LaunchedEffect(url) {
        if (url == null || image != null) return@LaunchedEffect
        image = withContext(Dispatchers.IO) {
            try {
                val bytes = UrlHttp.bytes(url)
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                    ?.also { synchronized(covers) { covers[url] = it } }
            } catch (e: Exception) {
                null
            }
        }
    }
    val shown = image
    if (shown != null) {
        Image(shown, null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(p.line))
    }
}
