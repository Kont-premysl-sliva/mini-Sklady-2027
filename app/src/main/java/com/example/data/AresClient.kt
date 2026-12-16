package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AresSidloDto(
    val textovaAdresa: String? = null,
    val nazevUlice: String? = null,
    val nazevCastiObce: String? = null,
    val nazevObce: String? = null,
    val nazevMestskeCastiObvodu: String? = null,
    val cisloDomovni: Int? = null,
    val cisloOrientacni: Int? = null,
    val cisloOrientacniPismeno: String? = null,
    val psc: Int? = null
)

data class AresSeznamRegistraciDto(
    val stavZdrojeVr: String? = null,
    val stavZdrojeDph: String? = null,
    val stavZdrojeRzp: String? = null
)

data class AresApiResponseDto(
    val ico: String? = null,
    val obchodniJmeno: String? = null,
    val dic: String? = null,
    val pravniForma: String? = null,
    val datumVzniku: String? = null,
    val sidlo: AresSidloDto? = null,
    val seznamRegistraci: AresSeznamRegistraciDto? = null
)

/**
 * Výsledek dotazu na veřejné REST API registru ARES (Ministerstvo financí ČR).
 */
data class AresSubject(
    val ico: String,
    val obchodniJmeno: String,
    val sidloAdresa: String,
    val dic: String = "",
    val platceDph: Boolean = false,
    val pravniFormaKod: String = "",
    val datumVzniku: String = ""
)

object AresClient {
    private const val BASE_URL = "https://ares.gov.cz/ekonomicke-subjekty-v-be/rest/ekonomicke-subjekty/"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
    private val responseAdapter by lazy { moshi.adapter(AresApiResponseDto::class.java) }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Odstraní mezery/nečíselné znaky a doplní případné úvodní nuly na 8 číslic.
     * Vrací null, pokud vstup neobsahuje platných 1–8 číslic.
     */
    fun normalizeIco(raw: String?): String? {
        val digits = raw.orEmpty().replace(Regex("[^0-9]"), "")
        if (digits.isEmpty() || digits.length > 8) return null
        return digits.padStart(8, '0')
    }

    /**
     * Ověří formát a kontrolní součet (modulo 11) českého 8místného IČO.
     */
    fun isValidIcoChecksum(ico8: String): Boolean {
        if (!Regex("^\\d{8}$").matches(ico8)) return false
        var sum = 0
        for (i in 0 until 7) {
            sum += (ico8[i] - '0') * (8 - i)
        }
        val mod = sum % 11
        val expected = when (mod) {
            0 -> 1
            1 -> 0
            else -> 11 - mod
        }
        return (ico8[7] - '0') == expected
    }

    /**
     * Naparsuje JSON odpověď z ARES REST API v2 (`/ekonomicke-subjekty/{ico}`).
     */
    fun parseAresJson(rawJson: String, fallbackIco: String = ""): AresSubject {
        val dto = responseAdapter.fromJson(rawJson)
            ?: throw IllegalStateException("Prázdná odpověď registru ARES.")
        val ico = normalizeIco(dto.ico ?: fallbackIco) ?: fallbackIco
        val obchodniJmeno = dto.obchodniJmeno.orEmpty().trim().take(200)
        val dic = dto.dic.orEmpty().trim().take(30)
        val pravniForma = dto.pravniForma.orEmpty().trim()
        val datumVzniku = dto.datumVzniku.orEmpty().trim()

        val dphStatus = dto.seznamRegistraci?.stavZdrojeDph.orEmpty().trim()
        val platceDph = dic.isNotBlank() || dphStatus.equals("AKTIVNI", ignoreCase = true)

        val adresa = formatSidloAddress(dto.sidlo).take(300)

        return AresSubject(
            ico = ico,
            obchodniJmeno = obchodniJmeno,
            sidloAdresa = adresa,
            dic = dic,
            platceDph = platceDph,
            pravniFormaKod = pravniForma,
            datumVzniku = datumVzniku
        )
    }

    internal fun formatSidloAddress(sidlo: AresSidloDto?): String {
        if (sidlo == null) return ""
        val textova = sidlo.textovaAdresa.orEmpty().trim()
        if (textova.isNotEmpty()) return textova

        val ulice = sidlo.nazevUlice.orEmpty().trim()
        val castObce = sidlo.nazevCastiObce.orEmpty().trim()
        val obec = sidlo.nazevObce.orEmpty().trim()
        val mestskaCast = sidlo.nazevMestskeCastiObvodu.orEmpty().trim()
        val cisloDomovni = sidlo.cisloDomovni?.takeIf { it > 0 }?.toString().orEmpty()
        val cisloOrientacni = sidlo.cisloOrientacni?.takeIf { it > 0 }?.toString().orEmpty()
        val pismenoOrientacni = sidlo.cisloOrientacniPismeno.orEmpty().trim()
        val pscRaw = sidlo.psc?.toString()?.padStart(5, '0').orEmpty()
        val psc = if (pscRaw.length == 5) "${pscRaw.substring(0, 3)} ${pscRaw.substring(3)}" else pscRaw

        val streetBase = ulice.ifBlank { castObce.ifBlank { obec } }
        val houseNumber = buildString {
            if (cisloDomovni.isNotEmpty()) {
                append(cisloDomovni)
                if (cisloOrientacni.isNotEmpty()) {
                    append("/")
                    append(cisloOrientacni)
                    append(pismenoOrientacni)
                }
            }
        }
        val line1 = listOf(streetBase, houseNumber).filter { it.isNotBlank() }.joinToString(" ")
        val city = mestskaCast.ifBlank { obec }
        val line2 = listOf(psc, city).filter { it.isNotBlank() }.joinToString(" ")

        return listOfNotNull(
            line1.takeIf { it.isNotBlank() },
            castObce.takeIf { it.isNotBlank() && it != streetBase && it != city },
            line2.takeIf { it.isNotBlank() }
        ).joinToString(", ")
    }

    /**
     * Načte aktuální údaje firmy z registru ARES podle IČO.
     */
    suspend fun fetchSubjectByIco(rawIco: String): Result<AresSubject> = withContext(Dispatchers.IO) {
        val ico = normalizeIco(rawIco)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Zadejte platné 8místné IČO firmy.")
            )

        if (!isValidIcoChecksum(ico)) {
            return@withContext Result.failure(
                IllegalArgumentException("IČO $ico nemá platný kontrolní součet.")
            )
        }

        try {
            val request = Request.Builder()
                .url("$BASE_URL$ico")
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when {
                    response.isSuccessful && body.isNotBlank() -> {
                        val subject = parseAresJson(body, ico)
                        if (subject.obchodniJmeno.isBlank()) {
                            Result.failure(IllegalStateException("ARES nevrátil název subjektu pro IČO $ico."))
                        } else {
                            Result.success(subject)
                        }
                    }
                    response.code == 404 -> {
                        Result.failure(NoSuchElementException("Subjekt s IČO $ico nebyl v registru ARES nalezen."))
                    }
                    response.code == 400 -> {
                        Result.failure(IllegalArgumentException("Neplatný formát IČO ($ico)."))
                    }
                    else -> {
                        Result.failure(IllegalStateException("Registr ARES vrátil chybu HTTP ${response.code}."))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Nepodařilo se spojit s registrem ARES: ${e.localizedMessage ?: "zkontrolujte internet"}",
                    e
                )
            )
        }
    }
}
