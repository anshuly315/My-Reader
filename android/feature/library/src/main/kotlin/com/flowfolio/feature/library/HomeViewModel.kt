package com.flowfolio.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.data.AuthorPortraits
import com.flowfolio.core.data.SettingsRepository
import com.flowfolio.core.model.Options
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The authors' pictures: files by author, and whether the reader has allowed asking for them. */
internal data class Portraits(val files: Map<String, String> = emptyMap(), val allowed: Boolean = true)

/** How Home is arranged, and the faces of the reader's authors. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val portraits: AuthorPortraits
) : ViewModel() {
    /** Null until the settings are read, so that no part shows for a moment and then goes. */
    internal val layout: StateFlow<HomeLayout?> = settings.settings
        .map { HomeLayout.of(it.options) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), null)

    private val files = MutableStateFlow<Map<String, String>>(emptyMap())
    private var looking: Job? = null

    internal val faces: StateFlow<Portraits> = combine(files.asStateFlow(), settings.settings) { found, s ->
        // What was fetched before the lookup was switched off stays on the phone, but is not shown.
        Portraits(if (s.onlineLookup) found else emptyMap(), s.onlineLookup)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), Portraits())

    fun choose(option: Pair<String, String>) {
        viewModelScope.launch { settings.setOption(option.first, option.second) }
    }

    fun usualLayout() {
        viewModelScope.launch {
            settings.clearOptions(listOf(Options.HOME_ORDER, Options.HOME_HIDDEN, Options.HOME_FOLDED))
        }
    }

    fun allowPortraits() {
        viewModelScope.launch { settings.setOnlineLookup(true) }
    }

    /**
     * Looks for the faces of [authors], one after another; nothing is sent unless allowed. Asked again on every visit
     * for those still missing, since the phone may have been offline; what the site does not have is remembered.
     */
    fun findFaces(authors: List<AuthorCount>) {
        looking?.cancel()
        looking = viewModelScope.launch {
            if (!settings.settings.first().onlineLookup) return@launch
            authors.filter { it.name !in files.value }.forEach { author ->
                portraits.find(author.name, author.titles)?.let { file ->
                    files.update { it + (author.name to file.path) }
                }
            }
        }
    }

    private companion object {
        const val KEEP_MS = 5_000L
    }
}
