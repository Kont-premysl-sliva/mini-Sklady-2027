package com.example.data

import java.text.Normalizer
import java.util.Locale

/**
 * Záznam přiřazení zákazníka ke kóji z importní tabulky (pouze pole:
 * Typ, Označení -> "Koje <označení>", Nájemce, Popis kóje z Vlastník + Popis, Stav).
 */
data class KojeAssignmentEntry(
    val typ: String,
    val oznaceniCislo: String,
    val najemce: String,
    val vlastnik: String,
    val popisText: String,
    val obsazeno: Boolean
) {
    val kojeZnaceni: String
        get() = "Koje ${oznaceniCislo.trim()}"

    val stav: String
        get() = if (obsazeno) "Obsazeno" else "Volná"

    val popisKoje: String
        get() {
            val v = vlastnik.trim()
            val p = popisText.trim()
            return when {
                v.isNotEmpty() && p.isNotEmpty() -> "$v – $p"
                v.isNotEmpty() -> v
                else -> p
            }
        }
}

val KOJE_ASSIGNMENT_BATCH_V239: List<KojeAssignmentEntry> = listOf(
    KojeAssignmentEntry("Skladový S", "18019", "Kontejnery Ostrava, s.r.o.", "Kontejnery", "8m kontejner u brány", true),
    KojeAssignmentEntry("Skladový S", "18018", "Sisley Kosmetika s.r.o.", "Kontejnery", "8m kontejner u brány", true),
    KojeAssignmentEntry("Skladový S", "18017", "SIMPLY UNIVERSE s.r.o.", "Kontejnery", "8m kontejner u brány", true),
    KojeAssignmentEntry("Skladový S", "17001", "Hierschová Zuzana", "Kontejnery", "12m kontejner M 3x", true),
    KojeAssignmentEntry("Skladový S", "17002", "Pavel Lampart", "Kontejnery", "12m kontejner M 3x", true),
    KojeAssignmentEntry("Skladový S", "17003", "Brady Martina", "Kontejnery", "12m kontejner M 3x", true),
    KojeAssignmentEntry("Skladový S", "17004", "Lukáš Brabec", "Kontejnery", "Vysoký kontejner 1ks", true),
    KojeAssignmentEntry("Skladový M", "17005", "Perun nářadí, s.r.o.", "Kontejnery", "12m bez zateplení", true),
    KojeAssignmentEntry("Skladový M", "17006", "Mgr.Bc.Matějíčková-Šťastná", "Kontejnery", "12m bez zateplení", true),
    KojeAssignmentEntry("Skladový M", "17007", "Nora Švec Markovičová", "Kontejnery", "12m bez zateplení", true),
    KojeAssignmentEntry("Skladový M", "15105", "Martin Bláha", "Kontejnery", "12m bez zateplení", true),
    KojeAssignmentEntry("Skladový S", "18013", "Wilím Martin", "Kontejnery", "T-mobile", true),
    KojeAssignmentEntry("Skladový S", "18014", "", "Kontejnery", "T-mobile", false),
    KojeAssignmentEntry("Skladový S", "18015", "Pastušková Martina", "Kontejnery", "T-mobile", true),
    KojeAssignmentEntry("Skladový S", "19024", "", "Kontejnery", "T-mobile", false),
    KojeAssignmentEntry("Skladový S", "19025", "Radek Cmíral", "Kontejnery", "T-mobile", true),
    KojeAssignmentEntry("Skladový S", "19032", "Zysek Zbygněv", "Kontejnery", "T-mobile", true),
    KojeAssignmentEntry("Skladový S", "19033", "", "Kontejnery", "T-mobile", false),
    KojeAssignmentEntry("Skladový L", "1201766", "Blanka Juraskova", "caru Praha", "L+ Skladový 6m", true),
    KojeAssignmentEntry("Skladový L", "8957679", "", "CARU Praha", "", false),
    KojeAssignmentEntry("Skladový L", "155108", "", "CARU Praha", "", false),
    KojeAssignmentEntry("Skladový S", "18020", "Petr Kokeš", "Kontejnery", "12m kontejner No-Kon", true),
    KojeAssignmentEntry("Skladový S", "18021", "Ladislav Suchý", "Kontejnery", "12m kontejner No-Kon", true),
    KojeAssignmentEntry("Skladový S", "18022", "Veronika Sedláčková", "Kontejnery", "12m kontejner No-Kon", true),
    KojeAssignmentEntry("Skladový S", "18023", "Spice Box s.r.o.", "Kontejnery", "12m kontejner No-Kon", true),
    KojeAssignmentEntry("Skladový L", "24092", "Dalibor Stepek", "Kontejnery Ostrava - koupený od caru 5.8.2024", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "24091", "Vladimír Janoušek", "Kontejnery Ostrava - koupený od caru 5.8.2024", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "24090", "Tomáš Urban", "Kontejnery Ostrava - koupený od caru 1.7.2024", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "24089", "Schneiderová Markéta", "Kontejnery Ostrava - koupený od caru 1.7.2024", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "24088", "Stefanová Karla", "Roman Hájek", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "24087", "Martin Obrátil", "Roman Hájek", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "19026", "Tietz & Kabelka Stavby s.r.o.", "Kontejnery", "Radim Janda Alobal", true),
    KojeAssignmentEntry("Skladový L", "19027", "Jupa Petr", "Kontejnery", "Radim Janda Alobal", true),
    KojeAssignmentEntry("Skladový L", "19028", "FRAMA CZ s.r.o.", "Kontejnery", "Radim Janda Alobal", true),
    KojeAssignmentEntry("Skladový L", "19029", "Takenaka Europe GmbH", "Kontejnery", "Radim Janda Alobal", true),
    KojeAssignmentEntry("Skladový L", "19030", "Dalibor Stepek", "Kontejnery", "Radim Janda Alobal", true)
)

/**
 * Zjistí, zda existující kóje odpovídá číslu z tabulky (např. "18019" odpovídá "S18019", "Koje 18019", "Kóje 18019" i "18019").
 */
fun kojeMatchesOznaceniCode(koje: Koje, oznaceniCislo: String): Boolean {
    val target = oznaceniCislo.trim()
    if (target.isEmpty()) return false
    val raw = koje.znaceni.trim()
    if (raw.isEmpty()) return false
    if (raw.equals(target, ignoreCase = true)) return true
    if (raw.equals("Koje $target", ignoreCase = true)) return true
    if (raw.equals("Kóje $target", ignoreCase = true)) return true

    val folded = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
    val escaped = Regex.escape(target.lowercase(Locale.ROOT))
    val pattern = Regex("""^(?:sklad(?:ov[ya]?)?\s*)?(?:xs|xl|l\+|s|m|l|koje|sk)?\s*$escaped$""")
    return pattern.matches(folded)
}

fun buildImportRezervaceDocId(name: String): String {
    val folded = Normalizer.normalize(name.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""[^a-z0-9]+"""), "_")
        .trim('_')
        .take(80)
    return "rez_imp_${folded.ifBlank { "zakaznik" }}"
}

fun applyAssignmentEntryToKoje(
    existing: Koje?,
    entry: KojeAssignmentEntry,
    todayCz: String,
    fallbackKod: String,
    matchedContact: String? = null
): Koje {
    val base = existing ?: Koje(
        id = "koje_imp_${entry.oznaceniCislo.replace(Regex("[^a-zA-Z0-9_-]"), "")}",
        kod = fallbackKod,
        skladId = DEFAULT_SKLAD_ID,
        mapaSirka = defaultMapaSirka(entry.typ),
        mapaVyska = defaultMapaVyska(entry.typ)
    )
    val resolvedKontakt = when {
        !entry.obsazeno -> null
        !matchedContact.isNullOrBlank() -> matchedContact.trim()
        !base.najemceKontakt.isNullOrBlank() -> base.najemceKontakt.trim()
        else -> null
    }
    val updatedNajemci = if (entry.obsazeno && entry.najemce.isNotBlank()) {
        val targetKey = canonicalPersonMatchKey(entry.najemce)
        val alreadyActive = base.najemci.lastOrNull {
            it.vraceno.isBlank() && canonicalPersonMatchKey(it.nazev) == targetKey
        }
        val closedOthers = base.najemci.mapNotNull { row ->
            if (row.vraceno.isBlank()) {
                if (canonicalPersonMatchKey(row.nazev) == targetKey) {
                    null
                } else if (row.predano.isBlank()) {
                    null
                } else {
                    row.copy(vraceno = todayCz)
                }
            } else {
                row
            }
        }
        val activeRow = NajemceZaznam(
            nazev = entry.najemce,
            predano = alreadyActive?.predano?.takeIf { it.isNotBlank() } ?: todayCz,
            vraceno = "",
            kontejner = entry.kojeZnaceni
        )
        sortNajemciWithActiveLast(closedOthers + activeRow)
    } else {
        base.najemci.mapNotNull { row ->
            if (row.vraceno.isBlank()) {
                if (row.predano.isBlank()) null else row.copy(vraceno = todayCz)
            } else {
                row
            }
        }
    }

    return base.copy(
        znaceni = entry.kojeZnaceni,
        typ = entry.typ,
        popis = entry.popisKoje,
        stav = entry.stav,
        obsazeno = entry.obsazeno,
        najemceJmeno = if (entry.obsazeno) entry.najemce else null,
        najemceKontakt = resolvedKontakt,
        najemci = updatedNajemci
    )
}
