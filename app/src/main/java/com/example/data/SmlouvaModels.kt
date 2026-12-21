package com.example.data

import androidx.annotation.Keep
import com.example.utils.RentalContractData
import com.example.utils.RentalContractTemplate
import com.example.utils.VopDocument
import com.example.utils.VopSection
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val DOC_ID_VZOR_SMLOUVY = "vzor_smlouvy"
const val DOC_ID_VZOR_VOP = "vzor_vop"
const val DOC_ID_PODPISY_PRONAJIMATELE = "podpisy_pronajimatele"

@Keep
@IgnoreExtraProperties
data class DokumentSablona(
    @DocumentId var id: String = "",
    val typ: String = "",
    val nazev: String = "",
    val obsahJson: String = "{}",
    val upraveno: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UlozenaSmlouva(
    @DocumentId var id: String = "",
    val cisloSmlouvy: String = "",
    val kojeId: String? = null,
    val kojeOznaceni: String = "",
    val kojeTyp: String = "",
    val rezervaceId: String? = null,
    val najemceJmeno: String = "",
    val najemceAdresa: String? = null,
    val najemceIco: String? = null,
    val najemceTelefon: String? = null,
    val najemceEmail: String? = null,
    val cipCislo: String? = null,
    val cipPocetKs: String? = null,
    val dobaNajmu: String = "",
    val cenaNajmu: String = "",
    val kauce: String = "5.000,- Kč",
    val datumPodpisu: String = "",
    val smsCode: String? = null,
    val includeLetterhead: Boolean = true,
    val attachVop: Boolean = false,
    val podepsano: Boolean = false,
    val podpisBase64: String? = null,
    val podpisPronajimateleBase64: String? = null,
    val podepsalZaPronajimatele: String? = null,
    val souhlasVop: Boolean = false,
    val podpisToken: String? = null,
    val podpisStav: String? = null,
    val stav: String = "Uložena",
    val poznamka: String? = null,
    val vzorSmlouvyJson: String? = null,
    val vzorVopJson: String? = null,
    val zakazkaId: String? = null,
    val odeslanoKdy: String? = null,
    val odeslanoKanal: String? = null,
    val odeslanoKam: String? = null,
    val podepsanoKdy: String? = null,
    val historieOdeslani: List<OdeslaniZaznam> = emptyList(),
    val datumVytvoreni: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toRentalContractData(): RentalContractData = RentalContractData(
        najemceJmeno = najemceJmeno,
        najemceAdresa = najemceAdresa.orEmpty(),
        najemceIco = najemceIco.orEmpty(),
        najemceTelefon = najemceTelefon.orEmpty(),
        najemceEmail = najemceEmail.orEmpty(),
        cipCislo = cipCislo.orEmpty(),
        cipPocetKs = cipPocetKs.orEmpty().ifBlank { "1" },
        velikostKontejneru = kojeTyp.ifBlank { "-" },
        dobaNajmu = dobaNajmu.ifBlank { "–" },
        oznaceniKontejneru = kojeOznaceni.ifBlank { "-" },
        cenaNajmu = cenaNajmu.ifBlank { "dle ceníku" },
        kauce = kauce.ifBlank { "5.000,- Kč" },
        datumPodpisu = datumPodpisu.ifBlank {
            SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(datumVytvoreni))
        },
        smsCode = smsCode.orEmpty()
    )

    companion object {
        fun generateContractNumber(kojeKod: String = "", nowMs: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault())
            val suffix = kojeKod.trim().replace(Regex("[^a-zA-Z0-9]"), "").take(8)
            return if (suffix.isNotEmpty()) "SML-${sdf.format(Date(nowMs))}-$suffix" else "SML-${sdf.format(Date(nowMs))}"
        }
    }
}

data class EditableContractTemplate(
    val headerTitle: String = RentalContractTemplate.HEADER_TITLE,
    val headerSubtitle: String = RentalContractTemplate.HEADER_SUBTITLE,
    val headerLaw: String = RentalContractTemplate.HEADER_LAW,
    val landlordLines: List<String> = RentalContractTemplate.LANDLORD_LINES,
    val article1Title: String = RentalContractTemplate.ARTICLE_1_TITLE,
    val article1P1: String = RentalContractTemplate.ARTICLE_1_P1,
    val article1P2Template: String = DEFAULT_ARTICLE_1_P2_TEMPLATE,
    val article2Title: String = RentalContractTemplate.ARTICLE_2_TITLE,
    val article2P1: String = RentalContractTemplate.ARTICLE_2_P1,
    val article2P2Template: String = DEFAULT_ARTICLE_2_P2_TEMPLATE,
    val article3Title: String = RentalContractTemplate.ARTICLE_3_TITLE,
    val article3Paragraphs: List<String> = RentalContractTemplate.ARTICLE_3_PARAGRAPHS.map { it.text },
    val article4Title: String = RentalContractTemplate.ARTICLE_4_TITLE,
    val article4Paragraphs: List<String> = RentalContractTemplate.ARTICLE_4_PARAGRAPHS.map { it.text },
    val article5Title: String = RentalContractTemplate.ARTICLE_5_TITLE,
    val article5Paragraphs: List<String> = RentalContractTemplate.ARTICLE_5_PARAGRAPHS.map { it.text },
    val article6Title: String = RentalContractTemplate.ARTICLE_6_TITLE,
    val article6Paragraphs: List<String> = RentalContractTemplate.ARTICLE_6_PARAGRAPHS.map { it.text }
) {
    fun renderArticle1P2(chipCount: String): String {
        val countDisplay = chipCount.trim().ifBlank { "…" }
        return if (article1P2Template.contains("{CIP_KS}")) {
            article1P2Template.replace("{CIP_KS}", countDisplay)
        } else {
            article1P2Template
        }
    }

    fun renderArticle2P2(kauce: String): String {
        val kauceDisplay = kauce.trim().ifBlank { "5.000,- Kč" }
        return if (article2P2Template.contains("{KAUCE}")) {
            article2P2Template.replace("{KAUCE}", kauceDisplay)
        } else {
            article2P2Template
        }
    }

    fun isCustomized(): Boolean = this != default()

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("headerTitle", headerTitle)
        obj.put("headerSubtitle", headerSubtitle)
        obj.put("headerLaw", headerLaw)
        obj.put("landlordLines", JSONArray(landlordLines))
        obj.put("article1Title", article1Title)
        obj.put("article1P1", article1P1)
        obj.put("article1P2Template", article1P2Template)
        obj.put("article2Title", article2Title)
        obj.put("article2P1", article2P1)
        obj.put("article2P2Template", article2P2Template)
        obj.put("article3Title", article3Title)
        obj.put("article3Paragraphs", JSONArray(article3Paragraphs))
        obj.put("article4Title", article4Title)
        obj.put("article4Paragraphs", JSONArray(article4Paragraphs))
        obj.put("article5Title", article5Title)
        obj.put("article5Paragraphs", JSONArray(article5Paragraphs))
        obj.put("article6Title", article6Title)
        obj.put("article6Paragraphs", JSONArray(article6Paragraphs))
        return obj.toString()
    }

    companion object {
        const val DEFAULT_ARTICLE_1_P2_TEMPLATE =
            "Nájemce potvrzuje, že předmět nájmu způsobilý řádného užívání dle této smlouvy mu byl pronajímatelem předán k užívání při uzavření této smlouvy, současně byl nájemci předán universální přístupový čip do areálu Minisklady, a to v počtu ks: {CIP_KS} ks"
        const val DEFAULT_ARTICLE_2_P2_TEMPLATE =
            "Smluvní strany sjednávají kauci následovně: Kauce – {KAUCE}"

        fun default(): EditableContractTemplate = EditableContractTemplate()

        private fun readStringList(obj: JSONObject, key: String, fallback: List<String>): List<String> {
            val arr = obj.optJSONArray(key) ?: return fallback
            if (arr.length() == 0) return fallback
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                out.add(arr.optString(i, ""))
            }
            return out
        }

        fun fromJson(json: String?): EditableContractTemplate {
            if (json.isNullOrBlank()) return default()
            return try {
                val obj = JSONObject(json)
                val def = default()
                EditableContractTemplate(
                    headerTitle = obj.optString("headerTitle", def.headerTitle).ifBlank { def.headerTitle },
                    headerSubtitle = obj.optString("headerSubtitle", def.headerSubtitle),
                    headerLaw = obj.optString("headerLaw", def.headerLaw),
                    landlordLines = readStringList(obj, "landlordLines", def.landlordLines),
                    article1Title = obj.optString("article1Title", def.article1Title).ifBlank { def.article1Title },
                    article1P1 = obj.optString("article1P1", def.article1P1),
                    article1P2Template = obj.optString("article1P2Template", def.article1P2Template),
                    article2Title = obj.optString("article2Title", def.article2Title).ifBlank { def.article2Title },
                    article2P1 = obj.optString("article2P1", def.article2P1),
                    article2P2Template = obj.optString("article2P2Template", def.article2P2Template),
                    article3Title = obj.optString("article3Title", def.article3Title).ifBlank { def.article3Title },
                    article3Paragraphs = readStringList(obj, "article3Paragraphs", def.article3Paragraphs),
                    article4Title = obj.optString("article4Title", def.article4Title).ifBlank { def.article4Title },
                    article4Paragraphs = readStringList(obj, "article4Paragraphs", def.article4Paragraphs),
                    article5Title = obj.optString("article5Title", def.article5Title).ifBlank { def.article5Title },
                    article5Paragraphs = readStringList(obj, "article5Paragraphs", def.article5Paragraphs),
                    article6Title = obj.optString("article6Title", def.article6Title).ifBlank { def.article6Title },
                    article6Paragraphs = readStringList(obj, "article6Paragraphs", def.article6Paragraphs)
                )
            } catch (_: Exception) {
                default()
            }
        }
    }
}

data class EditableVopTemplate(
    val title: String = VopDocument.TITLE,
    val subtitle: String = VopDocument.SUBTITLE,
    val website: String = VopDocument.WEBSITE,
    val effectiveDate: String = VopDocument.EFFECTIVE_DATE,
    val sections: List<VopSection> = VopDocument.SECTIONS
) {
    fun isCustomized(): Boolean = this != default()

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("title", title)
        obj.put("subtitle", subtitle)
        obj.put("website", website)
        obj.put("effectiveDate", effectiveDate)
        val secArr = JSONArray()
        sections.forEach { sec ->
            val sObj = JSONObject()
            sObj.put("id", sec.id)
            sObj.put("title", sec.title)
            sObj.put("paragraphs", JSONArray(sec.paragraphs))
            secArr.put(sObj)
        }
        obj.put("sections", secArr)
        return obj.toString()
    }

    companion object {
        fun default(): EditableVopTemplate = EditableVopTemplate()

        fun fromJson(json: String?): EditableVopTemplate {
            if (json.isNullOrBlank()) return default()
            return try {
                val obj = JSONObject(json)
                val def = default()
                val secArr = obj.optJSONArray("sections")
                val parsedSections = if (secArr != null && secArr.length() > 0) {
                    val list = mutableListOf<VopSection>()
                    for (i in 0 until secArr.length()) {
                        val sObj = secArr.optJSONObject(i) ?: continue
                        val id = sObj.optString("id", "vop_sec_${i + 1}").ifBlank { "vop_sec_${i + 1}" }
                        val title = sObj.optString("title", "").trim()
                        val pArr = sObj.optJSONArray("paragraphs")
                        val paragraphs = mutableListOf<String>()
                        if (pArr != null) {
                            for (j in 0 until pArr.length()) {
                                val p = pArr.optString(j, "").trim()
                                if (p.isNotEmpty()) paragraphs.add(p)
                            }
                        }
                        if (title.isNotEmpty() || paragraphs.isNotEmpty()) {
                            list.add(VopSection(id = id, title = title, paragraphs = paragraphs))
                        }
                    }
                    if (list.isNotEmpty()) list else def.sections
                } else {
                    def.sections
                }
                EditableVopTemplate(
                    title = obj.optString("title", def.title).ifBlank { def.title },
                    subtitle = obj.optString("subtitle", def.subtitle).ifBlank { def.subtitle },
                    website = obj.optString("website", def.website).ifBlank { def.website },
                    effectiveDate = obj.optString("effectiveDate", def.effectiveDate).ifBlank { def.effectiveDate },
                    sections = parsedSections
                )
            } catch (_: Exception) {
                default()
            }
        }
    }
}

data class PodpisPronajimateleProfil(
    val id: String = "",
    val jmeno: String = "",
    val role: String = "",
    val podpisBase64: String = ""
) {
    val hasSignature: Boolean get() = podpisBase64.startsWith("data:image/png;base64,") && podpisBase64.length > 64
    val displayLabel: String get() = if (role.isNotBlank()) "$jmeno ($role)" else jmeno
}

data class PodpisyPronajimateleCatalog(
    val selectedSignerId: String = "premysl",
    val signers: List<PodpisPronajimateleProfil> = defaultSigners()
) {
    fun activeSigner(): PodpisPronajimateleProfil? =
        signers.firstOrNull { it.id == selectedSignerId } ?: signers.firstOrNull()

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("selectedSignerId", selectedSignerId)
        val arr = JSONArray()
        signers.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("jmeno", s.jmeno)
                put("role", s.role)
                put("podpisBase64", s.podpisBase64)
            })
        }
        obj.put("signers", arr)
        return obj.toString()
    }

    companion object {
        fun defaultSigners(): List<PodpisPronajimateleProfil> = listOf(
            PodpisPronajimateleProfil(id = "premysl", jmeno = "Přemysl Slíva", role = "Jednatel", podpisBase64 = ""),
            PodpisPronajimateleProfil(id = "vojta", jmeno = "Vojta", role = "Správce depa", podpisBase64 = "")
        )

        fun default(): PodpisyPronajimateleCatalog = PodpisyPronajimateleCatalog()

        fun fromJson(json: String?): PodpisyPronajimateleCatalog {
            if (json.isNullOrBlank()) return default()
            return try {
                val obj = JSONObject(json)
                val selected = obj.optString("selectedSignerId", "premysl").ifBlank { "premysl" }
                val arr = obj.optJSONArray("signers")
                val parsed = mutableListOf<PodpisPronajimateleProfil>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "").trim()
                        val jmeno = o.optString("jmeno", "").trim()
                        if (id.isNotEmpty() && jmeno.isNotEmpty()) {
                            parsed.add(
                                PodpisPronajimateleProfil(
                                    id = id,
                                    jmeno = jmeno,
                                    role = o.optString("role", "").trim(),
                                    podpisBase64 = o.optString("podpisBase64", "").trim()
                                )
                            )
                        }
                    }
                }
                val finalSigners = if (parsed.isNotEmpty()) parsed else defaultSigners()
                PodpisyPronajimateleCatalog(
                    selectedSignerId = if (finalSigners.any { it.id == selected }) selected else finalSigners.first().id,
                    signers = finalSigners
                )
            } catch (_: Exception) {
                default()
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PodpisovaZadost(
    @DocumentId var id: String = "",
    val ownerId: String = "",
    val smlouvaId: String? = null,
    val zakazkaId: String? = null,
    val cisloSmlouvy: String = "",
    val kojeOznaceni: String = "",
    val kojeTyp: String = "",
    val najemceJmeno: String = "",
    val najemceAdresa: String? = null,
    val najemceIco: String? = null,
    val najemceTelefon: String? = null,
    val najemceEmail: String? = null,
    val cipCislo: String? = null,
    val cipPocetKs: String? = null,
    val dobaNajmu: String = "",
    val cenaNajmu: String = "",
    val kauce: String = "5.000,- Kč",
    val datumPodpisu: String = "",
    val attachVop: Boolean = true,
    val includeLetterhead: Boolean = true,
    val vzorSmlouvyJson: String? = null,
    val vzorVopJson: String? = null,
    val podpisPronajimateleBase64: String? = null,
    val podepsalZaPronajimatele: String? = null,
    val stav: String = "ceka",
    val souhlasVop: Boolean = false,
    val podpisNajemceBase64: String? = null,
    val podepsalJmeno: String? = null,
    val podepsanoKdy: String? = null,
    val platnostDoMs: Long = System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
