package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The paper ticket on a shelf's edge under a book: its title and, as a line along the ticket's foot, how much of it is
 * read ([progress], 0 to 1). The book above says the same to a screen reader.
 */
@Composable
fun ShelfTicket(title: String, progress: Float, finished: Boolean, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val paper = if (p.dark) TICKET_DARK else TICKET
    val read = if (finished) TICKET_DONE else TICKET_READ
    Box(
        modifier
            .height(TICKET_HEIGHT)
            .clearAndSetSemantics {}
            .drawBehind {
                val round = CornerRadius(2.dp.toPx())
                drawRoundRect(shade(CONTACT_SHADE), Offset(0f, 1.dp.toPx()), size, round)
                drawRoundRect(paper, cornerRadius = round)
                val line = 2.dp.toPx()
                val done = if (finished) 1f else progress.coerceIn(0f, 1f)
                drawRect(read, Offset(0f, size.height - line), Size(size.width * done, line))
            }
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            title,
            style = FlowFolioType.tileDetail.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = TICKET_INK,
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The top of the bookcase: a wider board with a moulding under it. */
@Composable
fun BookcaseTop(look: ShelfLook, modifier: Modifier = Modifier) =
    if (look.cabinet) CabinetTop(look, modifier) else Moulding(look, TOP_BOARD, TOP_REED, true, modifier)

/** What the bookcase stands on. The cabinet's drawer has a card saying which books these are ([label]). */
@Composable
fun BookcaseFoot(look: ShelfLook, label: String, modifier: Modifier = Modifier) =
    if (look.cabinet) CabinetFoot(look, label, modifier) else Moulding(look, FOOT_BOARD, FOOT_REED, false, modifier)

@Composable
private fun Moulding(look: ShelfLook, height: Dp, reed: Dp, boardFirst: Boolean, modifier: Modifier) {
    Spacer(
        modifier.fillMaxWidth().height(height + reed).drawWithCache {
            val wood = look.boardBrush(this, 0f, 0)
            val board = height.toPx()
            val split = if (boardFirst) board else reed.toPx()
            onDrawBehind {
                boardFront(look, wood, Rect(0f, 0f, size.width, split))
                boardFront(look, wood, Rect(0f, split, size.width, size.height))
                val thin = if (boardFirst) Rect(0f, split, size.width, size.height) else Rect(0f, 0f, size.width, split)
                drawRect(shade(REED_SHADE), thin.topLeft, thin.size)
            }
        }
    )
}

/** A small piece of a bookcase, for choosing between materials: its back with a board across it. */
fun Modifier.shelfSample(look: ShelfLook): Modifier = if (look.cabinet) cabinetSample(look) else openSample(look)

private fun Modifier.openSample(look: ShelfLook): Modifier = drawWithCache {
    val board = size.height * SAMPLE_BOARD
    val front = size.height * SAMPLE_FRONT
    val back = look.back.brush(SAMPLE_TILE.toPx())
    val across = if (look.planks) board * look.boards.picture.width / look.boards.picture.height else SAMPLE_TILE.toPx()
    val wood = look.boards.brush(across, Offset(0f, front))
    onDrawBehind {
        drawRect(back, colorFilter = look.back.filter)
        boardFront(look, wood, Rect(0f, front, size.width, front + board))
        val below = Rect(0f, front + board, size.width, size.height)
        drawRect(
            Brush.verticalGradient(listOf(shade(UNDER_SHELF), Color.Transparent), below.top, below.bottom),
            below.topLeft,
            below.size
        )
    }
}

private val TICKET_HEIGHT = 19.dp
internal val TICKET = Color(0xFFFAF4E6)
internal val TICKET_DARK = lerp(TICKET, Color.Black, 0.16f)
internal val TICKET_INK = Color(0xFF33281E)
private val TICKET_READ = Color(0xFF9A5530)
private val TICKET_DONE = Color(0xFF4C7F5F)
private val SAMPLE_TILE = 96.dp
private const val SAMPLE_FRONT = 0.58f
private const val SAMPLE_BOARD = 0.24f
private val TOP_BOARD = 16.dp
private val TOP_REED = 6.dp
private val FOOT_BOARD = 20.dp
private val FOOT_REED = 5.dp
private const val REED_SHADE = 0.2f
