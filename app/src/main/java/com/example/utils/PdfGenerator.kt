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
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.Koje
import com.example.data.Rezervace
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN_X // 515f
    private const val BODY_INDENT_X = MARGIN_X + 18f
    private const val BODY_INDENT_WIDTH = PAGE_WIDTH - BODY_INDENT_X - MARGIN_X

    data class ContractLayoutMetrics(
        val qrTop: Int,
        val qrSize: Int,
        val page1StartY: Float,
        val page1LineHeight: Float,
        val page2StartY: Float,
        val page2LineHeight: Float,
        val sigMinTop: Float,
        val sigMaxTop: Float
    )

    fun computeLayoutMetrics(includeLetterhead: Boolean): ContractLayoutMetrics =
        if (includeLetterhead) {
            ContractLayoutMetrics(
                qrTop = 74,
                qrSize = 68,
                page1StartY = 92f,
                page1LineHeight = 10.1f,
                page2StartY = 54f,
                page2LineHeight = 10.0f,
                sigMinTop = PAGE_HEIGHT - 152f, // 690f -> ends safely above Page 2 navy footer (~808f)
                sigMaxTop = PAGE_HEIGHT - 122f  // 720f
            )
        } else {
            ContractLayoutMetrics(
                qrTop = 30,
                qrSize = 74,
                page1StartY = 54f,
                page1LineHeight = 10.6f,
                page2StartY = 44f,
                page2LineHeight = 10.6f,
                sigMinTop = PAGE_HEIGHT - 135f,
                sigMaxTop = PAGE_HEIGHT - 105f
            )
        }

    fun generatePdf(
        context: Context,
        rezervace: Rezervace,
        assignedKoje: Koje? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = false
    ) {
        val contractData = RentalContractData.from(koje = assignedKoje, rezervace = rezervace)
        generateRentalContractPdf(
            context = context,
            data = contractData,
            signatureBitmap = null,
            includeLetterhead = includeLetterhead,
            attachVop = attachVop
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
        attachVop: Boolean = false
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
            attachVop = attachVop
        )
    }

    fun generateRentalContractPdf(
        context: Context,
        data: RentalContractData,
        signatureBitmap: Bitmap? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = false
    ) {
        val doc = PdfDocument()
        val metrics = computeLayoutMetrics(includeLetterhead)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 15.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitleBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val smallCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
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

        // QR Code top-right (below letterhead band if enabled)
        val qrSize = metrics.qrSize
        val qrLeft = (PAGE_WIDTH - MARGIN_X - qrSize).toInt()
        val qrTop = metrics.qrTop
        val qrBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.qr_kauce_csob)
        }.getOrNull()
        if (qrBitmap != null) {
            c1.drawBitmap(qrBitmap, null, Rect(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
            c1.drawText("vratná kauce", qrLeft + qrSize / 2f, (qrTop + qrSize + 8).toFloat(), smallCenterPaint)
            c1.drawText("ČSOB 5 tis. Kč", qrLeft + qrSize / 2f, (qrTop + qrSize + 17).toFloat(), smallCenterPaint)
        }

        var y1 = metrics.page1StartY
        c1.drawText(RentalContractTemplate.HEADER_TITLE, centerX - 18f, y1, titlePaint)
        y1 += 14f
        c1.drawText(RentalContractTemplate.HEADER_SUBTITLE, centerX - 18f, y1, subtitleBoldPaint)
        y1 += 11f
        c1.drawText(RentalContractTemplate.HEADER_LAW, centerX - 18f, y1, subtitlePaint)
        y1 += 20f

        // Two-column party block
        val leftColX = MARGIN_X
        val rightColX = 285f
        var yLeft = y1
        var yRight = y1

        c1.drawText("Pronajímatel:", leftColX, yLeft, bodyPaint); yLeft += 11.5f
        RentalContractTemplate.LANDLORD_LINES.forEachIndexed { idx, line ->
            if (line.isBlank()) {
                yLeft += 4f
            } else {
                val paint = if (idx == 0) bodyBoldPaint else bodyPaint
                c1.drawText(line, leftColX, yLeft, paint)
                yLeft += 10.4f
            }
        }

        c1.drawText("Nájemce:", rightColX, yRight, bodyPaint); yRight += 11.5f
        if (data.najemceJmeno.isNotBlank()) {
            RentalContractTemplate.wrapLines(data.najemceJmeno, 200f, bodyBoldPaint::measureText).forEach { ln ->
                c1.drawText(ln, rightColX, yRight, bodyBoldPaint); yRight += 10.4f
            }
        } else {
            yRight += 11.5f
        }
        if (data.najemceAdresa.isNotBlank()) {
            RentalContractTemplate.wrapLines(data.najemceAdresa, 200f, bodyPaint::measureText).forEach { ln ->
                c1.drawText(ln, rightColX, yRight, bodyPaint); yRight += 10.4f
            }
        } else {
            yRight += 18f
        }
        yRight = maxOf(yRight, y1 + 45f)
        c1.drawText("IČ: ${data.najemceIco}", rightColX, yRight, bodyPaint); yRight += 10.4f
        c1.drawText("Mobil.: ${data.najemceTelefon}", rightColX, yRight, bodyPaint); yRight += 10.4f
        c1.drawText("Mail: ${data.najemceEmail}", rightColX, yRight, bodyPaint); yRight += 10.4f
        val chipLine = if (data.cipCislo.isNotBlank()) "ČIP : ${data.cipCislo}" else "ČIP : ………………………………………"
        c1.drawText(chipLine, rightColX, yRight, bodyPaint); yRight += 10.4f

        y1 = maxOf(yLeft, yRight) + 8f

        // 1. PŘEDMĚT NÁJMU
        c1.drawText(RentalContractTemplate.ARTICLE_1_TITLE, centerX, y1, headingPaint); y1 += 12f
        y1 = drawNumberedParagraph(
            canvas = c1,
            numberPrefix = "1.",
            text = RentalContractTemplate.ARTICLE_1_P1,
            startY = y1,
            lineHeight = metrics.page1LineHeight,
            bodyPaint = bodyPaint
        )
        y1 = drawNumberedParagraph(
            canvas = c1,
            numberPrefix = "2.",
            text = RentalContractTemplate.article1P2(data.cipPocetKs),
            startY = y1,
            lineHeight = metrics.page1LineHeight,
            bodyPaint = bodyPaint
        )
        y1 += 5f

        // 2. DOBA NÁJMU, NÁJEMNÉ, SPLATNOST NÁJEMNÉHO, KAUCE
        c1.drawText(RentalContractTemplate.ARTICLE_2_TITLE, centerX, y1, headingPaint); y1 += 12f
        y1 = drawNumberedParagraph(
            canvas = c1,
            numberPrefix = "1.",
            text = RentalContractTemplate.ARTICLE_2_P1,
            startY = y1,
            lineHeight = metrics.page1LineHeight,
            bodyPaint = bodyPaint
        )
        y1 += 2f

        // Table (4 columns summing to CONTENT_WIDTH = 515f)
        val colWidths = floatArrayOf(82f, 128f, 118f, 187f)
        val headerH = 25f
        val rowH = 19f
        val tableLeft = MARGIN_X
        val tableTop = y1
        c1.drawRect(tableLeft, tableTop, tableLeft + CONTENT_WIDTH, tableTop + headerH + rowH, borderPaint)
        c1.drawLine(tableLeft, tableTop + headerH, tableLeft + CONTENT_WIDTH, tableTop + headerH, borderPaint)

        var colX = tableLeft
        for (i in 0 until colWidths.size - 1) {
            colX += colWidths[i]
            c1.drawLine(colX, tableTop, colX, tableTop + headerH + rowH, borderPaint)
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
                c1.drawText(hdrLines[0], midX, tableTop + 15.5f, tableHeaderPaint)
            } else {
                c1.drawText(hdrLines[0], midX, tableTop + 10.5f, tableHeaderPaint)
                c1.drawText(hdrLines[1], midX, tableTop + 20.5f, tableHeaderPaint)
            }
            val valText = rowValues[i]
            val fitted = fitSingleLine(valText, colWidths[i] - 8f, tableHeaderPaint)
            c1.drawText(fitted, midX, tableTop + headerH + 13f, tableHeaderPaint)
            curColX += colWidths[i]
        }

        y1 = tableTop + headerH + rowH + 10f
        y1 = drawNumberedParagraph(
            canvas = c1,
            numberPrefix = "2.",
            text = RentalContractTemplate.article2P2(data.kauce),
            startY = y1,
            lineHeight = metrics.page1LineHeight,
            bodyPaint = bodyPaint
        )
        y1 += 5f

        // 3. PRÁVA A POVINNOSTI SMLUVNÍCH STRAN
        c1.drawText(RentalContractTemplate.ARTICLE_3_TITLE, centerX, y1, headingPaint); y1 += 12f
        for (p in RentalContractTemplate.ARTICLE_3_PARAGRAPHS) {
            y1 = drawNumberedParagraph(
                canvas = c1,
                numberPrefix = p.numberPrefix,
                text = p.text,
                startY = y1,
                lineHeight = metrics.page1LineHeight,
                bodyPaint = bodyPaint
            )
        }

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

        var y2 = metrics.page2StartY

        // 4. DOHODA O ZŘÍZENÍ A VÝKONU ZADRŽOVACÍHO PRÁVA PRONAJÍMATELE
        c2.drawText(RentalContractTemplate.ARTICLE_4_TITLE, centerX, y2, headingPaint); y2 += 12f
        for (p in RentalContractTemplate.ARTICLE_4_PARAGRAPHS) {
            y2 = drawNumberedParagraph(
                canvas = c2,
                numberPrefix = p.numberPrefix,
                text = p.text,
                startY = y2,
                lineHeight = metrics.page2LineHeight,
                bodyPaint = bodyPaint
            )
        }
        y2 += 6f

        // 5. SOUHLAS SE ZPRACOVÁNÍM OSOBNÍCH ÚDAJŮ
        c2.drawText(RentalContractTemplate.ARTICLE_5_TITLE, centerX, y2, headingPaint); y2 += 12f
        for (p in RentalContractTemplate.ARTICLE_5_PARAGRAPHS) {
            y2 = drawNumberedParagraph(
                canvas = c2,
                numberPrefix = p.numberPrefix,
                text = p.text,
                startY = y2,
                lineHeight = metrics.page2LineHeight,
                bodyPaint = bodyPaint
            )
        }
        y2 += 6f

        // 6. ZÁVĚREČNÁ USTANOVENÍ
        c2.drawText(RentalContractTemplate.ARTICLE_6_TITLE, centerX, y2, headingPaint); y2 += 12f
        for (p in RentalContractTemplate.ARTICLE_6_PARAGRAPHS) {
            y2 = drawNumberedParagraph(
                canvas = c2,
                numberPrefix = p.numberPrefix,
                text = p.text,
                startY = y2,
                lineHeight = metrics.page2LineHeight,
                bodyPaint = bodyPaint
            )
        }

        // Signatures block on Page 2 (safely positioned above Page 2 navy footer bar)
        val sigSectionTop = maxOf(y2 + 18f, metrics.sigMinTop).coerceAtMost(metrics.sigMaxTop)
        val sigRightX = 330f
        c2.drawText("V Ostravě dne: ${data.datumPodpisu}", MARGIN_X, sigSectionTop, bodyPaint)
        c2.drawText("V Ostravě dne: ${data.datumPodpisu}", sigRightX, sigSectionTop, bodyPaint)

        val sigLineY = sigSectionTop + 42f
        if (signatureBitmap != null) {
            val destRect = Rect(
                (MARGIN_X + 52f).toInt(),
                (sigSectionTop + 6f).toInt(),
                (MARGIN_X + 202f).toInt(),
                (sigLineY - 2f).toInt()
            )
            c2.drawBitmap(signatureBitmap, null, destRect, null)
        }
        c2.drawText("Nájemce: ………………………………………", MARGIN_X, sigLineY, bodyPaint)
        if (data.smsCode.isNotBlank()) {
            c2.drawText(
                "Elektronický podpis ověřen SMS kódem: ${data.smsCode}",
                MARGIN_X + 44f,
                sigLineY + 11f,
                Paint(bodyPaint).apply { textSize = 7.2f; color = Color.DKGRAY }
            )
        }

        c2.drawText("Pronajímatel: ………………………………", sigRightX, sigLineY, bodyPaint)
        c2.drawText("mini SKLADY, s.r.o.", sigRightX + 62f, sigLineY + 11f, bodyPaint)

        doc.finishPage(page2)

        val appendedVopCount = if (attachVop) appendVopPagesFromAsset(context, doc) else 0
        val totalPages = 2 + appendedVopCount
        val safeUnit = data.oznaceniKontejneru.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "koje" }
        val fileSuffix = if (appendedVopCount > 0) "_vcetne_VOP" else ""
        val chooserTitle = if (appendedVopCount > 0) {
            "Odeslat smlouvu + VOP ($totalPages stran PDF)"
        } else {
            "Odeslat / uložit nájemní smlouvu (2 strany PDF)"
        }
        saveAndSharePdf(
            context = context,
            doc = doc,
            fileName = "smlouva_${safeUnit}${fileSuffix}_${System.currentTimeMillis()}.pdf",
            chooserTitle = chooserTitle
        )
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

    private fun drawNumberedParagraph(
        canvas: android.graphics.Canvas,
        numberPrefix: String,
        text: String,
        startY: Float,
        lineHeight: Float,
        bodyPaint: Paint
    ): Float {
        var y = startY
        canvas.drawText(numberPrefix, MARGIN_X + 2f, y, bodyPaint)
        val lines = RentalContractTemplate.wrapLines(text, BODY_INDENT_WIDTH, bodyPaint::measureText)
        lines.forEach { ln ->
            canvas.drawText(ln, BODY_INDENT_X, y, bodyPaint)
            y += lineHeight
        }
        return y + 1.5f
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
}
