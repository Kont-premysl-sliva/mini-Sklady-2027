package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Keep
@IgnoreExtraProperties
data class Rezervace(
    @DocumentId var id: String = "",
    val jmeno: String = "",
    val adresa: String = "",
    val ico: String = "",
    val dic: String = "",
    val email: String = "",
    val telefon: String = "",
    val pozadovanyTyp: String = "",
    val delkaNajmu: String = "",
    val cena: String = "",
    val zprava: String = "",
    val datumZahajeni: Long? = null,
    val ukonceniPronajmu: Long? = null,
    val datumSchuzky: Long? = null,
    val op: String = "",
    val platceDph: Boolean = false,
    val smlouvaOdeslana: Boolean = false,
    val stav: String = "Nová",
    val datumVytvoreni: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun looksLikeCompany(): Boolean {
        if (ico.isNotBlank() || dic.isNotBlank()) return true
        return Regex(
            """\b(s\.?\s*r\.?\s*o\.?|a\.?\s*s\.?|v\.?\s*o\.?\s*s\.?|k\.?\s*s\.?|z\.?\s*s\.?|spol\.|dru[žz]stvo|SE)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(jmeno)
    }
}

const val STAV_REZERVACE_REALIZOVANE = "Realizované"

fun isRealizovaneRezervaceStatus(raw: String): Boolean {
    return raw.trim().lowercase(Locale.ROOT) in setOf(
        "realizované",
        "realizována",
        "realizováno",
        "dokončena",
        "dokončeno",
        "vyřízeno",
        "zpracováno"
    )
}

fun isStornoRezervaceStatus(raw: String): Boolean {
    return raw.trim().lowercase(Locale.ROOT) in setOf(
        "storno",
        "zamítnuto",
        "stornována",
        "stornováno",
        "zrušena",
        "zrušeno"
    )
}

fun formatRezervaceStatusLabel(raw: String): String {
    return when {
        isRealizovaneRezervaceStatus(raw) -> STAV_REZERVACE_REALIZOVANE
        raw.isBlank() -> "Nová"
        else -> raw
    }
}

fun canonicalPersonMatchKey(raw: String?): String {
    val folded = Normalizer.normalize(raw.orEmpty().trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""[^a-z0-9]+"""), " ")
        .trim()
    if (folded.isEmpty()) return ""
    val tokens = folded.split(" ").filter { it.isNotBlank() }
    // For 2-word person names (e.g. "Hierschová Zuzana" vs "Zuzana Hierschová"), sort tokens
    return if (tokens.size == 2) tokens.sorted().joinToString(" ") else tokens.joinToString(" ")
}

fun canonicalPersonSortedKey(raw: String?): String {
    val folded = Normalizer.normalize(raw.orEmpty().trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""[^a-z0-9]+"""), " ")
        .trim()
    if (folded.isEmpty()) return ""
    return folded.split(" ").filter { it.isNotBlank() }.sorted().joinToString(" ")
}

fun personNamesMatch(a: String?, b: String?): Boolean {
    val ka = canonicalPersonMatchKey(a)
    val kb = canonicalPersonMatchKey(b)
    if (ka.isEmpty() || kb.isEmpty()) return false
    if (ka == kb) return true
    return canonicalPersonSortedKey(a) == canonicalPersonSortedKey(b)
}

fun resolveActiveTenantNameForKoje(koje: Koje): String {
    val isOccupied = koje.stav.equals("Obsazeno", ignoreCase = true) || koje.obsazeno
    val activeFromHistory = verifyActiveTenant(koje.najemci, koje.najemceJmeno.orEmpty(), koje.stav)
        .activeTenant
        ?.nazev
        ?.trim()
        .orEmpty()
    if (activeFromHistory.isNotEmpty() && (isOccupied || !koje.stav.equals("Volná", ignoreCase = true))) {
        return activeFromHistory
    }
    if (isOccupied) {
        return koje.najemceJmeno.orEmpty().trim()
    }
    return ""
}

fun findAssignedKojeForCustomer(customerName: String, kojeList: List<Koje>): List<Koje> {
    if (canonicalPersonMatchKey(customerName).isEmpty()) return emptyList()
    return kojeList.filter { k ->
        personNamesMatch(resolveActiveTenantNameForKoje(k), customerName)
    }.sortedWith(
        compareBy<Koje>({ it.kod.trim().toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni })
    )
}

fun findCustomersToPromoteForKoje(koje: Koje, rezervaceList: List<Rezervace>): List<Rezervace> {
    val activeName = resolveActiveTenantNameForKoje(koje)
    if (canonicalPersonMatchKey(activeName).isEmpty()) return emptyList()
    return rezervaceList.filter { r ->
        personNamesMatch(r.jmeno, activeName) && !isRealizovaneRezervaceStatus(r.stav)
    }
}

data class ParsedWebOrder(
    val rezervace: Rezervace,
    val matchedFieldsCount: Int,
    val isStructuredWebOrder: Boolean,
    val datumZahajeniIso: String = "",
    val ukonceniPronajmuIso: String = ""
)

object WebOrderParser {
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun parseOrderDateToMillis(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null

        // ISO format: YYYY-MM-DD (e.g. 2026-12-09)
        Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").find(text)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull() ?: return null
            val day = m.groupValues[3].toIntOrNull() ?: return null
            return buildUtcNoonMillis(year, month, day)
        }

        // Czech format: DD.MM.YYYY (e.g. 09.12.2026)
        Regex("""(\d{1,2})\.\s*(\d{1,2})\.\s*(\d{4})""").find(text)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull() ?: return null
            val year = m.groupValues[3].toIntOrNull() ?: return null
            return buildUtcNoonMillis(year, month, day)
        }

        return null
    }

    private fun buildUtcNoonMillis(year: Int, month: Int, day: Int): Long? {
        if (year !in 1970..2100 || month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(utcZone)
        cal.isLenient = false
        return try {
            cal.set(year, month - 1, day, 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    fun formatMillisToIsoDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = utcZone
        return fmt.format(Date(millis))
    }

    fun formatMillisToCzDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        val fmt = SimpleDateFormat("dd.MM.yyyy", Locale.US)
        fmt.timeZone = utcZone
        return fmt.format(Date(millis))
    }

    fun normalizeKojeTyp(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        val withoutPrefix = cleaned
            .replace(Regex("""^(?:k[oó]je|skladov[áa]\s+k[oó]je|typ|velikost)\s*[:\-]?\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        return (if (withoutPrefix.isNotEmpty()) withoutPrefix else cleaned).take(50)
    }

    private fun foldKey(raw: String): String {
        val normalized = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return normalized.replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }

    /**
     * Parses a structured web reservation text from miniSKLADY.cz:
     * REZERVACE SKLADU - miniSKLADY.cz
     * --------------------------------------
     * Kóje: Kóje L+
     * Délka nájmu: 6 měsíců
     * Cena: 2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)
     * --------------------------------------
     * Zákazník: Novák Jan
     * Adresa: Nádražní 10, Ostrava 702 00
     * Telefon: +420 777 000 000
     * E-mail: jan.novak@example.cz
     * Datum zahájení: 2026-12-09
     * Ukončení pronájmu: 2027-06-09
     * Poznámka: Možné prodloužení
     */
    fun parse(rawText: String): ParsedWebOrder {
        val text = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (text.isEmpty()) {
            return ParsedWebOrder(
                rezervace = Rezervace(),
                matchedFieldsCount = 0,
                isStructuredWebOrder = false
            )
        }

        var koje = ""
        var delkaNajmu = ""
        var cena = ""
        var jmeno = ""
        var adresa = ""
        var ico = ""
        var dic = ""
        var telefon = ""
        var email = ""
        var zahajeniStr = ""
        var ukonceniStr = ""
        val poznamkaLines = mutableListOf<String>()

        var matchedKeys = 0
        var lastKey: String? = null

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.all { it == '-' || it == '=' || it == '_' || it == '─' }) {
                lastKey = null
                continue
            }

            val colonIdx = line.indexOf(':')
            if (colonIdx in 1..40) {
                val keyPart = line.substring(0, colonIdx)
                val valPart = line.substring(colonIdx + 1).trim()
                val folded = foldKey(keyPart)

                val canonical = when (folded) {
                    "koje", "typ koje", "velikost koje", "velikost", "typ", "kontejner", "sklad" -> "koje"
                    "delka najmu", "delka pronajmu", "doba najmu", "doba pronajmu", "delka" -> "delkaNajmu"
                    "cena", "mesicni cena", "najemne", "cena pronajmu" -> "cena"
                    "zakaznik", "jmeno", "jmeno a prijmeni", "klient", "najemce", "objednatel", "firma", "spolecnost", "obchodni jmeno" -> "jmeno"
                    "adresa", "bydliste", "ulice", "trvale bydliste", "sidlo" -> "adresa"
                    "ic", "ico", "identifikacni cislo" -> "ico"
                    "dic", "danove identifikacni cislo" -> "dic"
                    "telefon", "mobil", "tel", "telefonni cislo" -> "telefon"
                    "e mail", "email", "mail" -> "email"
                    "datum zahajeni", "zahajeni", "zahajeni pronajmu", "od", "zacatek", "datum od" -> "zahajeni"
                    "ukonceni pronajmu", "datum ukonceni", "ukonceni", "ukonceni najmu", "do", "konec", "datum do" -> "ukonceni"
                    "poznamka", "zprava", "komentar", "poznamky" -> "poznamka"
                    else -> null
                }

                if (canonical != null) {
                    lastKey = canonical
                    if (valPart.isNotEmpty()) {
                        matchedKeys++
                        when (canonical) {
                            "koje" -> koje = normalizeKojeTyp(valPart)
                            "delkaNajmu" -> delkaNajmu = valPart.take(100)
                            "cena" -> cena = valPart.take(200)
                            "jmeno" -> jmeno = valPart.take(200)
                            "adresa" -> adresa = valPart.take(300)
                            "ico" -> ico = (AresClient.normalizeIco(valPart) ?: valPart.replace(Regex("[^0-9]"), "")).take(20)
                            "dic" -> dic = valPart.uppercase(Locale.ROOT).take(30)
                            "telefon" -> telefon = valPart.take(100)
                            "email" -> email = valPart.take(200)
                            "zahajeni" -> zahajeniStr = valPart
                            "ukonceni" -> ukonceniStr = valPart
                            "poznamka" -> poznamkaLines.add(valPart)
                        }
                    }
                    continue
                }
            }

            if (lastKey == "poznamka") {
                poznamkaLines.add(line)
            }
        }

        // Fallbacks when email/phone/size appear without structured labels
        if (email.isEmpty()) {
            Regex("""[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}""").find(text)?.let {
                email = it.value.trim().take(200)
                matchedKeys++
            }
        }
        if (telefon.isEmpty()) {
            Regex("""(?:\+?\d{3}\s*)?\d{3}\s*\d{3}\s*\d{3}""").find(text)?.let {
                telefon = it.value.trim().take(100)
                matchedKeys++
            }
        }
        if (koje.isEmpty()) {
            Regex("""\b(?:k[oó]je|typ)\s*(XS|XL|L\+|S|M|L)\b""", RegexOption.IGNORE_CASE).find(text)?.let {
                koje = it.groupValues[1].uppercase(Locale.ROOT)
            }
        }

        val zahajeniMillis = parseOrderDateToMillis(zahajeniStr)
        val ukonceniMillis = parseOrderDateToMillis(ukonceniStr)
        val poznamka = poznamkaLines.joinToString("\n").trim().take(4000)

        val isStructured = matchedKeys >= 2 ||
            text.contains("REZERVACE SKLADU", ignoreCase = true) ||
            text.contains("miniSKLADY", ignoreCase = true)

        val rez = Rezervace(
            jmeno = jmeno.ifBlank { if (email.isNotBlank()) email.substringBefore("@") else "" },
            adresa = adresa,
            ico = ico,
            dic = dic,
            email = email,
            telefon = telefon,
            pozadovanyTyp = koje.ifBlank { "M" },
            delkaNajmu = delkaNajmu,
            cena = cena,
            zprava = poznamka,
            datumZahajeni = zahajeniMillis,
            ukonceniPronajmu = ukonceniMillis,
            platceDph = dic.isNotBlank(),
            stav = "Nová"
        )

        return ParsedWebOrder(
            rezervace = rez,
            matchedFieldsCount = matchedKeys,
            isStructuredWebOrder = isStructured,
            datumZahajeniIso = formatMillisToIsoDate(zahajeniMillis),
            ukonceniPronajmuIso = formatMillisToIsoDate(ukonceniMillis)
        )
    }
}
