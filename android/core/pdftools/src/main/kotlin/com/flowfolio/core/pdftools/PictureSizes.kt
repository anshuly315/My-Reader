@file:Suppress("MagicNumber")

package com.flowfolio.core.pdftools

import com.tom_roush.pdfbox.contentstream.PDFStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.DrawObject
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.contentstream.operator.OperatorName
import com.tom_roush.pdfbox.contentstream.operator.state.Concatenate
import com.tom_roush.pdfbox.contentstream.operator.state.Restore
import com.tom_roush.pdfbox.contentstream.operator.state.Save
import com.tom_roush.pdfbox.contentstream.operator.state.SetGraphicsStateParameters
import com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.util.IdentityHashMap
import kotlin.math.hypot

/** A size on paper, in inches. */
internal data class Inches(val width: Float, val height: Float)

/**
 * Reads the pages to learn how big each picture is drawn, the biggest where it is drawn more than once, so that its
 * resolution can be judged by the page and not by its pixels alone.
 */
internal class PictureSizes(private val doc: PDDocument) : PDFStreamEngine() {
    private val drawn = IdentityHashMap<COSStream, Inches>()

    init {
        listOf(Concatenate(), DrawObject(), SetGraphicsStateParameters(), Save(), Restore(), SetMatrix())
            .forEach { addOperator(it) }
    }

    /** The drawn size of each picture the pages show. One a page's drawing could not be read for is missing. */
    fun measure(): Map<COSStream, Inches> {
        for (page in doc.pages) runCatching { processPage(page) }
        return drawn
    }

    override fun processOperator(operator: Operator, operands: List<COSBase>) {
        if (operator.name == OperatorName.DRAW_OBJECT) {
            (operands.firstOrNull() as? COSName)?.let { picture(it) }?.let { note(it) }
        }
        super.processOperator(operator, operands)
    }

    /** The picture called [name], without decoding it. */
    private fun picture(name: COSName): COSStream? {
        val all = resources?.cosObject?.getDictionaryObject(COSName.XOBJECT) as? COSDictionary
        return (all?.getDictionaryObject(name) as? COSStream)
            ?.takeIf { it.getCOSName(COSName.SUBTYPE) == COSName.IMAGE }
    }

    /** A picture fills a unit square, so the matrix it is drawn with holds its size. */
    private fun note(stream: COSStream) {
        val m = graphicsState.currentTransformationMatrix
        val width = hypot(m.scaleX, m.shearY) / POINTS
        val height = hypot(m.shearX, m.scaleY) / POINTS
        val before = drawn[stream]
        drawn[stream] = Inches(maxOf(width, before?.width ?: 0f), maxOf(height, before?.height ?: 0f))
    }

    private companion object {
        const val POINTS = 72f
    }
}
