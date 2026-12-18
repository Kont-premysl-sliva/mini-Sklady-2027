package com.example

import com.example.data.NajemceZaznam
import com.example.data.parseCzDateToMillis
import com.example.data.sortNajemciWithActiveLast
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
    fun verifyActiveTenant_verifiedWhenLastRowIsActiveAndLatest() {
        val list = listOf(
            NajemceZaznam("Petr Dvořák", "17.08.2018", "16.04.2023", "S 17003"),
            NajemceZaznam("Eva Nováková", "27.06.2023", "11.07.2023", "Skladový S 17003"),
            NajemceZaznam("Jan Novák", "15.07.2023", "", "Skladový S 17003")
        )
        val res = verifyActiveTenant(list, "Jan Novák", "Obsazeno")
        assertFalse(res.isWarning)
        assertTrue(res.isLastRow)
        assertEquals(2, res.activeIndex)
        assertEquals("Jan Novák", res.activeTenant?.nazev)
    }

    @Test
    fun verifyActiveTenant_warnsWhenActiveTenantNotOnLastRowAndSortFixesIt() {
        val list = listOf(
            NajemceZaznam("Jan Novák", "15.07.2023", "", "Skladový S 17003"),
            NajemceZaznam("Petr Dvořák", "17.08.2018", "16.04.2023", "S 17003")
        )
        val res = verifyActiveTenant(list, "Jan Novák", "Obsazeno")
        assertTrue(res.isWarning)
        assertFalse(res.isLastRow)

        val sorted = sortNajemciWithActiveLast(list)
        val resAfter = verifyActiveTenant(sorted, "Jan Novák", "Obsazeno")
        assertFalse(resAfter.isWarning)
        assertTrue(resAfter.isLastRow)
        assertEquals("Jan Novák", sorted.last().nazev)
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
    fun arealKojeCatalog_has144NonOverlappingUnitsNumbered001To144() {
        val catalog = com.example.data.AREAL_KOJE_CATALOG
        assertEquals(144, catalog.size)

        // Sequential system numbers 001..144 & unique names
        val names = mutableSetOf<String>()
        catalog.forEachIndexed { idx, k ->
            val expectedCode = (idx + 1).toString().padStart(3, '0')
            assertEquals("koje_$expectedCode", k.id)
            assertEquals(expectedCode, k.kod)
            assertTrue("Duplicate name ${k.znaceni}", names.add(k.znaceni))
            assertTrue("Popisek nesmí být prázdný pro ${k.znaceni}", k.popis.isNotBlank())
            assertNotNull(k.mapaX)
            assertNotNull(k.mapaY)
            assertNotNull(k.mapaSirka)
            assertNotNull(k.mapaVyska)
            assertEquals(0, k.mapaX!! % 200)
            assertEquals(0, k.mapaY!! % 200)
            assertEquals(0, k.mapaSirka!! % 200)
            assertEquals(0, k.mapaVyska!! % 200)
            assertTrue("mapaX out of rules bounds for ${k.znaceni}", k.mapaX!! in 0..20000)
            assertTrue("mapaY out of rules bounds for ${k.znaceni}", k.mapaY!! in 0..20000)
            assertEquals("Kóje ${k.znaceni} má začínat jako Volná", "Volná", k.stav)
            assertFalse("Kóje ${k.znaceni} nemá být obsazená", k.obsazeno)
            assertNull("Kóje ${k.znaceni} nemá mít předvyplněného nájemce", k.najemceJmeno)
        }

        // Left-side & right-side spot checks matching attachments
        assertEquals("SKLAD. KON994051-4", catalog[0].znaceni)
        assertEquals("Volná", catalog[0].stav)
        assertFalse(catalog[0].obsazeno)
        assertEquals("002233-2", catalog[65].znaceni)
        assertEquals(6200, catalog[65].mapaX)
        assertEquals("XL14104", catalog[73].znaceni)
        assertEquals(10000, catalog[73].mapaX)
        assertEquals(800, catalog[73].mapaSirka)
        assertEquals("M24085", catalog[108].znaceni)
        assertTrue(catalog[108].popis.contains("příznak F"))
        assertEquals("SKLAD L25102", catalog[132].znaceni)
        assertTrue(catalog[132].popis.contains("příznak F"))
        assertEquals("SKLADOV XL22060", catalog[137].znaceni)
        assertEquals(800, catalog[137].mapaSirka)
        assertEquals("L862", catalog[143].znaceni)
        assertEquals(11000, catalog[143].mapaX)
        assertEquals(400, catalog[143].mapaVyska)
        assertEquals("145", com.example.data.nextSystemNumber(catalog))

        // Zero geometric overlaps on the 200-unit XY grid across all 144 containers
        for (i in catalog.indices) {
            val a = catalog[i]
            val ax1 = a.mapaX!!
            val ay1 = a.mapaY!!
            val ax2 = ax1 + a.mapaSirka!!
            val ay2 = ay1 + a.mapaVyska!!
            for (j in i + 1 until catalog.size) {
                val b = catalog[j]
                val bx1 = b.mapaX!!
                val by1 = b.mapaY!!
                val bx2 = bx1 + b.mapaSirka!!
                val by2 = by1 + b.mapaVyska!!
                val overlaps = ax1 < bx2 && ax2 > bx1 && ay1 < by2 && ay2 > by1
                assertFalse("Překryv kójí ${a.znaceni} a ${b.znaceni}", overlaps)
            }
        }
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
}

