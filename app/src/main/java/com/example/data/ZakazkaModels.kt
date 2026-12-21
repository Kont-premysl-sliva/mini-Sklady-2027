package com.example.data

import androidx.annotation.Keep
import com.example.utils.RentalContractData
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

const val STAV_ZAKAZKY_NOVA = "Nová"
const val STAV_ZAKAZKY_AKTUALNI = "Aktuální"
const val STAV_ZAKAZKY_UKONCENA = "Ukončená"

@Keep
@IgnoreExtraProperties
data class ZakazkaPolozka(
    val kojeId: String = "",
    val popis: String = "",
    val pocet: Double = 1.0,
    val jednotka: String = "ks",
    val jednotkovaCena: Double = 0.0,
    val dph: Int = 21,
    val sleva: Double = 0.0,
    val komentar: String = "",
    val stav: String = "Předán",
    val datumPredani: String = "",
    val datumVraceni: String = "",
    val predkontace: String = "minisklady"
) {
    val cenaBezDph: Double
        get() {
            val base = pocet.coerceAtLeast(0.0) * jednotkovaCena.coerceAtLeast(0.0)
            val discountFactor = (1.0 - (sleva.coerceIn(0.0, 100.0) / 100.0))
            return ((base * discountFactor) * 100.0).roundToLong() / 100.0
        }

    val cenaSDph: Double
        get() {
            val rate = 1.0 + (dph.coerceIn(0, 100) / 100.0)
            return ((cenaBezDph * rate) * 100.0).roundToLong() / 100.0
        }
}

@Keep
@IgnoreExtraProperties
data class ZakazkaFakturace(
    val datum: String = "",
    val obdobi: String = "",
    val castka: String = "",
    val poznamka: String = ""
)

const val VYKLIZENI_PRITOMNI_COUNT = 3
const val VYKLIZENI_FOTO_COUNT = 6
const val VYKLIZENI_VIDEO_COUNT = 2
const val VYKLIZENI_PDF_COUNT = 3

@Keep
@IgnoreExtraProperties
data class OdeslaniZaznam(
    val datumCas: String = "",
    val kanal: String = "E-mail",
    val prijemce: String = "",
    val prilozenyVop: Boolean = false,
    val poznamka: String = ""
)

@Keep
@IgnoreExtraProperties
data class VyklizeniPrilohaRef(
    val id: String = "",
    val nazev: String = "",
    val mimeType: String = "",
    val velikost: Long = 0L,
    val chunkCount: Int = 0,
    val nahledBase64: String = "",
    val pridanoKdy: String = ""
) {
    val isFilled: Boolean
        get() = id.isNotBlank() || nahledBase64.isNotBlank()

    fun formattedSize(): String {
        if (velikost <= 0L) return ""
        return when {
            velikost >= 1_048_576L -> String.format(Locale.forLanguageTag("cs-CZ"), "%.1f MB", velikost / 1_048_576.0)
            velikost >= 1024L -> "${(velikost / 1024L).coerceAtLeast(1L)} KB"
            else -> "$velikost B"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ZakazkaVyklizeni(
    val datumVyklizeni: String = "",
    val pritomni: List<String> = List(VYKLIZENI_PRITOMNI_COUNT) { "" },
    val pritomniTelefony: List<String> = List(VYKLIZENI_PRITOMNI_COUNT) { "" },
    val fotografie: List<VyklizeniPrilohaRef> = List(VYKLIZENI_FOTO_COUNT) { VyklizeniPrilohaRef() },
    val videa: List<VyklizeniPrilohaRef> = List(VYKLIZENI_VIDEO_COUNT) { VyklizeniPrilohaRef() },
    val dokumentyPdf: List<VyklizeniPrilohaRef> = List(VYKLIZENI_PDF_COUNT) { VyklizeniPrilohaRef() },
    val poznamka: String = ""
) {
    fun normalized(): ZakazkaVyklizeni = ZakazkaVyklizeni(
        datumVyklizeni = datumVyklizeni.trim().take(50),
        pritomni = List(VYKLIZENI_PRITOMNI_COUNT) { idx -> pritomni.getOrNull(idx)?.trim()?.take(150).orEmpty() },
        pritomniTelefony = List(VYKLIZENI_PRITOMNI_COUNT) { idx -> pritomniTelefony.getOrNull(idx)?.trim()?.take(60).orEmpty() },
        fotografie = List(VYKLIZENI_FOTO_COUNT) { idx -> fotografie.getOrNull(idx) ?: VyklizeniPrilohaRef() },
        videa = List(VYKLIZENI_VIDEO_COUNT) { idx -> videa.getOrNull(idx) ?: VyklizeniPrilohaRef() },
        dokumentyPdf = List(VYKLIZENI_PDF_COUNT) { idx -> dokumentyPdf.getOrNull(idx) ?: VyklizeniPrilohaRef() },
        poznamka = poznamka.trim().take(4000)
    )

    val photoCount: Int get() = fotografie.count { it.isFilled }
    val videoCount: Int get() = videa.count { it.isFilled }
    val pdfCount: Int get() = dokumentyPdf.count { it.isFilled }
    val witnessCount: Int get() = pritomni.count { it.isNotBlank() }

    fun hasAnyContent(): Boolean =
        datumVyklizeni.isNotBlank() ||
            poznamka.isNotBlank() ||
            witnessCount > 0 ||
            pritomniTelefony.any { it.isNotBlank() } ||
            photoCount > 0 ||
            videoCount > 0 ||
            pdfCount > 0
}

@Keep
@IgnoreExtraProperties
data class Zakazka(
    @DocumentId var id: String = "",
    val cisloZakazky: String = "",
    val stav: String = STAV_ZAKAZKY_NOVA,
    val rezervaceId: String? = null,
    val kojeId: String? = null,
    val smlouvaId: String? = null,
    val smlouvaCislo: String? = null,
    val zakaznikJmeno: String = "",
    val zakaznikEmail: String = "",
    val zakaznikEmailFaktura: String = "",
    val zakaznikTelefon: String = "",
    val zakaznikIco: String = "",
    val zakaznikDic: String = "",
    val lokalita: String = "",
    val osobaKPrevzeti: String = "",
    val kontakt: String = "",
    val poznamkaObjednavka: String = "",
    val interniPoznamka: String = "",
    val splatnostDni: Int = 14,
    val obdobiOd: String = "",
    val obdobiDo: String = "",
    val dodano: String = "",
    val vraceno: String = "",
    val preprava1: String = "",
    val zpet1: String = "",
    val fakturaceDatum: String = "",
    val cipCislo: String = "",
    val cipPocetKs: String = "1",
    val cenovaNabidka: String = "",
    val protokolTam: String = "",
    val protokolZpet: String = "",
    val kauceDatum: String = "",
    val kauceCastka: String = "5000",
    val kauceVraceniDatum: String = "",
    val kauceVraceniCastka: String = "",
    val smlouvaOdeslana: Boolean = false,
    val smlouvaOdeslanaKdy: String? = null,
    val smlouvaOdeslanaKanal: String? = null,
    val smlouvaOdeslanaKam: String? = null,
    val smlouvaPodepsana: Boolean = false,
    val smlouvaPodepsanaKdy: String? = null,
    val vopPrilozeny: Boolean = false,
    val includeLetterhead: Boolean = true,
    val cipPredan: Boolean = false,
    val kauceSlozena: Boolean = false,
    val polozky: List<ZakazkaPolozka> = emptyList(),
    val fakturaceZaznamy: List<ZakazkaFakturace> = emptyList(),
    val historieOdeslani: List<OdeslaniZaznam> = emptyList(),
    val vyklizeni: ZakazkaVyklizeni = ZakazkaVyklizeni(),
    val datumVytvoreni: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val celkemBezDph: Double
        get() = ((polozky.sumOf { it.cenaBezDph }) * 100.0).roundToLong() / 100.0

    val celkemSDph: Double
        get() = ((polozky.sumOf { it.cenaSDph }) * 100.0).roundToLong() / 100.0

    fun formattedPriceWithVat(): String {
        if (celkemSDph <= 0.0) return "dle ceníku"
        return "${formatCzMoney(celkemSDph)} Kč"
    }

    fun formattedKauce(): String {
        val raw = kauceCastka.trim()
        if (raw.isBlank()) return "5.000,- Kč"
        val digits = raw.replace(Regex("[^0-9]"), "").toLongOrNull() ?: return raw
        val syms = DecimalFormatSymbols(Locale.forLanguageTag("cs-CZ")).apply { groupingSeparator = '.' }
        return "${DecimalFormat("#,##0", syms).format(digits)},- Kč"
    }

    fun toRentalContractData(matchedKoje: Koje? = null): RentalContractData {
        val firstItem = polozky.firstOrNull()
        val sizeStr = matchedKoje?.typ?.takeIf { it.isNotBlank() }
            ?: Regex("""\b(XL|L\+|L|M|S)\b""").find(firstItem?.popis.orEmpty())?.value
            ?: "M"
        val containerLabel = matchedKoje?.let { k ->
            val cleanZn = stripWordKojeFromText(k.znaceni).ifBlank { k.znaceni.trim() }
            if (k.kod.isNotBlank()) "$cleanZn (#${k.kod})" else cleanZn
        } ?: firstItem?.popis?.let { stripWordKojeFromText(it).ifBlank { it } } ?: "-"
        val periodStr = when {
            obdobiOd.isNotBlank() && obdobiDo.isNotBlank() -> "$obdobiOd – $obdobiDo"
            obdobiOd.isNotBlank() -> "od $obdobiOd"
            else -> "–"
        }
        val signDateStr = smlouvaPodepsanaKdy?.take(10)?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())

        return RentalContractData(
            najemceJmeno = zakaznikJmeno,
            najemceAdresa = lokalita,
            najemceIco = zakaznikIco,
            najemceTelefon = zakaznikTelefon.ifBlank { kontakt },
            najemceEmail = zakaznikEmail.ifBlank { zakaznikEmailFaktura },
            cipCislo = cipCislo,
            cipPocetKs = cipPocetKs.ifBlank { "1" },
            velikostKontejneru = sizeStr,
            dobaNajmu = periodStr,
            oznaceniKontejneru = containerLabel,
            cenaNajmu = formattedPriceWithVat(),
            kauce = formattedKauce(),
            datumPodpisu = signDateStr,
            smsCode = ""
        )
    }

    companion object {
        fun normalizeStav(raw: String?): String = when (raw?.trim()?.lowercase()) {
            "aktuální", "aktualni", "platná", "platna", "aktivní", "aktivni" -> STAV_ZAKAZKY_AKTUALNI
            "ukončená", "ukoncena", "ukončené", "ukoncene", "archiv" -> STAV_ZAKAZKY_UKONCENA
            else -> STAV_ZAKAZKY_NOVA
        }

        fun nextOrderNumber(existing: List<Zakazka>): String {
            val maxNum = existing.mapNotNull { it.cisloZakazky.replace(Regex("[^0-9]"), "").toIntOrNull() }
                .maxOrNull() ?: 452
            return (maxNum + 1).toString()
        }

        fun formatCzMoney(value: Double): String {
            val syms = DecimalFormatSymbols(Locale.forLanguageTag("cs-CZ")).apply {
                decimalSeparator = ','
                groupingSeparator = ' '
            }
            return DecimalFormat("#,##0.00", syms).format(value)
        }

        fun nowDateTimeString(nowMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("dd.MM.yyyy, HH:mm:ss", Locale.getDefault()).format(Date(nowMs))

        fun nowShortDateTimeString(nowMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(nowMs))

        fun todayDateString(nowMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(nowMs))

        fun parseMonthlyPriceExclVat(rawCena: String?, typ: String = "M"): Double {
            val text = rawCena.orEmpty()
            // Try to find "bez DPH" price first, else divide "s DPH" by 1.21
            val bezDphMatch = Regex("""(\d[\d\s.,]*)\s*kč\s*bez\s*dph""", RegexOption.IGNORE_CASE).find(text)
            if (bezDphMatch != null) {
                val n = parseCzNumber(bezDphMatch.groupValues[1])
                if (n > 0.0) return n
            }
            val anyPriceMatch = Regex("""(\d[\d\s.,]*)\s*(?:kč|,-)""", RegexOption.IGNORE_CASE).find(text)
            if (anyPriceMatch != null) {
                val n = parseCzNumber(anyPriceMatch.groupValues[1])
                if (n > 0.0) {
                    return if (text.contains("bez dph", ignoreCase = true)) n
                    else ((n / 1.21) * 100.0).roundToLong() / 100.0
                }
            }
            return when (shortKojeSizeCode(typ)) {
                "S" -> 1990.0
                "M" -> 2388.43
                "L" -> 2990.0
                "L+" -> 3290.0
                "XL" -> 3990.0
                else -> 2388.43
            }
        }

        private fun parseCzNumber(raw: String): Double {
            val cleaned = raw.replace(" ", "").replace("\u00A0", "").replace(",", ".")
            return cleaned.toDoubleOrNull() ?: 0.0
        }

        fun generateMonthlyBillingSchedule(
            obdobiOd: String,
            obdobiDo: String,
            monthlyAmountLabel: String
        ): List<ZakazkaFakturace> {
            val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }
            val startDate = runCatching { sdf.parse(obdobiOd.trim()) }.getOrNull() ?: return emptyList()
            val endDate = runCatching { sdf.parse(obdobiDo.trim()) }.getOrNull()
            val cal = Calendar.getInstance().apply { time = startDate }
            val endCal = Calendar.getInstance().apply {
                if (endDate != null && !endDate.before(startDate)) {
                    time = endDate
                } else {
                    time = startDate
                    add(Calendar.MONTH, 6)
                    add(Calendar.DAY_OF_MONTH, -1)
                }
            }
            val result = mutableListOf<ZakazkaFakturace>()
            val nowTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            var guard = 0
            while (!cal.after(endCal) && guard < 24) {
                val periodStart = sdf.format(cal.time)
                val nextMonth = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.DAY_OF_MONTH, -1)
                }
                val periodEndCal = if (nextMonth.after(endCal)) endCal else nextMonth
                val periodEnd = sdf.format(periodEndCal.time)
                val invoiceCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
                result.add(
                    ZakazkaFakturace(
                        datum = "${sdf.format(invoiceCal.time)}, $nowTime",
                        obdobi = "$periodStart - $periodEnd",
                        castka = monthlyAmountLabel,
                        poznamka = ""
                    )
                )
                cal.add(Calendar.MONTH, 1)
                guard++
            }
            return result.reversed()
        }

        fun fromKojeAndRezervace(
            existing: List<Zakazka>,
            koje: Koje?,
            rezervace: Rezervace?
        ): Zakazka {
            val today = todayDateString()
            val startStr = WebOrderParser.formatMillisToCzDate(rezervace?.datumZahajeni).ifBlank { today }
            val endStr = WebOrderParser.formatMillisToCzDate(rezervace?.ukonceniPronajmu)
            val customerName = rezervace?.jmeno?.takeIf { it.isNotBlank() }
                ?: koje?.najemceJmeno?.takeIf { it.isNotBlank() }
                ?: "Nový zákazník"
            val phone = rezervace?.telefon.orEmpty().ifBlank { koje?.najemceKontakt.orEmpty() }
            val email = rezervace?.email.orEmpty()
            val unitPrice = parseMonthlyPriceExclVat(rezervace?.cena, koje?.typ ?: rezervace?.pozadovanyTyp ?: "M")
            val items = if (koje != null) {
                val cleanZn = stripWordKojeFromText(koje.znaceni).ifBlank { koje.znaceni.trim() }
                val rawPopis = if (koje.typ.startsWith("Sklad", ignoreCase = true) || koje.typ.equals("SK", ignoreCase = true)) {
                    "${koje.typ} $cleanZn".trim()
                } else {
                    "Skladový ${koje.typ} $cleanZn".trim()
                }
                listOf(
                    ZakazkaPolozka(
                        kojeId = koje.id,
                        popis = stripWordKojeFromText(rawPopis).ifBlank { rawPopis },
                        pocet = 1.0,
                        jednotka = "ks",
                        jednotkovaCena = unitPrice,
                        dph = 21,
                        sleva = 0.0,
                        komentar = if (koje.kod.isNotBlank()) "#${koje.kod}" else "",
                        stav = if (koje.stav.equals("Obsazeno", ignoreCase = true)) "Předán" else "Rezervován",
                        datumPredani = startStr,
                        datumVraceni = endStr,
                        predkontace = "minisklady"
                    )
                )
            } else {
                emptyList()
            }
            return Zakazka(
                id = "",
                cisloZakazky = nextOrderNumber(existing),
                stav = STAV_ZAKAZKY_NOVA,
                rezervaceId = rezervace?.id?.takeIf { it.isNotBlank() },
                kojeId = koje?.id?.takeIf { it.isNotBlank() },
                zakaznikJmeno = customerName,
                zakaznikEmail = email,
                zakaznikEmailFaktura = email,
                zakaznikTelefon = phone,
                zakaznikIco = rezervace?.ico.orEmpty(),
                zakaznikDic = rezervace?.dic.orEmpty(),
                lokalita = rezervace?.adresa.orEmpty(),
                osobaKPrevzeti = customerName,
                kontakt = phone,
                poznamkaObjednavka = rezervace?.zprava.orEmpty(),
                interniPoznamka = "",
                splatnostDni = 14,
                obdobiOd = startStr,
                obdobiDo = endStr,
                dodano = startStr,
                vraceno = "",
                fakturaceDatum = startStr,
                cipCislo = "",
                cipPocetKs = "1",
                kauceDatum = startStr,
                kauceCastka = "5000",
                polozky = items,
                datumVytvoreni = System.currentTimeMillis()
            )
        }
    }
}

/**
 * Resolves the order number ("Zakázka") for a tenant row in Koje detail.
 * Prefers an explicitly saved `zaznam.zakazka`; otherwise looks up the best matching Zakázka
 * by customer name, unit ID/marking, and active/returned status.
 */
fun resolveZakazkaForNajemce(
    zaznam: NajemceZaznam,
    kojeId: String?,
    kojeZnaceni: String,
    zakazky: List<Zakazka>
): String {
    val explicit = zaznam.zakazka.trim()
    if (explicit.isNotEmpty()) return explicit
    val tenantName = zaznam.nazev.trim()
    if (tenantName.isEmpty() || zakazky.isEmpty()) return ""

    val cleanKojeId = kojeId?.trim().orEmpty()
    val cleanMark = kojeZnaceni.trim().lowercase(Locale.getDefault())
    val cleanKont = zaznam.kontejner.trim().lowercase(Locale.getDefault())
    val isActiveRow = zaznam.vraceno.isBlank()

    fun matchesUnit(z: Zakazka): Boolean {
        if (cleanKojeId.isNotEmpty() && z.kojeId?.trim() == cleanKojeId) return true
        return z.polozky.any { p ->
            (cleanKojeId.isNotEmpty() && p.kojeId.trim() == cleanKojeId) ||
                (cleanMark.isNotEmpty() && p.popis.lowercase(Locale.getDefault()).contains(cleanMark)) ||
                (cleanKont.isNotEmpty() && p.popis.lowercase(Locale.getDefault()).contains(cleanKont))
        }
    }

    val customerMatches = zakazky.filter { z ->
        z.cisloZakazky.isNotBlank() && personNamesMatch(z.zakaznikJmeno, tenantName)
    }
    if (customerMatches.isEmpty()) return ""

    val unitMatches = customerMatches.filter { matchesUnit(it) }
    val pool = when {
        unitMatches.isNotEmpty() -> unitMatches
        isActiveRow -> customerMatches.filter { Zakazka.normalizeStav(it.stav) != STAV_ZAKAZKY_UKONCENA }
            .ifEmpty { customerMatches }
        else -> return ""
    }

    val best = pool.maxByOrNull { z ->
        var score = 0
        if (matchesUnit(z)) score += 20
        val st = Zakazka.normalizeStav(z.stav)
        if (isActiveRow) {
            if (st == STAV_ZAKAZKY_AKTUALNI) score += 8
            else if (st == STAV_ZAKAZKY_NOVA) score += 5
        } else {
            if (st == STAV_ZAKAZKY_UKONCENA) score += 8
        }
        if (zaznam.predano.isNotBlank() && (z.obdobiOd.trim() == zaznam.predano.trim() || z.dodano.trim() == zaznam.predano.trim())) {
            score += 6
        }
        score
    }
    return best?.cisloZakazky?.trim().orEmpty()
}

