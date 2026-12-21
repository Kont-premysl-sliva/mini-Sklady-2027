package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.EditableContractTemplate
import com.example.data.EditableVopTemplate
import com.example.data.Koje
import com.example.data.Rezervace
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN_X // 527f
    private const val BODY_INDENT_X = MARGIN_X + 16f
    private const val BODY_INDENT_WIDTH = PAGE_WIDTH - BODY_INDENT_X - MARGIN_X // 511f

    data class ContractLayoutMetrics(
        val qrTop: Int,
        val qrSize: Int,
        val page1StartY: Float,
        val page1LineHeight: Float,
        val page2StartY: Float,
        val page2LineHeight: Float,
        val sigMinTop: Float,
        val sigMaxTop: Float,
        val page1BottomY: Float = PAGE_HEIGHT - 46f,
        val page2BottomY: Float = PAGE_HEIGHT - 46f
    )

    data class PageSpacing(
        val lineHeight: Float,
        val paragraphGap: Float,
        val sectionGapBefore: Float,
        val sectionGapAfter: Float,
        val partiesGapAfter: Float,
        val tableGapBefore: Float,
        val tableGapAfter: Float,
        val signatureTopGap: Float
    )

    private sealed class FlowItem {
        data class Heading(val text: String) : FlowItem()
        data class Paragraph(val numberPrefix: String, val text: String) : FlowItem()
        object RentTable : FlowItem()
    }

    private sealed class PlacedElement {
        data class Heading(val text: String) : PlacedElement()
        data class ParagraphSlice(
            val numberPrefix: String?,
            val lines: List<WrappedLine>,
            val isEndOfParagraph: Boolean
        ) : PlacedElement()
        object RentTable : PlacedElement()
    }

    private data class WrappedLine(
        val text: String,
        val isLastOfSubParagraph: Boolean
    )

    data class SolvedContractLayout(
        val bodyFontSize: Float,
        val titleFontSize: Float,
        val subtitleBoldFontSize: Float,
        val subtitleFontSize: Float,
        val headingFontSize: Float,
        val tableFontSize: Float,
        val smallFontSize: Float,
        val page1Spacing: PageSpacing,
        val page2Spacing: PageSpacing,
        val measuredPage1EndY: Float,
        val measuredPage2EndY: Float
    )

    private data class PaginatedContract(
        val page1Elements: List<PlacedElement>,
        val page2Elements: List<PlacedElement>,
        val page1EndY: Float,
        val page2EndY: Float
    )

    fun computeLayoutMetrics(includeLetterhead: Boolean): ContractLayoutMetrics =
        if (includeLetterhead) {
            ContractLayoutMetrics(
                qrTop = 72,
                qrSize = 66,
                page1StartY = 90f,
                page1LineHeight = 13.4f,
                page2StartY = 54f,
                page2LineHeight = 13.4f,
                sigMinTop = PAGE_HEIGHT - 134f, // 708f -> ends safely above Page 2 navy footer (~808f)
                sigMaxTop = PAGE_HEIGHT - 106f, // 736f -> +56f = 792f < 808f
                page1BottomY = PAGE_HEIGHT - 46f, // 796f (navy footer starts ~808f)
                page2BottomY = PAGE_HEIGHT - 48f  // 794f (matches sigMaxTop + 58f)
            )
        } else {
            ContractLayoutMetrics(
                qrTop = 26,
                qrSize = 70,
                page1StartY = 46f,
                page1LineHeight = 13.8f,
                page2StartY = 42f,
                page2LineHeight = 13.8f,
                sigMinTop = PAGE_HEIGHT - 120f,
                sigMaxTop = PAGE_HEIGHT - 92f,  // 750f -> +56f = 806f
                page1BottomY = PAGE_HEIGHT - 32f, // 810f
                page2BottomY = PAGE_HEIGHT - 34f  // 808f (matches sigMaxTop + 58f)
            )
        }

    fun bitmapToBase64Png(bitmap: Bitmap?): String? {
        if (bitmap == null) return null
        return try {
            val maxW = 480
            val scaled = if (bitmap.width > maxW) {
                val ratio = maxW.toFloat() / bitmap.width.toFloat()
                Bitmap.createScaledBitmap(bitmap, maxW, (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
            if (scaled !== bitmap) scaled.recycle()
            "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun base64ToBitmap(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank()) return null
        return try {
            val raw = dataUri.substringAfter(",", dataUri)
            val bytes = Base64.decode(raw, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun generatePdf(
        context: Context,
        rezervace: Rezervace,
        assignedKoje: Koje? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = false,
        contractTemplate: EditableContractTemplate = EditableContractTemplate.default(),
        vopTemplate: EditableVopTemplate? = null
    ) {
        val contractData = RentalContractData.from(koje = assignedKoje, rezervace = rezervace)
        generateRentalContractPdf(
            context = context,
            data = contractData,
            signatureBitmap = null,
            includeLetterhead = includeLetterhead,
            attachVop = attachVop,
            contractTemplate = contractTemplate,
            vopTemplate = vopTemplate
        )
    }

    fun generateContractMap(
        context: Context,
        koje: Koje,
        jmeno: String,
        telefon: String,
        signatureBitmap: Bitmap?,
        smsCode: String,
        rezervace: Rezervace? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = false,
        contractTemplate: EditableContractTemplate = EditableContractTemplate.default(),
        vopTemplate: EditableVopTemplate? = null
    ) {
        val contractData = RentalContractData.from(
            koje = koje,
            rezervace = rezervace,
            overrideJmeno = jmeno,
            overrideTelefon = telefon,
            smsCode = smsCode
        )
        generateRentalContractPdf(
            context = context,
            data = contractData,
            signatureBitmap = signatureBitmap,
            includeLetterhead = includeLetterhead,
            attachVop = attachVop,
            contractTemplate = contractTemplate,
            vopTemplate = vopTemplate
        )
    }

    fun generateStandaloneVopPdf(
        context: Context,
        vopTemplate: EditableVopTemplate,
        share: Boolean
    ) {
        if (!vopTemplate.isCustomized()) {
            if (share) VopDocument.shareStandaloneVopPdf(context) else VopDocument.openStandaloneVopPdf(context)
            return
        }
        val doc = PdfDocument()
        val pageCount = appendCustomVopPages(doc, vopTemplate, startPageNumber = 1)
        val fileName = "MiniSklady_VOP_upravene_${System.currentTimeMillis()}.pdf"
        if (share) {
            saveAndSharePdf(context, doc, fileName, "Odeslat / sdílet upravené VOP ($pageCount stran PDF)")
        } else {
            saveAndOpenPdf(context, doc, fileName, "Otevřít upravené VOP ($pageCount stran PDF)")
        }
    }

    private fun buildFlowItems(
        data: RentalContractData,
        tpl: EditableContractTemplate
    ): List<FlowItem> = buildList {
        add(FlowItem.Heading(tpl.article1Title))
        add(FlowItem.Paragraph("1.", tpl.article1P1))
        add(FlowItem.Paragraph("2.", tpl.renderArticle1P2(data.cipPocetKs)))

        add(FlowItem.Heading(tpl.article2Title))
        add(FlowItem.Paragraph("1.", tpl.article2P1))
        add(FlowItem.RentTable)
        add(FlowItem.Paragraph("2.", tpl.renderArticle2P2(data.kauce)))

        add(FlowItem.Heading(tpl.article3Title))
        tpl.article3Paragraphs.forEachIndexed { idx, p -> add(FlowItem.Paragraph("${idx + 1}.", p)) }

        add(FlowItem.Heading(tpl.article4Title))
        tpl.article4Paragraphs.forEachIndexed { idx, p -> add(FlowItem.Paragraph("${idx + 1}.", p)) }

        add(FlowItem.Heading(tpl.article5Title))
        tpl.article5Paragraphs.forEachIndexed { idx, p -> add(FlowItem.Paragraph("${idx + 1}.", p)) }

        add(FlowItem.Heading(tpl.article6Title))
        tpl.article6Paragraphs.forEachIndexed { idx, p -> add(FlowItem.Paragraph("${idx + 1}.", p)) }
    }

    private fun wrapParagraphDetailed(text: String, bodyPaint: Paint): List<WrappedLine> {
        val out = mutableListOf<WrappedLine>()
        for (sub in text.split('\n')) {
            val wrapped = RentalContractTemplate.wrapLines(sub, BODY_INDENT_WIDTH, bodyPaint::measureText)
            if (wrapped.isEmpty()) {
                out.add(WrappedLine("", isLastOfSubParagraph = true))
            } else {
                wrapped.forEachIndexed { idx, ln ->
                    out.add(WrappedLine(ln, isLastOfSubParagraph = idx == wrapped.lastIndex))
                }
            }
        }
        return out
    }

    private fun measurePage1HeaderAndPartiesEndY(
        data: RentalContractData,
        contractTemplate: EditableContractTemplate,
        metrics: ContractLayoutMetrics,
        bodySize: Float,
        sp: PageSpacing,
        bodyPaint: Paint,
        bodyBoldPaint: Paint
    ): Float {
        var y1 = metrics.page1StartY
        y1 += bodySize * 1.56f // title -> subtitle
        y1 += bodySize * 1.20f // subtitle -> law
        y1 += bodySize * 1.95f // law -> parties

        val partyLineH = sp.lineHeight.coerceAtMost(bodySize * 1.32f)
        var yLeft = y1 + partyLineH
        contractTemplate.landlordLines.forEach { line ->
            yLeft += if (line.isBlank()) bodySize * 0.50f else partyLineH
        }

        val qrLeftF = PAGE_WIDTH - MARGIN_X - metrics.qrSize
        val rightWidth = (qrLeftF - 285f - 8f).coerceAtLeast(180f)
        var yRight = y1 + partyLineH
        if (data.najemceJmeno.isNotBlank()) {
            yRight += RentalContractTemplate.wrapLines(data.najemceJmeno, rightWidth, bodyBoldPaint::measureText).size * partyLineH
        } else {
            yRight += partyLineH
        }
        if (data.najemceAdresa.isNotBlank()) {
            yRight += RentalContractTemplate.wrapLines(data.najemceAdresa, rightWidth, bodyPaint::measureText).size * partyLineH
        } else {
            yRight += partyLineH * 1.5f
        }
        yRight = maxOf(yRight, y1 + partyLineH * 4.1f)
        yRight += partyLineH * 4f // IČ, Mobil, Mail, ČIP

        return maxOf(yLeft, yRight) + sp.partiesGapAfter
    }

    private fun paginateFlow(
        data: RentalContractData,
        contractTemplate: EditableContractTemplate,
        metrics: ContractLayoutMetrics,
        bodySize: Float,
        sp: PageSpacing,
        bodyPaint: Paint,
        bodyBoldPaint: Paint,
        page1CapY: Float = metrics.page1BottomY
    ): PaginatedContract {
        val items = buildFlowItems(data, contractTemplate)
        val p1 = mutableListOf<PlacedElement>()
        val p2 = mutableListOf<PlacedElement>()

        var onPage1 = true
        var y1 = measurePage1HeaderAndPartiesEndY(data, contractTemplate, metrics, bodySize, sp, bodyPaint, bodyBoldPaint)
        var y2 = metrics.page2StartY
        val headerH = bodySize * 2.7f
        val rowH = bodySize * 2.1f

        fun switchToPage2() {
            onPage1 = false
        }

        var idx = 0
        while (idx < items.size) {
            when (val item = items[idx]) {
                is FlowItem.Heading -> {
                    val gapBefore = if (onPage1 && p1.isNotEmpty()) sp.sectionGapBefore else if (!onPage1 && p2.isNotEmpty()) sp.sectionGapBefore else 0f
                    // Keep heading with at least 2 lines of the following paragraph (avoid orphan heading at bottom of Page 1)
                    val nextItem = items.getOrNull(idx + 1)
                    val minFollowingHeight = when (nextItem) {
                        is FlowItem.Paragraph -> {
                            val lines = wrapParagraphDetailed(nextItem.text, bodyPaint)
                            minOf(2, lines.size) * sp.lineHeight
                        }
                        is FlowItem.RentTable -> sp.tableGapBefore + headerH + rowH
                        else -> 0f
                    }
                    if (onPage1 && y1 + gapBefore + sp.sectionGapAfter + minFollowingHeight > page1CapY) {
                        switchToPage2()
                    }
                    if (onPage1) {
                        if (p1.isNotEmpty()) y1 += sp.sectionGapBefore
                        p1.add(PlacedElement.Heading(item.text))
                        y1 += sp.sectionGapAfter
                    } else {
                        if (p2.isNotEmpty()) y2 += sp.sectionGapBefore
                        p2.add(PlacedElement.Heading(item.text))
                        y2 += sp.sectionGapAfter
                    }
                }

                is FlowItem.RentTable -> {
                    val needed = sp.tableGapBefore + headerH + rowH + sp.tableGapAfter
                    if (onPage1 && y1 + needed > page1CapY) {
                        switchToPage2()
                    }
                    if (onPage1) {
                        p1.add(PlacedElement.RentTable)
                        y1 += needed
                    } else {
                        p2.add(PlacedElement.RentTable)
                        y2 += needed
                    }
                }

                is FlowItem.Paragraph -> {
                    val lines = wrapParagraphDetailed(item.text, bodyPaint)
                    if (!onPage1) {
                        p2.add(PlacedElement.ParagraphSlice(item.numberPrefix, lines, isEndOfParagraph = true))
                        y2 += lines.size * sp.lineHeight + sp.paragraphGap
                    } else {
                        val fullHeight = lines.size * sp.lineHeight
                        if (y1 + fullHeight <= page1CapY) {
                            p1.add(PlacedElement.ParagraphSlice(item.numberPrefix, lines, isEndOfParagraph = true))
                            y1 += fullHeight + sp.paragraphGap
                        } else {
                            // How many lines fit on Page 1? Avoid 1-line widows/orphans when splitting.
                            val avail = page1CapY - y1
                            val fittingLines = (avail / sp.lineHeight).toInt()
                            val remainingLines = lines.size - fittingLines
                            if (fittingLines >= 2 && remainingLines >= 2) {
                                p1.add(
                                    PlacedElement.ParagraphSlice(
                                        numberPrefix = item.numberPrefix,
                                        lines = lines.subList(0, fittingLines),
                                        isEndOfParagraph = false
                                    )
                                )
                                y1 += fittingLines * sp.lineHeight
                                switchToPage2()
                                p2.add(
                                    PlacedElement.ParagraphSlice(
                                        numberPrefix = null,
                                        lines = lines.subList(fittingLines, lines.size),
                                        isEndOfParagraph = true
                                    )
                                )
                                y2 += remainingLines * sp.lineHeight + sp.paragraphGap
                            } else {
                                switchToPage2()
                                p2.add(PlacedElement.ParagraphSlice(item.numberPrefix, lines, isEndOfParagraph = true))
                                y2 += lines.size * sp.lineHeight + sp.paragraphGap
                            }
                        }
                    }
                }
            }
            idx++
        }

        val finalP1End = if (p1.lastOrNull() is PlacedElement.ParagraphSlice && (p1.last() as PlacedElement.ParagraphSlice).isEndOfParagraph) {
            y1 - sp.paragraphGap
        } else {
            y1
        }
        val finalP2End = measurePage2ElementsEndY(data, p2, metrics, bodySize, sp)
        return PaginatedContract(p1, p2, finalP1End, finalP2End)
    }

    private fun measurePage1ElementsEndY(
        data: RentalContractData,
        contractTemplate: EditableContractTemplate,
        elements: List<PlacedElement>,
        metrics: ContractLayoutMetrics,
        bodySize: Float,
        sp: PageSpacing,
        bodyPaint: Paint,
        bodyBoldPaint: Paint
    ): Float {
        var y = measurePage1HeaderAndPartiesEndY(data, contractTemplate, metrics, bodySize, sp, bodyPaint, bodyBoldPaint)
        val headerH = bodySize * 2.7f
        val rowH = bodySize * 2.1f
        elements.forEachIndexed { idx, el ->
            when (el) {
                is PlacedElement.Heading -> {
                    if (idx > 0) y += sp.sectionGapBefore
                    y += sp.sectionGapAfter
                }
                is PlacedElement.RentTable -> {
                    y += sp.tableGapBefore + headerH + rowH + sp.tableGapAfter
                }
                is PlacedElement.ParagraphSlice -> {
                    y += el.lines.size * sp.lineHeight
                    if (el.isEndOfParagraph && idx < elements.lastIndex) {
                        y += sp.paragraphGap
                    }
                }
            }
        }
        return y
    }

    private fun measurePage2ElementsEndY(
        data: RentalContractData,
        elements: List<PlacedElement>,
        metrics: ContractLayoutMetrics,
        bodySize: Float,
        sp: PageSpacing
    ): Float {
        var y = metrics.page2StartY
        val headerH = bodySize * 2.7f
        val rowH = bodySize * 2.1f
        elements.forEachIndexed { idx, el ->
            when (el) {
                is PlacedElement.Heading -> {
                    if (idx > 0) y += sp.sectionGapBefore
                    y += sp.sectionGapAfter
                }
                is PlacedElement.RentTable -> {
                    y += sp.tableGapBefore + headerH + rowH + sp.tableGapAfter
                }
                is PlacedElement.ParagraphSlice -> {
                    y += el.lines.size * sp.lineHeight
                    if (el.isEndOfParagraph && idx < elements.lastIndex) {
                        y += sp.paragraphGap
                    }
                }
            }
        }
        val sigTop = y + sp.signatureTopGap
        val sigLineY = sigTop + 44f
        val extraLine = if (data.smsCode.isNotBlank()) 14f else 13f
        return sigLineY + extraLine
    }

    /**
     * Finds the largest unified body font size where all 6 articles + signatures flow
     * strictly across 2 pages inside safe margins, then smoothly expands per-page spacing
     * so BOTH sheets are filled evenly from top to bottom with no blank white areas.
     */
    fun solveContractLayout(
        data: RentalContractData,
        contractTemplate: EditableContractTemplate,
        includeLetterhead: Boolean
    ): SolvedContractLayout = solveContractLayoutInternal(data, contractTemplate, includeLetterhead).first

    private fun solveContractLayoutInternal(
        data: RentalContractData,
        contractTemplate: EditableContractTemplate,
        includeLetterhead: Boolean
    ): Pair<SolvedContractLayout, PaginatedContract> {
        val metrics = computeLayoutMetrics(includeLetterhead)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val maxCandidate = if (includeLetterhead) 13.6f else 14.0f
        val minCandidate = 7.6f
        var chosenBody = minCandidate
        var chosenPaginated: PaginatedContract? = null
        var candidate = maxCandidate

        while (candidate >= minCandidate - 0.001f) {
            val baseSp = baseSpacingForFont(candidate)
            bodyPaint.textSize = candidate
            bodyBoldPaint.textSize = candidate
            val pag = paginateFlow(data, contractTemplate, metrics, candidate, baseSp, bodyPaint, bodyBoldPaint)
            if (pag.page1EndY <= metrics.page1BottomY && pag.page2EndY <= metrics.page2BottomY) {
                chosenBody = candidate
                chosenPaginated = pag
                break
            }
            candidate -= 0.1f
        }

        bodyPaint.textSize = chosenBody
        bodyBoldPaint.textSize = chosenBody
        val chosenBaseSp = baseSpacingForFont(chosenBody)
        var paginated = chosenPaginated ?: paginateFlow(
            data, contractTemplate, metrics, chosenBody, chosenBaseSp, bodyPaint, bodyBoldPaint
        )

        // If greedy Page 1 packing left Page 2 shorter than Page 1, find the Page 1 cap
        // that best balances both pages so neither sheet has blank white space after spacing expansion.
        val p1Avail = (metrics.page1BottomY - metrics.page1StartY).coerceAtLeast(1f)
        val p2Avail = (metrics.page2BottomY - metrics.page2StartY).coerceAtLeast(1f)
        fun balanceScore(pag: PaginatedContract): Float {
            val f1 = (pag.page1EndY - metrics.page1StartY) / p1Avail
            val f2 = (pag.page2EndY - metrics.page2StartY) / p2Avail
            return minOf(f1, f2) - kotlin.math.abs(f1 - f2) * 0.35f
        }
        val initialF1 = (paginated.page1EndY - metrics.page1StartY) / p1Avail
        val initialF2 = (paginated.page2EndY - metrics.page2StartY) / p2Avail
        if (initialF1 - initialF2 > 0.03f) {
            var bestPag = paginated
            var bestScore = balanceScore(paginated)
            val minCap = metrics.page1StartY + p1Avail * 0.60f
            var cap = metrics.page1BottomY - chosenBaseSp.lineHeight * 0.5f
            while (cap >= minCap) {
                val candPag = paginateFlow(
                    data, contractTemplate, metrics, chosenBody, chosenBaseSp, bodyPaint, bodyBoldPaint, page1CapY = cap
                )
                if (candPag.page1EndY <= metrics.page1BottomY && candPag.page2EndY <= metrics.page2BottomY) {
                    val s = balanceScore(candPag)
                    if (s > bestScore) {
                        bestScore = s
                        bestPag = candPag
                    }
                }
                cap -= chosenBaseSp.lineHeight * 0.5f
            }
            paginated = bestPag
        }

        val p1Spacing = expandSpacingToFillPage(
            bodySize = chosenBody,
            targetBottomY = metrics.page1BottomY - 3f,
            maxBottomY = metrics.page1BottomY,
            isPage2 = false
        ) { sp ->
            measurePage1ElementsEndY(data, contractTemplate, paginated.page1Elements, metrics, chosenBody, sp, bodyPaint, bodyBoldPaint)
        }

        val p2Spacing = expandSpacingToFillPage(
            bodySize = chosenBody,
            targetBottomY = metrics.page2BottomY - 3f,
            maxBottomY = metrics.page2BottomY,
            isPage2 = true
        ) { sp ->
            measurePage2ElementsEndY(data, paginated.page2Elements, metrics, chosenBody, sp)
        }

        val finalP1End = measurePage1ElementsEndY(data, contractTemplate, paginated.page1Elements, metrics, chosenBody, p1Spacing, bodyPaint, bodyBoldPaint)
        val finalP2End = measurePage2ElementsEndY(data, paginated.page2Elements, metrics, chosenBody, p2Spacing)

        val solved = SolvedContractLayout(
            bodyFontSize = chosenBody,
            titleFontSize = (chosenBody * 1.58f).coerceIn(15.0f, 19.6f),
            subtitleBoldFontSize = (chosenBody * 1.00f).coerceIn(9.4f, 12.2f),
            subtitleFontSize = (chosenBody * 0.95f).coerceIn(8.8f, 11.6f),
            headingFontSize = (chosenBody * 1.09f).coerceIn(10.0f, 13.4f),
            tableFontSize = (chosenBody * 0.93f).coerceIn(8.6f, 11.4f),
            smallFontSize = (chosenBody * 0.76f).coerceIn(7.4f, 9.0f),
            page1Spacing = p1Spacing,
            page2Spacing = p2Spacing,
            measuredPage1EndY = finalP1End,
            measuredPage2EndY = finalP2End
        )
        return solved to paginated
    }

    private fun baseSpacingForFont(bodySize: Float): PageSpacing = PageSpacing(
        lineHeight = bodySize * 1.20f,
        paragraphGap = bodySize * 0.28f,
        sectionGapBefore = bodySize * 0.78f,
        sectionGapAfter = bodySize * 1.38f,
        partiesGapAfter = bodySize * 1.05f,
        tableGapBefore = bodySize * 0.35f,
        tableGapAfter = bodySize * 1.15f,
        signatureTopGap = 20f
    )

    private fun expandSpacingToFillPage(
        bodySize: Float,
        targetBottomY: Float,
        maxBottomY: Float,
        isPage2: Boolean,
        measureEndY: (PageSpacing) -> Float
    ): PageSpacing {
        val base = baseSpacingForFont(bodySize)
        val baseEnd = measureEndY(base)
        if (baseEnd >= targetBottomY) return base

        fun spacingAt(t: Float): PageSpacing {
            val maxLineHeight = bodySize * 1.44f
            val maxParaGap = bodySize * 0.72f
            val maxSecBefore = bodySize * 1.65f
            val maxSecAfter = bodySize * 1.68f
            val maxPartiesGap = bodySize * 1.80f
            val maxTableBefore = bodySize * 0.88f
            val maxTableAfter = bodySize * 1.65f
            val maxSigGap = if (isPage2) 46f else 20f
            return PageSpacing(
                lineHeight = base.lineHeight + (maxLineHeight - base.lineHeight) * t,
                paragraphGap = base.paragraphGap + (maxParaGap - base.paragraphGap) * t,
                sectionGapBefore = base.sectionGapBefore + (maxSecBefore - base.sectionGapBefore) * t,
                sectionGapAfter = base.sectionGapAfter + (maxSecAfter - base.sectionGapAfter) * t,
                partiesGapAfter = base.partiesGapAfter + (maxPartiesGap - base.partiesGapAfter) * t,
                tableGapBefore = base.tableGapBefore + (maxTableBefore - base.tableGapBefore) * t,
                tableGapAfter = base.tableGapAfter + (maxTableAfter - base.tableGapAfter) * t,
                signatureTopGap = base.signatureTopGap + (maxSigGap - base.signatureTopGap) * t
            )
        }

        var lo = 0f
        var hi = 1f
        var best = base
        repeat(16) {
            val mid = (lo + hi) * 0.5f
            val sp = spacingAt(mid)
            val endY = measureEndY(sp)
            if (endY <= maxBottomY) {
                best = sp
                lo = mid
            } else {
                hi = mid
            }
        }
        return best
    }

    private fun drawRentTable(
        canvas: android.graphics.Canvas,
        data: RentalContractData,
        tableTop: Float,
        bodySize: Float,
        tableHeaderPaint: Paint,
        tableValuePaint: Paint,
        borderPaint: Paint
    ): Float {
        val colWidths = floatArrayOf(84f, 132f, 120f, CONTENT_WIDTH - 336f)
        val headerH = bodySize * 2.7f
        val rowH = bodySize * 2.1f
        val tableLeft = MARGIN_X
        canvas.drawRect(tableLeft, tableTop, tableLeft + CONTENT_WIDTH, tableTop + headerH + rowH, borderPaint)
        canvas.drawLine(tableLeft, tableTop + headerH, tableLeft + CONTENT_WIDTH, tableTop + headerH, borderPaint)

        var colX = tableLeft
        for (i in 0 until colWidths.size - 1) {
            colX += colWidths[i]
            canvas.drawLine(colX, tableTop, colX, tableTop + headerH + rowH, borderPaint)
        }

        val headers = listOf(
            listOf("Velikost", "kontejneru"),
            listOf("Doba nájmu", "(od – do)"),
            listOf("Označení kontejneru"),
            listOf("Cena nájmu za sjednanou dobu", "nájmu celkem (vč. DPH)")
        )
        val rowValues = listOf(
            data.velikostKontejneru,
            data.dobaNajmu,
            data.oznaceniKontejneru,
            if (data.cenaNajmu.contains("měsíc", ignoreCase = true)) data.cenaNajmu else "${data.cenaNajmu} za měsíc"
        )
        var curColX = tableLeft
        for (i in colWidths.indices) {
            val midX = curColX + colWidths[i] / 2f
            val hdrLines = headers[i]
            if (hdrLines.size == 1) {
                canvas.drawText(hdrLines[0], midX, tableTop + headerH * 0.62f, tableHeaderPaint)
            } else {
                canvas.drawText(hdrLines[0], midX, tableTop + headerH * 0.42f, tableHeaderPaint)
                canvas.drawText(hdrLines[1], midX, tableTop + headerH * 0.82f, tableHeaderPaint)
            }
            val valText = rowValues[i]
            val fitted = fitSingleLine(valText, colWidths[i] - 8f, tableValuePaint)
            canvas.drawText(fitted, midX, tableTop + headerH + rowH * 0.67f, tableValuePaint)
            curColX += colWidths[i]
        }
        return tableTop + headerH + rowH
    }

    private fun drawPlacedElements(
        canvas: android.graphics.Canvas,
        elements: List<PlacedElement>,
        startY: Float,
        centerX: Float,
        data: RentalContractData,
        bodySize: Float,
        sp: PageSpacing,
        headingPaint: Paint,
        bodyPaint: Paint,
        tableHeaderPaint: Paint,
        tableValuePaint: Paint,
        borderPaint: Paint
    ): Float {
        var y = startY
        elements.forEachIndexed { idx, el ->
            when (el) {
                is PlacedElement.Heading -> {
                    if (idx > 0) y += sp.sectionGapBefore
                    canvas.drawText(el.text, centerX, y, headingPaint)
                    y += sp.sectionGapAfter
                }
                is PlacedElement.RentTable -> {
                    y += sp.tableGapBefore
                    y = drawRentTable(canvas, data, y, bodySize, tableHeaderPaint, tableValuePaint, borderPaint)
                    y += sp.tableGapAfter
                }
                is PlacedElement.ParagraphSlice -> {
                    if (!el.numberPrefix.isNullOrBlank()) {
                        canvas.drawText(el.numberPrefix, MARGIN_X + 1f, y, bodyPaint)
                    }
                    el.lines.forEach { ln ->
                        if (!ln.isLastOfSubParagraph) {
                            drawJustifiedLine(canvas, ln.text, BODY_INDENT_X, y, BODY_INDENT_WIDTH, bodyPaint)
                        } else {
                            canvas.drawText(ln.text, BODY_INDENT_X, y, bodyPaint)
                        }
                        y += sp.lineHeight
                    }
                    if (el.isEndOfParagraph && idx < elements.lastIndex) {
                        y += sp.paragraphGap
                    }
                }
            }
        }
        return y
    }

    fun generateRentalContractPdf(
        context: Context,
        data: RentalContractData,
        signatureBitmap: Bitmap? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = false,
        contractTemplate: EditableContractTemplate = EditableContractTemplate.default(),
        vopTemplate: EditableVopTemplate? = null,
        deliveryMode: String = "share",
        recipientEmail: String = "",
        recipientPhone: String = "",
        emailSubject: String = "",
        messageBody: String = "",
        landlordSignatureBitmap: Bitmap? = null,
        landlordSignerName: String = "",
        vopAccepted: Boolean = false,
        signedTimestamp: String = ""
    ) {
        val doc = PdfDocument()
        val metrics = computeLayoutMetrics(includeLetterhead)
        val (solved, paginated) = solveContractLayoutInternal(data, contractTemplate, includeLetterhead)
        val bodySize = solved.bodyFontSize
        val sp1 = solved.page1Spacing
        val sp2 = solved.page2Spacing

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.titleFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitleBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.subtitleBoldFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.subtitleFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.headingFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = bodySize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = bodySize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val smallCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.smallFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.tableFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val tableValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = solved.tableFontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }

        // ==================== PAGE 1 ====================
        val page1 = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val c1 = page1.canvas
        val centerX = PAGE_WIDTH / 2f

        if (includeLetterhead) {
            val bg1 = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.contract_bg_page1)
            }.getOrNull()
            if (bg1 != null) {
                c1.drawBitmap(bg1, null, Rect(0, 0, PAGE_WIDTH, PAGE_HEIGHT), null)
                bg1.recycle()
            }
        }

        val qrSize = metrics.qrSize
        val qrLeft = (PAGE_WIDTH - MARGIN_X - qrSize).toInt()
        val qrTop = metrics.qrTop
        val qrBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.qr_kauce_csob)
        }.getOrNull()
        if (qrBitmap != null) {
            c1.drawBitmap(qrBitmap, null, Rect(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
            c1.drawText("vratná kauce", qrLeft + qrSize / 2f, (qrTop + qrSize + 9).toFloat(), smallCenterPaint)
            c1.drawText("ČSOB 5 tis. Kč", qrLeft + qrSize / 2f, (qrTop + qrSize + 18).toFloat(), smallCenterPaint)
        }

        var y1 = metrics.page1StartY
        val headerCenterX = (MARGIN_X + (qrLeft - 8f)) / 2f
        val headerMaxWidth = (qrLeft - MARGIN_X - 10f).coerceAtLeast(320f)
        c1.drawText(fitSingleLine(contractTemplate.headerTitle, headerMaxWidth, titlePaint), headerCenterX, y1, titlePaint)
        y1 += bodySize * 1.56f
        c1.drawText(fitSingleLine(contractTemplate.headerSubtitle, headerMaxWidth, subtitleBoldPaint), headerCenterX, y1, subtitleBoldPaint)
        y1 += bodySize * 1.20f
        c1.drawText(fitSingleLine(contractTemplate.headerLaw, headerMaxWidth, subtitlePaint), headerCenterX, y1, subtitlePaint)
        y1 += bodySize * 1.95f

        val leftColX = MARGIN_X
        val rightColX = 285f
        val rightColWidth = (qrLeft.toFloat() - rightColX - 8f).coerceAtLeast(180f)
        val partyLineH = sp1.lineHeight.coerceAtMost(bodySize * 1.32f)
        var yLeft = y1
        var yRight = y1

        c1.drawText("Pronajímatel:", leftColX, yLeft, bodyPaint); yLeft += partyLineH
        contractTemplate.landlordLines.forEachIndexed { idx, line ->
            if (line.isBlank()) {
                yLeft += bodySize * 0.50f
            } else {
                val paint = if (idx == 0) bodyBoldPaint else bodyPaint
                c1.drawText(line, leftColX, yLeft, paint)
                yLeft += partyLineH
            }
        }

        c1.drawText("Nájemce:", rightColX, yRight, bodyPaint); yRight += partyLineH
        if (data.najemceJmeno.isNotBlank()) {
            RentalContractTemplate.wrapLines(data.najemceJmeno, rightColWidth, bodyBoldPaint::measureText).forEach { ln ->
                c1.drawText(ln, rightColX, yRight, bodyBoldPaint); yRight += partyLineH
            }
        } else {
            yRight += partyLineH
        }
        if (data.najemceAdresa.isNotBlank()) {
            RentalContractTemplate.wrapLines(data.najemceAdresa, rightColWidth, bodyPaint::measureText).forEach { ln ->
                c1.drawText(ln, rightColX, yRight, bodyPaint); yRight += partyLineH
            }
        } else {
            yRight += partyLineH * 1.5f
        }
        yRight = maxOf(yRight, y1 + partyLineH * 4.1f)
        c1.drawText("IČ: ${data.najemceIco}", rightColX, yRight, bodyPaint); yRight += partyLineH
        c1.drawText("Mobil.: ${data.najemceTelefon}", rightColX, yRight, bodyPaint); yRight += partyLineH
        c1.drawText("Mail: ${data.najemceEmail}", rightColX, yRight, bodyPaint); yRight += partyLineH
        val chipLine = if (data.cipCislo.isNotBlank()) "ČIP : ${data.cipCislo}" else "ČIP : ………………………………………"
        c1.drawText(chipLine, rightColX, yRight, bodyPaint); yRight += partyLineH

        y1 = maxOf(yLeft, yRight) + sp1.partiesGapAfter

        drawPlacedElements(
            canvas = c1,
            elements = paginated.page1Elements,
            startY = y1,
            centerX = centerX,
            data = data,
            bodySize = bodySize,
            sp = sp1,
            headingPaint = headingPaint,
            bodyPaint = bodyPaint,
            tableHeaderPaint = tableHeaderPaint,
            tableValuePaint = tableValuePaint,
            borderPaint = borderPaint
        )

        doc.finishPage(page1)

        // ==================== PAGE 2 ====================
        val page2 = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
        val c2 = page2.canvas

        if (includeLetterhead) {
            val bg2 = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.contract_bg_page2)
            }.getOrNull()
            if (bg2 != null) {
                c2.drawBitmap(bg2, null, Rect(0, 0, PAGE_WIDTH, PAGE_HEIGHT), null)
                bg2.recycle()
            }
        }

        val y2 = drawPlacedElements(
            canvas = c2,
            elements = paginated.page2Elements,
            startY = metrics.page2StartY,
            centerX = centerX,
            data = data,
            bodySize = bodySize,
            sp = sp2,
            headingPaint = headingPaint,
            bodyPaint = bodyPaint,
            tableHeaderPaint = tableHeaderPaint,
            tableValuePaint = tableValuePaint,
            borderPaint = borderPaint
        )

        val sigSectionTop = (y2 + sp2.signatureTopGap).coerceAtMost(metrics.sigMaxTop)
        val sigRightX = 330f
        c2.drawText("V Ostravě dne: ${data.datumPodpisu}", MARGIN_X, sigSectionTop, bodyPaint)
        c2.drawText("V Ostravě dne: ${data.datumPodpisu}", sigRightX, sigSectionTop, bodyPaint)

        val sigLineY = sigSectionTop + 44f
        if (signatureBitmap != null) {
            val destRect = Rect(
                (MARGIN_X + 52f).toInt(),
                (sigSectionTop + 6f).toInt(),
                (MARGIN_X + 206f).toInt(),
                (sigLineY - 2f).toInt()
            )
            c2.drawBitmap(signatureBitmap, null, destRect, null)
        }
        c2.drawText("Nájemce: ………………………………………", MARGIN_X, sigLineY, bodyPaint)
        val notePaint = Paint(bodyPaint).apply { textSize = solved.smallFontSize; color = Color.DKGRAY }
        val tenantNote = when {
            data.smsCode.isNotBlank() -> "Elektronický podpis ověřen SMS kódem: ${data.smsCode}"
            vopAccepted && signedTimestamp.isNotBlank() -> "Podpis + souhlas s VOP ($signedTimestamp)"
            vopAccepted -> "Elektronický podpis + souhlas s VOP"
            signedTimestamp.isNotBlank() -> "Podepsáno elektronicky: $signedTimestamp"
            else -> ""
        }
        if (tenantNote.isNotBlank()) {
            c2.drawText(
                fitSingleLine(tenantNote, 260f, notePaint),
                MARGIN_X,
                sigLineY + 12f,
                notePaint
            )
        }

        val landlordTitle = contractTemplate.landlordLines.firstOrNull()?.takeIf { it.isNotBlank() } ?: "mini SKLADY, s.r.o."
        if (landlordSignatureBitmap != null) {
            val landlordRect = Rect(
                (sigRightX + 68f).toInt(),
                (sigSectionTop + 6f).toInt(),
                (sigRightX + 220f).toInt(),
                (sigLineY - 2f).toInt()
            )
            c2.drawBitmap(landlordSignatureBitmap, null, landlordRect, null)
        }
        c2.drawText("Pronajímatel: ………………………………", sigRightX, sigLineY, bodyPaint)
        val landlordSubline = if (landlordSignerName.isNotBlank()) {
            "$landlordTitle ($landlordSignerName)"
        } else {
            landlordTitle
        }
        c2.drawText(
            fitSingleLine(landlordSubline, PAGE_WIDTH - MARGIN_X - sigRightX, bodyPaint),
            sigRightX + 24f,
            sigLineY + 12f,
            bodyPaint
        )

        doc.finishPage(page2)

        val appendedVopCount = if (attachVop) {
            if (vopTemplate != null && vopTemplate.isCustomized()) {
                appendCustomVopPages(doc, vopTemplate, startPageNumber = 3)
            } else {
                appendVopPagesFromAsset(context, doc)
            }
        } else {
            0
        }
        val totalPages = 2 + appendedVopCount
        val safeUnit = data.oznaceniKontejneru.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "koje" }
        val fileSuffix = if (appendedVopCount > 0) "_vcetne_VOP" else ""
        val chooserTitle = if (appendedVopCount > 0) {
            "Odeslat smlouvu + VOP ($totalPages stran PDF)"
        } else {
            "Odeslat / uložit nájemní smlouvu (2 strany PDF)"
        }
        val fileName = "smlouva_${safeUnit}${fileSuffix}_${System.currentTimeMillis()}.pdf"
        when (deliveryMode.lowercase()) {
            "email" -> saveAndSendPdfViaEmail(
                context = context,
                doc = doc,
                fileName = fileName,
                recipientEmail = recipientEmail.ifBlank { data.najemceEmail },
                subject = emailSubject.ifBlank { "Nájemní smlouva MiniSklady – ${data.oznaceniKontejneru}" },
                body = messageBody.ifBlank {
                    buildDefaultContractMessage(data, attachVop)
                }
            )
            "whatsapp" -> saveAndSendPdfViaWhatsApp(
                context = context,
                doc = doc,
                fileName = fileName,
                recipientPhone = recipientPhone.ifBlank { data.najemceTelefon },
                body = messageBody.ifBlank {
                    buildDefaultContractMessage(data, attachVop)
                }
            )
            else -> saveAndSharePdf(
                context = context,
                doc = doc,
                fileName = fileName,
                chooserTitle = chooserTitle
            )
        }
    }

    private fun buildDefaultContractMessage(data: RentalContractData, attachVop: Boolean): String {
        val vopNote = if (attachVop) " včetně Všeobecných obchodních podmínek (VOP)" else ""
        return "Dobrý den ${data.najemceJmeno},\n\nv příloze zasíláme nájemní smlouvu MiniSklady Ostrava$vopNote pro kóji ${data.oznaceniKontejneru} (${data.velikostKontejneru}), období ${data.dobaNajmu}, nájemné ${data.cenaNajmu}, vratná kauce ${data.kauce}.\n\nS pozdravem\nmini SKLADY, s.r.o.\n+420 608 813 484"
    }

    private fun appendCustomVopPages(
        doc: PdfDocument,
        vop: EditableVopTemplate,
        startPageNumber: Int
    ): Int {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val secHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val footerRightPaint = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }

        // Pre-layout into virtual pages so we know total VOP page count
        data class DrawLine(val text: String, val isHeading: Boolean = false, val isTitle: Boolean = false, val isSub: Boolean = false, val gapAfter: Float = 0f)
        val items = mutableListOf<DrawLine>()
        items.add(DrawLine(vop.title, isTitle = true, gapAfter = 4f))
        items.add(DrawLine("${vop.subtitle} • účinné od ${vop.effectiveDate}", isSub = true, gapAfter = 12f))
        for (sec in vop.sections) {
            items.add(DrawLine(sec.title, isHeading = true, gapAfter = 4f))
            for (p in sec.paragraphs) {
                val wrapped = RentalContractTemplate.wrapLines(p, CONTENT_WIDTH, bodyPaint::measureText)
                wrapped.forEachIndexed { idx, line ->
                    items.add(DrawLine(line, gapAfter = if (idx == wrapped.lastIndex) 5f else 0f))
                }
            }
            items.add(DrawLine("", gapAfter = 6f))
        }

        val topY = 52f
        val bottomY = PAGE_HEIGHT - 64f
        val pages = mutableListOf<MutableList<DrawLine>>()
        var curList = mutableListOf<DrawLine>()
        var curY = topY
        for (item in items) {
            val h = when {
                item.isTitle -> 17f
                item.isSub -> 13f
                item.isHeading -> 14f
                item.text.isEmpty() -> 0f
                else -> 11.2f
            } + item.gapAfter
            if (curY + h > bottomY && curList.isNotEmpty()) {
                pages.add(curList)
                curList = mutableListOf()
                curY = topY
            }
            curList.add(item)
            curY += h
        }
        if (curList.isNotEmpty()) pages.add(curList)

        val totalVopPages = pages.size
        pages.forEachIndexed { pIdx, lines ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, startPageNumber + pIdx).create())
            val c = page.canvas
            var y = topY
            for (item in lines) {
                when {
                    item.isTitle -> {
                        c.drawText(item.text, PAGE_WIDTH / 2f, y, titlePaint)
                        y += 17f + item.gapAfter
                    }
                    item.isSub -> {
                        c.drawText(item.text, PAGE_WIDTH / 2f, y, subPaint)
                        y += 13f + item.gapAfter
                    }
                    item.isHeading -> {
                        c.drawText(item.text, MARGIN_X, y, secHeadingPaint)
                        y += 14f + item.gapAfter
                    }
                    item.text.isEmpty() -> {
                        y += item.gapAfter
                    }
                    else -> {
                        c.drawText(item.text, MARGIN_X, y, bodyPaint)
                        y += 11.2f + item.gapAfter
                    }
                }
            }
            c.drawText("Všeobecné obchodní podmínky ${vop.subtitle}", PAGE_WIDTH / 2f, PAGE_HEIGHT - 38f, footerPaint)
            c.drawText(vop.website, PAGE_WIDTH / 2f, PAGE_HEIGHT - 27f, footerPaint)
            c.drawText("Stránka ${pIdx + 1} z $totalVopPages", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, footerRightPaint)
            doc.finishPage(page)
        }
        return totalVopPages
    }

    private fun appendVopPagesFromAsset(context: Context, doc: PdfDocument): Int {
        return try {
            val cachedVopFile = VopDocument.exportAssetVopPdfToCache(context)
            ParcelFileDescriptor.open(cachedVopFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    val renderW = PAGE_WIDTH * 2
                    val renderH = PAGE_HEIGHT * 2
                    for (i in 0 until count) {
                        renderer.openPage(i).use { srcPage ->
                            val bitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val outPage = doc.startPage(
                                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 3 + i).create()
                                )
                                outPage.canvas.drawBitmap(bitmap, null, Rect(0, 0, PAGE_WIDTH, PAGE_HEIGHT), null)
                                doc.finishPage(outPage)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    count
                }
            }
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Nepodařilo se připojit stránky VOP: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            0
        }
    }

    private fun drawJustifiedLine(
        canvas: android.graphics.Canvas,
        line: String,
        startX: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint
    ) {
        val words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) {
            canvas.drawText(line, startX, y, paint)
            return
        }
        val wordsWidth = words.sumOf { paint.measureText(it).toDouble() }.toFloat()
        val extraSpace = maxWidth - wordsWidth
        // Only justify if natural text already fills at least 65% of line width so spacing stays balanced.
        if (extraSpace <= 0f || wordsWidth < maxWidth * 0.65f) {
            canvas.drawText(line, startX, y, paint)
            return
        }
        val gap = extraSpace / (words.size - 1)
        var x = startX
        for (i in words.indices) {
            canvas.drawText(words[i], x, y, paint)
            x += paint.measureText(words[i]) + gap
        }
    }

    private fun fitSingleLine(text: String, maxWidth: Float, paint: Paint): String {
        val clean = text.trim()
        if (clean.isEmpty() || paint.measureText(clean) <= maxWidth) return clean
        var trimmed = clean
        while (trimmed.length > 1 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun saveAndOpenPdf(
        context: Context,
        doc: PdfDocument,
        fileName: String,
        chooserTitle: String
    ) {
        try {
            val file = File(context.cacheDir, fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(Intent.createChooser(viewIntent, chooserTitle))
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
            }
        } catch (e: Exception) {
            try { doc.close() } catch (_: Exception) {}
            Toast.makeText(context, "Nepodařilo se otevřít PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveAndSharePdf(
        context: Context,
        doc: PdfDocument,
        fileName: String,
        chooserTitle: String
    ) {
        try {
            val file = File(context.cacheDir, fileName)
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
            }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            try { doc.close() } catch (_: Exception) {}
            Toast.makeText(context, "Nepodařilo se vytvořit PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveAndSendPdfViaEmail(
        context: Context,
        doc: PdfDocument,
        fileName: String,
        recipientEmail: String,
        subject: String,
        body: String
    ) {
        try {
            val file = File(context.cacheDir, fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                if (recipientEmail.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
                }
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Odeslat smlouvu e-mailem"))
        } catch (e: Exception) {
            try { doc.close() } catch (_: Exception) {}
            Toast.makeText(context, "Nepodařilo se připravit e-mail se smlouvou: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveAndSendPdfViaWhatsApp(
        context: Context,
        doc: PdfDocument,
        fileName: String,
        recipientPhone: String,
        body: String
    ) {
        try {
            val file = File(context.cacheDir, fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (waIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waIntent)
            } else {
                val waBizIntent = Intent(waIntent).apply { setPackage("com.whatsapp.w4b") }
                if (waBizIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(waBizIntent)
                } else {
                    // Fallback: generic share sheet with PDF + message
                    val fallback = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, body)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(fallback, "Odeslat smlouvu (WhatsApp / PDF)"))
                }
            }
        } catch (e: Exception) {
            try { doc.close() } catch (_: Exception) {}
            val digits = recipientPhone.replace(Regex("[^0-9]"), "").let { d ->
                when {
                    d.startsWith("00") -> d.drop(2)
                    d.length == 9 -> "420$d"
                    else -> d
                }
            }
            if (digits.length >= 9) {
                val url = "https://wa.me/$digits?text=${android.net.Uri.encode(body)}"
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            } else {
                Toast.makeText(context, "Nepodařilo se otevřít WhatsApp: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
