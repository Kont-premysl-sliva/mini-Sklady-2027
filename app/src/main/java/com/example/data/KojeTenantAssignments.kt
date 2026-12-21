package com.example.data

import java.text.Normalizer
import java.util.Locale

/**
 * Odstraní samostatné slovo "Koje" / "Kóje" (včetně případné tečky) z označení nebo popisu kóje,
 * např. "Koje 15105" -> "15105", "Skladový M Koje 15105" -> "Skladový M 15105".
 */
fun stripWordKojeFromText(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return trimmed
        .replace(Regex("""(?iu)(?:^|\s)k[oó]je\.?(?=\s|$)"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

/**
 * Záznam přiřazení zákazníka ke kóji z importní tabulky (pouze pole:
 * Typ, Označení -> "<označení>" bez slova Koje, Nájemce, Popis kóje z Vlastník + Popis, Stav).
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
        get() = stripWordKojeFromText(oznaceniCislo).ifBlank { oznaceniCislo.trim() }

    val stav: String
        get() = if (obsazeno) "Obsazeno" else "Volná"

    val popisKoje: String
        get() {
            val v = stripWordKojeFromText(vlastnik)
            val p = stripWordKojeFromText(popisText)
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

val KOJE_ASSIGNMENT_BATCH_V240: List<KojeAssignmentEntry> = listOf(
    KojeAssignmentEntry("Skladový L", "18016", "Ondič Jan", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "16108", "Jan Kočí", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "23109", "Absolín Martin", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "869", "Yvona Cimalová", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový S", "876", "Petr Hargaš", "Kontejnery", "Malý materiálový", true),
    KojeAssignmentEntry("Skladový L", "17008", "Kacprzyk Dominik", "Kontejnery", "Lodní skladový SK 08", true),
    KojeAssignmentEntry("Skladový L", "17009", "SUCHANPRO s.r.o.", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "17010", "Grande Trade EU s.r.o.", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "17011", "Joklová Sandra", "Kontejnery Ostrava od 23.9.25", "Lodní kontejner 1103", true),
    KojeAssignmentEntry("Skladový L", "17012", "Josef Pintér", "Kontejnery", "Lodní kontejner", true),
    KojeAssignmentEntry("Skladový L", "24086", "František Hažík", "Roman Hájek", "CARU PRAHA po repasi", true),
    KojeAssignmentEntry("Skladový L", "866", "Šimková Andrea", "Kontejnery Ostrava", "Lodní skladový", true),
    KojeAssignmentEntry("Skladový L", "1008006", "", "Algeco", "Lodní skladový", false),
    KojeAssignmentEntry("Skladový L", "20035", "Tereza Saifrtová", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20034", "Přemek", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20036", "SHERWOOD Digital a.s.", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20037", "Zazzle s.r.o.", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20038", "Jarolím Marek", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový S", "20039", "IRISS velkoobchod s.r.o.", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20040", "Dubovský Pavol, MuDr.", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20041", "Ramík Robert", "Kontejnery Ostrava", "vyrobený", true),
    KojeAssignmentEntry("Skladový L", "20042", "", "Kontejnery Ostrava", "vyrobený", false),
    KojeAssignmentEntry("Skladový L", "862", "Akcičky smích. radost. odpočinek, z. s.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "20043", "Company VOMO s.r.o.", "Kontejnery Ostrava, s.r.o.", "flexi kontejner vyro", true),
    KojeAssignmentEntry("Skladový L", "20044", "Dobiášová Gabriela", "Kontejnery Ostrava, s.r.o.", "flexi kontejner vyro", true),
    KojeAssignmentEntry("Skladový L", "20045", "ESQIMAR PLUS s.r.o.", "Kontejnery", "Skladový 6m mini SKL", true),
    KojeAssignmentEntry("Skladový S", "20046", "Pacnerová Kristýna", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20047", "VPTD Technologie s.r.o.", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20048", "Michal Papadopulos", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20049", "Mazur Michal", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20050", "Miroslav Bulín", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20051", "CP - SERVICE, a.s.", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20052", "Jirková SINGH Petra", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový S", "20053", "Potor Petr", "Kontejnery", "Původní lodní kontej", true),
    KojeAssignmentEntry("Skladový M", "20054", "Zdenkovič Jan", "Kontejnery", "L lodní kontejner", true),
    KojeAssignmentEntry("Skladový M", "21055", "Kundrik Patrik", "Kontejnery Ostrava", "Kontejnery", true),
    KojeAssignmentEntry("Skladový M", "21056", "Dočekal Lukáš", "Kontejnery", "", true),
    KojeAssignmentEntry("Skladový M", "21057", "Jan Matucha", "Kontejnery Ostrava", "Flexi M", true),
    KojeAssignmentEntry("Skladový S", "21058", "Sylvie Pěčková", "Kontejnery Ostrava", "Flexi S", true),
    KojeAssignmentEntry("Skladový S", "21059", "Miroslaw Pinkowski", "Kontejnery Ostrava", "T mobile - S", true),
    KojeAssignmentEntry("Skladový S", "872", "Softprint s.r.o.", "Kontejnery Ostrava", "materiálový kontejne", true),
    KojeAssignmentEntry("Skladový XL", "22060", "Marek Tolasz", "Kontejnery Ostrava", "12m HC Lodní kontejn", true),
    KojeAssignmentEntry("Skladový L", "220611", "Martin Matera", "Kontejnery Ostrava", "12m HC Lodní kontejn", true),
    KojeAssignmentEntry("Skladový L", "220621", "Cygal Dominik", "Kontejnery Ostrava", "12m HC Lodní kontejn", true)
)

val KOJE_ASSIGNMENT_BATCH_V241: List<KojeAssignmentEntry> = listOf(
    KojeAssignmentEntry("Skladový L", "22064", "Hladká Ivana", "Kontejnery", "Flexi", true),
    KojeAssignmentEntry("Skladový L", "22065", "ALL4EL service s.r.o.", "Kontejnery", "Skladový 6m mini SKL", true),
    KojeAssignmentEntry("SK", "0863", "Agelon servis s.r.o.", "Kontejnery", "L+Skladový", true),
    KojeAssignmentEntry("Skladový L", "22067", "Izolace Molnár s.r.o.", "Kontejnery Ostrava", "Flexi", true),
    KojeAssignmentEntry("Skladový L", "61633845", "Kontejnery Ostrava, s.r.o.", "Containex", "L+Skladový", true),
    KojeAssignmentEntry("Skladový L", "22063 (6240221)", "Geass Trading s.r.o.", "Kontejnery Ostrava", "L+Skladový", true),
    KojeAssignmentEntry("Skladový S", "0721", "Kubiesa Vojtěch", "Kontejnery Ostrava", "3m", true),
    KojeAssignmentEntry("Skladový S", "23081", "Monika Holčáková", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový S", "23080", "Beza Jiří", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový S", "23079", "Shape Steel a.s.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový S", "23078", "Shape Steel a.s.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23074", "Jirková SINGH Petra", "Kontejnery Ostrava", "Vysoký HC", true),
    KojeAssignmentEntry("Skladový L", "23075", "Kurcin Milan", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23076", "Spice Box s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23077", "Kandráč Pavel", "Kontejnery Ostrava", "L+Skladový", true),
    KojeAssignmentEntry("Skladový L", "23070", "Youcare s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23071", "Profeel agency s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23072", "Prokeš Jiří", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "23073", "Gašperáková Vanessa", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "0753", "THIERRA Construction s.r.o.", "Kontejnery Ostrava", "Lodní kontejner - re", true),
    KojeAssignmentEntry("Skladový XL", "14104", "Geass Trading s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový M", "15107", "Czech Wonder Plants s.r.o.", "Kontejnery Ostrava", "Lodní ISO kontejner", true),
    KojeAssignmentEntry("Skladový S", "727", "COPY GENERAL TECHNOLOGY, s.r.o.", "Kontejnery Ostrava", "materiálový", true),
    KojeAssignmentEntry("Skladový S", "24082", "Rollerová Světlana", "Kontejnery Ostrava", "Vyrobený z lodního 1", true)
)

val KOJE_ASSIGNMENT_BATCH_V242: List<KojeAssignmentEntry> = listOf(
    KojeAssignmentEntry("Skladový S", "24084", "Štok Pavel", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový M", "24085", "Bachratý Jiří", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový XS", "867", "Jirková SINGH Petra", "Kontejnery Ostrava", "Materiálový 1 X 2,5", true),
    KojeAssignmentEntry("Skladový", "002231-1", "Šíma Lubomír", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový", "002241-4", "Fabau Construct s.r.o.", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový", "002258-5", "Špinková Zuzana", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový", "002233-2", "Jakub Hlavinka", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový L", "02268-8", "Pospíchal Marcel", "CARU Praha", "Lodní ISO kontejner", true),
    KojeAssignmentEntry("Skladový L", "02269-3", "Kocurková Lenka", "CARU Praha", "Lodní ISO kontejner", true),
    KojeAssignmentEntry("Skladový", "002266-7", "Pažický René", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový", "002238-0", "Blahut Lukáš", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový S", "25093", "Čapková Silvie", "Kontejnery Ostrava", "Flexi kontejner", true),
    KojeAssignmentEntry("Skladový L", "25095", "Jirková SINGH Petra", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový L", "25097", "Jirková SINGH Petra", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový L", "25096", "Jirková SINGH Petra", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový L", "25098", "Jirková SINGH Petra", "Kontejnery Ostrava", "Vyrobený z lodního 1", true),
    KojeAssignmentEntry("Skladový L", "344670", "Walltron, s.r.o.", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový L", "381159", "Jirková SINGH Petra", "CARU Praha", "", true),
    KojeAssignmentEntry("Skladový L", "205935", "HANSANET s.r.o.", "CARU Praha", "", true),
    KojeAssignmentEntry("Sklad. kon", "994051-4", "Eco Vehicle s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "25094", "Drážní revize s.r.o.", "Kontejnery Ostrava", "", true),
    KojeAssignmentEntry("Skladový L", "25099", "p.Blanariková Yveta", "Kontejnery Ostrava - koupený od caru", "Lodní ISO kontejner", true),
    KojeAssignmentEntry("Skladový L", "25127", "Jordanov Jordan Dimitrov", "Kontejnery Ostrava - koupený od caru", "Lodní ISO kontejner", true),
    KojeAssignmentEntry("Skladový L", "25100", "Janča Aleš", "Kontejnery Ostrava", "Původně 522335-8", true),
    KojeAssignmentEntry("Skladový L", "25102", "Daňková Gabriela", "Kontejnery Ostrava", "Původně 307189-4", true),
    KojeAssignmentEntry("Skladový L", "XHCU 272804-8 pronájem plochy", "Škuta Matěj", "Škuta", "Antracit Nový", true),
    KojeAssignmentEntry("Skladový L", "26106", "Jirková SINGH Petra", "Kontejnery Ostrava", "2x6m HC Lodní kontej", true),
    KojeAssignmentEntry("Skladový L", "26104", "Voltík elektro s.r.o.", "Kontejnery Ostrava", "2x6m HC Lodní kontej", true),
    KojeAssignmentEntry("Skladový L", "220622", "Cygal Dominik", "Kontejnery Ostrava", "12m HC Lodní kontejn", true),
    KojeAssignmentEntry("Skladový L", "25101", "Sýkorová Eva", "Kontejnery Ostrava", "12m HC Lodní kontejn", true),
    KojeAssignmentEntry("Skladový L", "26105", "Voltík elektro s.r.o.", "Kontejnery Ostrava", "2x6m HC Lodní kontej", true)
)

val KOJE_ASSIGNMENT_ALL: List<KojeAssignmentEntry> =
    KOJE_ASSIGNMENT_BATCH_V239 + KOJE_ASSIGNMENT_BATCH_V240 + KOJE_ASSIGNMENT_BATCH_V241 + KOJE_ASSIGNMENT_BATCH_V242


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
    val foldedTarget = Normalizer.normalize(target.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
    val escaped = Regex.escape(foldedTarget)
    val pattern = Regex("""^(?:sklad(?:\.\s*kon|ov[ya]?)?\s*)?(?:xs|xl|l\+|s|m|l|koje|sk)?\s*$escaped$""")
    if (pattern.matches(folded)) return true

    // Fallback pro označení s poznámkou nebo mezerou v kódu kontejneru (např. "XHCU 272804-8 pronájem plochy" <-> "LXHCU272804-8")
    val compactRaw = folded.replace(" ", "")
    val coreTarget = foldedTarget.replace(Regex("""\s+pronajem\s+plochy$"""), "").replace(" ", "")
    if (coreTarget.length >= 6) {
        val compactEsc = Regex.escape(coreTarget)
        val compactPattern = Regex("""^(?:sklad(?:\.kon|ov[ya]?)?)?(?:xs|xl|l\+|s|m|l|koje|sk)?$compactEsc$""")
        if (compactPattern.matches(compactRaw)) return true
    }
    return false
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
            kontejner = entry.kojeZnaceni,
            zakazka = alreadyActive?.zakazka.orEmpty()
        )
        sortNajemciWithActiveFirst(listOf(activeRow) + closedOthers)
    } else {
        sortNajemciWithActiveFirst(
            base.najemci.mapNotNull { row ->
                if (row.vraceno.isBlank()) {
                    if (row.predano.isBlank()) null else row.copy(vraceno = todayCz)
                } else {
                    row
                }
            }
        )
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
