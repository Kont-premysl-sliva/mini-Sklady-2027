package com.example

import com.example.data.NajemceZaznam
import com.example.data.hasPhoto
import com.example.data.parseCzDateToMillis
import com.example.data.photoCount
import com.example.data.sortNajemciWithActiveFirst
import com.example.data.verifyActiveTenant
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun parseCzDateToMillis_parsesValidFormats() {
        val t1 = parseCzDateToMillis("17.08.2018")
        val t2 = parseCzDateToMillis("23.05.2023")
        assertNotNull(t1)
        assertNotNull(t2)
        assertTrue(t2!! > t1!!)
        assertNull(parseCzDateToMillis(""))
    }

    @Test
    fun verifyActiveTenant_verifiedWhenFirstRowIsActiveAndOldestIsAtBottom() {
        val list = listOf(
            NajemceZaznam("Jan Novák", "15.07.2023", "", "Skladový S 17003"),
            NajemceZaznam("Eva Nováková", "27.06.2023", "11.07.2023", "Skladový S 17003"),
            NajemceZaznam("Petr Dvořák", "17.08.2018", "16.04.2023", "S 17003")
        )
        val res = verifyActiveTenant(list, "Jan Novák", "Obsazeno")
        assertFalse(res.isWarning)
        assertTrue(res.isFirstRow)
        assertEquals(0, res.activeIndex)
        assertEquals("Jan Novák", res.activeTenant?.nazev)
    }

    @Test
    fun verifyActiveTenant_warnsWhenActiveTenantNotOnFirstRowAndSortFixesIt() {
        val list = listOf(
            NajemceZaznam("Petr Dvořák", "17.08.2018", "16.04.2023", "S 17003"),
            NajemceZaznam("Eva Nováková", "27.06.2023", "11.07.2023", "Skladový S 17003"),
            NajemceZaznam("Jan Novák", "15.07.2023", "", "Skladový S 17003")
        )
        val res = verifyActiveTenant(list, "Jan Novák", "Obsazeno")
        assertTrue(res.isWarning)
        assertFalse(res.isFirstRow)

        val sorted = sortNajemciWithActiveFirst(list)
        val resAfter = verifyActiveTenant(sorted, "Jan Novák", "Obsazeno")
        assertFalse(resAfter.isWarning)
        assertTrue(resAfter.isFirstRow)
        assertEquals(0, resAfter.activeIndex)
        assertEquals("Jan Novák", sorted.first().nazev)
        assertEquals("Eva Nováková", sorted[1].nazev)
        assertEquals("Petr Dvořák", sorted.last().nazev)
    }

    @Test
    fun verifyActiveTenant_warnsWhenMultipleActiveTenantsExist() {
        val list = listOf(
            NajemceZaznam("První Aktivní", "01.01.2023", "", "S 1"),
            NajemceZaznam("Druhý Aktivní", "10.05.2024", "", "S 1")
        )
        val res = verifyActiveTenant(list, "Druhý Aktivní", "Obsazeno")
        assertTrue(res.isWarning)
        assertEquals(2, res.activeCount)
        assertEquals("Druhý Aktivní", res.activeTenant?.nazev)
    }

    @Test
    fun verifyActiveTenant_warnsWhenObsazenoHasNoActiveTenant() {
        val list = listOf(
            NajemceZaznam("Petr Dvořák", "17.08.2018", "16.04.2023", "S 17003")
        )
        val res = verifyActiveTenant(list, "", "Obsazeno")
        assertTrue(res.isWarning)
        assertNull(res.activeTenant)
    }

    @Test
    fun mapaGridHelpers_snapAndComputeNonOverlappingLayout() {
        assertEquals(600, com.example.data.snapToMapaGrid(580))
        assertEquals(400, com.example.data.snapToMapaGrid(410))
        assertEquals(0, com.example.data.snapToMapaGrid(-150))

        assertEquals(200, com.example.data.defaultMapaSirka("S"))
        assertEquals(400, com.example.data.defaultMapaSirka("M"))
        assertEquals(600, com.example.data.defaultMapaSirka("L"))
        assertEquals(200, com.example.data.defaultMapaSirka("XL"))
        assertEquals(600, com.example.data.defaultMapaVyska("XL"))

        val placed = com.example.data.Koje(id = "k1", znaceni = "A01", typ = "M", mapaX = 0, mapaY = 0, mapaSirka = 400, mapaVyska = 200)
        val unplaced1 = com.example.data.Koje(id = "k2", znaceni = "A02", typ = "S")
        val unplaced2 = com.example.data.Koje(id = "k3", znaceni = "B01", typ = "L")
        val layout = com.example.data.computeAutoLayoutForUnplaced(listOf(placed, unplaced1, unplaced2))

        assertEquals(400 to 0, layout["k2"])
        assertEquals(600 to 0, layout["k3"])
    }

    @Test
    fun webOrderParser_parsesFullMiniSkladyOrderExactFormat() {
        val raw = """
            REZERVACE SKLADU - miniSKLADY.cz
            --------------------------------------
            Kóje: Kóje L+
            Délka nájmu: 6 měsíců
            Cena: 2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)
            --------------------------------------
            Zákazník: Novák Jan
            Adresa: Nádražní 10, Ostrava 702 00
            Telefon: +420 777 000 000
            E-mail: jan.novak@example.cz
            Datum zahájení: 2026-12-09
            Ukončení pronájmu: 2027-06-09
            Poznámka: Možné prodloužení
        """.trimIndent()

        val parsed = com.example.data.WebOrderParser.parse(raw)
        assertTrue(parsed.isStructuredWebOrder)
        assertEquals(10, parsed.matchedFieldsCount)
        assertEquals("L+", parsed.rezervace.pozadovanyTyp)
        assertEquals("6 měsíců", parsed.rezervace.delkaNajmu)
        assertEquals("2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)", parsed.rezervace.cena)
        assertEquals("Novák Jan", parsed.rezervace.jmeno)
        assertEquals("Nádražní 10, Ostrava 702 00", parsed.rezervace.adresa)
        assertEquals("+420 777 000 000", parsed.rezervace.telefon)
        assertEquals("jan.novak@example.cz", parsed.rezervace.email)
        assertEquals("2026-12-09", parsed.datumZahajeniIso)
        assertEquals("2027-06-09", parsed.ukonceniPronajmuIso)
        assertEquals("Možné prodloužení", parsed.rezervace.zprava)
        assertNotNull(parsed.rezervace.datumZahajeni)
        assertNotNull(parsed.rezervace.ukonceniPronajmu)
        assertTrue(parsed.rezervace.ukonceniPronajmu!! > parsed.rezervace.datumZahajeni!!)
    }

    @Test
    fun arealKojeCatalog_containsNoHardcodedUnitsAndNextSystemNumberWorks() {
        assertTrue(
            "Kóje se načítají výhradně z Firebase Firestore",
            com.example.data.AREAL_KOJE_CATALOG.isEmpty()
        )
        assertEquals("001", com.example.data.nextSystemNumber(emptyList()))
        val sample = listOf(
            com.example.data.Koje(id = "koje_001", znaceni = "M1", kod = "001", typ = "M", popis = "", stav = "Volná"),
            com.example.data.Koje(id = "koje_144", znaceni = "L862", kod = "144", typ = "L", popis = "", stav = "Volná")
        )
        assertEquals("145", com.example.data.nextSystemNumber(sample))
    }

    @Test
    fun aresClient_normalizesValidatesChecksumAndParsesJson() {
        assertEquals("27082440", com.example.data.AresClient.normalizeIco("270 82 440"))
        assertEquals("00006947", com.example.data.AresClient.normalizeIco("6947"))
        assertNull(com.example.data.AresClient.normalizeIco(""))
        assertNull(com.example.data.AresClient.normalizeIco("123456789"))

        assertTrue(com.example.data.AresClient.isValidIcoChecksum("27082440"))
        assertTrue(com.example.data.AresClient.isValidIcoChecksum("45274649"))
        assertTrue(com.example.data.AresClient.isValidIcoChecksum("00006947"))
        assertFalse(com.example.data.AresClient.isValidIcoChecksum("27082441"))
        assertFalse(com.example.data.AresClient.isValidIcoChecksum("12345678"))

        val sampleJson = """
            {
              "ico": "27082440",
              "obchodniJmeno": "Alza.cz a.s.",
              "dic": "CZ27082440",
              "pravniForma": "121",
              "datumVzniku": "2003-08-26",
              "sidlo": {
                "textovaAdresa": "Jankovcova 1522/53, Holešovice, 17000 Praha 7"
              },
              "seznamRegistraci": {
                "stavZdrojeDph": "AKTIVNI"
              }
            }
        """.trimIndent()
        val parsed = com.example.data.AresClient.parseAresJson(sampleJson)
        assertEquals("27082440", parsed.ico)
        assertEquals("Alza.cz a.s.", parsed.obchodniJmeno)
        assertEquals("CZ27082440", parsed.dic)
        assertTrue(parsed.platceDph)
        assertEquals("Jankovcova 1522/53, Holešovice, 17000 Praha 7", parsed.sidloAdresa)

        // Fallback structured sidlo without textovaAdresa and non-VAT entity
        val fallbackJson = """
            {
              "ico": "45274649",
              "obchodniJmeno": "Testovací Firma s.r.o.",
              "sidlo": {
                "nazevUlice": "Nádražní",
                "cisloDomovni": 120,
                "cisloOrientacni": 4,
                "nazevObce": "Ostrava",
                "psc": 70200
              }
            }
        """.trimIndent()
        val fallback = com.example.data.AresClient.parseAresJson(fallbackJson)
        assertEquals("Testovací Firma s.r.o.", fallback.obchodniJmeno)
        assertEquals("", fallback.dic)
        assertFalse(fallback.platceDph)
        assertEquals("Nádražní 120/4, 702 00 Ostrava", fallback.sidloAdresa)

        // Company web order parsing with IČO & DIČ
        val companyOrder = """
            REZERVACE SKLADU - miniSKLADY.cz
            Kóje: Kóje L
            Firma: Ukázková Firma s.r.o.
            IČO: 27082440
            DIČ: CZ27082440
            Adresa: Nádražní 10, Ostrava 702 00
            Telefon: +420 777 000 000
            E-mail: info@example.cz
        """.trimIndent()
        val orderParsed = com.example.data.WebOrderParser.parse(companyOrder)
        assertEquals("Ukázková Firma s.r.o.", orderParsed.rezervace.jmeno)
        assertEquals("27082440", orderParsed.rezervace.ico)
        assertEquals("CZ27082440", orderParsed.rezervace.dic)
        assertTrue(orderParsed.rezervace.platceDph)
        assertTrue(orderParsed.rezervace.looksLikeCompany())
    }

    @Test
    fun payingCustomersCatalog_containsNoHardcodedCustomerPii() {
        assertTrue(
            "Source code must not embed personal customer records",
            com.example.data.PAYING_CUSTOMERS_CATALOG.isEmpty()
        )
    }

    @Test
    fun githubVersionChecker_parsesAndComparesVersions() {
        assertEquals(
            "Kont-premysl-sliva/mini-Sklady-2027",
            com.example.data.GitHubVersionChecker.GITHUB_REPO_SLUG
        )
        assertEquals("main", com.example.data.GitHubVersionChecker.GITHUB_BRANCH)

        val jsonReady = """
            {
              "version": "v2.29",
              "versionName": "2.29",
              "versionCode": 30,
              "releaseDate": "2026-12-19",
              "notes": "Testovací poznámky",
              "apkFile": "Minisklady-aktualni.apk",
              "apkReady": true
            }
        """.trimIndent()
        val parsedReady = com.example.data.GitHubVersionChecker.parseVersionJson(jsonReady)
        assertNotNull(parsedReady)
        assertEquals("v2.29", parsedReady?.version)
        assertEquals(30, parsedReady?.versionCode)
        assertEquals(
            com.example.data.GitHubVersionChecker.GITHUB_APK_URL,
            parsedReady?.apkDownloadUrl
        )
        assertEquals(
            com.example.data.GitHubVersionChecker.GITHUB_APK_URL,
            parsedReady?.preferredUpdateUrl
        )

        val jsonWithExplicitApkUrl = """
            {
              "version": "v2.31",
              "versionName": "2.31",
              "versionCode": 32,
              "apkFile": "Minisklady-aktualni.apk",
              "apkUrl": "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/latest/download/Minisklady-aktualni.apk",
              "apkReady": true
            }
        """.trimIndent()
        val parsedExplicit = com.example.data.GitHubVersionChecker.parseVersionJson(jsonWithExplicitApkUrl)
        assertEquals(
            com.example.data.GitHubVersionChecker.GITHUB_RELEASE_APK_URL,
            parsedExplicit?.preferredUpdateUrl
        )

        val jsonPending = """
            {
              "version": "v2.29",
              "versionName": "2.29",
              "versionCode": 30,
              "releaseDate": "2026-12-19",
              "apkReady": false
            }
        """.trimIndent()
        val parsedPending = com.example.data.GitHubVersionChecker.parseVersionJson(jsonPending)
        assertNotNull(parsedPending)
        assertNull(parsedPending?.apkDownloadUrl)
        assertEquals(
            com.example.data.GitHubVersionChecker.GITHUB_RELEASES_URL,
            parsedPending?.preferredUpdateUrl
        )

        val pickedSameVersion = com.example.data.GitHubVersionChecker.pickBetterVersion(
            current = parsedPending,
            candidate = parsedReady!!
        )
        assertTrue(pickedSameVersion.apkReady)

        val older = com.example.data.GitHubVersionChecker.parseVersionJson(
            """{"version":"v2.28","versionName":"2.28","versionCode":29,"apkReady":true}"""
        )!!
        val pickedNewer = com.example.data.GitHubVersionChecker.pickBetterVersion(
            current = older,
            candidate = parsedPending!!
        )
        assertEquals(30, pickedNewer.versionCode)

        assertTrue(
            com.example.data.GitHubVersionChecker.isNewerVersion(
                remoteCode = 30,
                remoteVersionName = "2.29",
                localCode = 29,
                localVersionName = "2.28"
            )
        )
        assertFalse(
            com.example.data.GitHubVersionChecker.isNewerVersion(
                remoteCode = 30,
                remoteVersionName = "2.29",
                localCode = 30,
                localVersionName = "2.29"
            )
        )

        val jsonV251 = """
            {
              "version": "v2.51",
              "versionName": "2.51",
              "versionCode": 52,
              "apkFile": "Minisklady-aktualni.apk",
              "apkUrl": "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/latest/download/Minisklady-aktualni.apk",
              "apkReady": true,
              "apkSizeBytes": 24117248,
              "apkSha256": "abc123def456"
            }
        """.trimIndent()
        val parsedV251 = com.example.data.GitHubVersionChecker.parseVersionJson(jsonV251)
        assertNotNull(parsedV251)
        assertEquals(52, parsedV251?.versionCode)
        assertEquals("2.51", parsedV251?.apkVersionName)
        assertEquals(24117248L, parsedV251?.apkSizeBytes)
        assertEquals("abc123def456", parsedV251?.apkSha256)
        assertTrue(parsedV251?.allCandidateApkUrls()?.contains(com.example.data.GitHubVersionChecker.GITHUB_APK_URL) == true)

        val releaseApiJson = """
            {
              "tag_name": "v2.51",
              "name": "Minisklady v2.51 (build 52)",
              "body": "Automatická Wi-Fi aktualizace z GitHubu",
              "html_url": "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/tag/v2.51",
              "published_at": "2026-12-29T10:00:00Z",
              "assets": [
                {
                  "name": "Minisklady-aktualni.apk",
                  "size": 24117248,
                  "browser_download_url": "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/download/v2.51/Minisklady-aktualni.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedRelease = com.example.data.GitHubVersionChecker.parseGitHubReleaseJson(releaseApiJson)
        assertNotNull(parsedRelease)
        assertEquals("v2.51", parsedRelease?.version)
        assertEquals("2.51", parsedRelease?.versionName)
        assertEquals(52, parsedRelease?.versionCode)
        assertTrue(parsedRelease?.apkReady == true)
        assertEquals(24117248L, parsedRelease?.apkSizeBytes)
        assertTrue(
            com.example.data.GitHubVersionChecker.isNewerVersion(
                remoteCode = parsedRelease!!.versionCode,
                remoteVersionName = parsedRelease.versionName,
                localCode = 51,
                localVersionName = "2.50"
            )
        )

        val tmpShaFile = kotlin.io.path.createTempFile("sha_test", ".bin").toFile()
        try {
            tmpShaFile.writeText("minisklady")
            assertEquals(
                "931262f4b70b43629074dd3c36ef74c0b64ab3111b2de11d2a651063aa67e693",
                com.example.data.GitHubVersionChecker.computeSha256(tmpShaFile)
            )
        } finally {
            tmpShaFile.delete()
        }
    }

    @Test
    fun koje_hasPhotoDetectsFotografieAndLegacyObrazekUri() {
        val noPhoto = com.example.data.Koje(id = "k0", znaceni = "M1")
        assertFalse(noPhoto.hasPhoto())
        assertEquals(0, noPhoto.photoCount())

        val blankOnly = com.example.data.Koje(
            id = "k1",
            znaceni = "M2",
            fotografie = listOf("", "   "),
            obrazekUri = "  "
        )
        assertFalse(blankOnly.hasPhoto())
        assertEquals(0, blankOnly.photoCount())

        val withList = com.example.data.Koje(
            id = "k2",
            znaceni = "M3",
            fotografie = listOf("data:image/jpeg;base64,AAA", "data:image/jpeg;base64,BBB")
        )
        assertTrue(withList.hasPhoto())
        assertEquals(2, withList.photoCount())

        val withLegacyOnly = com.example.data.Koje(
            id = "k3",
            znaceni = "M4",
            obrazekUri = "content://media/photo1"
        )
        assertTrue(withLegacyOnly.hasPhoto())
        assertEquals(1, withLegacyOnly.photoCount())

        val deduplicated = com.example.data.Koje(
            id = "k4",
            znaceni = "M5",
            fotografie = listOf("content://media/photo1"),
            obrazekUri = "content://media/photo1"
        )
        assertTrue(deduplicated.hasPhoto())
        assertEquals(1, deduplicated.photoCount())
    }

    @Test
    fun photoDataUriLimit_fitsFourPhotosUnderFirestoreOneMibLimit() {
        val perPhotoMax = com.example.ui.MAX_KOJE_PHOTO_DATA_URI_CHARS
        assertTrue(perPhotoMax in 100_000..165_000)
        // 4 photos in fotografie + 1 primary mirror in obrazekUri must stay well under 1 MiB (1_048_576 bytes)
        val worstCasePhotoBytes = perPhotoMax * 5
        assertTrue(worstCasePhotoBytes < 750_000)
    }

    @Test
    fun customerUnitLinking_promotesNewCustomerToRealizovaneAndFindsAssignedKoje() {
        assertTrue(com.example.data.isRealizovaneRezervaceStatus("Realizované"))
        assertTrue(com.example.data.isRealizovaneRezervaceStatus("Dokončena"))
        assertTrue(com.example.data.isRealizovaneRezervaceStatus("Vyřízeno"))
        assertFalse(com.example.data.isRealizovaneRezervaceStatus("Nová"))
        assertEquals("Realizované", com.example.data.formatRezervaceStatusLabel("Realizované"))
        assertEquals("Realizované", com.example.data.formatRezervaceStatusLabel("Dokončena"))

        val assignedKoje = com.example.data.Koje(
            id = "koje_001",
            kod = "001",
            znaceni = "A01",
            typ = "M",
            stav = "Obsazeno",
            obsazeno = true,
            najemceJmeno = "Jan Novák",
            najemci = listOf(NajemceZaznam("Jan Novák", "19.12.2026", "", "Skladový A01"))
        )
        val freeKoje = com.example.data.Koje(
            id = "koje_002",
            kod = "002",
            znaceni = "A02",
            typ = "S",
            stav = "Volná",
            obsazeno = false,
            najemceJmeno = "Jan Novák",
            najemci = listOf(NajemceZaznam("Jan Novák", "01.01.2025", "01.06.2025", "Skladový A02"))
        )

        val assigned = com.example.data.findAssignedKojeForCustomer("  jan   novák ", listOf(freeKoje, assignedKoje))
        assertEquals(1, assigned.size)
        assertEquals("koje_001", assigned.first().id)

        val novaRez = com.example.data.Rezervace(id = "rez_1", jmeno = "Jan Novák", stav = "Nová")
        val alreadyRealized = com.example.data.Rezervace(id = "rez_2", jmeno = "Jan Novák", stav = "Realizované")
        val otherRez = com.example.data.Rezervace(id = "rez_3", jmeno = "Eva Svobodová", stav = "Nová")

        val toPromote = com.example.data.findCustomersToPromoteForKoje(
            assignedKoje,
            listOf(novaRez, alreadyRealized, otherRez)
        )
        assertEquals(1, toPromote.size)
        assertEquals("rez_1", toPromote.first().id)
        assertTrue(com.example.data.findCustomersToPromoteForKoje(freeKoje, listOf(novaRez)).isEmpty())
    }

    @Test
    fun rentalContractTemplate_containsExactTwoPageMiniSkladyOstravaContractAndMapsFields() {
        assertEquals("SMLOUVA O PRONÁJMU", com.example.utils.RentalContractTemplate.HEADER_TITLE)
        assertTrue(com.example.utils.RentalContractTemplate.LANDLORD_LINES.any { it.contains("mini SKLADY, s.r.o.") })
        assertTrue(com.example.utils.RentalContractTemplate.LANDLORD_LINES.any { it.contains("290955517/0300") })
        assertEquals(3, com.example.utils.RentalContractTemplate.ARTICLE_3_PARAGRAPHS.size)
        assertEquals(2, com.example.utils.RentalContractTemplate.ARTICLE_4_PARAGRAPHS.size)
        assertEquals(3, com.example.utils.RentalContractTemplate.ARTICLE_5_PARAGRAPHS.size)
        assertEquals(4, com.example.utils.RentalContractTemplate.ARTICLE_6_PARAGRAPHS.size)

        val unit = com.example.data.Koje(
            id = "koje_012",
            kod = "012",
            znaceni = "B12",
            typ = "L+",
            stav = "Obsazeno",
            obsazeno = true,
            najemceJmeno = "Novák Jan",
            najemceKontakt = "+420 777 000 000"
        )
        val rez = com.example.data.Rezervace(
            id = "rez_12",
            jmeno = "Novák Jan",
            adresa = "Nádražní 10, Ostrava",
            ico = "08678669",
            telefon = "+420 777 000 000",
            email = "jan@novak.cz",
            cena = "2 990,- Kč",
            delkaNajmu = "6 měsíců"
        )
        val contractData = com.example.utils.RentalContractData.from(koje = unit, rezervace = rez)
        assertEquals("Novák Jan", contractData.najemceJmeno)
        assertEquals("08678669", contractData.najemceIco)
        assertEquals("jan@novak.cz", contractData.najemceEmail)
        assertEquals("L+", contractData.velikostKontejneru)
        assertEquals("B12 (#012)", contractData.oznaceniKontejneru)
        assertEquals("2 990,- Kč", contractData.cenaNajmu)
        assertEquals("5.000,- Kč", contractData.kauce)
        assertEquals("1", contractData.cipPocetKs)
    }

    @Test
    fun pdfLayoutMetrics_reservesSafeMarginsForLetterheadAndPlainModes() {
        val withBg = com.example.utils.PdfGenerator.computeLayoutMetrics(includeLetterhead = true)
        val plain = com.example.utils.PdfGenerator.computeLayoutMetrics(includeLetterhead = false)

        // Page 1 header band ends around ~63.4pt -> title & QR must start safely below it
        assertTrue(withBg.qrTop >= 70)
        assertTrue(withBg.page1StartY >= 88f)
        assertTrue(withBg.page1StartY > plain.page1StartY)

        // Page 2 top-right emblem ends around ~43pt and navy footer starts around ~808pt
        assertTrue(withBg.page2StartY >= 50f)
        assertTrue(withBg.sigMaxTop + 55f < 808f)
    }

    @Test
    fun vopDocument_containsCompleteNineSectionsAndMetadata() {
        assertEquals("MiniSklady_VOP_2026.pdf", com.example.utils.VopDocument.ASSET_FILE_NAME)
        assertEquals("28.07.2021", com.example.utils.VopDocument.EFFECTIVE_DATE)
        assertEquals(9, com.example.utils.VopDocument.PAGE_COUNT)
        assertEquals(9, com.example.utils.VopDocument.SECTIONS.size)

        val allText = com.example.utils.VopDocument.SECTIONS.joinToString("\n") {
            it.title + "\n" + it.paragraphs.joinToString("\n")
        }
        assertTrue(allText.contains("1. ÚVODNÍ USTANOVENÍ"))
        assertTrue(allText.contains("POJIŠTĚNÍ PŘEDMĚTU NÁJMU"))
        assertTrue(allText.contains("8. ZÁVĚREČNÁ USTANOVENÍ"))
        assertTrue(allText.contains("200,- Kč za kus"))
        assertTrue(allText.contains("0,3%"))
        assertTrue(allText.contains("6.000,- Kč"))
    }

    @Test
    fun editableTemplates_defaultStateAndPlaceholdersWorkCorrectly() {
        val defaultContract = com.example.data.EditableContractTemplate.default()
        assertFalse(defaultContract.isCustomized())
        assertTrue(defaultContract.renderArticle1P2("2").contains("2 ks"))
        assertTrue(defaultContract.renderArticle2P2("6.000,- Kč").contains("6.000,- Kč"))

        val modifiedContract = defaultContract.copy(headerTitle = "VLASTNÍ SMLOUVA")
        assertTrue(modifiedContract.isCustomized())

        val defaultVop = com.example.data.EditableVopTemplate.default()
        assertFalse(defaultVop.isCustomized())
        assertEquals(9, defaultVop.sections.size)
        assertTrue(defaultVop.copy(effectiveDate = "01.01.2027").isCustomized())
    }

    @Test
    fun ulozenaSmlouva_convertsToContractDataAndGeneratesNumber() {
        val saved = com.example.data.UlozenaSmlouva(
            id = "sml_1",
            cisloSmlouvy = "SML-20261220-1200-A01",
            kojeId = "koje_1",
            kojeOznaceni = "A01 (#001)",
            kojeTyp = "M",
            najemceJmeno = "Petr Svoboda",
            najemceAdresa = "Hlavní 5, Ostrava",
            najemceIco = "12345678",
            najemceTelefon = "+420 608 111 222",
            najemceEmail = "petr@svoboda.cz",
            cipCislo = "CHIP-42",
            cipPocetKs = "2",
            dobaNajmu = "01.01.2027 – 31.12.2027",
            cenaNajmu = "2 490,- Kč",
            kauce = "5.000,- Kč",
            datumPodpisu = "20.12.2026"
        )
        val data = saved.toRentalContractData()
        assertEquals("Petr Svoboda", data.najemceJmeno)
        assertEquals("A01 (#001)", data.oznaceniKontejneru)
        assertEquals("M", data.velikostKontejneru)
        assertEquals("2", data.cipPocetKs)
        assertEquals("2 490,- Kč", data.cenaNajmu)

        val generated = com.example.data.UlozenaSmlouva.generateContractNumber("A-01 #2", 1797768000000L)
        assertTrue(generated.startsWith("SML-"))
        assertTrue(generated.endsWith("-A012"))
    }

    @Test
    fun gitHubVersionChecker_pickBetterVersionPrefersNewerAndMergesApk() {
        val olderWithApk = com.example.data.GitHubVersionInfo(
            version = "v2.36",
            versionName = "2.36",
            versionCode = 37,
            releaseDate = "2026-12-20",
            notes = "Stará",
            downloadPageUrl = "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/latest",
            apkDownloadUrl = "https://example.com/old.apk",
            apkReady = true
        )
        val newerNoApk = com.example.data.GitHubVersionInfo(
            version = "v2.37",
            versionName = "2.37",
            versionCode = 38,
            releaseDate = "2026-12-20",
            notes = "Nová verze 2.37",
            downloadPageUrl = "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/latest",
            apkDownloadUrl = null,
            apkReady = false
        )
        val newerWithApk = newerNoApk.copy(
            apkDownloadUrl = "https://github.com/Kont-premysl-sliva/mini-Sklady-2027/releases/download/aktualni-verze/Minisklady-aktualni.apk",
            apkReady = true,
            notes = ""
        )

        val picked = com.example.data.GitHubVersionChecker.pickBetterVersion(olderWithApk, newerNoApk)
        assertEquals(38, picked.versionCode)
        assertEquals("2.37", picked.versionName)

        val merged = com.example.data.GitHubVersionChecker.pickBetterVersion(newerNoApk, newerWithApk)
        assertTrue(merged.apkReady)
        assertEquals(newerWithApk.apkDownloadUrl, merged.apkDownloadUrl)
        assertEquals("Nová verze 2.37", merged.notes)
    }

    @Test
    fun kojeCardHelpers_extractPhoneEmailAndFormatWhatsApp() {
        val unit = com.example.data.Koje(
            id = "k1",
            kod = "001",
            znaceni = "A1",
            typ = "S",
            najemceJmeno = "Jan Novák",
            najemceKontakt = "Tel: 608 123 456, mail: jan.novak@example.cz"
        )
        assertEquals("608 123 456", com.example.ui.extractPhoneForKoje(unit, null))
        assertEquals("jan.novak@example.cz", com.example.ui.extractEmailForKoje(unit, null))
        assertEquals("420608123456", com.example.ui.formatWhatsAppDigits("608 123 456"))
        assertEquals("420608123456", com.example.ui.formatWhatsAppDigits("+420 608-123-456"))
        assertEquals("420608123456", com.example.ui.formatWhatsAppDigits("00420 608 123 456"))
        assertNull(com.example.ui.formatWhatsAppDigits("12345"))
    }

    @Test
    fun zakazkaPolozka_computesDiscountedPriceExclAndInclVat() {
        val item = com.example.data.ZakazkaPolozka(
            kojeId = "k_24084",
            popis = "Skladový S 24084",
            pocet = 1.0,
            jednotka = "ks",
            jednotkovaCena = 2388.43,
            dph = 21,
            sleva = 15.0,
            stav = "Předán",
            datumPredani = "01.07.2026",
            predkontace = "minisklady"
        )
        assertEquals(2030.17, item.cenaBezDph, 0.005)
        assertEquals(2456.51, item.cenaSDph, 0.005)
    }

    @Test
    fun zakazka_nextOrderNumberContractMappingAndBillingScheduleWork() {
        assertEquals("453", com.example.data.Zakazka.nextOrderNumber(emptyList()))
        val existing = listOf(
            com.example.data.Zakazka(id = "z1", cisloZakazky = "453"),
            com.example.data.Zakazka(id = "z2", cisloZakazky = "460")
        )
        assertEquals("461", com.example.data.Zakazka.nextOrderNumber(existing))

        val unit = com.example.data.Koje(id = "k1", kod = "084", znaceni = "24084", typ = "S")
        val order = com.example.data.Zakazka(
            id = "z_453",
            cisloZakazky = "453",
            stav = com.example.data.STAV_ZAKAZKY_AKTUALNI,
            kojeId = "k1",
            zakaznikJmeno = "Pavel Štok",
            zakaznikTelefon = "731614623",
            zakaznikEmail = "pavel@example.cz",
            lokalita = "Ostrava",
            obdobiOd = "01.07.2026",
            obdobiDo = "31.12.2026",
            kauceCastka = "5000",
            polozky = listOf(
                com.example.data.ZakazkaPolozka(
                    kojeId = "k1",
                    popis = "Skladový S 24084",
                    pocet = 1.0,
                    jednotkovaCena = 2388.43,
                    dph = 21,
                    sleva = 15.0
                )
            )
        )
        val contractData = order.toRentalContractData(unit)
        assertEquals("Pavel Štok", contractData.najemceJmeno)
        assertEquals("S", contractData.velikostKontejneru)
        assertEquals("24084 (#084)", contractData.oznaceniKontejneru)
        assertEquals("01.07.2026 – 31.12.2026", contractData.dobaNajmu)
        assertEquals("5.000,- Kč", contractData.kauce)
        assertTrue(contractData.cenaNajmu.contains("2 456,51"))

        val schedule = com.example.data.Zakazka.generateMonthlyBillingSchedule(
            obdobiOd = "01.07.2026",
            obdobiDo = "31.12.2026",
            monthlyAmountLabel = order.formattedPriceWithVat()
        )
        assertEquals(6, schedule.size)
        assertEquals("01.12.2026 - 31.12.2026", schedule.first().obdobi)
        assertEquals("01.07.2026 - 31.07.2026", schedule.last().obdobi)
    }

    @Test
    fun kojeAssignmentsV239_mapsAll36RowsAndMatchesExistingUnitsAndCustomers() {
        assertEquals(36, com.example.data.KOJE_ASSIGNMENT_BATCH_V239.size)
        val first = com.example.data.KOJE_ASSIGNMENT_BATCH_V239.first()
        assertEquals("Skladový S", first.typ)
        assertEquals("18019", first.kojeZnaceni)
        assertEquals("Kontejnery Ostrava, s.r.o.", first.najemce)
        assertEquals("Kontejnery – 8m kontejner u brány", first.popisKoje)
        assertEquals("Obsazeno", first.stav)

        val existingUnit = com.example.data.Koje(
            id = "koje_025",
            kod = "025",
            znaceni = "S18019",
            typ = "S",
            stav = "Volná",
            mapaX = 200,
            mapaY = 2000
        )
        assertTrue(com.example.data.kojeMatchesOznaceniCode(existingUnit, "18019"))
        assertFalse(com.example.data.kojeMatchesOznaceniCode(existingUnit, "18018"))

        val updated = com.example.data.applyAssignmentEntryToKoje(
            existing = existingUnit,
            entry = first,
            todayCz = "20.12.2026",
            fallbackKod = "025",
            matchedContact = "+420 608 813 484"
        )
        assertEquals("koje_025", updated.id)
        assertEquals("025", updated.kod)
        assertEquals(200, updated.mapaX)
        assertEquals(2000, updated.mapaY)
        assertEquals("Skladový S", updated.typ)
        assertEquals("18019", updated.znaceni)
        assertEquals("Kontejnery Ostrava, s.r.o.", updated.najemceJmeno)
        assertEquals("Kontejnery – 8m kontejner u brány", updated.popis)
        assertEquals("Obsazeno", updated.stav)
        assertTrue(updated.obsazeno)
        assertEquals(1, updated.najemci.size)

        // Verify shortKojeSizeCode & map dimensions for Skladový types
        assertEquals("S", com.example.data.shortKojeSizeCode("Skladový S"))
        assertEquals("M", com.example.data.shortKojeSizeCode("Skladový M"))
        assertEquals("L", com.example.data.shortKojeSizeCode("Skladový L"))
        assertEquals(200, com.example.data.defaultMapaSirka("Skladový S"))
        assertEquals(400, com.example.data.defaultMapaSirka("Skladový M"))
        assertEquals(600, com.example.data.defaultMapaSirka("Skladový L"))

        // Verify accent & word-order agnostic customer matching
        assertEquals(
            com.example.data.canonicalPersonMatchKey("Hierschová Zuzana"),
            com.example.data.canonicalPersonMatchKey("Zuzana Hierschova")
        )
        assertEquals(
            com.example.data.canonicalPersonMatchKey("Dalibor Stepek"),
            com.example.data.canonicalPersonMatchKey("Štěpek Dalibor")
        )

        // Verify free unit row (18014) stays Volná with empty tenant
        val freeEntry = com.example.data.KOJE_ASSIGNMENT_BATCH_V239.first { it.oznaceniCislo == "18014" }
        assertFalse(freeEntry.obsazeno)
        assertEquals("Volná", freeEntry.stav)
        assertEquals("Kontejnery – T-mobile", freeEntry.popisKoje)
    }

    @Test
    fun kojeAssignmentsV240_mapsAll44NewRowsAndMatchesCatalogVariants() {
        assertEquals(44, com.example.data.KOJE_ASSIGNMENT_BATCH_V240.size)
        assertEquals(135, com.example.data.KOJE_ASSIGNMENT_ALL.size)
        assertEquals(42, com.example.data.KOJE_ASSIGNMENT_BATCH_V240.count { it.obsazeno })
        assertEquals(2, com.example.data.KOJE_ASSIGNMENT_BATCH_V240.count { !it.obsazeno })

        // Verify matching against existing catalog names including SKLADOV XL / SKLAD L / SKLADOV L / L869 / S876
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SKLADOV XL22060"), "22060"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SKLAD L220611"), "220611"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SKLADOV L220621"), "220621"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L869"), "869"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "S876"), "876"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L866"), "866"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L862"), "862"))

        // Verify shortKojeSizeCode supports Skladový XL as well as legacy Skladov XL / Sklad L
        assertEquals("XL", com.example.data.shortKojeSizeCode("Skladový XL"))
        assertEquals("XL", com.example.data.shortKojeSizeCode("Skladov XL"))
        assertEquals("L", com.example.data.shortKojeSizeCode("Sklad L"))
        assertEquals("L", com.example.data.shortKojeSizeCode("Skladov L"))
        assertEquals(200, com.example.data.defaultMapaSirka("Skladový XL"))
        assertEquals(600, com.example.data.defaultMapaVyska("Skladový XL"))

        // Verify rows with empty Popis fall back cleanly to Vlastník
        val row862 = com.example.data.KOJE_ASSIGNMENT_BATCH_V240.first { it.oznaceniCislo == "862" }
        assertEquals("862", row862.kojeZnaceni)
        assertEquals("Akcičky smích. radost. odpočinek, z. s.", row862.najemce)
        assertEquals("Kontejnery Ostrava", row862.popisKoje)
        assertEquals("Obsazeno", row862.stav)

        val row21056 = com.example.data.KOJE_ASSIGNMENT_BATCH_V240.first { it.oznaceniCislo == "21056" }
        assertEquals("Kontejnery", row21056.popisKoje)

        // Verify free rows (1008006, 20042)
        val row1008006 = com.example.data.KOJE_ASSIGNMENT_BATCH_V240.first { it.oznaceniCislo == "1008006" }
        assertFalse(row1008006.obsazeno)
        assertEquals("Volná", row1008006.stav)
        assertEquals("Algeco – Lodní skladový", row1008006.popisKoje)

        val row20042 = com.example.data.KOJE_ASSIGNMENT_BATCH_V240.first { it.oznaceniCislo == "20042" }
        assertFalse(row20042.obsazeno)
        assertEquals("Volná", row20042.stav)
        assertEquals("Kontejnery Ostrava – vyrobený", row20042.popisKoje)
    }

    @Test
    fun kojeAssignmentsV241_mapsOnly24RedRowsAndMatchesCatalogVariants() {
        assertEquals(24, com.example.data.KOJE_ASSIGNMENT_BATCH_V241.size)
        assertTrue(com.example.data.KOJE_ASSIGNMENT_BATCH_V241.all { it.obsazeno && it.najemce.isNotBlank() })

        // Verify white (volný) rows from attachment are excluded
        val excludedCodes = listOf("22066", "22068", "22069", "130236", "62261163", "868", "061510509", "0726", "0720", "0868", "0875", "1201853", "61758328", "2118951", "864", "200918-5", "201365-2")
        assertTrue(excludedCodes.none { code -> com.example.data.KOJE_ASSIGNMENT_BATCH_V241.any { it.oznaceniCislo == code } })

        // Verify matching against existing catalog names including SK0863, L22063 (6240221), S0721, L0753, XL14104, M15107, S727, S24082
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SK0863"), "0863"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L22063 (6240221)"), "22063 (6240221)"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "S0721"), "0721"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L0753"), "0753"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "XL14104"), "14104"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "M15107"), "15107"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "S727"), "727"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "S24082"), "24082"))

        // Verify shortKojeSizeCode handles SK and SkladovýXL
        assertEquals("SK", com.example.data.shortKojeSizeCode("SK"))
        assertEquals("XL", com.example.data.shortKojeSizeCode("SkladovýXL"))

        // Verify specific rows
        val row0863 = com.example.data.KOJE_ASSIGNMENT_BATCH_V241.first { it.oznaceniCislo == "0863" }
        assertEquals("SK", row0863.typ)
        assertEquals("0863", row0863.kojeZnaceni)
        assertEquals("Agelon servis s.r.o.", row0863.najemce)
        assertEquals("Kontejnery – L+Skladový", row0863.popisKoje)

        val row22063 = com.example.data.KOJE_ASSIGNMENT_BATCH_V241.first { it.oznaceniCislo == "22063 (6240221)" }
        assertEquals("22063 (6240221)", row22063.kojeZnaceni)
        assertEquals("Geass Trading s.r.o.", row22063.najemce)
        assertEquals("Kontejnery Ostrava – L+Skladový", row22063.popisKoje)

        val row24082 = com.example.data.KOJE_ASSIGNMENT_BATCH_V241.first { it.oznaceniCislo == "24082" }
        assertEquals("Rollerová Světlana", row24082.najemce)
        assertEquals("Kontejnery Ostrava – Vyrobený z lodního 1", row24082.popisKoje)
    }

    @Test
    fun kojeAssignmentsV242_mapsOnly31RedRowsAndMatchesCatalogVariants() {
        assertEquals(31, com.example.data.KOJE_ASSIGNMENT_BATCH_V242.size)
        assertTrue(com.example.data.KOJE_ASSIGNMENT_BATCH_V242.all { it.obsazeno && it.najemce.isNotBlank() })

        // Verify white (volný) rows from 4th attachment are excluded
        val excludedCodes = listOf(
            "220850-4", "211757-5", "707", "002253-8", "002252-2", "EMCU 144716-1",
            "504858-0", "310915-3", "5238375", "162694", "584 984-9", "26108", "25103", "220612"
        )
        assertTrue(excludedCodes.none { code -> com.example.data.KOJE_ASSIGNMENT_BATCH_V242.any { it.oznaceniCislo == code } })

        // Verify tricky catalog matches: SKLAD. KON994051-4, LXHCU272804-8, XS867, SKLAD L26106, L02269-3, 002231-1
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SKLAD. KON994051-4"), "994051-4"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "LXHCU272804-8"), "XHCU 272804-8 pronájem plochy"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "XS867"), "867"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "SKLAD L26106"), "26106"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "L02269-3"), "02269-3"))
        assertTrue(com.example.data.kojeMatchesOznaceniCode(com.example.data.Koje(znaceni = "002231-1"), "002231-1"))

        // Verify shortKojeSizeCode for Skladový, Sklad. kon, Skladový XS
        assertEquals("K", com.example.data.shortKojeSizeCode("Skladový"))
        assertEquals("K", com.example.data.shortKojeSizeCode("Sklad. kon"))
        assertEquals("XS", com.example.data.shortKojeSizeCode("Skladový XS"))
        assertEquals("XS", com.example.data.shortKojeSizeCode("SkladovýXS"))

        // Verify specific rows
        val row190 = com.example.data.KOJE_ASSIGNMENT_BATCH_V242.first { it.oznaceniCislo.startsWith("XHCU") }
        assertEquals("XHCU 272804-8 pronájem plochy", row190.kojeZnaceni)
        assertEquals("Škuta Matěj", row190.najemce)
        assertEquals("Škuta – Antracit Nový", row190.popisKoje)

        val row198 = com.example.data.KOJE_ASSIGNMENT_BATCH_V242.first { it.oznaceniCislo == "26105" }
        assertEquals("Voltík elektro s.r.o.", row198.najemce)
        assertEquals("Kontejnery Ostrava – 2x6m HC Lodní kontej", row198.popisKoje)
    }

    @Test
    fun zakazkyImportV243_containsAll114UniqueOrdersAndLinksCustomerAndKoje() {
        val batch = com.example.data.ZAKAZKY_IMPORT_BATCH_V243
        assertEquals(114, batch.size)
        assertEquals(114, batch.map { it.cisloZakazky }.toSet().size)

        assertEquals("472", batch.first().cisloZakazky)
        assertEquals("Sýkorová Eva", batch.first().zakaznikJmeno)
        assertEquals("09.12.2026", batch.first().obdobiOd)
        assertEquals("09.06.2027", batch.first().obdobiDo)

        assertEquals("3", batch.last().cisloZakazky)
        assertEquals("Bohemian Capital Group LLC", batch.last().zakaznikJmeno)
        assertEquals("01.01.2020", batch.last().obdobiOd)
        assertEquals("31.12.2020", batch.last().obdobiDo)

        val voltikEntry = batch.first { it.cisloZakazky == "461" }
        val voltikUnits = listOf(
            com.example.data.Koje(id = "k_26104", kod = "140", znaceni = "Koje 26104", typ = "Sklad L", stav = "Obsazeno", obsazeno = true, najemceJmeno = "Voltík elektro s.r.o."),
            com.example.data.Koje(id = "k_26105", kod = "144", znaceni = "Koje 26105", typ = "Sklad L", stav = "Obsazeno", obsazeno = true, najemceJmeno = "Voltík elektro s.r.o.")
        )
        val voltikRez = com.example.data.Rezervace(
            id = "rez_voltik",
            jmeno = "Voltík elektro s.r.o.",
            email = "info@voltik.cz",
            telefon = "+420 777 111 222",
            ico = "12345678",
            stav = com.example.data.STAV_REZERVACE_REALIZOVANE
        )
        val builtVoltik = com.example.data.buildZakazkaFromImportEntry(
            entry = voltikEntry,
            matchedKojeList = voltikUnits,
            matchedRezervace = voltikRez,
            nowMs = 1_700_000_000_000L
        )
        assertEquals("zak_imp_461", builtVoltik.id)
        assertEquals(com.example.data.STAV_ZAKAZKY_AKTUALNI, builtVoltik.stav)
        assertEquals("rez_voltik", builtVoltik.rezervaceId)
        assertEquals("k_26104", builtVoltik.kojeId)
        assertEquals("info@voltik.cz", builtVoltik.zakaznikEmail)
        assertEquals("+420 777 111 222", builtVoltik.zakaznikTelefon)
        assertEquals("12345678", builtVoltik.zakaznikIco)
        assertEquals(2, builtVoltik.polozky.size)
        assertEquals("04.08.2026", builtVoltik.polozky[0].datumPredani)
        assertEquals("03.08.2027", builtVoltik.polozky[0].datumVraceni)
        assertEquals("Sklad L 26104", builtVoltik.polozky[0].popis)
        assertEquals("Sklad L 26105", builtVoltik.polozky[1].popis)

        val unlinkedEntry = batch.first { it.cisloZakazky == "454" }
        val builtUnlinked = com.example.data.buildZakazkaFromImportEntry(
            entry = unlinkedEntry,
            matchedKojeList = emptyList(),
            matchedRezervace = null,
            nowMs = 1_700_000_000_000L
        )
        assertEquals("Tomaszek Ondřej", builtUnlinked.zakaznikJmeno)
        assertEquals(null, builtUnlinked.kojeId)
        assertTrue(builtUnlinked.polozky.isEmpty())

        val allBuilt = batch.map { com.example.data.buildZakazkaFromImportEntry(it, emptyList(), null, 1_700_000_000_000L) }
        assertEquals("473", com.example.data.Zakazka.nextOrderNumber(allBuilt))
    }

    @Test
    fun zakazkyPairingAndStripWordKoje_v247() {
        assertEquals("15105", com.example.data.stripWordKojeFromText("Koje 15105"))
        assertEquals("15105", com.example.data.stripWordKojeFromText("Kóje 15105"))
        assertEquals("15105", com.example.data.stripWordKojeFromText("Koje. 15105"))
        assertEquals("Skladový M 15105", com.example.data.stripWordKojeFromText("Skladový M Koje 15105"))
        assertEquals(
            "Kontejnery – 12m bez zateplení",
            com.example.data.stripWordKojeFromText("Kontejnery – 12m bez zateplení")
        )

        assertTrue(com.example.data.personNamesMatch("Petra Jirková Singh", "Jirková SINGH Petra"))
        assertTrue(com.example.data.personNamesMatch("Zdenković Jan", "Zdenkovič Jan"))
        assertFalse(com.example.data.personNamesMatch("Novák Petr", "Svoboda Jan"))

        val entry230 = com.example.data.ZAKAZKY_IMPORT_BATCH_V243.first { it.cisloZakazky == "230" }
        assertEquals("Zdenković Jan", entry230.zakaznikJmeno)
        assertTrue(com.example.data.personNamesMatch(entry230.zakaznikJmeno, "Zdenkovič Jan"))
    }

    @Test
    fun zakazkaVyklizeni_normalizesFixedSlotsAndCounts() {
        val empty = com.example.data.ZakazkaVyklizeni()
        assertFalse(empty.hasAnyContent())
        assertEquals(3, empty.pritomni.size)
        assertEquals(6, empty.fotografie.size)
        assertEquals(2, empty.videa.size)
        assertEquals(3, empty.dokumentyPdf.size)

        val raw = com.example.data.ZakazkaVyklizeni(
            datumVyklizeni = " 21.12.2026 ",
            pritomni = listOf("Jan Novák", "Petr Svoboda", "Eva Malá", "Extra Osoba"),
            fotografie = List(8) { idx ->
                com.example.data.VyklizeniPrilohaRef(
                    id = "pr_foto_$idx",
                    nazev = "foto_$idx.jpg",
                    mimeType = "image/jpeg",
                    velikost = 204_800L,
                    chunkCount = 1
                )
            },
            videa = listOf(
                com.example.data.VyklizeniPrilohaRef(
                    id = "pr_vid_1",
                    nazev = "video1.mp4",
                    mimeType = "video/mp4",
                    velikost = 2_621_440L,
                    chunkCount = 6
                )
            ),
            dokumentyPdf = listOf(
                com.example.data.VyklizeniPrilohaRef(
                    id = "pr_pdf_1",
                    nazev = "upominka.pdf",
                    mimeType = "application/pdf",
                    velikost = 512_000L,
                    chunkCount = 2
                )
            ),
            poznamka = "  Kóje vyklizena bez poškození.  "
        ).normalized()

        assertTrue(raw.hasAnyContent())
        assertEquals("21.12.2026", raw.datumVyklizeni)
        assertEquals(3, raw.pritomni.size)
        assertEquals(3, raw.witnessCount)
        assertEquals(6, raw.fotografie.size)
        assertEquals(6, raw.photoCount)
        assertEquals(2, raw.videa.size)
        assertEquals(1, raw.videoCount)
        assertEquals(3, raw.dokumentyPdf.size)
        assertEquals(1, raw.pdfCount)
        assertEquals("Kóje vyklizena bez poškození.", raw.poznamka)
        assertEquals("200 KB", raw.fotografie.first().formattedSize())
        assertTrue(raw.videa.first().formattedSize().contains("MB"))
    }
}
