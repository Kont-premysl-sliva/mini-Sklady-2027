package com.example.data

private fun makePayingCustomer(
    num: Int,
    jmeno: String,
    cena: String,
    adresa: String,
    telefon: String,
    email: String,
    dic: String = "",
    ico: String = "",
    doklad: String = "",
    poznamkaExtra: String = ""
): Rezervace {
    val id = "cust_" + num.toString().padStart(3, '0')
    val zpravaParts = buildList {
        if (doklad.isNotBlank()) add("Č. dokladu: $doklad")
        add("Stávající platící zákazník – čeká na přiřazení kóje")
        if (poznamkaExtra.isNotBlank()) add(poznamkaExtra)
    }
    return Rezervace(
        id = id,
        jmeno = jmeno.trim().take(200),
        adresa = adresa.trim().take(300),
        ico = ico.trim().take(20),
        dic = dic.trim().uppercase().take(30),
        email = email.trim().take(200),
        telefon = telefon.trim().take(100),
        pozadovanyTyp = "",
        delkaNajmu = "",
        cena = cena.trim().take(200),
        zprava = zpravaParts.joinToString(" • ").take(4000),
        op = "",
        platceDph = dic.trim().isNotEmpty(),
        smlouvaOdeslana = true,
        stav = "Nová",
        datumVytvoreni = 1_765_000_000_000L + (200 - num) * 1000L
    )
}

/**
 * Stávající již platící zákazníci ze seznamu účetnictví (104 záznamů) pro sekci Zákazníci / Nové (čekají na přiřazení kóje).
 * Idempotentní deterministická ID (cust_001 .. cust_104) shodná mezi Android a PC aplikací.
 */
val PAYING_CUSTOMERS_CATALOG: List<Rezervace> = listOf(
    // Strana 1 (001–037)
    makePayingCustomer(
        num = 1,
        jmeno = "Absolín Martin",
        cena = "3 300,00 Kč",
        adresa = "Ahepjukova 4, Ostrava 2 702 00",
        telefon = "774 302 628",
        email = "martin.absolin@post.cz"
    ),
    makePayingCustomer(
        num = 2,
        jmeno = "Agelon servis s.r.o.",
        cena = "3 306,51 Kč",
        adresa = "28. října 2663/150, Ostrava 702 00",
        telefon = "602 123 531 (Bujnoch Jiří)",
        email = "jiri.bujnoch@subwayova.cz",
        dic = "CZ29382084",
        ico = "29382084"
    ),
    makePayingCustomer(
        num = 3,
        jmeno = "Akcičky smích. radost",
        cena = "2 203,49 Kč",
        adresa = "Smetanovo náměstí 1, Ostrava 702 00",
        telefon = "775309128 Fučík R., účetní 607073817",
        email = "fakturace@rainbowrun.cz; margita.dolezalova@contaduria.cz",
        ico = "02133962"
    ),
    makePayingCustomer(
        num = 4,
        jmeno = "ALL4EL service s.r.o.",
        cena = "3 051,00 Kč",
        adresa = "Pulkavova 1171/20, Ostrava 716 00",
        telefon = "603 423 088",
        email = "info@all4el.cz",
        dic = "CZ01408089",
        ico = "01408089"
    ),
    makePayingCustomer(
        num = 5,
        jmeno = "Bachratý Jiří",
        cena = "3 490,00 Kč",
        adresa = "Sokolovská 69, Ostrava-Poruba 708 00",
        telefon = "735 973 177",
        email = "bachratyjirka@gmail.com"
    ),
    makePayingCustomer(
        num = 6,
        jmeno = "Beza Jiří",
        cena = "1 800,00 Kč",
        adresa = "Okružní 1078 / 14, Havířov - Šumbark 736 01",
        telefon = "722 542 513",
        email = "jazeb@outlook.cz"
    ),
    makePayingCustomer(
        num = 7,
        jmeno = "Blahut Lukáš",
        cena = "3 306,51 Kč",
        adresa = "Jugoslávská 2842/45, Ostrava 30 700 30",
        telefon = "605 445 349",
        email = "lukblahut@gmail.com"
    ),
    makePayingCustomer(
        num = 8,
        jmeno = "Blanarikova Yveta",
        cena = "3 000,00 Kč",
        adresa = "Via Giardino 58, Sale Marasino 250 57, IT",
        telefon = "+420731274138, +393200882027",
        email = "yveta@hotmail.it"
    ),
    makePayingCustomer(
        num = 9,
        jmeno = "Bohemian Capital Group",
        cena = "2 793,00 Kč",
        adresa = "Sharjah Media City, Sharjah, UAE (AE)",
        telefon = "724 686 633 (Mašlaň Lukáš)",
        email = "lukas.maslan@seznam.cz",
        ico = "1702091.01"
    ),
    makePayingCustomer(
        num = 10,
        jmeno = "Brady Martina",
        cena = "2 990,00 Kč",
        adresa = "Dolní Domaslavice, Dolní Domaslavice 739 38",
        telefon = "734 514 426",
        email = "martinaberesova@seznam.cz"
    ),
    makePayingCustomer(
        num = 11,
        jmeno = "Bulín Miroslav, Ing.",
        cena = "2 690,00 Kč",
        adresa = "E.Krásnohorské 21, Opava 746 01",
        telefon = "739 675 337",
        email = "miroslavbulin@gmail.com"
    ),
    makePayingCustomer(
        num = 12,
        jmeno = "Cimalová Yvona",
        cena = "3 390,00 Kč",
        adresa = "Mariánskohorská 2787, Ostrava 9 709 00",
        telefon = "736 774 852 (původní 739145066)",
        email = "y.cimalova@gmail.com"
    ),
    makePayingCustomer(
        num = 13,
        jmeno = "cleanzen s.r.o.",
        cena = "2 890,00 Kč",
        adresa = "Dlouhá 3403/2b, Ostrava 702 00",
        telefon = "731 349 675, 603 317 315",
        email = "cleanzen@cleanzen.cz",
        dic = "CZ23495642",
        ico = "23495642"
    ),
    makePayingCustomer(
        num = 14,
        jmeno = "Cmíral Radek",
        cena = "2 690,00 Kč",
        adresa = "Horní 1765, Frýdek-Místek 738 01",
        telefon = "731 714 375",
        email = "CmiralR@centrum.cz"
    ),
    makePayingCustomer(
        num = 15,
        jmeno = "Company VOMO s.r.o.",
        cena = "2 240,00 Kč",
        adresa = "Okrajní 350/1, Ostrava 712 00",
        telefon = "731 744 523 Vojtěch Bernatík",
        email = "vbernatik@gmail.com",
        dic = "CZ10935312",
        ico = "10935312"
    ),
    makePayingCustomer(
        num = 16,
        jmeno = "COPY GENERAL TECHNOLOGIES",
        cena = "2 116,50 Kč",
        adresa = "Křížová 2598/4, Praha 150 00",
        telefon = "725 923 775, 720731148 Kuchař L., 705687976",
        email = "faktury@copygeneral.cz",
        dic = "CZ03846440",
        ico = "03846440"
    ),
    makePayingCustomer(
        num = 17,
        jmeno = "CP-service, a. s.",
        cena = "2 116,50 Kč",
        adresa = "náměstí Republiky 204, Plzeň 301 00",
        telefon = "777 775 880, Ing. Petr Zborovský",
        email = "cermakova@cpservice.cz; silovska@cpservice.cz",
        dic = "CZ64361497",
        ico = "64361497"
    ),
    makePayingCustomer(
        num = 18,
        jmeno = "Cygal Dominik",
        cena = "3 723,00 Kč",
        adresa = "Blahoslava 3324/2a, Ostrava 2 702 00",
        telefon = "606 311 300",
        email = "cygal.dominik@gmail.com",
        poznamkaExtra = "Tarif 3 723,00 Kč"
    ),
    makePayingCustomer(
        num = 19,
        jmeno = "Cygal Dominik",
        cena = "1 228,25 Kč",
        adresa = "Blahoslava 3324/2a, Ostrava 2 702 00",
        telefon = "606 311 300",
        email = "cygal.dominik@gmail.com",
        poznamkaExtra = "Tarif 1 228,25 Kč"
    ),
    makePayingCustomer(
        num = 20,
        jmeno = "Czech Wonder Plants",
        cena = "3 490,00 Kč",
        adresa = "Pstruží 95, Pstruží 739 11",
        telefon = "603 568 444 (Tanistra Ondra)",
        email = "ondra.tanistra@gmail.com",
        dic = "CZ19867352",
        ico = "19867352"
    ),
    makePayingCustomer(
        num = 21,
        jmeno = "Čapková Silvie",
        cena = "2 116,50 Kč",
        adresa = "Dr. Martínka 1489/1, Ostrava - Hrabůvka 700 30",
        telefon = "608 864 204",
        email = "sy.capkova@seznam.cz"
    ),
    makePayingCustomer(
        num = 22,
        jmeno = "Daňková Gabriela",
        cena = "2 990,00 Kč",
        adresa = "Fryčovice 702, Fryčovice 739 45",
        telefon = "604 317 873",
        email = "dankova25@seznam.cz"
    ),
    makePayingCustomer(
        num = 23,
        jmeno = "Dobiášová Gabriela",
        cena = "3 390,00 Kč",
        adresa = "Kozina 561, Štramberk 742 66",
        telefon = "736 432 260",
        email = "dobiasova.g@seznam.cz",
        dic = "CZ8358285419",
        ico = "87995654"
    ),
    makePayingCustomer(
        num = 24,
        jmeno = "Drážní revize s.r.o.",
        cena = "6 780,00 Kč",
        adresa = "Místecká 1120/103, Ostrava 703 00",
        telefon = "732 215 112 Stachiv Pavel",
        email = "pavel.stachiv@draznirevize.cz",
        dic = "CZ03472001",
        ico = "03472001"
    ),
    makePayingCustomer(
        num = 25,
        jmeno = "Eco Vehicle s.r.o.",
        cena = "6 706,50 Kč",
        adresa = "Revoluční 1082/8, Praha 110 00",
        telefon = "606 176 710",
        email = "info@ecovehicle.cz",
        dic = "CZ08336491",
        ico = "08336491"
    ),
    makePayingCustomer(
        num = 26,
        jmeno = "ESQIMAR PLUS s.r.o.",
        cena = "3 221,50 Kč",
        adresa = "náměstí Gen. Svobody, Ostrava 700 30",
        telefon = "724 326 431 Lukáš Mucha",
        email = "lukas.mucha@email.cz",
        ico = "23389605"
    ),
    makePayingCustomer(
        num = 27,
        jmeno = "Fabau Construct s.r.o.",
        cena = "3 306,51 Kč",
        adresa = "Nerudova 270/28, Ostrava 703 00",
        telefon = "736 755 092 (Petr Fabián)",
        email = "fabau@email.cz",
        dic = "CZ09862846",
        ico = "09862846"
    ),
    makePayingCustomer(
        num = 28,
        jmeno = "FRAMA CZ s.r.o.",
        cena = "1 495,00 Kč",
        adresa = "Místecká 2906/105, Ostrava 703 00",
        telefon = "724 101 878 Koch Marek",
        email = "jana.skrabanova@framacz.cz; karin.voznicova@framacz.cz",
        dic = "CZ26842556",
        ico = "26842556"
    ),
    makePayingCustomer(
        num = 29,
        jmeno = "Gašperáková Vanessa",
        cena = "3 723,00 Kč",
        adresa = "Výškovická 429/157, Ostrava 700 30",
        telefon = "736 182 879",
        email = "vanessa.gasperakova@seznam.cz",
        ico = "22471634"
    ),
    makePayingCustomer(
        num = 30,
        jmeno = "Geass Trading s.r.o.",
        cena = "11 567,60 Kč",
        adresa = "Rybná 716/24, Praha 110 00",
        telefon = "+420 737 861 827 L.Ryška",
        email = "lukas.ryska@geasstrading.cz",
        dic = "CZ09041940",
        ico = "09041940"
    ),
    makePayingCustomer(
        num = 31,
        jmeno = "Grande Trade EU s.r.o.",
        cena = "3 306,63 Kč",
        adresa = "Sokolská třída 1615/50, Ostrava 702 00",
        telefon = "735 900 243, 737 694 730",
        email = "office@grandetrade.eu",
        dic = "CZ17136024",
        ico = "17136024"
    ),
    makePayingCustomer(
        num = 32,
        jmeno = "HANSANET s.r.o.",
        cena = "3 306,51 Kč",
        adresa = "Štramberská 515/45, Ostrava 703 00",
        telefon = "607 802 746 Petr Bartmann",
        email = "info@hansanet.cz",
        dic = "CZ25829301",
        ico = "25829301"
    ),
    makePayingCustomer(
        num = 33,
        jmeno = "Hargaš Petr",
        cena = "2 116,50 Kč",
        adresa = "Zámek 49/1, Benátky nad Jizerou 294 71",
        telefon = "776 679 554",
        email = "ptrhargash89@seznam.cz"
    ),
    makePayingCustomer(
        num = 34,
        jmeno = "Hladká Ivana",
        cena = "847,50 Kč",
        adresa = "Dr. Martínka 34, Ostrava 30 700 30",
        telefon = "776 420 012",
        email = "slunickoivik@seznam.cz"
    ),
    makePayingCustomer(
        num = 35,
        jmeno = "IRISS velkoobchod s.r.o.",
        cena = "2 990,00 Kč",
        adresa = "Vratimovská 624/11, Ostrava 718 00",
        telefon = "737 471 050",
        email = "iriss.nemeth@seznam.cz",
        dic = "CZ03665101",
        ico = "03665101"
    ),
    makePayingCustomer(
        num = 36,
        jmeno = "Janča Aleš",
        cena = "3 591,59 Kč",
        adresa = "Smirnovova 1643/11, Ostrava Jih 700 30",
        telefon = "727 975 765",
        email = "cenacula2020@gmail.com"
    ),
    makePayingCustomer(
        num = 37,
        jmeno = "Jarolím Marek",
        cena = "2 990,00 Kč",
        adresa = "Oty Synka 1833/12, Ostrava 8 708 00",
        telefon = "732 968 186, 608410108 maminka",
        email = "Jarolimova25@seznam.cz; mastodont1810@gmail.com"
    ),

    // Strana 2 (038–075)
    makePayingCustomer(
        num = 38,
        jmeno = "Joklová Sandra",
        cena = "3 290,00 Kč",
        adresa = "28.října 1511 / 93, Ostrava 702 00",
        telefon = "778 007 901",
        email = "joklova.sandra@gmail.com",
        doklad = "260101173"
    ),
    makePayingCustomer(
        num = 39,
        jmeno = "Jordanov Jordan Dimi",
        cena = "3 306,51 Kč",
        adresa = "Ferdiše Duši 1199, Frýdlant nad Ostravicí 739 11",
        telefon = "602 582 130",
        email = "jordanov@seznam.cz",
        dic = "CZ6103192271",
        ico = "42070074",
        doklad = "260101135"
    ),
    makePayingCustomer(
        num = 40,
        jmeno = "Josef Pintér",
        cena = "3 240,00 Kč",
        adresa = "Horymírova 2975/4, Ostrava 700 30",
        telefon = "605 002 752",
        email = "donsep@seznam.cz",
        dic = "CZ7511065540",
        ico = "00708305",
        doklad = "260101099"
    ),
    makePayingCustomer(
        num = 41,
        jmeno = "Jupa Petr",
        cena = "2 881,50 Kč",
        adresa = "V. Jiříkovského 134/18, Ostrava 30 700 30",
        telefon = "704 044 099",
        email = "elaia@centrum.cz",
        doklad = "260101132"
    ),
    makePayingCustomer(
        num = 42,
        jmeno = "Jurašková Blanka",
        cena = "2 990,00 Kč",
        adresa = "Vrbická 10, Bohumín 735 51",
        telefon = "603 802 682",
        email = "blankajuraskova@seznam.cz",
        doklad = "260101090"
    ),
    makePayingCustomer(
        num = 43,
        jmeno = "Kandráč Pavel",
        cena = "2 990,00 Kč",
        adresa = "Sirotčí 692/45, Ostrava 3 703 00",
        telefon = "774 093 352",
        email = "stavprofi3@gmail.com",
        doklad = "260101169"
    ),
    makePayingCustomer(
        num = 44,
        jmeno = "Kocurková Lenka",
        cena = "4 380,00 Kč",
        adresa = "Makerenkova 1, Havířov 1 736 01",
        telefon = "721 317 121",
        email = "KocurkaL@seznam.cz",
        doklad = "260101158"
    ),
    makePayingCustomer(
        num = 45,
        jmeno = "Kočí Jan",
        cena = "2 990,00 Kč",
        adresa = "Hlavní třída 867/38, Ostrava 8 708 00",
        telefon = "",
        email = "j_koci@hotmail.com",
        doklad = "260101088"
    ),
    makePayingCustomer(
        num = 46,
        jmeno = "Kubiesa Vojtěch",
        cena = "2 116,50 Kč",
        adresa = "Dukelská 771, Třinec 739 61",
        telefon = "777 023 505",
        email = "vojtech.kubiesa@gmail.com",
        ico = "09867589",
        doklad = "260101141"
    ),
    makePayingCustomer(
        num = 47,
        jmeno = "Ladislav Suchý",
        cena = "2 690,00 Kč",
        adresa = "K Lomům 302/5, Hlučín 748 01",
        telefon = "602 742 309",
        email = "suchy.ladislav@seznam.cz",
        dic = "CZ460817435",
        ico = "45202800",
        doklad = "260101094"
    ),
    makePayingCustomer(
        num = 48,
        jmeno = "Lubomír Šima",
        cena = "4 380,00 Kč",
        adresa = "Dobešov 22, Odry 742 35",
        telefon = "604 156 571",
        email = "lubomir.sima@seznam.cz",
        dic = "CZ8611035906",
        ico = "02722976",
        doklad = "260101147"
    ),
    makePayingCustomer(
        num = 49,
        jmeno = "Lukáš Brabec",
        cena = "2 690,00 Kč",
        adresa = "Baarova 2074/6, Ostrava 709 00",
        telefon = "739 971 342",
        email = "Brabec.prace@gmail.com",
        dic = "CZ8303225546",
        ico = "73349861",
        doklad = "260101174"
    ),
    makePayingCustomer(
        num = 50,
        jmeno = "Markéta Schneiderová",
        cena = "3 400,00 Kč",
        adresa = "Krmelínská 177/41, Ostrava 720 00",
        telefon = "725 250 021",
        email = "potisknahrnky@seznam.cz",
        ico = "75286769",
        doklad = "260101176"
    ),
    makePayingCustomer(
        num = 51,
        jmeno = "Martin Bláha",
        cena = "2 792,00 Kč",
        adresa = "Čeladna 532, Čeladná 739 12",
        telefon = "730 191 786",
        email = "martin.blaha@cz.ey.com",
        doklad = "260101153"
    ),
    makePayingCustomer(
        num = 52,
        jmeno = "Martin Matera",
        cena = "3 390,00 Kč",
        adresa = "Venclíkova 457/13, Ostrava 700 30",
        telefon = "777953747",
        email = "matera.m@email.cz",
        dic = "CZ8012085609",
        ico = "69222231",
        doklad = "260101168"
    ),
    makePayingCustomer(
        num = 53,
        jmeno = "Martin Obrátil",
        cena = "2 881,49 Kč",
        adresa = "Nedbalova 30, Ostrava 702 00",
        telefon = "604 849 792",
        email = "Martin.Obratil@seznam.cz",
        doklad = "260101164"
    ),
    makePayingCustomer(
        num = 54,
        jmeno = "Matucha Jan",
        cena = "2 541,50 Kč",
        adresa = "Dolní Bečva 330, Dolní Bečva 756 55",
        telefon = "734 416 955",
        email = "janmatucha@seznam.cz",
        doklad = "260101138"
    ),
    makePayingCustomer(
        num = 55,
        jmeno = "Mazur Michal",
        cena = "2 890,00 Kč",
        adresa = "Gen. Hrušky 20, Ostrava 9 709 00",
        telefon = "605 554 814",
        email = "michal.mazur@post.cz",
        doklad = "260101172"
    ),
    makePayingCustomer(
        num = 56,
        jmeno = "Mgr. Jakub Hlavinka",
        cena = "3 085,50 Kč",
        adresa = "Na Starém břehu 1223, Opava 746 01",
        telefon = "777 674 197",
        email = "hlavinka@domaciohen.cz",
        dic = "CZ7406065414",
        ico = "73089931",
        doklad = "260101119"
    ),
    makePayingCustomer(
        num = 57,
        jmeno = "Mgr.Bc.Lenka Matějíčková",
        cena = "2 691,00 Kč",
        adresa = "Václava Jiříkovského 1, Ostrava - Hrabůvka 700 30",
        telefon = "778 485 645",
        email = "lenkams@seznam.cz",
        doklad = "260101082"
    ),
    makePayingCustomer(
        num = 58,
        jmeno = "Michal Papadopulos",
        cena = "2 690,00 Kč",
        adresa = "Rozcestí 1268/4e, Ostrava 724 00",
        telefon = "777 140 470",
        email = "m.papadopulos@hotmail.cz",
        dic = "CZ8504146013",
        ico = "09440241",
        doklad = "260101097"
    ),
    makePayingCustomer(
        num = 59,
        jmeno = "Molnár - stavební s.r.o.",
        cena = "2 881,49 Kč",
        adresa = "Sokolská třída 2657/3, Ostrava 702 00",
        telefon = "725 865 339",
        email = "montaze.tzb@gmail.com",
        dic = "CZ10745955",
        ico = "10745955",
        doklad = "260101131"
    ),
    makePayingCustomer(
        num = 60,
        jmeno = "Monika Holčáková",
        cena = "2 116,50 Kč",
        adresa = "Hornopolní 2958 / 41, Ostrava 702 00",
        telefon = "739 468 194",
        email = "monika.holcakova@seznam.cz",
        doklad = "260101125"
    ),
    makePayingCustomer(
        num = 61,
        jmeno = "Nora Švec Markovičová",
        cena = "3 490,00 Kč",
        adresa = "Masarykovo nám. 7, Ostrava 2 702 00",
        telefon = "605 109 010",
        email = "nora.svec.markovicova@vsb.cz",
        doklad = "260101149"
    ),
    makePayingCustomer(
        num = 62,
        jmeno = "Ostravská psychiatrie s.r.o.",
        cena = "2 800,00 Kč",
        adresa = "Daliborova 426/25, Ostrava 709 00",
        telefon = "732 606 447 Dubovský Pavol, MuDr.",
        email = "dubovsky@centrum.cz",
        dic = "CZ28654528",
        ico = "28654528",
        doklad = "260101165"
    ),
    makePayingCustomer(
        num = 63,
        jmeno = "Pacnerová Kristýna",
        cena = "2 200,00 Kč",
        adresa = "Výškovická 72, Ostrava 30 700 30",
        telefon = "605 871 672",
        email = "pacnerova.kristyna@icloud.com",
        doklad = "260101098"
    ),
    makePayingCustomer(
        num = 64,
        jmeno = "Pastušková Martina",
        cena = "2 690,00 Kč",
        adresa = "Krestova 1302/23, Ostrava 30 700 30",
        telefon = "777 276 016",
        email = "martina.pastuskova@seznam.cz",
        doklad = "260101083"
    ),
    makePayingCustomer(
        num = 65,
        jmeno = "Patrycja Klaudia Bogumil",
        cena = "498,00 Kč",
        adresa = "Topolová 2317, Petřvald u Karviné 735 41",
        telefon = "777 014 221",
        email = "patrycja.klaudia.bogumil@gmail.com",
        doklad = "260101136"
    ),
    makePayingCustomer(
        num = 66,
        jmeno = "Pavel Lampart",
        cena = "2 490,00 Kč",
        adresa = "Vráclavská 354, Šenov 739 34",
        telefon = "603 207 060",
        email = "lampart.pavel@volny.cz",
        dic = "CZ7402144937",
        ico = "48406686",
        doklad = "260101171"
    ),
    makePayingCustomer(
        num = 67,
        jmeno = "Pažický René",
        cena = "3 306,00 Kč",
        adresa = "Volgogradská 2384/16, Ostrava 30 700 30",
        telefon = "737 941 256",
        email = "rene.pazicky1@seznam.cz",
        doklad = "260101133"
    ),
    makePayingCustomer(
        num = 68,
        jmeno = "Pěčková Sylvie",
        cena = "2 490,00 Kč",
        adresa = "K Pastevníku 98, Brušperk 739 44",
        telefon = "778 554 945",
        email = "sylvie.peckova@email.cz",
        doklad = "260101137"
    ),
    makePayingCustomer(
        num = 69,
        jmeno = "Perun nářadí s.r.o.",
        cena = "2 662,00 Kč",
        adresa = "Hoblíkova 591/5, Nový Jičín 741 01",
        telefon = "604 690162 Bc. Ondřej Dámek",
        email = "ondrej.damek@tiscali.cz",
        dic = "CZ28644409",
        ico = "28644409",
        doklad = "260101107"
    ),
    makePayingCustomer(
        num = 70,
        jmeno = "Petr Hažík",
        cena = "3 389,00 Kč",
        adresa = "Borovského 416, Postoloprty 439 42",
        telefon = "777 317 332 Saxová Romana",
        email = "Romanasax@seznam.cz",
        dic = "CZ7802205532",
        ico = "66714052",
        doklad = "260101079"
    ),
    makePayingCustomer(
        num = 71,
        jmeno = "Petr Kokeš",
        cena = "2 116,50 Kč",
        adresa = "Ke Stovkám 1424, Šenov 739 34",
        telefon = "603 578 154",
        email = "info@vseprovrata.cz",
        dic = "CZ6810180564",
        ico = "44925832",
        doklad = "260101162"
    ),
    makePayingCustomer(
        num = 72,
        jmeno = "Petr Potor",
        cena = "2 116,50 Kč",
        adresa = "Kaprova 42/14, Praha 110 00",
        telefon = "704 046 965",
        email = "petr.potor@icloud.com",
        ico = "06258883",
        doklad = "260101140"
    ),
    makePayingCustomer(
        num = 73,
        jmeno = "Petra Szarowski",
        cena = "508,30 Kč",
        adresa = "Milana Fialy 245/2, Ostrava 700 30",
        telefon = "739 313 588 Lazecký Matěj",
        email = "doprava.sa@seznam.cz; matej.lazecky@seznam.cz",
        dic = "CZ7161105534",
        ico = "73894974",
        doklad = "260101129"
    ),
    makePayingCustomer(
        num = 74,
        jmeno = "Pinkowski Miroslav",
        cena = "2 241,00 Kč",
        adresa = "Dr. Martínka 1147/24, Ostrava 30 700 30",
        telefon = "777 109 440",
        email = "pinkowski55@gmail.com",
        doklad = "260101113"
    ),
    makePayingCustomer(
        num = 75,
        jmeno = "Pospíchal Marcel",
        cena = "3 890,00 Kč",
        adresa = "Paskovská 581, Ostrava - Hrabová 720 00",
        telefon = "604 964 272",
        email = "marcel.pospichal@seznam.cz",
        doklad = "260101134"
    ),

    // Strana 3 (076–104)
    makePayingCustomer(
        num = 76,
        jmeno = "Ramík Robert",
        cena = "3 390,00 Kč",
        adresa = "Nádražní 613/38, Ostrava 2 702 00",
        telefon = "602 434 007, 733 693 854",
        email = "robert.ramik@seznam.cz",
        doklad = "260101175"
    ),
    makePayingCustomer(
        num = 77,
        jmeno = "Rollerová Světlana",
        cena = "2 456,51 Kč",
        adresa = "Zborovská 2395/3, Ostrava 2 702 00",
        telefon = "604 564 904",
        email = "rsvetlana@seznam.cz",
        doklad = "260101154"
    ),
    makePayingCustomer(
        num = 78,
        jmeno = "Shape Steel a.s.",
        cena = "3 075,00 Kč",
        adresa = "Ruská 2974, Ostrava 703 00",
        telefon = "603 142 340, Ing. Vaněk Alois",
        email = "l.richtrova@shapesteel.cz; invoice@shapesteel.cz",
        dic = "CZ25816675",
        ico = "25816675",
        doklad = "260101110"
    ),
    makePayingCustomer(
        num = 79,
        jmeno = "SHERWOOD Digital a.s.",
        cena = "2 881,50 Kč",
        adresa = "Záhřebská 562/41, Praha 120 00",
        telefon = "731 620 885 Matlášková Andrea",
        email = "faktury@sherwood.cz",
        dic = "CZ28465911",
        ico = "28465911",
        doklad = "260101144"
    ),
    makePayingCustomer(
        num = 80,
        jmeno = "SIMPLY UNIVERSE s.r.o.",
        cena = "2 690,00 Kč",
        adresa = "Zámostní 1155/27, Ostrava 710 00",
        telefon = "725 494280 Niemiec Jan",
        email = "jan_niemiec@seznam.cz",
        ico = "08972478",
        doklad = "260101085"
    ),
    makePayingCustomer(
        num = 81,
        jmeno = "Sisley Kosmetika s.r.o.",
        cena = "2 690,00 Kč",
        adresa = "Žerotínova 1133/32, Praha 130 00",
        telefon = "725 523 216",
        email = "lenka.priborska@sisley.fr",
        dic = "CZ26744741",
        ico = "26744741",
        doklad = "260101076"
    ),
    makePayingCustomer(
        num = 82,
        jmeno = "Spice Box s.r.o.",
        cena = "6 080,00 Kč",
        adresa = "Sokolská třída 1263/24, Ostrava 702 00",
        telefon = "+420702160447 (Amit Shantital Thacker)",
        email = "Thacker.amit@gmail.com",
        dic = "CZ03804526",
        ico = "03804526",
        doklad = "260101084"
    ),
    makePayingCustomer(
        num = 83,
        jmeno = "STAVBY TIETZ s.r.o.",
        cena = "2 990,00 Kč",
        adresa = "28. října 2663/150, Ostrava 702 00",
        telefon = "725793959, 723212541",
        email = "info@tk-sp.cz",
        dic = "CZ07612702",
        ico = "07612702",
        doklad = "260101078"
    ),
    makePayingCustomer(
        num = 84,
        jmeno = "Stefanova Karla",
        cena = "3 600,00 Kč",
        adresa = "K Jezeru 37/370, Ostrava 30 700 30",
        telefon = "608 47 47 85",
        email = "stefanova.karla@seznam.cz",
        doklad = "260101093"
    ),
    makePayingCustomer(
        num = 85,
        jmeno = "Stepek Dalibor",
        cena = "6 780,00 Kč",
        adresa = "Maroldova 8, Ostrava 2 702 00",
        telefon = "737 058 109",
        email = "zbytek.ds@gmail.com",
        doklad = "260101089"
    ),
    makePayingCustomer(
        num = 86,
        jmeno = "SUCHANPRO s.r.o.",
        cena = "3 723,00 Kč",
        adresa = "Pavlovova 3048/40, Ostrava 700 30",
        telefon = "777 783 400",
        email = "robert@suchanpro.cz",
        dic = "CZ24633771",
        ico = "24633771",
        doklad = "260101250"
    ),
    makePayingCustomer(
        num = 87,
        jmeno = "Šimková Andrea",
        cena = "3 240,00 Kč",
        adresa = "Vlčnov 184, Starý Jičín 742 31",
        telefon = "774 64 64 37",
        email = "obchodsimkova@seznam.cz",
        dic = "CZ7361095280",
        ico = "69227217",
        doklad = "260101100"
    ),
    makePayingCustomer(
        num = 88,
        jmeno = "Škuta Matěj",
        cena = "2 420,00 Kč",
        adresa = "Dětmarovice 229, Dětmarovice 735 71",
        telefon = "737 639 601",
        email = "skutam@seznam.cz",
        doklad = "260101148"
    ),
    makePayingCustomer(
        num = 89,
        jmeno = "Špinková Zuzana",
        cena = "3 490,00 Kč",
        adresa = "Smirnovova 13, Ostrava 30 700 30",
        telefon = "606 645 963",
        email = "zuzanaspinkova@seznam.cz",
        doklad = "260101157"
    ),
    makePayingCustomer(
        num = 90,
        jmeno = "Štok Pavel",
        cena = "2 456,51 Kč",
        adresa = "Prostřední Bludovice 5, Horní Bludovice 739 37",
        telefon = "731 614 623",
        email = "pavel.stok@email.cz",
        doklad = "260101151"
    ),
    makePayingCustomer(
        num = 91,
        jmeno = "TAKENAKA EUROPE GmbH",
        cena = "3 390,00 Kč",
        adresa = "Evropská 846/176a, Praha 160 00",
        telefon = "724 160 964 Knotek Karel",
        email = "invoice@takenaka.cz",
        dic = "CZ64355535",
        ico = "64355535",
        doklad = "260101105"
    ),
    makePayingCustomer(
        num = 92,
        jmeno = "Tereza Saifrtová",
        cena = "3 390,00 Kč",
        adresa = "Křižkovského 655 / 3, Hradec Králové 500 04",
        telefon = "+43 68 120 356 036",
        email = "terezasaifrtova@seznam.cz",
        doklad = "260101143"
    ),
    makePayingCustomer(
        num = 93,
        jmeno = "THIERRA Construction s.r.o.",
        cena = "3 215,01 Kč",
        adresa = "Trnitá 491/3, Brno 602 00",
        telefon = "725 867 136 Matěj Mikulín",
        email = "fakturace@thierra.com; matej.mikulin@thierra.com",
        dic = "CZ17399629",
        ico = "17399629",
        doklad = "260101121"
    ),
    makePayingCustomer(
        num = 94,
        jmeno = "Tomaszek Ondřej",
        cena = "2 890,00 Kč",
        adresa = "Matuškova 493/1a, Havířov 1 736 01",
        telefon = "731 086 338",
        email = "tomaszekondrej@gmail.com",
        doklad = "260101256"
    ),
    makePayingCustomer(
        num = 95,
        jmeno = "Urban Tomáš",
        cena = "2 880,01 Kč",
        adresa = "Fibichova 219/5, Havířov 1 736 01",
        telefon = "604 297 562",
        email = "tomasek.urban@seznam.cz",
        doklad = "260101095"
    ),
    makePayingCustomer(
        num = 96,
        jmeno = "VALTIO Mobility s.r.o.",
        cena = "7 890,00 Kč",
        adresa = "Vyšní Lhoty 273, Vyšní Lhoty 739 51",
        telefon = "+316 824 946 90 Tolasz Marek",
        email = "marek.tolasz@gmail.com",
        dic = "CZ24003051",
        ico = "24003051",
        doklad = "260101117"
    ),
    makePayingCustomer(
        num = 97,
        jmeno = "Veronika Sedláčková",
        cena = "2 456,51 Kč",
        adresa = "Františka Formana 242, Ostrava 700 30",
        telefon = "774 565665",
        email = "modaveronika@email.cz",
        dic = "CZ8962055927",
        ico = "07153414",
        doklad = "260101177"
    ),
    makePayingCustomer(
        num = 98,
        jmeno = "Vladimír Janoušek",
        cena = "3 306,51 Kč",
        adresa = "J.Matuška 13 / 22, Ostrava - Hrabůvka 700 30",
        telefon = "605 077 407",
        email = "janousek.vlada@seznam.cz",
        doklad = "260101126"
    ),
    makePayingCustomer(
        num = 99,
        jmeno = "Walltron s.r.o.",
        cena = "972,50 Kč",
        adresa = "Roháčova 1666/94, Praha 130 00",
        telefon = "601 388 589",
        email = "p.krautman@walltron.cz",
        dic = "CZ19180705",
        ico = "19180705",
        doklad = "260101075"
    ),
    makePayingCustomer(
        num = 100,
        jmeno = "Wilím Martin",
        cena = "2 000,00 Kč",
        adresa = "Volgogradská 109, Ostrava 30 700 30",
        telefon = "602 29 39 54",
        email = "wwwiking@seznam.cz",
        doklad = "260101086"
    ),
    makePayingCustomer(
        num = 101,
        jmeno = "Youcare s.r.o.",
        cena = "3 723,00 Kč",
        adresa = "Vojtěšská 211/6, Praha 110 00",
        telefon = "736 665 702 Pokorná Olga",
        email = "lilipokorna@centrum.cz",
        ico = "19462344",
        doklad = "260101152"
    ),
    makePayingCustomer(
        num = 102,
        jmeno = "ZAZZLE s.r.o.",
        cena = "2 712,00 Kč",
        adresa = "Švabinského 1700/4, Ostrava 702 00",
        telefon = "+420 792523787 Maciej Bis",
        email = "zazzle.sro@gmail.com",
        dic = "CZ17659876",
        ico = "17659876",
        doklad = "260101116"
    ),
    makePayingCustomer(
        num = 103,
        jmeno = "Zbigniew Zysek",
        cena = "2 990,00 Kč",
        adresa = "Koperníkova 1599 / 19, Český Těšín 737 01",
        telefon = "+420 702 049 809",
        email = "nadegiri@seznam.cz",
        doklad = "260101108"
    ),
    makePayingCustomer(
        num = 104,
        jmeno = "Zdenkovič Jan",
        cena = "2 541,50 Kč",
        adresa = "Svornosti 13, Havířov 736 01",
        telefon = "604 841 800, 734659505",
        email = "arna.zdenkovicova@seznam.cz",
        doklad = "260101103"
    )
)
