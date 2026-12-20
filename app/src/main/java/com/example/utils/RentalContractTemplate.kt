package com.example.utils

import com.example.data.Koje
import com.example.data.Rezervace
import com.example.data.WebOrderParser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RentalContractData(
    val najemceJmeno: String,
    val najemceAdresa: String,
    val najemceIco: String,
    val najemceTelefon: String,
    val najemceEmail: String,
    val cipCislo: String,
    val cipPocetKs: String,
    val velikostKontejneru: String,
    val dobaNajmu: String,
    val oznaceniKontejneru: String,
    val cenaNajmu: String,
    val kauce: String = "5.000,- Kč",
    val datumPodpisu: String = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date()),
    val smsCode: String = ""
) {
    companion object {
        fun from(
            koje: Koje?,
            rezervace: Rezervace? = null,
            overrideJmeno: String = "",
            overrideTelefon: String = "",
            smsCode: String = ""
        ): RentalContractData {
            val resolvedName = overrideJmeno.trim()
                .ifBlank { rezervace?.jmeno?.trim().orEmpty() }
                .ifBlank { koje?.najemceJmeno?.trim().orEmpty() }

            val resolvedPhone = overrideTelefon.trim()
                .ifBlank { rezervace?.telefon?.trim().orEmpty() }
                .ifBlank { koje?.najemceKontakt?.trim().orEmpty() }

            val resolvedEmail = rezervace?.email?.trim().orEmpty()
                .ifBlank {
                    val contact = overrideTelefon.trim().ifBlank { koje?.najemceKontakt?.trim().orEmpty() }
                    if ("@" in contact) contact else ""
                }

            val resolvedAdresa = rezervace?.adresa?.trim().orEmpty()
            val resolvedIco = rezervace?.ico?.trim().orEmpty()

            val odStr = WebOrderParser.formatMillisToCzDate(rezervace?.datumZahajeni)
            val doStr = WebOrderParser.formatMillisToCzDate(rezervace?.ukonceniPronajmu)
            val doba = when {
                odStr.isNotBlank() && doStr.isNotBlank() -> "$odStr – $doStr"
                odStr.isNotBlank() -> "$odStr – neurčito"
                rezervace?.delkaNajmu?.isNotBlank() == true -> rezervace.delkaNajmu.trim()
                else -> "–"
            }

            val velikost = koje?.typ?.trim().orEmpty()
                .ifBlank { rezervace?.pozadovanyTyp?.trim().orEmpty() }
                .ifBlank { "-" }

            val oznaceni = buildString {
                val kod = koje?.kod?.trim().orEmpty()
                val zn = koje?.znaceni?.trim().orEmpty()
                if (kod.isNotBlank() && zn.isNotBlank()) {
                    append("$zn (#$kod)")
                } else if (zn.isNotBlank()) {
                    append(zn)
                } else if (kod.isNotBlank()) {
                    append("#$kod")
                } else {
                    append("-")
                }
            }

            val cena = rezervace?.cena?.trim().orEmpty().ifBlank { "dle ceníku" }

            return RentalContractData(
                najemceJmeno = resolvedName,
                najemceAdresa = resolvedAdresa,
                najemceIco = resolvedIco,
                najemceTelefon = resolvedPhone,
                najemceEmail = resolvedEmail,
                cipCislo = koje?.kod?.trim().orEmpty(),
                cipPocetKs = if (koje != null) "1" else "…",
                velikostKontejneru = velikost,
                dobaNajmu = doba,
                oznaceniKontejneru = oznaceni,
                cenaNajmu = cena,
                smsCode = smsCode.trim()
            )
        }
    }
}

data class ContractSectionParagraph(
    val numberPrefix: String,
    val text: String
)

object RentalContractTemplate {
    const val HEADER_TITLE = "SMLOUVA O PRONÁJMU"
    const val HEADER_SUBTITLE = "(dále též jen „Smlouva o pronájmu MiniSklady Ostrava“ či „smlouva“)"
    const val HEADER_LAW = "uzavřená dle ust. §2201 a násl. zák.č. 89/2012 Sb., v platném znění."

    val LANDLORD_LINES = listOf(
        "mini SKLADY, s.r.o.",
        "Zast. Přemysl Slíva",
        "Ul.Pavlovova 2701/50",
        "700 30 Ostrava Zábřeh",
        "",
        "IČ : 08678669   DIČ : CZ08678669",
        "Mob. : +420 608 813 484",
        "Mail : sliva@minisklady.cz",
        "banka : 290955517/0300 ČSOB"
    )

    const val ARTICLE_1_TITLE = "1. PŘEDMĚT NÁJMU"
    const val ARTICLE_1_P1 =
        "Předmětem této smlouvy je pronájem materiálových kontejnerů ve vlastnictví pronajímatele za účelem uložení movitých věcí nájemce, a to ve velikosti a počtu kusů, jak je uvedeno níže v čl. 2 této smlouvy (dále též jen souhrnně „předmět nájmu“)."

    fun article1P2(chipCount: String): String {
        val countDisplay = chipCount.trim().ifBlank { "…" }
        return "Nájemce potvrzuje, že předmět nájmu způsobilý řádného užívání dle této smlouvy mu byl pronajímatelem předán k užívání při uzavření této smlouvy, současně byl nájemci předán universální přístupový čip do areálu Minisklady, a to v počtu ks: $countDisplay ks"
    }

    const val ARTICLE_2_TITLE = "2. DOBA NÁJMU, NÁJEMNÉ, SPLATNOST NÁJEMNÉHO, KAUCE"
    const val ARTICLE_2_P1 = "Výše nájemného za užívání předmětu nájmu po níže uvedenou dobu nájmu je sjednáno následovně:"
    fun article2P2(kauce: String): String =
        "Smluvní strany sjednávají kauci následovně: Kauce – ${kauce.trim().ifBlank { "5.000,- Kč" }}"

    const val ARTICLE_3_TITLE = "3. PRÁVA A POVINNOSTI SMLUVNÍCH STRAN"
    val ARTICLE_3_PARAGRAPHS = listOf(
        ContractSectionParagraph(
            "1.",
            "Veškerá práva a povinnosti smluvních stran výslovně neuvedená v této smlouvě, včetně způsobů ukončení nájemního vztahu, sankčních ujednání a ujednání o zajištění a utvrzení dluhu se řídí Všeobecnými obchodními podmínkami pronajímatele (VOP), jež jsou nájemci přístupné v sídle pronajímatele a dále na internetových stránkách pronajímatele www.minisklady-ostrava.cz, při zadání hesla. Nájemce prohlašuje, že obsah VOP je mu znám, když s VOP se seznámil před uzavřením této smlouvy, a všechna ustanovení VOP výslovně přijímá, což stvrzuje níže svým podpisem na této smlouvě. Současně nájemce potvrzuje, že se seznámil s Požárním řádem, který se v areálu pronajímatele zavazuje dodržovat."
        ),
        ContractSectionParagraph(
            "2.",
            "S odkazem na ustanovení §1753 NOZ pronajímatel výslovně upozorňuje nájemce na následující ustanovení VOP, kde jsou uvedena pravidla pro užívání bezpečnostního systému areálu Minisklady, jež je nájemce povinen dodržovat.\n" +
                "Dále dle VOP jsou podrobně uvedeny povinnosti nájemce, včetně uvedení věcí, jež nesmí být nájemcem do předmětu nájmu ukládány.\n" +
                "Jsou zde uvedeny způsoby ukončení nájmu a řádný postup předání kontejneru pronajímateli při ukončení nájmu, včetně práva pronajímatele vlastními silami otevřít kontejner, nebude-li mu řádně předán.\n" +
                "Nájemce níže podpisem na této smlouvě potvrzuje, že byl pronajímatelem na předmětná ujednání VOP výslovně upozorněn, byl podrobně seznámen s jejich obsahem, byly mu vysvětleny veškeré důsledky a dopady předmětných ustanovení na práva a povinnosti nájemce, přičemž nájemce podpisem na této smlouvě předmětná ustanovení VOP výslovně přijímá."
        ),
        ContractSectionParagraph(
            "3.",
            "Smluvní strany výslovně sjednávají, že místně příslušným soudem prvního stupně pro řešení sporů vyplývajících z této Smlouvy je obecný soud Pronajímatele."
        )
    )

    const val ARTICLE_4_TITLE = "4. DOHODA O ZŘÍZENÍ A VÝKONU ZADRŽOVACÍHO PRÁVA PRONAJÍMATELE"
    val ARTICLE_4_PARAGRAPHS = listOf(
        ContractSectionParagraph(
            "1.",
            "Smluvní strany sjednávají, že pronajímatel má zadržovací právo k věcem uloženým v pronajatém kontejneru dle této smlouvy, přičemž předmětné věci je pronajímatel oprávněn ze své vůle zadržet k zajištění jakéhokoliv splatného dluhu nájemce z titulu této smlouvy a VOP. Zadržovací právo pronajímatel vykoná tak, že nevydá uložené věci nájemci, ať již v průběhu trvání nájemního vztahu a/nebo při ukončení trvání nájemního vztahu při vyklízení kontejneru a/nebo po ukončení trvání nájemního vztahu, kdy nevydá uložené věci nájemci, má-li nájemce splatný dluh vůči pronajímateli i po ukončení trvání nájmu. Způsob a forma doručení oznámení o uplatnění zadržovacího práva a dalších písemností týkajících se uplatnění a výkonu zadržovacích práv dle tohoto ustanovení smlouvy jsou stanoveny v ust. čl. 8 odst. 6 VOP, přičemž nájemce toto ustanovení VOP výslovně přijímá, což stvrzuje níže podpisem na této smlouvě."
        ),
        ContractSectionParagraph(
            "2.",
            "Smluvní strany tímto sjednávají, že pronajímatel může uspokojit svůj splatný dluh z výtěžku zpeněžení zadržených věcí, přičemž smluvní strany výslovně sjednávají možnost pronajímatele zpeněžit zadržené věci dle uvážení pronajímatele formou jejich přímého prodeje (zejména přímý prodej případným zájemcům, prodej na inzerát či prodej do bazaru apod.), pronajímatel se též může rozhodnout prodat věci formou soukromé dražby či aukce, a to i elektronické, či jakýmkoliv jiným vhodným způsobem dle uvážení pronajímatele. Smluvní strany výslovně sjednávají, že nebude-li mít o koupi předmětných věcí nikdo zájem za jejich obvyklou cenu, a to i přes jejich opakovanou nabídku (např. formou inzerátu na internetu opakujícího se alespoň třikrát v průběhu dvou kalendářních týdnů), pak je pronajímatel oprávněn prodat věci hromadně jak stojí a leží za symbolickou částku (nejméně však 100,- Kč), najde-li se za takovou symbolickou částku kupec. Pronajímatel může zadržené věci zpeněžit nejdříve po uplynutí 30 - ti dnů poté, co započetí výkonu zadržovacího práva nájemci oznámil v souladu s VOP. Bude-li výtěžek zpeněžení zadržených věcí převyšovat uspokojené splatné dluhy pronajímatele, je pronajímatel povinen zbývající část výtěžku vydat nájemci."
        )
    )

    const val ARTICLE_5_TITLE = "5. SOUHLAS SE ZPRACOVÁNÍM OSOBNÍCH ÚDAJŮ"
    val ARTICLE_5_PARAGRAPHS = listOf(
        ContractSectionParagraph(
            "1.",
            "Nájemce níže podpisem na této smlouvě uděluje pronajímateli výslovný souhlas, aby pronajímatel shromažďoval, zpracovával, případně předával osobní údaje nájemce (a to jak v listinné, tak i elektronické formě), v následujícím rozsahu: titul, jméno, příjmení, adresa trvalého bydliště, datum narození, telefonní číslo, e-mailová adresa, IP adresa, k následujícímu účelu: evidence pronajímatele v souvislosti s plněním smluvních stran dle této smlouvy, dále pak účetní a daňová evidence, případně evidence za účelem dokazování při vymáhání nároků z této smlouvy, a to po následující dobu: vždy zásadně po celou dobu trvání tohoto nájemního vztahu a dále pak po dobu 3 let ode dne ukončení nájemního vztahu dle této smlouvy."
        ),
        ContractSectionParagraph(
            "2.",
            "Nájemce dále níže svým podpisem na této smlouvě uděluje pronajímateli výslovný souhlas s pořizováním obrazového a zvukově-obrazového záznamu pořizovaného pronajímatelem pomocí kamerového systému umístěného v prostoru areálu MiniSklady a to za účelem zajištění bezpečnosti nájemců a kontroly a ochrany majetku nájemců a pronajímatele v areálu Minisklady, dále též za účelem případného použití záznamů z takového kamerového systému v případě řešení případných přestupků či trestné činnosti ze strany správních či policejních orgánů ČR, a to na následující dobu: pořizování záznamů ve vztahu k nájemci po celou dobu trvání nájemního vztahu, použití záznamů z kamerového systému k výše uvedeným účelům po celou dobu jejich uchování, tj. po dobu nejméně 15 dnů ode dne jejich pořízení."
        ),
        ContractSectionParagraph(
            "3.",
            "Nájemce potvrzuje, že byl poučen o svých právech a povinnostech vztahujících se k ochraně osobních údajů v souladu s právními předpisy účinnými ke dni uzavření této smlouvy, zejména pak byl poučen o svém právu tento souhlas kdykoli odvolat, a to i bez udání důvodů – a to doručením takového sdělení o odvolání souhlasu prostřednictvím listinné podoby na adresu pronajímatele či elektronicky formou na e-mail pronajímatele uvedené v záhlaví této smlouvy."
        )
    )

    const val ARTICLE_6_TITLE = "6. ZÁVĚREČNÁ USTANOVENÍ"
    val ARTICLE_6_PARAGRAPHS = listOf(
        ContractSectionParagraph(
            "1.",
            "Není-li ujednáno jinak, řídí se tento závazkový vztah VOP a příslušnými ustanoveními zákona 89/2012 Sb., občanského zákoníku."
        ),
        ContractSectionParagraph(
            "2.",
            "Smluvní strany jednaly o obsahu smlouvy, přičemž nájemce potvrzuje, že tato smlouva není tzv. formulářovou smlouvou a nájemci byla dána možnost k jednáním o úpravě jejího znění, včetně možnosti vyloučení, resp. modifikace některých ustanovení VOP, přičemž výsledné znění této smlouvy je vyjádřením svobodné vůle obou smluvních stran, což strany stvrzují níže svými podpisy."
        ),
        ContractSectionParagraph(
            "3.",
            "Nájemci s bydlištěm na obecním úřadě jsou z možnosti pronájmu vyloučení 100 % - bez výjimek."
        ),
        ContractSectionParagraph(
            "4.",
            "Nájemce je povinen v pronajaté kóji pravidelně větrat. Vznik plísní z titulu špatné cirkulace vzduchu v uzavřeném prostoru není považován za pojistnou událost."
        )
    )

    fun wrapLines(text: String, maxWidth: Float, measureWidth: (String) -> Float): List<String> {
        val result = mutableListOf<String>()
        for (paragraph in text.split('\n')) {
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                continue
            }
            var current = words[0]
            for (i in 1 until words.size) {
                val candidate = "$current ${words[i]}"
                if (measureWidth(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    result.add(current)
                    current = words[i]
                }
            }
            result.add(current)
        }
        return result
    }
}
