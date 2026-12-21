package com.example.data

/**
 * Položka importní tabulky aktivních zakázek (Zakázka, Název, Pronájem od, Pronájem do).
 */
data class ZakazkaImportEntry(
    val cisloZakazky: String,
    val zakaznikJmeno: String,
    val obdobiOd: String,
    val obdobiDo: String = ""
)

val ZAKAZKY_IMPORT_BATCH_V243: List<ZakazkaImportEntry> = listOf(
    // Strana 1 (39 zakázek)
    ZakazkaImportEntry("472", "Sýkorová Eva", "09.12.2026", "09.06.2027"),
    ZakazkaImportEntry("471", "Kundrik Patrik", "09.12.2026", "08.01.2027"),
    ZakazkaImportEntry("470", "Kacprzyk Dominik", "03.12.2026", ""),
    ZakazkaImportEntry("469", "Ondič Jan", "02.12.2026", "01.01.2027"),
    ZakazkaImportEntry("468", "Dočekal Lukáš", "24.11.2026", "24.05.2027"),
    ZakazkaImportEntry("467", "Joklová Sandra", "25.11.2026", "24.12.2026"),
    ZakazkaImportEntry("466", "Čapková Silvie", "01.11.2026", ""),
    ZakazkaImportEntry("465", "ESQIMAR PLUS s.r.o.", "09.10.2026", ""),
    ZakazkaImportEntry("464", "Kocurková Lenka", "28.08.2026", ""),
    ZakazkaImportEntry("463", "Špinková Zuzana", "01.09.2026", ""),
    ZakazkaImportEntry("461", "Voltík elektro s.r.o.", "04.08.2026", "03.08.2027"),
    ZakazkaImportEntry("458", "Rollerová Světlana", "14.07.2026", ""),
    ZakazkaImportEntry("457", "Bachratý Jiří", "13.07.2026", "12.09.2026"),
    ZakazkaImportEntry("456", "Martin Bláha", "15.07.2026", ""),
    ZakazkaImportEntry("455", "Youcare s.r.o.", "03.07.2026", "03.07.2027"),
    ZakazkaImportEntry("454", "Tomaszek Ondřej", "03.07.2026", ""),
    ZakazkaImportEntry("453", "Štok Pavel", "01.07.2026", "31.05.2027"),
    ZakazkaImportEntry("450", "Czech Wonder Plants s.r.o.", "29.05.2026", ""),
    ZakazkaImportEntry("449", "Nora Švec Markovičová", "29.05.2026", ""),
    ZakazkaImportEntry("448", "Škuta Matěj", "12.05.2026", ""),
    ZakazkaImportEntry("447", "Mazur Michal", "20.05.2026", ""),
    ZakazkaImportEntry("446", "Šíma Lubomír", "11.05.2026", ""),
    ZakazkaImportEntry("445", "SUCHANPRO s.r.o.", "27.04.2026", "31.12.2029"),
    ZakazkaImportEntry("444", "Veronika Sedláčková", "26.04.2026", ""),
    ZakazkaImportEntry("442", "VPTD Technologie s.r.o.", "27.04.2026", "26.04.2027"),
    ZakazkaImportEntry("441", "Janča Aleš", "01.04.2026", ""),
    ZakazkaImportEntry("439", "Fabau Construct s.r.o.", "12.03.2026", ""),
    ZakazkaImportEntry("438", "Martin Obrátil", "11.03.2026", "10.05.2026"),
    ZakazkaImportEntry("434", "Daňková Gabriela", "15.02.2026", ""),
    ZakazkaImportEntry("433", "SHERWOOD Digital a.s.", "13.02.2026", ""),
    ZakazkaImportEntry("432", "Petr Kokeš", "07.02.2026", "07.08.2026"),
    ZakazkaImportEntry("431", "Tereza Saifrtová", "29.01.2026", ""),
    ZakazkaImportEntry("429", "Hladká Ivana", "06.01.2026", ""),
    ZakazkaImportEntry("428", "Dobiášová Gabriela", "29.12.2025", ""),
    ZakazkaImportEntry("427", "Kubiesa Vojtěch", "22.12.2025", ""),
    ZakazkaImportEntry("424", "Potor Petr", "27.11.2025", ""),
    ZakazkaImportEntry("422", "CP - SERVICE, a.s.", "01.12.2025", ""),
    ZakazkaImportEntry("421", "Jan Matucha", "20.11.2025", "30.06.2026"),
    ZakazkaImportEntry("420", "Sylvie Pěčková", "19.11.2025", "19.05.2026"),
    // Strana 2 (38 zakázek)
    ZakazkaImportEntry("418", "Jordanov Jordan Dimitrov", "15.11.2025", ""),
    ZakazkaImportEntry("416", "Pospíchal Marcel", "08.11.2025", ""),
    ZakazkaImportEntry("415", "Pažický René", "08.11.2025", ""),
    ZakazkaImportEntry("414", "Jupa Petr", "01.11.2025", ""),
    ZakazkaImportEntry("411", "HANSANET s.r.o.", "10.10.2025", "31.10.2026"),
    ZakazkaImportEntry("407", "Kandráč Pavel", "18.09.2025", ""),
    ZakazkaImportEntry("406", "Ramík Robert", "25.09.2025", ""),
    ZakazkaImportEntry("405", "COPY GENERAL TECHNOLOGY, s.r.o.", "03.09.2025", ""),
    ZakazkaImportEntry("400", "Eco Vehicle s.r.o.", "13.08.2025", ""),
    ZakazkaImportEntry("393", "Walltron, s.r.o.", "22.07.2025", "22.09.2025"),
    ZakazkaImportEntry("389", "Vladimír Janoušek", "21.07.2025", "21.07.2027"),
    ZakazkaImportEntry("388", "Monika Holčáková", "10.07.2025", "10.03.2026"),
    ZakazkaImportEntry("385", "Izolace Molnár s.r.o.", "04.07.2025", ""),
    ZakazkaImportEntry("377", "Blahut Lukáš", "12.05.2025", ""),
    ZakazkaImportEntry("376", "Gašperáková Vanessa", "12.05.2025", ""),
    ZakazkaImportEntry("375", "Agelon servis s.r.o.", "01.05.2025", "24.10.2025"),
    ZakazkaImportEntry("372", "THIERRA Construction s.r.o.", "10.04.2025", "31.05.2025"),
    ZakazkaImportEntry("370", "Petr Hargaš", "29.03.2025", "31.10.2025"),
    ZakazkaImportEntry("368", "Pavel Lampart", "22.03.2025", "22.06.2025"),
    ZakazkaImportEntry("349", "Jakub Hlavinka", "16.12.2024", "16.06.2025"),
    ZakazkaImportEntry("335", "Profeel agency s.r.o.", "08.08.2024", "08.08.2026"),
    ZakazkaImportEntry("333", "Absolín Martin", "15.09.2024", ""),
    ZakazkaImportEntry("329", "Grande Trade EU s.r.o.", "01.08.2024", "31.10.2024"),
    ZakazkaImportEntry("324", "Marek Tolasz", "05.08.2024", "05.08.2025"),
    ZakazkaImportEntry("321", "Zazzle s.r.o.", "27.06.2024", "30.06.2025"),
    ZakazkaImportEntry("318", "Dubovský Pavol, MuDr.", "08.06.2024", "08.07.2024"),
    ZakazkaImportEntry("317", "Company VOMO s.r.o.", "01.12.2023", ""),
    ZakazkaImportEntry("312", "Cygal Dominik", "06.05.2024", "01.08.2024"),
    ZakazkaImportEntry("301", "Schneiderová Markéta", "26.03.2024", ""),
    ZakazkaImportEntry("297", "Miroslaw Pinkowski", "24.02.2024", "24.08.2024"),
    ZakazkaImportEntry("296", "Geass Trading s.r.o.", "24.02.2024", ""),
    ZakazkaImportEntry("295", "Beza Jiří", "28.02.2024", "27.08.2024"),
    ZakazkaImportEntry("292", "Kurcin Milan", "10.02.2024", ""),
    ZakazkaImportEntry("288", "Prokeš Jiří", "25.01.2024", "25.01.2025"),
    ZakazkaImportEntry("283", "Shape Steel a.s.", "18.11.2023", ""),
    ZakazkaImportEntry("277", "Martin Matera", "18.10.2023", "18.01.2024"),
    ZakazkaImportEntry("266", "Brady Martina", "23.05.2023", ""),
    ZakazkaImportEntry("254", "Zysek Zbygněv", "15.06.2023", "04.06.2024"),
    // Strana 3 (37 zakázek)
    ZakazkaImportEntry("247", "Perun nářadí, s.r.o.", "06.05.2023", "31.12.2023"),
    ZakazkaImportEntry("240", "IRISS velkoobchod s.r.o.", "19.03.2023", "15.12.2023"),
    ZakazkaImportEntry("236", "Takenaka Europe GmbH", "21.02.2023", "31.12.2023"),
    ZakazkaImportEntry("235", "Drážní revize s.r.o.", "20.02.2023", ""),
    ZakazkaImportEntry("230", "Zdenković Jan", "01.02.2023", "01.02.2024"),
    ZakazkaImportEntry("229", "Jarolím Marek", "15.01.2023", ""),
    ZakazkaImportEntry("226", "ALL4EL service s.r.o.", "12.01.2023", "30.06.2023"),
    ZakazkaImportEntry("216", "Šimková Andrea", "01.11.2022", ""),
    ZakazkaImportEntry("210", "Josef Pintér", "09.10.2022", "08.10.2023"),
    ZakazkaImportEntry("183", "Lukáš Brabec", "24.05.2022", "31.07.2022"),
    ZakazkaImportEntry("176", "Pacnerová Kristýna", "09.04.2022", ""),
    ZakazkaImportEntry("173", "Michal Papadopulos", "08.04.2022", ""),
    ZakazkaImportEntry("167", "Přemek", "01.11.2021", ""),
    ZakazkaImportEntry("161", "Miroslav Bulín", "15.12.2021", "01.02.2022"),
    ZakazkaImportEntry("152", "Tomáš Urban", "30.10.2021", "30.11.2021"),
    ZakazkaImportEntry("150", "Ladislav Suchý", "28.10.2021", ""),
    ZakazkaImportEntry("149", "Stefanová Karla", "21.10.2021", ""),
    ZakazkaImportEntry("143", "Radek Cmíral", "30.09.2021", "30.11.2021"),
    ZakazkaImportEntry("136", "Jirková SINGH Petra", "10.09.2021", ""),
    ZakazkaImportEntry("96", "Blanka Juraskova", "04.02.2021", "25.03.2021"),
    ZakazkaImportEntry("93", "Dalibor Stepek", "22.01.2021", "31.05.2021"),
    ZakazkaImportEntry("88", "Jan Kočí", "05.01.2021", "07.12.2021"),
    ZakazkaImportEntry("76", "Akcičky smích. radost. odpočinek, z. s.", "26.08.2020", ""),
    ZakazkaImportEntry("75", "Wilím Martin", "01.09.2020", ""),
    ZakazkaImportEntry("69", "SIMPLY UNIVERSE s.r.o.", "19.08.2020", ""),
    ZakazkaImportEntry("65", "Spice Box s.r.o.", "01.08.2020", ""),
    ZakazkaImportEntry("42", "Pastušková Martina", "18.01.2020", ""),
    ZakazkaImportEntry("36", "Kontejnery Ostrava, s.r.o.", "01.01.2020", "31.12.2025"),
    ZakazkaImportEntry("30", "Mgr.Bc.Matějíčková-Šťastná", "01.01.2019", ""),
    ZakazkaImportEntry("28", "p.Blanariková Yveta", "15.07.2019", ""),
    ZakazkaImportEntry("27", "Yvona Cimalová", "02.10.2018", ""),
    ZakazkaImportEntry("23", "František Hažík", "18.07.2018", ""),
    ZakazkaImportEntry("16", "Tietz & Kabelka Stavby s.r.o.", "01.11.2019", ""),
    ZakazkaImportEntry("13", "FRAMA CZ s.r.o.", "06.09.2019", ""),
    ZakazkaImportEntry("8", "Sisley Kosmetika s.r.o.", "01.12.2018", ""),
    ZakazkaImportEntry("5", "Hierschová Zuzana", "09.12.2018", ""),
    ZakazkaImportEntry("3", "Bohemian Capital Group LLC", "01.01.2020", "31.12.2020")
)

fun buildImportZakazkaDocId(cisloZakazky: String): String {
    val clean = cisloZakazky.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
    return "zak_imp_${clean.ifBlank { "0" }}"
}

fun zakazkaNumberSortKey(cisloZakazky: String): Int {
    return cisloZakazky.replace(Regex("[^0-9]"), "").toIntOrNull() ?: -1
}

fun buildZakazkaPolozkyFromKoje(
    matchedKojeList: List<Koje>,
    matchedRezervace: Rezervace?,
    obdobiOd: String,
    obdobiDo: String
): List<ZakazkaPolozka> {
    return matchedKojeList.map { k ->
        val typLabel = k.typ.trim().ifBlank { "M" }
        val cleanZnaceni = stripWordKojeFromText(k.znaceni).ifBlank { k.znaceni.trim() }
        val rawPopis = if (typLabel.startsWith("Sklad", ignoreCase = true) || typLabel.equals("SK", ignoreCase = true)) {
            "$typLabel $cleanZnaceni".trim()
        } else {
            "Skladový $typLabel $cleanZnaceni".trim()
        }
        val popis = stripWordKojeFromText(rawPopis).ifBlank { rawPopis }
        val unitPrice = Zakazka.parseMonthlyPriceExclVat(matchedRezervace?.cena, typLabel)
        ZakazkaPolozka(
            kojeId = k.id,
            popis = popis,
            pocet = 1.0,
            jednotka = "ks",
            jednotkovaCena = unitPrice,
            dph = 21,
            sleva = 0.0,
            komentar = if (k.kod.isNotBlank()) "#${k.kod}" else "",
            stav = "Předán",
            datumPredani = obdobiOd,
            datumVraceni = obdobiDo,
            predkontace = "minisklady"
        )
    }
}

fun buildZakazkaFromImportEntry(
    entry: ZakazkaImportEntry,
    matchedKojeList: List<Koje>,
    matchedRezervace: Rezervace?,
    nowMs: Long = System.currentTimeMillis()
): Zakazka {
    val primaryKoje = matchedKojeList.firstOrNull()
    val phone = matchedRezervace?.telefon?.trim().orEmpty().ifBlank {
        primaryKoje?.najemceKontakt?.trim().orEmpty()
    }
    val email = matchedRezervace?.email?.trim().orEmpty()
    val polozky = buildZakazkaPolozkyFromKoje(
        matchedKojeList = matchedKojeList,
        matchedRezervace = matchedRezervace,
        obdobiOd = entry.obdobiOd,
        obdobiDo = entry.obdobiDo
    )
    return Zakazka(
        id = buildImportZakazkaDocId(entry.cisloZakazky),
        cisloZakazky = entry.cisloZakazky,
        stav = STAV_ZAKAZKY_AKTUALNI,
        rezervaceId = matchedRezervace?.id?.takeIf { it.isNotBlank() },
        kojeId = primaryKoje?.id?.takeIf { it.isNotBlank() },
        zakaznikJmeno = entry.zakaznikJmeno,
        zakaznikEmail = email,
        zakaznikEmailFaktura = email,
        zakaznikTelefon = phone,
        zakaznikIco = matchedRezervace?.ico?.trim().orEmpty(),
        zakaznikDic = matchedRezervace?.dic?.trim().orEmpty(),
        lokalita = matchedRezervace?.adresa?.trim().orEmpty(),
        osobaKPrevzeti = entry.zakaznikJmeno,
        kontakt = phone,
        poznamkaObjednavka = matchedRezervace?.zprava?.trim().orEmpty(),
        interniPoznamka = "",
        splatnostDni = 14,
        obdobiOd = entry.obdobiOd,
        obdobiDo = entry.obdobiDo,
        dodano = entry.obdobiOd,
        vraceno = "",
        fakturaceDatum = entry.obdobiOd,
        cipCislo = "",
        cipPocetKs = "1",
        kauceDatum = entry.obdobiOd,
        kauceCastka = "5000",
        polozky = polozky,
        datumVytvoreni = parseCzDateToMillis(entry.obdobiOd) ?: nowMs
    )
}
