package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class NajemceZaznam(
    val nazev: String = "",
    val predano: String = "",
    val vraceno: String = "",
    val kontejner: String = "",
    val zakazka: String = ""
)

@Keep
@IgnoreExtraProperties
data class Koje(
    @DocumentId var id: String = "",
    val znaceni: String = "",
    val kod: String = "",
    val typ: String = "",
    val popis: String = "",
    val stav: String = "Volná",
    val obsazeno: Boolean = false,
    val najemceJmeno: String? = null,
    val najemceKontakt: String? = null,
    val najemci: List<NajemceZaznam> = emptyList(),
    val fotografie: List<String> = emptyList(),
    val obrazekUri: String? = null,
    val skladId: String = "",
    val mapaX: Int? = null,
    val mapaY: Int? = null,
    val mapaSirka: Int? = null,
    val mapaVyska: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val MAPA_GRID_STEP = 200
const val MAPA_DEFAULT_WIDTH = 11600
const val MAPA_DEFAULT_HEIGHT = 2600

val CANONICAL_KOJE_TYPES = listOf("XS", "S", "M", "L", "L+", "XL")

fun shortKojeSizeCode(typ: String): String {
    val raw = typ.trim().uppercase()
    if (raw.isEmpty()) return "K"
    val stripped = raw
        .replace(Regex("""^(?:SKLAD(?:\.\s*KON|OV[ÝY]?)?\s*|TYP\s+|K[OÓ]JE\s+)+"""), "")
        .trim()
    return when {
        stripped == "SK" -> "SK"
        stripped.startsWith("XL") -> "XL"
        stripped.startsWith("XS") -> "XS"
        stripped.startsWith("L+") -> "L+"
        stripped.startsWith("L") -> "L"
        stripped.startsWith("M") -> "M"
        stripped.startsWith("S") -> "S"
        else -> stripped.take(4).ifBlank { "K" }
    }
}

fun normalizeKojeTypeCode(typ: String): String {
    val code = shortKojeSizeCode(typ)
    return if (code in CANONICAL_KOJE_TYPES) code else "M"
}

fun defaultMapaSirka(typ: String): Int = when (shortKojeSizeCode(typ)) {
    "XL" -> 200
    "L", "L+" -> 600
    "M" -> 400
    else -> 200
}

fun defaultMapaVyska(typ: String): Int = when (shortKojeSizeCode(typ)) {
    "XL" -> 600
    else -> 200
}

fun Koje.effectiveMapaSirka(): Int = (mapaSirka ?: defaultMapaSirka(typ)).coerceIn(50, 5000)

fun Koje.effectiveMapaVyska(): Int = (mapaVyska ?: defaultMapaVyska(typ)).coerceIn(50, 5000)

fun Koje.hasMapPosition(): Boolean = mapaX != null && mapaY != null

fun Koje.photoCount(): Int {
    val unique = linkedSetOf<String>()
    fotografie.forEach { uri ->
        val trimmed = uri.trim()
        if (trimmed.isNotEmpty()) unique.add(trimmed)
    }
    obrazekUri?.trim()?.takeIf { it.isNotEmpty() }?.let { unique.add(it) }
    return unique.size
}

fun Koje.hasPhoto(): Boolean = photoCount() > 0

fun snapToMapaGrid(value: Int, step: Int = MAPA_GRID_STEP): Int {
    if (step <= 0) return value.coerceAtLeast(0)
    val snapped = ((value + step / 2) / step) * step
    return snapped.coerceAtLeast(0)
}

fun computeAutoLayoutForUnplaced(
    allKoje: List<Koje>,
    maxRowX: Int = 11400,
    step: Int = MAPA_GRID_STEP
): Map<String, Pair<Int, Int>> {
    data class RectBox(val x: Int, val y: Int, val w: Int, val h: Int) {
        fun overlaps(other: RectBox): Boolean =
            x < other.x + other.w && x + w > other.x && y < other.y + other.h && y + h > other.y
    }

    val occupied = allKoje.filter { it.hasMapPosition() }.map {
        RectBox(it.mapaX!!, it.mapaY!!, it.effectiveMapaSirka(), it.effectiveMapaVyska())
    }.toMutableList()

    val result = linkedMapOf<String, Pair<Int, Int>>()
    val unplaced = allKoje.filter { !it.hasMapPosition() }.sortedBy { it.znaceni }
    for (unit in unplaced) {
        val w = unit.effectiveMapaSirka()
        val h = unit.effectiveMapaVyska()
        var placed: Pair<Int, Int>? = null
        var y = 0
        while (placed == null && y <= 12000) {
            var x = 0
            while (x + w <= maxRowX) {
                val cand = RectBox(x, y, w, h)
                if (occupied.none { it.overlaps(cand) }) {
                    occupied.add(cand)
                    placed = x to y
                    break
                }
                x += step
            }
            y += step
        }
        result[unit.id] = placed ?: (0 to y)
    }
    return result
}

data class ActiveTenantCheckResult(
    val activeTenant: NajemceZaznam?,
    val activeIndex: Int,
    val activeCount: Int,
    val isFirstRow: Boolean,
    val isWarning: Boolean,
    val message: String
)

fun parseCzDateToMillis(dateStr: String): Long? {
    val cleaned = dateStr.trim()
    if (cleaned.isEmpty()) return null
    val patterns = listOf("dd.MM.yyyy", "d.M.yyyy", "yyyy-MM-dd")
    for (p in patterns) {
        try {
            val sdf = java.text.SimpleDateFormat(p, java.util.Locale.getDefault())
            sdf.isLenient = false
            val parsed = sdf.parse(cleaned)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
        }
    }
    return null
}

/**
 * Sorts tenants in Koje detail so that the active tenant is ALWAYS at the top (index 0),
 * followed by returned/historical tenants ordered newest -> oldest (oldest always at the bottom).
 */
fun sortNajemciWithActiveFirst(list: List<NajemceZaznam>): List<NajemceZaznam> {
    val active = list.filter { it.vraceno.isBlank() }
        .sortedByDescending { parseCzDateToMillis(it.predano) ?: Long.MAX_VALUE }
    val returned = list.filter { it.vraceno.isNotBlank() }
        .sortedWith(
            compareByDescending<NajemceZaznam> {
                parseCzDateToMillis(it.predano) ?: parseCzDateToMillis(it.vraceno) ?: Long.MIN_VALUE
            }.thenByDescending {
                parseCzDateToMillis(it.vraceno) ?: Long.MIN_VALUE
            }
        )
    return active + returned
}

fun verifyActiveTenant(
    najemci: List<NajemceZaznam>,
    currentNajemceJmeno: String,
    stav: String
): ActiveTenantCheckResult {
    val activeIndexed = najemci.mapIndexedNotNull { idx, item ->
        if (item.vraceno.isBlank() && item.nazev.isNotBlank()) idx to item else null
    }
    if (activeIndexed.isEmpty()) {
        val warn = stav.equals("Obsazeno", ignoreCase = true)
        val msg = when {
            warn -> "Kóje je Obsazeno, ale v tabulce Nájemci není žádný aktivní nájemce (bez data Vráceno)."
            najemci.isEmpty() -> "Zatím bez nájemce."
            else -> "Ověřeno: Všichni nájemci v historii mají vyplněné datum vrácení (kóje bez aktivního nájemce)."
        }
        return ActiveTenantCheckResult(
            activeTenant = null,
            activeIndex = -1,
            activeCount = 0,
            isFirstRow = true,
            isWarning = warn,
            message = msg
        )
    }

    // Pick the active tenant with latest Předáno date (tie-break: top-most row in list)
    val latestPair = activeIndexed.maxWith(
        compareBy<Pair<Int, NajemceZaznam>>(
            { parseCzDateToMillis(it.second.predano) ?: Long.MIN_VALUE },
            { -it.first }
        )
    )
    val (activeIdx, active) = latestPair
    val isFirst = activeIdx == 0
    val activeDate = parseCzDateToMillis(active.predano)
    val newestReturnedDate = najemci
        .filter { it.vraceno.isNotBlank() }
        .mapNotNull { parseCzDateToMillis(it.predano) }
        .maxOrNull()
    val hasNewerReturned = activeDate != null && newestReturnedDate != null && newestReturnedDate > activeDate

    return when {
        activeIndexed.size > 1 -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = activeIndexed.size,
            isFirstRow = isFirst,
            isWarning = true,
            message = "Pozor: V tabulce je ${activeIndexed.size} aktivních záznamů bez data Vráceno. Jako aktuální je vybrán nejnovější: ${active.nazev}."
        )
        !isFirst -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = 1,
            isFirstRow = false,
            isWarning = true,
            message = "Pozor: Aktivní nájemce ${active.nazev} není na prvním řádku tabulky (nahoře). Klikněte na „Seřadit a ověřit“."
        )
        hasNewerReturned -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = 1,
            isFirstRow = true,
            isWarning = true,
            message = "Pozor: Aktivní nájemce ${active.nazev} (${active.predano}) má starší datum předání než jiný již vrácený záznam."
        )
        !stav.equals("Obsazeno", ignoreCase = true) -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = 1,
            isFirstRow = true,
            isWarning = true,
            message = "Pozor: První nájemce ${active.nazev} je aktivní (bez data Vráceno), ale stav kóje je „$stav“."
        )
        currentNajemceJmeno.isNotBlank() && !currentNajemceJmeno.trim().equals(active.nazev.trim(), ignoreCase = true) -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = 1,
            isFirstRow = true,
            isWarning = true,
            message = "Pozor: Jméno aktivního nájemce („$currentNajemceJmeno“) nesouhlasí s prvním řádkem („${active.nazev}“)."
        )
        else -> ActiveTenantCheckResult(
            activeTenant = active,
            activeIndex = activeIdx,
            activeCount = 1,
            isFirstRow = true,
            isWarning = false,
            message = "Ověřeno: Aktuální nájemce ${active.nazev} je nahoře jako aktivní záznam."
        )
    }
}
