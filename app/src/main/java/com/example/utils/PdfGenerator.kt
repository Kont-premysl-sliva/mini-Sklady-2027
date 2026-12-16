package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.Koje
import com.example.data.Rezervace
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {
    fun generatePdf(context: Context, rezervace: Rezervace) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(140, 20, 53)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            isAntiAlias = true
        }

        var y = 60f
        canvas.drawText("MINISKLADY - ZÁZNAM ZÁKAZNÍKA", 48f, y, titlePaint)
        y += 36f
        canvas.drawText("Kóje: ${rezervace.pozadovanyTyp}", 48f, y, bodyPaint); y += 22f
        if (rezervace.delkaNajmu.isNotBlank()) {
            canvas.drawText("Délka nájmu: ${rezervace.delkaNajmu}", 48f, y, bodyPaint); y += 22f
        }
        if (rezervace.cena.isNotBlank()) {
            canvas.drawText("Cena: ${rezervace.cena}", 48f, y, bodyPaint); y += 22f
        }
        y += 8f
        canvas.drawText("Zákazník: ${rezervace.jmeno}", 48f, y, bodyPaint); y += 22f
        if (rezervace.ico.isNotBlank()) {
            val dicPart = if (rezervace.dic.isNotBlank()) "  •  DIČ: ${rezervace.dic}" else ""
            val dphPart = if (rezervace.platceDph) " (Plátce DPH)" else " (Neplátce DPH)"
            canvas.drawText("IČO: ${rezervace.ico}$dicPart$dphPart", 48f, y, bodyPaint); y += 22f
        }
        if (rezervace.adresa.isNotBlank()) {
            canvas.drawText("Adresa: ${rezervace.adresa}", 48f, y, bodyPaint); y += 22f
        }
        canvas.drawText("Telefon: ${rezervace.telefon}", 48f, y, bodyPaint); y += 22f
        canvas.drawText("E-mail: ${rezervace.email}", 48f, y, bodyPaint); y += 22f
        val zahajeni = com.example.data.WebOrderParser.formatMillisToIsoDate(rezervace.datumZahajeni)
        val ukonceni = com.example.data.WebOrderParser.formatMillisToIsoDate(rezervace.ukonceniPronajmu)
        if (zahajeni.isNotBlank()) {
            canvas.drawText("Datum zahájení: $zahajeni", 48f, y, bodyPaint); y += 22f
        }
        if (ukonceni.isNotBlank()) {
            canvas.drawText("Ukončení pronájmu: $ukonceni", 48f, y, bodyPaint); y += 22f
        }
        canvas.drawText("Stav: ${rezervace.stav}", 48f, y, bodyPaint); y += 28f
        if (rezervace.zprava.isNotBlank()) {
            canvas.drawText("Poznámka: ${rezervace.zprava.take(120)}", 48f, y, bodyPaint)
        }

        doc.finishPage(page)
        saveAndSharePdf(context, doc, "minisklady_zakaznik_${System.currentTimeMillis()}.pdf", "Sdílet PDF zákazníka")
    }

    fun generateContractMap(
        context: Context,
        koje: Koje,
        jmeno: String,
        telefon: String,
        signatureBitmap: Bitmap?,
        smsCode: String
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(140, 20, 53)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(88, 28, 69)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        var y = 60f
        canvas.drawText("SMLOUVA O NÁJMU SKLADOVACÍ KÓJE", 48f, y, titlePaint)
        y += 14f
        canvas.drawLine(48f, y, 547f, y, linePaint)
        y += 28f

        canvas.drawText("Pronajímatel: Minisklady", 48f, y, bodyPaint); y += 20f
        canvas.drawText("Nájemce: ${jmeno.ifBlank { "-" }}", 48f, y, bodyPaint); y += 20f
        canvas.drawText("Telefon: ${telefon.ifBlank { "-" }}", 48f, y, bodyPaint); y += 28f

        canvas.drawText("I. Předmět nájmu", 48f, y, sectionPaint); y += 22f
        canvas.drawText("Označení kóje: ${koje.znaceni} (Typ ${koje.typ.ifBlank { "M" }})", 48f, y, bodyPaint); y += 20f
        canvas.drawText("Přístupový PIN / kód: ${koje.kod.ifBlank { "-" }}", 48f, y, bodyPaint); y += 20f
        if (koje.popis.isNotBlank()) {
            canvas.drawText("Popis: ${koje.popis.take(90)}", 48f, y, bodyPaint); y += 20f
        }
        y += 12f
        canvas.drawText("II. Elektronické ověření a podpis", 48f, y, sectionPaint); y += 22f
        canvas.drawText("Datum podpisu: $dateStr", 48f, y, bodyPaint); y += 20f
        canvas.drawText("Ověřovací SMS kód: $smsCode", 48f, y, bodyPaint); y += 28f

        if (signatureBitmap != null) {
            canvas.drawText("Podpis nájemce:", 48f, y, bodyPaint)
            y += 10f
            val destRect = Rect(48, y.toInt(), 308, (y + 130).toInt())
            canvas.drawBitmap(signatureBitmap, null, destRect, null)
            y += 145f
        }
        canvas.drawLine(48f, y, 280f, y, linePaint)

        doc.finishPage(page)
        saveAndSharePdf(
            context = context,
            doc = doc,
            fileName = "smlouva_${koje.znaceni.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_${System.currentTimeMillis()}.pdf",
            chooserTitle = "Odeslat / uložit smlouvu PDF"
        )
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
