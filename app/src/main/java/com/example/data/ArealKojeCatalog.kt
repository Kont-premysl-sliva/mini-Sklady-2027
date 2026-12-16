package com.example.data

const val DEFAULT_SKLAD_ID = "sklad_1"
const val DEFAULT_SKLAD_NAME = "Minisklady – Hlavní areál"

private fun arealUnit(
    num: Int,
    znaceni: String,
    typ: String,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    stav: String = "Obsazeno",
    sekce: String,
    poznamka: String = "",
    najemce: String? = null
): Koje {
    val sysCode = num.toString().padStart(3, '0')
    val basePopis = "Skladový kontejner $znaceni (typ $typ, ${w}×${h}) – $sekce"
    val fullPopis = if (poznamka.isNotBlank()) "$basePopis • $poznamka" else basePopis
    val isObsazeno = stav.equals("Obsazeno", ignoreCase = true)
    return Koje(
        id = "koje_$sysCode",
        znaceni = znaceni,
        kod = sysCode,
        typ = typ,
        popis = fullPopis,
        stav = stav,
        obsazeno = isObsazeno,
        najemceJmeno = najemce,
        najemceKontakt = null,
        najemci = if (!najemce.isNullOrBlank()) {
            listOf(NajemceZaznam(nazev = najemce, predano = "", vraceno = "", kontejner = znaceni))
        } else {
            emptyList()
        },
        skladId = DEFAULT_SKLAD_ID,
        mapaX = x,
        mapaY = y,
        mapaSirka = w,
        mapaVyska = h
    )
}

/**
 * Kompletní katalog 144 samostatných kójí areálu dle mapy (měřítko osy XY = 200).
 * Systémová čísla začínají 001 (001–065 levá část, 066–144 pravá část) a jsou uložena v poli `kod`.
 */
val AREAL_KOJE_CATALOG: List<Koje> = listOf(
    // Horní levá sekce – svislé kontejnery (001–003)
    arealUnit(1, "SKLAD. KON994051-4", "XL", 0, 0, 200, 600, "Obsazeno", "horní levá sekce", "ev. č. 183", najemce = "Eco Vehicle s.r.o."),
    arealUnit(2, "XL584984-9", "XL", 200, 0, 200, 600, "Volná", "horní levá sekce"),
    arealUnit(3, "LXHCU272804-8", "XL", 1600, 200, 200, 400, "Obsazeno", "horní střední sekce"),

    // Horní vodorovná řada Y=600 (004–018)
    arealUnit(4, "M17005", "M", 600, 600, 400, 200, "Obsazeno", "horní řada"),
    arealUnit(5, "M17006", "M", 1000, 600, 400, 200, "Obsazeno", "horní řada"),
    arealUnit(6, "M17007", "M", 1400, 600, 400, 200, "Obsazeno", "horní řada"),
    arealUnit(7, "M15105", "M", 2200, 600, 400, 200, "Obsazeno", "horní řada"),
    arealUnit(8, "S18013", "S", 2600, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(9, "S18014", "S", 2800, 600, 200, 200, "Volná", "horní řada"),
    arealUnit(10, "S18015", "S", 3000, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(11, "S19024", "S", 3400, 600, 200, 200, "Volná", "horní řada"),
    arealUnit(12, "M15107", "M", 3600, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(13, "S727", "S", 3800, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(14, "S0721", "S", 4000, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(15, "S19025", "S", 4200, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(16, "S21058", "S", 4600, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(17, "S25093", "S", 4800, 600, 200, 200, "Obsazeno", "horní řada"),
    arealUnit(18, "S19032", "S", 5000, 600, 200, 200, "Obsazeno", "horní řada"),

    // Levý svislý pás (019–025)
    arealUnit(19, "S17004", "S", 400, 800, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(20, "S17003", "S", 400, 1000, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(21, "S17002", "S", 400, 1200, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(22, "S17001", "S", 400, 1400, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(23, "S18017", "S", 200, 1600, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(24, "S18018", "S", 200, 1800, 200, 200, "Obsazeno", "levý pás"),
    arealUnit(25, "S18019", "S", 200, 2000, 200, 200, "Obsazeno", "levý pás", "příznak F"),

    // Levý blok (026–037)
    arealUnit(26, "L24086", "L", 1400, 1200, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(27, "S876", "S", 2000, 1200, 200, 200, "Obsazeno", "levý blok"),
    arealUnit(28, "L17008", "L", 1200, 1400, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(29, "L869", "L", 1800, 1400, 600, 200, "Obsazeno", "levý blok", "příznak F"),
    arealUnit(30, "L17009", "L", 1200, 1600, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(31, "L23109", "L", 1800, 1600, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(32, "L17010", "L", 1200, 1800, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(33, "L866", "L", 1800, 1800, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(34, "L17011", "L", 1200, 2000, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(35, "L16108", "L", 1800, 2000, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(36, "L17012", "L", 1200, 2200, 600, 200, "Obsazeno", "levý blok"),
    arealUnit(37, "L18016", "L", 1800, 2200, 600, 200, "Obsazeno", "levý blok"),

    // Střední blok (038–051)
    arealUnit(38, "M21055", "M", 3000, 1000, 400, 200, "Obsazeno", "střední blok"),
    arealUnit(39, "M21056", "M", 3400, 1000, 400, 200, "Obsazeno", "střední blok"),
    arealUnit(40, "L20044", "L", 2800, 1200, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(41, "L20045", "L", 3400, 1200, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(42, "L20043", "L", 2800, 1400, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(43, "L19030", "L", 3400, 1400, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(44, "L20042", "L", 2800, 1600, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(45, "L19029", "L", 3400, 1600, 600, 200, "Obsazeno", "střední blok", "příznak F"),
    arealUnit(46, "L20041", "L", 2800, 1800, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(47, "L19028", "L", 3400, 1800, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(48, "L20040", "L", 2800, 2000, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(49, "L19027", "L", 3400, 2000, 600, 200, "Obsazeno", "střední blok"),
    arealUnit(50, "S20039", "S", 2800, 2200, 200, 200, "Obsazeno", "střední blok"),
    arealUnit(51, "L19026", "L", 3400, 2200, 600, 200, "Obsazeno", "střední blok"),

    // Pravý blok (052–065)
    arealUnit(52, "XS868", "XS", 5200, 1000, 200, 200, "Obsazeno", "pravý blok"),
    arealUnit(53, "XS867", "XS", 5400, 1000, 200, 200, "Obsazeno", "pravý blok"),
    arealUnit(54, "L24087", "L", 4600, 1200, 600, 200, "Obsazeno", "pravý blok", "příznak F"),
    arealUnit(55, "M21057", "M", 5200, 1200, 400, 200, "Obsazeno", "pravý blok"),
    arealUnit(56, "L24088", "L", 4400, 1400, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(57, "L20038", "L", 5000, 1400, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(58, "L24089", "L", 4400, 1600, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(59, "L20037", "L", 5000, 1600, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(60, "L24090", "L", 4400, 1800, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(61, "L20036", "L", 5000, 1800, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(62, "L24091", "L", 4400, 2000, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(63, "L20035", "L", 5000, 2000, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(64, "L24092", "L", 4400, 2200, 600, 200, "Obsazeno", "pravý blok"),
    arealUnit(65, "L20034", "L", 5000, 2200, 600, 200, "Obsazeno", "pravý blok", "příznak F"),

    // Pravá horní sekce – svislé kontejnery + XL14104 (066–074)
    arealUnit(66, "002233-2", "XL", 6200, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(67, "002231-1", "XL", 6600, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(68, "002241-4", "XL", 6800, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(69, "002253-8", "XL", 7000, 0, 200, 400, "Volná", "pravá horní sekce"),
    arealUnit(70, "L22063 (6240221)", "L", 8000, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(71, "L02269-3", "L", 8400, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(72, "002266-7", "XL", 8600, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(73, "002238-0", "XL", 8800, 0, 200, 400, "Obsazeno", "pravá horní sekce"),
    arealUnit(74, "XL14104", "XL", 10000, 200, 800, 200, "Obsazeno", "pravá horní sekce"),

    // Pravá horní vodorovná řada Y=400 (075–092)
    arealUnit(75, "S19033", "S", 6000, 400, 200, 200, "Volná", "pravá horní řada"),
    arealUnit(76, "S0875", "S", 6200, 400, 200, 200, "Volná", "pravá horní řada"),
    arealUnit(77, "S20046", "S", 6400, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(78, "S20047", "S", 6600, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(79, "S20048", "S", 6800, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(80, "S20049", "S", 7000, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(81, "S20050", "S", 7200, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(82, "S20051", "S", 7400, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(83, "S20052", "S", 7600, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(84, "S20053", "S", 7800, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(85, "M20054", "M", 8000, 400, 400, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(86, "S21059", "S", 8400, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(87, "S0726", "S", 8600, 400, 200, 200, "Volná", "pravá horní řada"),
    arealUnit(88, "S0720", "S", 8800, 400, 200, 200, "Volná", "pravá horní řada"),
    arealUnit(89, "S23078", "S", 9000, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(90, "S23079", "S", 9200, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(91, "S23080", "S", 9400, 400, 200, 200, "Obsazeno", "pravá horní řada"),
    arealUnit(92, "S23081", "S", 9600, 400, 200, 200, "Obsazeno", "pravá horní řada"),

    // Pravý blok 1 X=6000..7200 (093–105)
    arealUnit(93, "L26108", "L", 6000, 1000, 600, 200, "Volná", "pravý blok 1"),
    arealUnit(94, "L22069", "L", 6000, 1200, 600, 200, "Volná", "pravý blok 1"),
    arealUnit(95, "L25099", "L", 6600, 1200, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(96, "L22068", "L", 6000, 1400, 600, 200, "Volná", "pravý blok 1"),
    arealUnit(97, "L62261163", "L", 6600, 1400, 600, 200, "Volná", "pravý blok 1"),
    arealUnit(98, "L22067", "L", 6000, 1600, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(99, "L0753", "L", 6600, 1600, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(100, "L22066", "L", 6000, 1800, 600, 200, "Volná", "pravý blok 1"),
    arealUnit(101, "L1201766", "L", 6600, 1800, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(102, "L22065", "L", 6000, 2000, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(103, "L25094", "L", 6600, 2000, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(104, "L22064", "L", 6000, 2200, 600, 200, "Obsazeno", "pravý blok 1"),
    arealUnit(105, "SK0863", "L", 6600, 2200, 600, 200, "Obsazeno", "pravý blok 1"),

    // Pravý blok 2 X=7600..8800 (106–121)
    arealUnit(106, "S24082", "S", 7600, 1000, 200, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(107, "S24083", "S", 7800, 1000, 200, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(108, "S24084", "S", 8000, 1000, 200, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(109, "M24085", "M", 8200, 1000, 400, 200, "Obsazeno", "pravý blok 2", "příznak F"),
    arealUnit(110, "L25095", "L", 7600, 1200, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(111, "L25096", "L", 8200, 1200, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(112, "L25097", "L", 7600, 1400, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(113, "L25098", "L", 8200, 1400, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(114, "L23070", "L", 7600, 1600, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(115, "L23077", "L", 8200, 1600, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(116, "L23071", "L", 7600, 1800, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(117, "L23076", "L", 8200, 1800, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(118, "L23072", "L", 7600, 2000, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(119, "L23075", "L", 8200, 2000, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(120, "L23073", "L", 7600, 2200, 600, 200, "Obsazeno", "pravý blok 2"),
    arealUnit(121, "L23074", "L", 8200, 2200, 600, 200, "Obsazeno", "pravý blok 2"),

    // Pravý blok 3 X=9200..10000 (122–138)
    arealUnit(122, "S18023", "S", 9200, 800, 200, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(123, "S18022", "S", 9400, 800, 200, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(124, "S18021", "S", 9600, 800, 200, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(125, "S18020", "S", 9800, 800, 200, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(126, "SKLAD L26106", "L", 9200, 1000, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(127, "SKLAD L26107", "L", 9600, 1000, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(128, "SKLAD L26104", "L", 9200, 1200, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(129, "SKLAD L26105", "L", 9600, 1200, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(130, "SKLAD L220612", "L", 9200, 1400, 400, 200, "Volná", "pravý blok 3"),
    arealUnit(131, "SKLAD L220611", "L", 9600, 1400, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(132, "SKLAD L25103", "L", 9200, 1600, 400, 200, "Volná", "pravý blok 3"),
    arealUnit(133, "SKLAD L25102", "L", 9600, 1600, 400, 200, "Obsazeno", "pravý blok 3", "příznak F"),
    arealUnit(134, "L25101", "L", 9200, 1800, 400, 200, "Volná", "pravý blok 3"),
    arealUnit(135, "SKLAD L25100", "L", 9600, 1800, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(136, "SKLADOV L220621", "L", 9200, 2000, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(137, "L220622", "L", 9600, 2000, 400, 200, "Obsazeno", "pravý blok 3"),
    arealUnit(138, "SKLADOV XL22060", "XL", 9200, 2200, 800, 200, "Obsazeno", "pravý blok 3"),

    // Pravý blok 4 X=10400..11200 (139–144)
    arealUnit(139, "L25127", "L", 10400, 1400, 600, 200, "Obsazeno", "pravý blok 4"),
    arealUnit(140, "L205935", "L", 10400, 1600, 600, 200, "Obsazeno", "pravý blok 4"),
    arealUnit(141, "L344670", "L", 10400, 1800, 600, 200, "Obsazeno", "pravý blok 4"),
    arealUnit(142, "L162694", "L", 10400, 2000, 600, 200, "Volná", "pravý blok 4"),
    arealUnit(143, "L381159", "L", 10400, 2200, 600, 200, "Obsazeno", "pravý blok 4"),
    arealUnit(144, "L862", "L", 11000, 1400, 200, 400, "Obsazeno", "pravý blok 4")
)

fun nextSystemNumber(existing: List<Koje>): String {
    val maxNum = existing
        .mapNotNull { it.kod.trim().toIntOrNull() }
        .filter { it in 1..9999 }
        .maxOrNull() ?: 0
    return (maxNum + 1).toString().padStart(3, '0')
}

fun isLegacyDemoStub(koje: Koje): Boolean {
    return (koje.id == "koje_1" && koje.znaceni == "A01") ||
        (koje.id == "koje_2" && koje.znaceni == "A02") ||
        (koje.id == "koje_3" && koje.znaceni == "B01")
}
