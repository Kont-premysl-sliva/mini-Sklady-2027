package com.example.data

const val DEFAULT_SKLAD_ID = "sklad_1"
const val DEFAULT_SKLAD_NAME = "Minisklady – Hlavní areál"

/**
 * Kóje se již nezapisují napevno do zdrojového kódu — veškerá data kójí
 * jsou uložena výhradně v soukromé Firebase Cloud Firestore databázi
 * chráněné přihlášením Google účtem (`users/{uid}/koje`).
 */
val AREAL_KOJE_CATALOG: List<Koje> = emptyList()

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
