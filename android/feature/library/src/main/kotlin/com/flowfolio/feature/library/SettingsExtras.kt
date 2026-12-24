@file:Suppress("TooManyFunctions")

package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.BookmarkDesignPicker
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioSegmented
import com.flowfolio.core.designsystem.FlowFolioSlider
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.LiquidGlassSupported
import com.flowfolio.core.model.GlassMode
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.UserSettings
import kotlin.math.roundToInt

/** The tabs a reader may hide; Settings always stays so the choice can be undone. */
internal val HIDEABLE_TABS =
    listOf(
        "explore" to R.string.custom_tab_explore,
        "listen" to R.string.custom_tab_listen,
        "notebook" to R.string.custom_tab_notebook,
        "tools" to R.string.custom_tab_tools
    )

/** The tabs the app can open on, in the order Settings offers them. */
internal val START_TABS =
    listOf("home" to R.string.custom_tab_home, "library" to R.string.custom_tab_library) + HIDEABLE_TABS

/** Appearance, after the theme: the reader's day and night papers, and the widgets' look. */
@Composable
internal fun AppearanceExtras(settings: UserSettings, actions: SettingsActions) {
    PaperGroup(settings, actions)
    WidgetGroup(settings, actions)
}

/** Tabs and start-up: what the app opens on, which tabs show and in what order, and the bar itself. */
@Composable
internal fun TabsGroups(settings: UserSettings, actions: SettingsActions) {
    StartupGroup(settings, actions)
    TabBarGroup(settings, actions)
}

/** Glass and effects: the see-through bars and panels, then how rows and buttons feel. */
@Suppress("LongMethod")
@Composable
internal fun EffectsGroups(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.custom_glass, 2) {
        Choice(R.string.custom_glass_detail) {
            FlowFolioSegmented(
                listOf(R.string.glass_off, R.string.glass_soft, R.string.glass_frosted, R.string.glass_crystal)
                    .map { stringResource(it) },
                GlassMode.entries.indexOf(Options.glass(o)),
                { actions.onOption(Options.GLASS, GlassMode.entries[it].name) }
            )
        }
        com.flowfolio.core.designsystem.GlassPreview(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        )
        Divider()
        SwitchRow(R.string.glass_fine_tune, R.string.glass_fine_tune_detail, Options.on(o, Options.GLASS_FINE, false), {
            actions.onOption(Options.GLASS_FINE, if (it) "1" else "0")
        })
        Divider()
        SwitchRow(
            R.string.glass_where_bar,
            R.string.glass_where_bar_detail,
            Options.on(
                o,
                Options.GLASS_TAB_BAR,
                true
            ),
            {
                actions.onOption(Options.GLASS_TAB_BAR, if (it) "1" else "0")
            }
        )
        Divider()
        SwitchRow(
            R.string.glass_where_panels,
            R.string.glass_where_panels_detail,
            Options.on(
                o,
                Options.GLASS_PANELS,
                true
            ),
            {
                actions.onOption(Options.GLASS_PANELS, if (it) "1" else "0")
            }
        )
        Divider()
        SwitchRow(
            R.string.glass_readable,
            R.string.glass_readable_detail,
            Options.on(
                o,
                Options.GLASS_READABLE,
                true
            ),
            {
                actions.onOption(Options.GLASS_READABLE, if (it) "1" else "0")
            }
        )
        Divider()
        Choice(R.string.glass_reader) {
            FlowFolioSegmented(
                listOf(R.string.glass_off, R.string.glass_reader_blur, R.string.glass_reader_liquid)
                    .map { stringResource(it) },
                Options.readerGlass(o),
                { actions.onOption(Options.READER_GLASS, it.toString()) }
            )
        }
    }
    if (Options.glass(o) != GlassMode.OFF &&
        Options.on(o, Options.GLASS_FINE, false)
    ) {
        GlassCustomGroup(settings, actions)
    }
    Group(R.string.feel_group, 5) {
        SwitchRow(
            R.string.feel_section_colours,
            R.string.feel_section_colours_detail,
            Options.on(
                o,
                Options.SECTION_COLOURS,
                false
            ),
            {
                actions.onOption(Options.SECTION_COLOURS, if (it) "1" else "0")
            }
        )
        Divider()
        SwitchRow(R.string.feel_press, R.string.feel_press_detail, Options.on(o, Options.PRESS_FEEL, true), {
            actions.onOption(Options.PRESS_FEEL, if (it) "1" else "0")
        })
    }
}

/** Library, after import: how covers look, then keeping the library in order. */
@Composable
internal fun LibraryExtras(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.custom_covers, 4) {
        // The library's totals band (moved here from Appearance, where it sat apart from the rest of the library).
        ChoiceRow(
            R.string.settings_stats_band,
            R.string.settings_stats_band_detail,
            listOf(R.string.stats_band_collapsed, R.string.stats_band_expanded, R.string.stats_band_hidden),
            com.flowfolio.core.model.StatsBand.entries.indexOf(settings.statsBand)
        ) { actions.onStatsBand(com.flowfolio.core.model.StatsBand.entries[it]) }
        Divider()
        Choice(R.string.custom_cover_size) {
            // Only the sizes that look different on this screen; a saved size left out shows as the one it looks like.
            val base = booksPerRow()
            val sizes = coverSizesFor(base)
            val now = booksAcross(base, Options.coverSizes[Options.coverSizeIndex(o)])
            FlowFolioSegmented(
                sizes.map { "${Options.coverSizes[it]}x" },
                sizes.indexOfFirst { booksAcross(base, Options.coverSizes[it]) == now },
                { actions.onOption(Options.COVER_SIZE, sizes[it].toString()) }
            )
        }
        Divider()
        Choice(R.string.custom_columns) {
            FlowFolioSegmented(
                listOf(stringResource(R.string.custom_columns_auto)) + (2..6).map { it.toString() },
                Options.columns(o).let { if (it == 0) 0 else it - 1 },
                { actions.onOption(Options.COLUMNS, if (it == 0) "0" else (it + 1).toString()) }
            )
        }
        Divider()
        Choice(R.string.custom_cover_radius) {
            FlowFolioSegmented(
                Options.coverRadiusDp.map { it.toString() },
                Options.coverRadiusIndex(o),
                { actions.onOption(Options.COVER_RADIUS, it.toString()) }
            )
        }
    }
    LibraryUpkeepGroup(actions, 5)
}

/** Reading, after spreads and turns: what taps and the volume buttons do, the bookmark, warmth and orientation. */
@Suppress("LongMethod")
@Composable
internal fun ReadingExtras(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.reading_taps, 3) {
        listOf(
            R.string.reading_tap_left to Options.TAP_LEFT,
            R.string.reading_tap_centre to Options.TAP_CENTRE,
            R.string.reading_tap_right to Options.TAP_RIGHT
        ).forEachIndexed { i, (label, key) ->
            if (i > 0) Divider()
            ChoiceSheetRow(
                label,
                null,
                listOf(
                    SheetChoice(
                        stringResource(R.string.reading_tap_usual),
                        stringResource(R.string.reading_tap_usual_detail)
                    ),
                    SheetChoice(
                        stringResource(R.string.reading_tap_back),
                        stringResource(R.string.reading_tap_back_detail)
                    ),
                    SheetChoice(
                        stringResource(R.string.reading_tap_next),
                        stringResource(R.string.reading_tap_next_detail)
                    ),
                    SheetChoice(
                        stringResource(R.string.reading_tap_bars),
                        stringResource(R.string.reading_tap_bars_detail)
                    ),
                    SheetChoice(
                        stringResource(R.string.reading_tap_nothing),
                        stringResource(R.string.reading_tap_nothing_detail)
                    )
                ),
                Options.tapAction(o, key)
            ) { actions.onOption(key, it.toString()) }
        }
        Divider()
        Choice(R.string.reading_volume) {
            FlowFolioSegmented(
                listOf(R.string.reading_volume_off, R.string.reading_volume_down, R.string.reading_volume_up)
                    .map { stringResource(it) },
                Options.volumeKeys(o),
                { actions.onOption(Options.VOLUME_KEYS, it.toString()) }
            )
        }
    }
    Group(R.string.reading_bookmark, 4) {
        Choice(R.string.reading_bookmark_detail) {
            BookmarkDesignPicker(
                Options.bookmarkDesign(o),
                { actions.onOption(Options.BOOKMARK_DESIGN, it.name) }
            )
        }
    }
    Group(R.string.reading_screen, 5) {
        Choice(R.string.reading_blue) {
            FlowFolioSlider(
                Options.warmth(o),
                { actions.onOption(Options.WARMTH, it.toString()) },
                label = stringResource(R.string.reading_blue)
            )
        }
        Divider()
        Choice(R.string.reading_orientation) {
            FlowFolioSegmented(
                listOf(
                    R.string.reading_orient_auto,
                    R.string.reading_orient_portrait,
                    R.string.reading_orient_landscape
                )
                    .map { stringResource(it) },
                Options.orientationIndex(o),
                { actions.onOption(Options.ORIENTATION, Options.orientations[it]) }
            )
        }
    }
}

/** Start-up and tabs: which tab opens, reopening the last book, tab order, and which tabs show. */
@Composable
private fun StartupGroup(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.custom_startup, 5) {
        Choice(R.string.custom_start_tab) {
            FlowFolioSegmented(
                START_TABS.map { stringResource(it.second) },
                START_TABS.indexOfFirst { it.first == Options.startTab(o) }.coerceAtLeast(0),
                { actions.onOption(Options.START_TAB, START_TABS[it].first) }
            )
        }
        Divider()
        SwitchRow(R.string.custom_open_last, R.string.custom_open_last_detail, Options.openLast(o), {
            actions.onOption(Options.OPEN_LAST, if (it) "1" else "0")
        })
        Divider()
        SwitchRow(R.string.custom_recommended, R.string.custom_recommended_detail, Options.recommended(o), {
            actions.onOption(Options.RECOMMENDED, if (it) "1" else "0")
        })
        Divider()
        Choice(R.string.custom_tab_order) {
            FlowFolioSegmented(
                listOf(
                    R.string.custom_order_usual,
                    R.string.custom_order_tools_first,
                    R.string.custom_order_notebook_first
                )
                    .map { stringResource(it) },
                TAB_ORDERS.indexOfFirst {
                    it.substringBefore(',') == o[Options.TAB_ORDER].orEmpty().substringBefore(',')
                }.coerceAtLeast(0),
                { actions.onOption(Options.TAB_ORDER, TAB_ORDERS[it]) }
            )
        }
    }
    Group(R.string.custom_tabs, 6) {
        val hidden = Options.hiddenTabs(o)
        HIDEABLE_TABS.forEachIndexed { i, (route, label) ->
            if (i > 0) Divider()
            SwitchRow(label, null, route !in hidden, { on ->
                val next = if (on) hidden - route else hidden + route
                actions.onOption(Options.HIDDEN_TABS, next.joinToString(","))
            })
        }
    }
}

/** The papers Auto uses by day and by night. */
@Composable
private fun PaperGroup(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.custom_daynight, 3) {
        Choice(R.string.custom_day_paper) {
            FlowFolioSegmented(
                listOf(R.string.custom_paper_auto, R.string.custom_paper_paper, R.string.custom_paper_sepia)
                    .map { stringResource(it) },
                Options.dayPaperIndex(o),
                { actions.onOption(Options.DAY_PAPER, Options.dayPapers[it]) }
            )
        }
        Divider()
        Choice(R.string.custom_night_paper) {
            FlowFolioSegmented(
                listOf(R.string.custom_paper_black, R.string.custom_paper_night, R.string.custom_paper_rustic)
                    .map { stringResource(it) },
                Options.nightPaperIndex(o),
                { actions.onOption(Options.NIGHT_PAPER, Options.nightPapers[it]) }
            )
        }
    }
}

/** The home-screen widgets' colours and how see-through their background is. */
@Composable
private fun WidgetGroup(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.custom_widgets, 4) {
        Choice(R.string.custom_widget_theme) {
            FlowFolioSegmented(
                listOf(R.string.custom_widget_follow, R.string.custom_widget_light, R.string.custom_widget_dark)
                    .map { stringResource(it) },
                Options.widgetTheme(o),
                { actions.onOption(Options.WIDGET_THEME, it.toString()) }
            )
        }
        Divider()
        Choice(R.string.custom_widget_background) {
            FlowFolioSegmented(
                listOf(
                    R.string.custom_widget_solid,
                    R.string.custom_widget_soft,
                    R.string.custom_widget_glassy,
                    R.string.custom_widget_clear
                ).map { stringResource(it) },
                Options.widgetOpacityIndex(o),
                { actions.onOption(Options.WIDGET_OPACITY, it.toString()) }
            )
        }
    }
}

private val TAB_ORDERS = listOf("", "tools,home,library,notebook", "notebook,home,library,tools")

@Composable
private fun ColumnScope.Choice(label: Int, content: @Composable () -> Unit) {
    Text(
        stringResource(label),
        style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)
    )
    Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) { content() }
}

/**
 * Glass → Customise, from Lede: every part of the glass on its own slider or switch, starting from the preset's
 * values; Reset gives the preset back. Each slider saves when let go, and the sample above shows it at once.
 */
@Composable
private fun GlassCustomGroup(settings: UserSettings, actions: SettingsActions) {
    val look = Options.glassLook(settings.options)
    Group(R.string.glass_customise, 3) {
        GlassSlider(R.string.glass_blur, look.blurDp / MAX_BLUR, { "${(it * MAX_BLUR).roundToInt()} dp" }) {
            actions.onOption(Options.GLASS_BLUR, (it * MAX_BLUR).toString())
        }
        GlassSlider(R.string.glass_frost, look.frost, PERCENT) { actions.onOption(Options.GLASS_FROST, it.toString()) }
        GlassSlider(R.string.glass_tint, look.themeTint / MAX_TINT, { percent(it * MAX_TINT) }) {
            actions.onOption(Options.GLASS_TINT, (it * MAX_TINT).toString())
        }
        GlassSlider(
            R.string.glass_saturation,
            (look.saturation - MIN_SATURATION) / SATURATION_SPAN,
            { percent(MIN_SATURATION + it * SATURATION_SPAN) }
        ) { actions.onOption(Options.GLASS_SATURATION, (MIN_SATURATION + it * SATURATION_SPAN).toString()) }
        GlassSlider(R.string.glass_grain, look.grain / MAX_GRAIN, { percent(it * MAX_GRAIN) }) {
            actions.onOption(Options.GLASS_GRAIN, (it * MAX_GRAIN).toString())
        }
        GlassSlider(R.string.glass_shine, look.shine / MAX_SHINE, { percent(it * MAX_SHINE) }) {
            actions.onOption(Options.GLASS_SHINE, (it * MAX_SHINE).toString())
        }
        GlassSlider(R.string.glass_rim, look.rim, PERCENT) { actions.onOption(Options.GLASS_RIM, it.toString()) }
        Divider()
        SwitchRow(
            R.string.glass_refraction,
            if (LiquidGlassSupported) R.string.glass_refraction_detail else R.string.glass_liquid_unsupported,
            look.refraction,
            { actions.onOption(Options.GLASS_REFRACTION, if (it) "1" else "0") }
        )
        Divider()
        SwitchRow(R.string.glass_outline, R.string.glass_outline_detail, look.outline, {
            actions.onOption(Options.GLASS_OUTLINE, if (it) "1" else "0")
        })
        if (look.customised) {
            Divider()
            ActionRow(R.string.glass_reset, R.string.glass_reset_detail) { actions.onClearOptions(Options.glassCustom) }
        }
    }
}

@Composable
private fun GlassSlider(label: Int, value: Float, readout: (Float) -> String, onSet: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            stringResource(label),
            style = FlowFolioType.rowLabel.merge(FlowFolio.title)
        )
        com.flowfolio.core.designsystem.FlowFolioSlider(
            value.coerceIn(0f, 1f),
            onValueChangeFinished = onSet,
            label = stringResource(label),
            readout = readout
        )
    }
}

private fun percent(v: Float) = "${(v * HUNDRED).roundToInt()}%"
private const val HUNDRED = 100
private val PERCENT: (Float) -> String = ::percent
private const val MAX_BLUR = 40f
private const val MAX_GRAIN = 0.3f
private const val MAX_SHINE = 0.4f
private const val MAX_TINT = 0.8f
private const val MIN_SATURATION = 0.5f
private const val SATURATION_SPAN = 2f

/** The tab bar (ideas from Lede): names under the icons or not, its height, and the sliding pill. */
@Composable
private fun TabBarGroup(settings: UserSettings, actions: SettingsActions) {
    val o = settings.options
    Group(R.string.tabbar_group, 7) {
        ChoiceRow(
            R.string.tabbar_labels,
            R.string.tabbar_labels_detail,
            listOf(R.string.tabbar_labels_all, R.string.tabbar_labels_none, R.string.tabbar_labels_chosen),
            Options.tabLabels(o)
        ) { actions.onOption(Options.TAB_LABELS, it.toString()) }
        Divider()
        ChoiceRow(
            R.string.tabbar_height,
            R.string.tabbar_height_detail,
            listOf(R.string.tabbar_height_compact, R.string.tabbar_height_standard, R.string.tabbar_height_tall),
            Options.tabHeight(o)
        ) { actions.onOption(Options.TAB_HEIGHT, it.toString()) }
        Divider()
        SwitchRow(R.string.tabbar_sliding, R.string.tabbar_sliding_detail, Options.on(o, Options.SLIDING_TABS, true), {
            actions.onOption(Options.SLIDING_TABS, if (it) "1" else "0")
        })
    }
}
