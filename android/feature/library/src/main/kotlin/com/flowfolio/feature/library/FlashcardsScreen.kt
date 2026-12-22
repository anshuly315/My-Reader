package com.flowfolio.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.data.Flashcard
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioProgressBar
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.designsystem.chromeBottom
import com.flowfolio.core.designsystem.chromeStart

/** Flashcards of the words looked up while reading: the word, then a tap turns it over. Reached from the Notebook. */
@Composable
fun FlashcardsScreen(onBack: () -> Unit, viewModel: FlashcardsViewModel = hiltViewModel()) {
    val round by viewModel.round.collectAsStateWithLifecycle()
    FlashcardsContent(round, onBack, viewModel::turn, viewModel::answer, viewModel::start)
}

@Composable
internal fun FlashcardsContent(
    round: FlashcardRound,
    onBack: () -> Unit,
    onTurn: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onMore: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .chromeStart()
            .chromeBottom()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = libraryGutter()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(Modifier.widthIn(max = CARD_WIDTH).fillMaxSize()) {
            PageHeader(R.string.flashcards_title, R.string.flashcards_slogan, onBack)
            val card = round.card
            when {
                round.loading -> Unit

                card != null -> {
                    FlowFolioProgressBar(
                        round.done.toFloat() / round.size.coerceAtLeast(1),
                        Modifier.padding(vertical = 14.dp)
                    )
                    key(card.key, round.queue.size) {
                        CardFace(card, round.turned, onTurn, Modifier.weight(1f).padding(vertical = 8.dp))
                    }
                    Answers(round.turned, onTurn, onAnswer)
                }

                else -> RoundOver(round, onMore, onBack)
            }
        }
    }
}

@Composable
private fun CardFace(card: Flashcard, turned: Boolean, onTurn: () -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(26.dp)
    val turn by animateFloatAsState(if (turned) HALF_TURN else 0f, Motion.springSpec(), label = "cardTurn")
    val back = turn > HALF_TURN / 2
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = turn
                cameraDistance = CAMERA * density
            }
            .card(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.flashcards_turn), onClick = onTurn)
            .testTag(LibraryTestTags.FLASHCARD),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                // The back is drawn turned round, so it is turned again to read the right way.
                .graphicsLayer { rotationY = if (back) HALF_TURN else 0f }
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                card.word,
                style = FlowFolioType.heroTitle.copy(fontSize = 30.sp, lineHeight = 36.sp, color = p.ink),
                textAlign = TextAlign.Center
            )
            if (back) {
                card.translation?.let {
                    Text(
                        it,
                        style = FlowFolioType.rowLabel.copy(fontSize = 18.sp, color = p.accent),
                        textAlign = TextAlign.Center
                    )
                }
                card.partOfSpeech?.let {
                    Text(it, style = FlowFolioType.body.copy(fontStyle = FontStyle.Italic, color = p.ink2))
                }
                card.definition?.let {
                    Text(it, style = FlowFolioType.body.copy(color = p.ink), textAlign = TextAlign.Center)
                }
            } else {
                Text(
                    stringResource(R.string.flashcards_tap),
                    style = FlowFolioType.body.copy(fontSize = 13.sp, color = p.ink3)
                )
            }
        }
    }
}

@Composable
private fun Answers(turned: Boolean, onTurn: () -> Unit, onAnswer: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (turned) {
            FlowFolioButton(
                stringResource(R.string.flashcards_again),
                { onAnswer(false) },
                Modifier.testTag(LibraryTestTags.FLASHCARD_AGAIN),
                style = ButtonStyle.GHOST
            )
            FlowFolioButton(
                stringResource(R.string.flashcards_known),
                { onAnswer(true) },
                Modifier.testTag(LibraryTestTags.FLASHCARD_KNOWN)
            )
        } else {
            FlowFolioButton(stringResource(R.string.flashcards_show), onTurn, style = ButtonStyle.GHOST)
        }
    }
}

/** Nothing to ask: the round is done, nothing is due today, or no word has been saved yet. */
@Composable
private fun RoundOver(round: FlashcardRound, onMore: () -> Unit, onBack: () -> Unit) {
    val p = FlowFolio.palette
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SceneArt(if (round.any) Scene.FINISHED else Scene.EMPTY_NOTEBOOK)
        Text(
            when {
                !round.any -> stringResource(R.string.flashcards_empty)
                round.size == 0 -> stringResource(R.string.flashcards_nothing_due)
                else -> pluralStringResource(R.plurals.flashcards_done, round.size, round.size)
            },
            style = FlowFolioType.body.copy(color = p.ink2),
            textAlign = TextAlign.Center
        )
        if (round.left > 0) {
            FlowFolioButton(stringResource(R.string.flashcards_more, round.left), onMore)
        } else {
            FlowFolioButton(stringResource(R.string.action_back), onBack, style = ButtonStyle.GHOST)
        }
    }
}

private const val HALF_TURN = 180f
private const val CAMERA = 14f
private val CARD_WIDTH = 560.dp
