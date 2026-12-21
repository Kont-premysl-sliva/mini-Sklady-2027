package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.google.android.gms.tasks.Task
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class MiniskladyRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseManager.getFirestore(context)
) {
    private val auth = Firebase.auth
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Uživatel musí být přihlášen přes Google pro přístup do Firestore.")
        }
        return uid
    }

    private fun sanitizeDocId(rawId: String, prefix: String): String {
        val cleaned = rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isNotBlank() && cleaned != "-1" && cleaned != "new" && validIdRegex.matches(cleaned)) {
            cleaned
        } else {
            "${prefix}_${System.currentTimeMillis()}"
        }
    }

    private fun userCollection(uid: String, name: String): CollectionReference {
        return db.collection("users").document(uid).collection(name)
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    val vsechnySklady: Flow<List<Sklad>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/sklady"
        emitAll(
            userCollection(uid, "sklady")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseSkladFromDoc(doc) }.getOrNull()
                    }.sortedBy { it.oznaceni }
                    saveSkladyCache(list)
                    FirebaseManager.updateAgendaStatus("sklady", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("sklady", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení skladů")
                    }
                    throw error
                }
        )
    }

    val vsechnyKoje: Flow<List<Koje>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/koje"
        emitAll(
            userCollection(uid, "koje")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseKojeFromDoc(doc) }.getOrNull()
                    }.sortedWith(
                        compareBy<Koje>({ it.kod.trim().toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni })
                    )
                    saveKojeCache(list)
                    FirebaseManager.updateAgendaStatus("koje", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("koje", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení kójí")
                    }
                    throw error
                }
        )
    }

    val vsechnyRezervace: Flow<List<Rezervace>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/rezervace"
        emitAll(
            userCollection(uid, "rezervace")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseRezervaceFromDoc(doc) }.getOrNull()
                    }.sortedByDescending { it.datumVytvoreni }
                    saveRezervaceCache(list)
                    FirebaseManager.updateAgendaStatus("rezervace", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("rezervace", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení zákazníků")
                    }
                    throw error
                }
        )
    }

    val vsechnyUdalosti: Flow<List<Udalost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/udalosti"
        emitAll(
            userCollection(uid, "udalosti")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseUdalostFromDoc(doc) }.getOrNull()
                    }.sortedByDescending { it.datumCas }
                    FirebaseManager.updateAgendaStatus("udalosti", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("udalosti", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení událostí")
                    }
                    throw error
                }
        )
    }

    val vsechnyDokumenty: Flow<List<DokumentSablona>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/dokumenty"
        emitAll(
            userCollection(uid, "dokumenty")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseDokumentFromDoc(doc) }.getOrNull()
                    }
                    FirebaseManager.updateAgendaStatus("dokumenty", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("dokumenty", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení šablon/VOP")
                    }
                    throw error
                }
        )
    }

    val vsechnyUlozeneSmlouvy: Flow<List<UlozenaSmlouva>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/smlouvy"
        emitAll(
            userCollection(uid, "smlouvy")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseUlozenaSmlouvaFromDoc(doc) }.getOrNull()
                    }.sortedByDescending { it.datumVytvoreni }
                    saveSmlouvyCache(list)
                    FirebaseManager.updateAgendaStatus("smlouvy", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("smlouvy", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení smluv")
                    }
                    throw error
                }
        )
    }

    val vsechnyZakazky: Flow<List<Zakazka>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/zakazky"
        emitAll(
            userCollection(uid, "zakazky")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching { parseZakazkaFromDoc(doc) }.getOrNull()
                    }.sortedByDescending { it.datumVytvoreni }
                    saveZakazkyCache(list)
                    FirebaseManager.updateAgendaStatus("zakazky", ok = true, count = list.size)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateAgendaStatus("zakazky", ok = false, errorMsg = ex.localizedMessage ?: "Chyba čtení zakázek")
                    }
                    throw error
                }
        )
    }

    val vsechnyPodpisoveZadosti: Flow<List<PodpisovaZadost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "podpisove_zadosti"
        emitAll(
            db.collection("podpisove_zadosti")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching { parsePodpisovaZadostFromDoc(doc) }.getOrNull()
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun getKoje(id: String): Flow<Koje?> = vsechnyKoje.map { list -> list.find { it.id == id } }

    fun getSklad(id: String): Flow<Sklad?> = vsechnySklady.map { list -> list.find { it.id == id } }

    // --- Payload builders (strict 1:1 parity with firestore.rules, NO "id", strip null optional keys) ---

    private fun skladCreatePayload(sklad: Sklad): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "oznaceni" to sklad.oznaceni.trim().ifBlank { "Sklad" }.take(200),
            "barva" to sklad.barva.trim().ifBlank { "#B71C1C" }.take(32),
            "popis" to sklad.popis.trim().take(2000),
            "obrazekUri" to sklad.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun skladUpdatePayload(sklad: Sklad): Map<String, Any?> {
        return mapOf(
            "oznaceni" to sklad.oznaceni.trim().ifBlank { "Sklad" }.take(200),
            "barva" to sklad.barva.trim().ifBlank { "#B71C1C" }.take(32),
            "popis" to sklad.popis.trim().take(2000),
            "obrazekUri" to (sklad.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 }),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun serializeNajemci(list: List<NajemceZaznam>): List<Map<String, String>> {
        return list.take(100).mapNotNull { n ->
            val nazev = n.nazev.trim().take(200)
            val predano = n.predano.trim().take(50)
            val vraceno = n.vraceno.trim().take(50)
            val kontejner = n.kontejner.trim().take(150)
            val zakazka = n.zakazka.trim().take(60)
            if (nazev.isEmpty() && predano.isEmpty() && vraceno.isEmpty() && kontejner.isEmpty() && zakazka.isEmpty()) {
                null
            } else {
                mapOf(
                    "nazev" to nazev,
                    "predano" to predano,
                    "vraceno" to vraceno,
                    "kontejner" to kontejner,
                    "zakazka" to zakazka
                )
            }
        }
    }

    private fun isValidPersistedPhoto(raw: String): Boolean {
        if (raw.isEmpty() || raw.length > 165_000) return false
        if (raw.startsWith("file://") || raw.startsWith("content://")) return false
        if (raw.startsWith("data:image", ignoreCase = true)) {
            val commaIdx = raw.indexOf(',')
            return commaIdx > 0 && raw.length - commaIdx > 48
        }
        return raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)
    }

    private fun serializeFotografie(list: List<String>, fallbackSingle: String?): List<String> {
        val cleaned = list
            .map { it.trim() }
            .filter { isValidPersistedPhoto(it) }
            .take(4)
        if (cleaned.isNotEmpty()) return cleaned
        val single = fallbackSingle?.trim().orEmpty()
        return if (isValidPersistedPhoto(single)) {
            listOf(single)
        } else {
            emptyList()
        }
    }

    /**
     * Awaits Firestore server acknowledgement up to [timeoutMs].
     * - Returns `true` if server confirmed the write within [timeoutMs].
     * - Returns `false` if the device is offline / slow (write is already persisted in Firestore's local offline queue and will sync automatically).
     * - Rethrows immediately if Firestore rejects the write (e.g., PERMISSION_DENIED, INVALID_ARGUMENT, NOT_FOUND).
     */
    private suspend fun awaitWriteWithOfflineFallback(task: Task<Void>, timeoutMs: Long = 12_000L): Boolean {
        val confirmed = withTimeoutOrNull(timeoutMs) {
            task.await()
            true
        }
        return confirmed == true
    }

    private fun kojeCreatePayload(koje: Koje): Map<String, Any> {
        val stav = koje.stav.trim().ifBlank { "Volná" }.take(50)
        val fotos = serializeFotografie(koje.fotografie, koje.obrazekUri)
        val primaryFoto = fotos.firstOrNull() ?: koje.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 }
        val raw = mutableMapOf<String, Any?>(
            "znaceni" to koje.znaceni.trim().ifBlank { "Kóje" }.take(100),
            "kod" to koje.kod.trim().take(100),
            "typ" to koje.typ.trim().ifBlank { "M" }.take(50),
            "popis" to koje.popis.trim().take(2000),
            "stav" to stav,
            "obsazeno" to (koje.obsazeno || stav.equals("Obsazeno", ignoreCase = true)),
            "najemceJmeno" to koje.najemceJmeno?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "najemceKontakt" to koje.najemceKontakt?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "najemci" to serializeNajemci(koje.najemci),
            "fotografie" to fotos,
            "obrazekUri" to primaryFoto,
            "skladId" to koje.skladId.trim().take(128),
            "mapaX" to koje.mapaX?.coerceIn(0, 20000),
            "mapaY" to koje.mapaY?.coerceIn(0, 20000),
            "mapaSirka" to koje.mapaSirka?.coerceIn(50, 5000),
            "mapaVyska" to koje.mapaVyska?.coerceIn(50, 5000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun kojeUpdatePayload(koje: Koje): Map<String, Any?> {
        val stav = koje.stav.trim().ifBlank { "Volná" }.take(50)
        val fotos = serializeFotografie(koje.fotografie, koje.obrazekUri)
        val primaryFoto = fotos.firstOrNull() ?: koje.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 }
        return mapOf(
            "znaceni" to koje.znaceni.trim().ifBlank { "Kóje" }.take(100),
            "kod" to koje.kod.trim().take(100),
            "typ" to koje.typ.trim().ifBlank { "M" }.take(50),
            "popis" to koje.popis.trim().take(2000),
            "stav" to stav,
            "obsazeno" to (koje.obsazeno || stav.equals("Obsazeno", ignoreCase = true)),
            "najemceJmeno" to koje.najemceJmeno?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "najemceKontakt" to koje.najemceKontakt?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "najemci" to serializeNajemci(koje.najemci),
            "fotografie" to fotos,
            "obrazekUri" to primaryFoto,
            "skladId" to koje.skladId.trim().take(128),
            "mapaX" to koje.mapaX?.coerceIn(0, 20000),
            "mapaY" to koje.mapaY?.coerceIn(0, 20000),
            "mapaSirka" to koje.mapaSirka?.coerceIn(50, 5000),
            "mapaVyska" to koje.mapaVyska?.coerceIn(50, 5000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun rezervaceCreatePayload(rezervace: Rezervace): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "jmeno" to rezervace.jmeno.trim().ifBlank { "Zákazník" }.take(200),
            "adresa" to rezervace.adresa.trim().take(300),
            "ico" to rezervace.ico.trim().take(20),
            "dic" to rezervace.dic.trim().take(30),
            "email" to rezervace.email.trim().take(200),
            "telefon" to rezervace.telefon.trim().take(100),
            "pozadovanyTyp" to rezervace.pozadovanyTyp.trim().take(50),
            "delkaNajmu" to rezervace.delkaNajmu.trim().take(100),
            "cena" to rezervace.cena.trim().take(200),
            "zprava" to rezervace.zprava.trim().take(4000),
            "datumZahajeni" to rezervace.datumZahajeni,
            "ukonceniPronajmu" to rezervace.ukonceniPronajmu,
            "datumSchuzky" to rezervace.datumSchuzky,
            "op" to rezervace.op.trim().take(100),
            "platceDph" to rezervace.platceDph,
            "smlouvaOdeslana" to rezervace.smlouvaOdeslana,
            "stav" to rezervace.stav.trim().ifBlank { "Nová" }.take(50),
            "datumVytvoreni" to rezervace.datumVytvoreni,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun rezervaceUpdatePayload(rezervace: Rezervace): Map<String, Any?> {
        return mapOf(
            "jmeno" to rezervace.jmeno.trim().ifBlank { "Zákazník" }.take(200),
            "adresa" to rezervace.adresa.trim().take(300),
            "ico" to rezervace.ico.trim().take(20),
            "dic" to rezervace.dic.trim().take(30),
            "email" to rezervace.email.trim().take(200),
            "telefon" to rezervace.telefon.trim().take(100),
            "pozadovanyTyp" to rezervace.pozadovanyTyp.trim().take(50),
            "delkaNajmu" to rezervace.delkaNajmu.trim().take(100),
            "cena" to rezervace.cena.trim().take(200),
            "zprava" to rezervace.zprava.trim().take(4000),
            "datumZahajeni" to rezervace.datumZahajeni,
            "ukonceniPronajmu" to rezervace.ukonceniPronajmu,
            "datumSchuzky" to rezervace.datumSchuzky,
            "op" to rezervace.op.trim().take(100),
            "platceDph" to rezervace.platceDph,
            "smlouvaOdeslana" to rezervace.smlouvaOdeslana,
            "stav" to rezervace.stav.trim().ifBlank { "Nová" }.take(50),
            "datumVytvoreni" to rezervace.datumVytvoreni,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    // --- CRUD Mutations (Crash-safe Result<Unit>, preserves immutable createdAt) ---

    suspend fun insertKoje(koje: Koje, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/koje"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(koje.id, "koje")
            val docRef = userCollection(uid, "koje").document(docId)
            path = docRef.path
            awaitWriteWithOfflineFallback(docRef.set(kojeCreatePayload(koje)))
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(5_000L) {
                    zaznamenejUdalost("Vložení", "Přidána kóje ${koje.znaceni}", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun updateKoje(koje: Koje, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/koje/${koje.id}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(koje.id, "koje")
            val docRef = userCollection(uid, "koje").document(docId)
            path = docRef.path
            try {
                awaitWriteWithOfflineFallback(docRef.update(kojeUpdatePayload(koje)))
            } catch (updErr: FirebaseFirestoreException) {
                if (updErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    awaitWriteWithOfflineFallback(docRef.set(kojeCreatePayload(koje)))
                } else {
                    throw updErr
                }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(5_000L) {
                    zaznamenejUdalost("Úprava", "Upravena kóje ${koje.znaceni}", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Immediately persists only the photo fields (`fotografie`, `obrazekUri`, `updatedAt`)
     * for an existing Koje document without overwriting any unsaved text fields.
     * Returns `Result.success(true)` when confirmed by server, or `Result.success(false)` when queued offline.
     */
    suspend fun updateKojePhotos(
        kojeId: String,
        znaceni: String,
        fotografie: List<String>,
        fallbackKoje: Koje?,
        uzivatel: String
    ): Result<Boolean> {
        var path = "users/unauthenticated/koje/$kojeId"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(kojeId, "koje")
            val docRef = userCollection(uid, "koje").document(docId)
            path = docRef.path
            val fotos = serializeFotografie(fotografie, fotografie.firstOrNull())
            val primaryFoto = fotos.firstOrNull()
            val payload = mapOf<String, Any?>(
                "fotografie" to fotos,
                "obrazekUri" to primaryFoto,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val syncedNow = try {
                awaitWriteWithOfflineFallback(docRef.update(payload))
            } catch (updErr: FirebaseFirestoreException) {
                if (updErr.code == FirebaseFirestoreException.Code.NOT_FOUND && fallbackKoje != null) {
                    val merged = fallbackKoje.copy(
                        id = docId,
                        fotografie = fotos,
                        obrazekUri = primaryFoto
                    )
                    awaitWriteWithOfflineFallback(docRef.set(kojeCreatePayload(merged)))
                } else {
                    throw updErr
                }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost(
                        "Fotografie",
                        "Aktualizovány fotografie kóje ${znaceni.ifBlank { docId }} (${fotos.size}×)",
                        uzivatel
                    )
                }
            }
            Result.success(syncedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteKoje(koje: Koje, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/koje/${koje.id}"
        return try {
            val uid = requireUserId()
            if (koje.id.isBlank()) return Result.success(Unit)
            val docId = sanitizeDocId(koje.id, "koje")
            val docRef = userCollection(uid, "koje").document(docId)
            path = docRef.path
            docRef.delete().await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Smazání", "Smazána kóje ${koje.znaceni}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun insertSklad(sklad: Sklad, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/sklady"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(sklad.id, "sklad")
            val docRef = userCollection(uid, "sklady").document(docId)
            path = docRef.path
            docRef.set(skladCreatePayload(sklad)).await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Vložení", "Přidán sklad ${sklad.oznaceni}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun updateSklad(sklad: Sklad, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/sklady/${sklad.id}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(sklad.id, "sklad")
            val docRef = userCollection(uid, "sklady").document(docId)
            path = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(skladUpdatePayload(sklad)).await()
            } else {
                docRef.set(skladCreatePayload(sklad)).await()
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Úprava", "Upraven sklad ${sklad.oznaceni}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteSklad(sklad: Sklad, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/sklady/${sklad.id}"
        return try {
            val uid = requireUserId()
            if (sklad.id.isBlank()) return Result.success(Unit)
            val docId = sanitizeDocId(sklad.id, "sklad")
            val docRef = userCollection(uid, "sklady").document(docId)
            path = docRef.path
            docRef.delete().await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Smazání", "Smazán sklad ${sklad.oznaceni}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun insertRezervace(rezervace: Rezervace, uzivatel: String = "Správce"): Result<Unit> {
        var path = "users/unauthenticated/rezervace"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(rezervace.id, "rez")
            val docRef = userCollection(uid, "rezervace").document(docId)
            path = docRef.path
            docRef.set(rezervaceCreatePayload(rezervace)).await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Vložení", "Přidána rezervace pro ${rezervace.jmeno}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun updateRezervace(rezervace: Rezervace, uzivatel: String = "Správce"): Result<Unit> {
        var path = "users/unauthenticated/rezervace/${rezervace.id}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(rezervace.id, "rez")
            val docRef = userCollection(uid, "rezervace").document(docId)
            path = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(rezervaceUpdatePayload(rezervace)).await()
            } else {
                docRef.set(rezervaceCreatePayload(rezervace)).await()
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Úprava", "Upravena rezervace pro ${rezervace.jmeno} (Stav: ${rezervace.stav})", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteRezervace(rezervace: Rezervace, uzivatel: String = "Správce"): Result<Unit> {
        var path = "users/unauthenticated/rezervace/${rezervace.id}"
        return try {
            val uid = requireUserId()
            if (rezervace.id.isBlank()) return Result.success(Unit)
            val docId = sanitizeDocId(rezervace.id, "rez")
            val docRef = userCollection(uid, "rezervace").document(docId)
            path = docRef.path
            docRef.delete().await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Smazání", "Smazána rezervace pro ${rezervace.jmeno}", uzivatel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun zaznamenejUdalost(typZmeny: String, popis: String, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/udalosti"
        return try {
            val uid = requireUserId()
            val docId = "ud_${System.currentTimeMillis()}"
            val docRef = userCollection(uid, "udalosti").document(docId)
            path = docRef.path
            val payload = mapOf(
                "uzivatel" to uzivatel.trim().ifBlank { "Správce" }.take(200),
                "typZmeny" to typZmeny.trim().ifBlank { "Změna" }.take(100),
                "popis" to popis.trim().ifBlank { "Provedena akce" }.take(2000),
                "datumCas" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Editable Templates (dokumenty) & Saved Contracts (smlouvy) ---

    private fun dokumentCreatePayload(docId: String, nazev: String, obsahJson: String, upraveno: Boolean): Map<String, Any> =
        mapOf(
            "typ" to docId.trim().take(50),
            "nazev" to nazev.trim().ifBlank { "Šablona" }.take(200),
            "obsahJson" to obsahJson.take(500_000),
            "upraveno" to upraveno,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

    private fun dokumentUpdatePayload(docId: String, nazev: String, obsahJson: String, upraveno: Boolean): Map<String, Any> =
        mapOf(
            "typ" to docId.trim().take(50),
            "nazev" to nazev.trim().ifBlank { "Šablona" }.take(200),
            "obsahJson" to obsahJson.take(500_000),
            "upraveno" to upraveno,
            "updatedAt" to FieldValue.serverTimestamp()
        )

    suspend fun saveDokumentSablona(
        docId: String,
        nazev: String,
        obsahJson: String,
        upraveno: Boolean,
        uzivatel: String
    ): Result<Unit> {
        var path = "users/unauthenticated/dokumenty/$docId"
        return try {
            val uid = requireUserId()
            val cleanId = sanitizeDocId(docId, "doc")
            val docRef = userCollection(uid, "dokumenty").document(cleanId)
            path = docRef.path
            try {
                awaitWriteWithOfflineFallback(docRef.update(dokumentUpdatePayload(cleanId, nazev, obsahJson, upraveno)))
            } catch (updErr: FirebaseFirestoreException) {
                if (updErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    awaitWriteWithOfflineFallback(docRef.set(dokumentCreatePayload(cleanId, nazev, obsahJson, upraveno)))
                } else {
                    throw updErr
                }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost("Šablona", "Uložen upravený dokument: $nazev", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteDokumentSablona(docId: String, nazev: String, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/dokumenty/$docId"
        return try {
            val uid = requireUserId()
            val cleanId = sanitizeDocId(docId, "doc")
            val docRef = userCollection(uid, "dokumenty").document(cleanId)
            path = docRef.path
            awaitWriteWithOfflineFallback(docRef.delete())
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost("Šablona", "Obnoven výchozí oficiální vzor: $nazev", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    private fun serializeOdeslani(list: List<OdeslaniZaznam>): List<Map<String, Any>> {
        return list.take(100).map { o ->
            mapOf(
                "datumCas" to o.datumCas.trim().take(80),
                "kanal" to o.kanal.trim().ifBlank { "E-mail" }.take(50),
                "prijemce" to o.prijemce.trim().take(200),
                "prilozenyVop" to o.prilozenyVop,
                "poznamka" to o.poznamka.trim().take(500)
            )
        }
    }

    private fun serializePolozky(list: List<ZakazkaPolozka>): List<Map<String, Any>> {
        return list.take(50).map { p ->
            mapOf(
                "kojeId" to p.kojeId.trim().take(128),
                "popis" to p.popis.trim().take(200),
                "pocet" to p.pocet,
                "jednotka" to p.jednotka.trim().ifBlank { "ks" }.take(30),
                "jednotkovaCena" to p.jednotkovaCena,
                "dph" to p.dph.coerceIn(0, 100),
                "sleva" to p.sleva.coerceIn(0.0, 100.0),
                "komentar" to p.komentar.trim().take(300),
                "stav" to p.stav.trim().ifBlank { "Předán" }.take(50),
                "datumPredani" to p.datumPredani.trim().take(50),
                "datumVraceni" to p.datumVraceni.trim().take(50),
                "predkontace" to p.predkontace.trim().ifBlank { "minisklady" }.take(80)
            )
        }
    }

    private fun serializeFakturace(list: List<ZakazkaFakturace>): List<Map<String, String>> {
        return list.take(200).map { f ->
            mapOf(
                "datum" to f.datum.trim().take(60),
                "obdobi" to f.obdobi.trim().take(80),
                "castka" to f.castka.trim().take(60),
                "poznamka" to f.poznamka.trim().take(200)
            )
        }
    }

    private fun serializeVyklizeniPriloha(ref: VyklizeniPrilohaRef): Map<String, Any> {
        val cleanThumb = ref.nahledBase64.trim().takeIf { it.length <= 45_000 } ?: ""
        return mapOf(
            "id" to ref.id.trim().take(100),
            "nazev" to ref.nazev.trim().take(260),
            "mimeType" to ref.mimeType.trim().take(120),
            "velikost" to ref.velikost.coerceAtLeast(0L),
            "chunkCount" to ref.chunkCount.coerceIn(0, 36),
            "nahledBase64" to cleanThumb,
            "pridanoKdy" to ref.pridanoKdy.trim().take(80)
        )
    }

    private fun serializeVyklizeni(raw: ZakazkaVyklizeni): Map<String, Any> {
        val v = raw.normalized()
        return mapOf(
            "datumVyklizeni" to v.datumVyklizeni,
            "pritomni" to v.pritomni,
            "pritomniTelefony" to v.pritomniTelefony,
            "fotografie" to v.fotografie.map { serializeVyklizeniPriloha(it) },
            "videa" to v.videa.map { serializeVyklizeniPriloha(it) },
            "dokumentyPdf" to v.dokumentyPdf.map { serializeVyklizeniPriloha(it) },
            "poznamka" to v.poznamka
        )
    }

    private fun smlouvaCreatePayload(s: UlozenaSmlouva): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "cisloSmlouvy" to s.cisloSmlouvy.trim().ifBlank { UlozenaSmlouva.generateContractNumber() }.take(100),
            "kojeId" to s.kojeId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "kojeOznaceni" to s.kojeOznaceni.trim().take(120),
            "kojeTyp" to s.kojeTyp.trim().take(50),
            "rezervaceId" to s.rezervaceId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "zakazkaId" to s.zakazkaId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "najemceJmeno" to s.najemceJmeno.trim().ifBlank { "Nájemce" }.take(200),
            "najemceAdresa" to s.najemceAdresa?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "najemceIco" to s.najemceIco?.trim()?.takeIf { it.isNotBlank() }?.take(30),
            "najemceTelefon" to s.najemceTelefon?.trim()?.takeIf { it.isNotBlank() }?.take(100),
            "najemceEmail" to s.najemceEmail?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "cipCislo" to s.cipCislo?.trim()?.takeIf { it.isNotBlank() }?.take(100),
            "cipPocetKs" to s.cipPocetKs?.trim()?.takeIf { it.isNotBlank() }?.take(50),
            "dobaNajmu" to s.dobaNajmu.trim().take(200),
            "cenaNajmu" to s.cenaNajmu.trim().take(200),
            "kauce" to s.kauce.trim().ifBlank { "5.000,- Kč" }.take(100),
            "datumPodpisu" to s.datumPodpisu.trim().take(50),
            "smsCode" to s.smsCode?.trim()?.takeIf { it.isNotBlank() }?.take(50),
            "includeLetterhead" to s.includeLetterhead,
            "attachVop" to s.attachVop,
            "podepsano" to s.podepsano,
            "podpisBase64" to s.podpisBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 },
            "podpisPronajimateleBase64" to s.podpisPronajimateleBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 },
            "podepsalZaPronajimatele" to s.podepsalZaPronajimatele?.trim()?.takeIf { it.isNotBlank() }?.take(120),
            "souhlasVop" to s.souhlasVop,
            "podpisToken" to s.podpisToken?.trim()?.takeIf { it.isNotBlank() }?.take(80),
            "podpisStav" to s.podpisStav?.trim()?.takeIf { it.isNotBlank() }?.take(40),
            "stav" to s.stav.trim().ifBlank { "Uložena" }.take(50),
            "poznamka" to s.poznamka?.trim()?.takeIf { it.isNotBlank() }?.take(2000),
            "vzorSmlouvyJson" to s.vzorSmlouvyJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
            "vzorVopJson" to s.vzorVopJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
            "odeslanoKdy" to s.odeslanoKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
            "odeslanoKanal" to s.odeslanoKanal?.trim()?.takeIf { it.isNotBlank() }?.take(50),
            "odeslanoKam" to s.odeslanoKam?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            "podepsanoKdy" to s.podepsanoKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
            "historieOdeslani" to serializeOdeslani(s.historieOdeslani),
            "datumVytvoreni" to s.datumVytvoreni,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun smlouvaUpdatePayload(s: UlozenaSmlouva): Map<String, Any?> = mapOf(
        "cisloSmlouvy" to s.cisloSmlouvy.trim().ifBlank { UlozenaSmlouva.generateContractNumber() }.take(100),
        "kojeId" to s.kojeId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "kojeOznaceni" to s.kojeOznaceni.trim().take(120),
        "kojeTyp" to s.kojeTyp.trim().take(50),
        "rezervaceId" to s.rezervaceId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "zakazkaId" to s.zakazkaId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "najemceJmeno" to s.najemceJmeno.trim().ifBlank { "Nájemce" }.take(200),
        "najemceAdresa" to s.najemceAdresa?.trim()?.takeIf { it.isNotBlank() }?.take(300),
        "najemceIco" to s.najemceIco?.trim()?.takeIf { it.isNotBlank() }?.take(30),
        "najemceTelefon" to s.najemceTelefon?.trim()?.takeIf { it.isNotBlank() }?.take(100),
        "najemceEmail" to s.najemceEmail?.trim()?.takeIf { it.isNotBlank() }?.take(200),
        "cipCislo" to s.cipCislo?.trim()?.takeIf { it.isNotBlank() }?.take(100),
        "cipPocetKs" to s.cipPocetKs?.trim()?.takeIf { it.isNotBlank() }?.take(50),
        "dobaNajmu" to s.dobaNajmu.trim().take(200),
        "cenaNajmu" to s.cenaNajmu.trim().take(200),
        "kauce" to s.kauce.trim().ifBlank { "5.000,- Kč" }.take(100),
        "datumPodpisu" to s.datumPodpisu.trim().take(50),
        "smsCode" to s.smsCode?.trim()?.takeIf { it.isNotBlank() }?.take(50),
        "includeLetterhead" to s.includeLetterhead,
        "attachVop" to s.attachVop,
        "podepsano" to s.podepsano,
        "podpisBase64" to s.podpisBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 },
        "podpisPronajimateleBase64" to s.podpisPronajimateleBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 },
        "podepsalZaPronajimatele" to s.podepsalZaPronajimatele?.trim()?.takeIf { it.isNotBlank() }?.take(120),
        "souhlasVop" to s.souhlasVop,
        "podpisToken" to s.podpisToken?.trim()?.takeIf { it.isNotBlank() }?.take(80),
        "podpisStav" to s.podpisStav?.trim()?.takeIf { it.isNotBlank() }?.take(40),
        "stav" to s.stav.trim().ifBlank { "Uložena" }.take(50),
        "poznamka" to s.poznamka?.trim()?.takeIf { it.isNotBlank() }?.take(2000),
        "vzorSmlouvyJson" to s.vzorSmlouvyJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
        "vzorVopJson" to s.vzorVopJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
        "odeslanoKdy" to s.odeslanoKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
        "odeslanoKanal" to s.odeslanoKanal?.trim()?.takeIf { it.isNotBlank() }?.take(50),
        "odeslanoKam" to s.odeslanoKam?.trim()?.takeIf { it.isNotBlank() }?.take(200),
        "podepsanoKdy" to s.podepsanoKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
        "historieOdeslani" to serializeOdeslani(s.historieOdeslani),
        "datumVytvoreni" to s.datumVytvoreni,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun saveUlozenaSmlouva(smlouva: UlozenaSmlouva, uzivatel: String): Result<String> {
        var path = "users/unauthenticated/smlouvy"
        return try {
            val uid = requireUserId()
            val isNew = smlouva.id.isBlank()
            val docId = sanitizeDocId(smlouva.id, "sml")
            val docRef = userCollection(uid, "smlouvy").document(docId)
            path = docRef.path
            if (isNew) {
                awaitWriteWithOfflineFallback(docRef.set(smlouvaCreatePayload(smlouva)))
            } else {
                try {
                    awaitWriteWithOfflineFallback(docRef.update(smlouvaUpdatePayload(smlouva)))
                } catch (updErr: FirebaseFirestoreException) {
                    if (updErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        awaitWriteWithOfflineFallback(docRef.set(smlouvaCreatePayload(smlouva)))
                    } else {
                        throw updErr
                    }
                }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost(
                        "Smlouva",
                        "Uložena smlouva ${smlouva.cisloSmlouvy} pro ${smlouva.najemceJmeno} (${smlouva.kojeOznaceni})",
                        uzivatel
                    )
                }
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteUlozenaSmlouva(smlouva: UlozenaSmlouva, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/smlouvy/${smlouva.id}"
        return try {
            val uid = requireUserId()
            if (smlouva.id.isBlank()) return Result.success(Unit)
            val docId = sanitizeDocId(smlouva.id, "sml")
            val docRef = userCollection(uid, "smlouvy").document(docId)
            path = docRef.path
            awaitWriteWithOfflineFallback(docRef.delete())
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost("Smlouva", "Smazána uložená smlouva ${smlouva.cisloSmlouvy}", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    // --- Remote Online Signing Requests (/podpisove_zadosti/{token}) ---

    suspend fun createPodpisovaZadost(
        token: String,
        zadost: PodpisovaZadost,
        uzivatel: String
    ): Result<String> {
        val cleanToken = token.replace(Regex("[^a-zA-Z0-9]"), "")
        if (cleanToken.length !in 24..64) {
            return Result.failure(IllegalArgumentException("Neplatný bezpečnostní token pro podpis."))
        }
        val path = "podpisove_zadosti/$cleanToken"
        return try {
            val uid = requireUserId()
            val raw = mutableMapOf<String, Any?>(
                "ownerId" to uid,
                "smlouvaId" to zadost.smlouvaId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                "zakazkaId" to zadost.zakazkaId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                "cisloSmlouvy" to zadost.cisloSmlouvy.trim().ifBlank { UlozenaSmlouva.generateContractNumber() }.take(100),
                "kojeOznaceni" to zadost.kojeOznaceni.trim().take(120),
                "kojeTyp" to zadost.kojeTyp.trim().take(50),
                "najemceJmeno" to zadost.najemceJmeno.trim().ifBlank { "Nájemce" }.take(200),
                "najemceAdresa" to zadost.najemceAdresa?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "najemceIco" to zadost.najemceIco?.trim()?.takeIf { it.isNotBlank() }?.take(30),
                "najemceTelefon" to zadost.najemceTelefon?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                "najemceEmail" to zadost.najemceEmail?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                "cipCislo" to zadost.cipCislo?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                "cipPocetKs" to zadost.cipPocetKs?.trim()?.takeIf { it.isNotBlank() }?.take(50),
                "dobaNajmu" to zadost.dobaNajmu.trim().take(200),
                "cenaNajmu" to zadost.cenaNajmu.trim().take(200),
                "kauce" to zadost.kauce.trim().ifBlank { "5.000,- Kč" }.take(100),
                "datumPodpisu" to zadost.datumPodpisu.trim().take(50),
                "attachVop" to zadost.attachVop,
                "includeLetterhead" to zadost.includeLetterhead,
                "vzorSmlouvyJson" to zadost.vzorSmlouvyJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
                "vzorVopJson" to zadost.vzorVopJson?.takeIf { it.isNotBlank() && it.length <= 120_000 },
                "podpisPronajimateleBase64" to zadost.podpisPronajimateleBase64?.takeIf { it.isNotBlank() && it.length <= 250_000 },
                "podepsalZaPronajimatele" to zadost.podepsalZaPronajimatele?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                "stav" to "ceka",
                "souhlasVop" to false,
                "platnostDoMs" to zadost.platnostDoMs.coerceAtLeast(System.currentTimeMillis() + 60_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payload = raw.filterValues { it != null }.mapValues { it.value!! }
            awaitWriteWithOfflineFallback(db.collection("podpisove_zadosti").document(cleanToken).set(payload))
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost(
                        "Online podpis",
                        "Vytvořen podpisový odkaz ke smlouvě ${zadost.cisloSmlouvy} (${zadost.najemceJmeno})",
                        uzivatel
                    )
                }
            }
            Result.success(cleanToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markPodpisovaZadostZpracovana(token: String): Result<Unit> {
        val cleanToken = token.replace(Regex("[^a-zA-Z0-9]"), "")
        if (cleanToken.length !in 24..64) return Result.success(Unit)
        val path = "podpisove_zadosti/$cleanToken"
        return try {
            requireUserId()
            awaitWriteWithOfflineFallback(
                db.collection("podpisove_zadosti").document(cleanToken).update(
                    mapOf(
                        "stav" to "zpracovano",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPodpisovaZadost(token: String): Result<Unit> {
        val cleanToken = token.replace(Regex("[^a-zA-Z0-9]"), "")
        if (cleanToken.length !in 24..64) return Result.success(Unit)
        val path = "podpisove_zadosti/$cleanToken"
        return try {
            requireUserId()
            awaitWriteWithOfflineFallback(
                db.collection("podpisove_zadosti").document(cleanToken).update(
                    mapOf(
                        "stav" to "zruseno",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Zakazky (Orders: Nová / Aktuální / Ukončená) ---

    private fun zakazkaBaseMap(z: Zakazka): MutableMap<String, Any?> = mutableMapOf(
        "cisloZakazky" to z.cisloZakazky.trim().ifBlank { "1" }.take(60),
        "stav" to Zakazka.normalizeStav(z.stav),
        "rezervaceId" to z.rezervaceId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "kojeId" to z.kojeId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "smlouvaId" to z.smlouvaId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
        "smlouvaCislo" to z.smlouvaCislo?.trim()?.takeIf { it.isNotBlank() }?.take(100),
        "zakaznikJmeno" to z.zakaznikJmeno.trim().ifBlank { "Zákazník" }.take(200),
        "zakaznikEmail" to z.zakaznikEmail.trim().take(200),
        "zakaznikEmailFaktura" to z.zakaznikEmailFaktura.trim().take(200),
        "zakaznikTelefon" to z.zakaznikTelefon.trim().take(100),
        "zakaznikIco" to z.zakaznikIco.trim().take(30),
        "zakaznikDic" to z.zakaznikDic.trim().take(30),
        "lokalita" to z.lokalita.trim().take(1000),
        "osobaKPrevzeti" to z.osobaKPrevzeti.trim().take(200),
        "kontakt" to z.kontakt.trim().take(200),
        "poznamkaObjednavka" to z.poznamkaObjednavka.trim().take(4000),
        "interniPoznamka" to z.interniPoznamka.trim().take(4000),
        "splatnostDni" to z.splatnostDni.coerceIn(0, 365),
        "obdobiOd" to z.obdobiOd.trim().take(50),
        "obdobiDo" to z.obdobiDo.trim().take(50),
        "dodano" to z.dodano.trim().take(50),
        "vraceno" to z.vraceno.trim().take(50),
        "preprava1" to z.preprava1.trim().take(100),
        "zpet1" to z.zpet1.trim().take(100),
        "fakturaceDatum" to z.fakturaceDatum.trim().take(50),
        "cipCislo" to z.cipCislo.trim().take(100),
        "cipPocetKs" to z.cipPocetKs.trim().ifBlank { "1" }.take(50),
        "cenovaNabidka" to z.cenovaNabidka.trim().take(150),
        "protokolTam" to z.protokolTam.trim().take(150),
        "protokolZpet" to z.protokolZpet.trim().take(150),
        "kauceDatum" to z.kauceDatum.trim().take(50),
        "kauceCastka" to z.kauceCastka.trim().take(60),
        "kauceVraceniDatum" to z.kauceVraceniDatum.trim().take(50),
        "kauceVraceniCastka" to z.kauceVraceniCastka.trim().take(60),
        "smlouvaOdeslana" to z.smlouvaOdeslana,
        "smlouvaOdeslanaKdy" to z.smlouvaOdeslanaKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
        "smlouvaOdeslanaKanal" to z.smlouvaOdeslanaKanal?.trim()?.takeIf { it.isNotBlank() }?.take(50),
        "smlouvaOdeslanaKam" to z.smlouvaOdeslanaKam?.trim()?.takeIf { it.isNotBlank() }?.take(200),
        "smlouvaPodepsana" to z.smlouvaPodepsana,
        "smlouvaPodepsanaKdy" to z.smlouvaPodepsanaKdy?.trim()?.takeIf { it.isNotBlank() }?.take(80),
        "vopPrilozeny" to z.vopPrilozeny,
        "includeLetterhead" to z.includeLetterhead,
        "cipPredan" to z.cipPredan,
        "kauceSlozena" to z.kauceSlozena,
        "polozky" to serializePolozky(z.polozky),
        "fakturaceZaznamy" to serializeFakturace(z.fakturaceZaznamy),
        "historieOdeslani" to serializeOdeslani(z.historieOdeslani),
        "vyklizeni" to serializeVyklizeni(z.vyklizeni),
        "datumVytvoreni" to z.datumVytvoreni
    )

    private fun zakazkaCreatePayload(z: Zakazka): Map<String, Any> {
        val raw = zakazkaBaseMap(z)
        raw["createdAt"] = FieldValue.serverTimestamp()
        raw["updatedAt"] = FieldValue.serverTimestamp()
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun zakazkaUpdatePayload(z: Zakazka): Map<String, Any?> {
        val raw = zakazkaBaseMap(z)
        raw["updatedAt"] = FieldValue.serverTimestamp()
        return raw
    }

    suspend fun saveZakazka(zakazka: Zakazka, uzivatel: String): Result<String> {
        var path = "users/unauthenticated/zakazky"
        return try {
            val uid = requireUserId()
            val isNew = zakazka.id.isBlank()
            val docId = sanitizeDocId(zakazka.id, "zak")
            val docRef = userCollection(uid, "zakazky").document(docId)
            path = docRef.path
            if (isNew) {
                awaitWriteWithOfflineFallback(docRef.set(zakazkaCreatePayload(zakazka)))
            } else {
                try {
                    awaitWriteWithOfflineFallback(docRef.update(zakazkaUpdatePayload(zakazka)))
                } catch (updErr: FirebaseFirestoreException) {
                    if (updErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        awaitWriteWithOfflineFallback(docRef.set(zakazkaCreatePayload(zakazka)))
                    } else {
                        throw updErr
                    }
                }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost(
                        "Zakázka",
                        "${if (isNew) "Vytvořena" else "Uložena"} zakázka č. ${zakazka.cisloZakazky} (${zakazka.zakaznikJmeno}, stav: ${zakazka.stav})",
                        uzivatel
                    )
                }
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun deleteZakazka(zakazka: Zakazka, uzivatel: String): Result<Unit> {
        var path = "users/unauthenticated/zakazky/${zakazka.id}"
        return try {
            val uid = requireUserId()
            if (zakazka.id.isBlank()) return Result.success(Unit)
            val docId = sanitizeDocId(zakazka.id, "zak")
            val docRef = userCollection(uid, "zakazky").document(docId)
            path = docRef.path
            awaitWriteWithOfflineFallback(docRef.delete())
            // Clean up any chunked vyklizeni media attachments best-effort
            val allRefs = zakazka.vyklizeni.fotografie + zakazka.vyklizeni.videa + zakazka.vyklizeni.dokumentyPdf
            allRefs.filter { it.id.isNotBlank() }.forEach { ref ->
                runCatching { deleteZakazkaPriloha(ref) }
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            runCatching {
                withTimeoutOrNull(4_000L) {
                    zaznamenejUdalost("Zakázka", "Smazána zakázka č. ${zakazka.cisloZakazky} (${zakazka.zakaznikJmeno})", uzivatel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    // --- Chunked cloud attachments for Zakazka Vyklizeni (foto / video / pdf) ---

    suspend fun uploadZakazkaPriloha(
        zakazkaId: String,
        typ: String,
        nazev: String,
        mimeType: String,
        bytes: ByteArray,
        nahledBase64: String = ""
    ): Result<VyklizeniPrilohaRef> {
        var path = "users/unauthenticated/zakazky_prilohy"
        return try {
            val uid = requireUserId()
            val cleanTyp = typ.trim().lowercase()
            require(cleanTyp in setOf("foto", "video", "pdf")) { "Neplatný typ přílohy: $typ" }
            require(bytes.isNotEmpty()) { "Soubor je prázdný." }

            val maxBytes = when (cleanTyp) {
                "foto" -> 3 * 1024 * 1024
                "video" -> 15 * 1024 * 1024
                else -> 10 * 1024 * 1024
            }
            if (bytes.size > maxBytes) {
                val limitMb = maxBytes / (1024 * 1024)
                return Result.failure(IllegalArgumentException("Soubor je příliš velký (limit ${limitMb} MB pro $cleanTyp)."))
            }

            val chunkRawBytes = 450_000
            val chunkCount = ((bytes.size + chunkRawBytes - 1) / chunkRawBytes).coerceAtLeast(1)
            if (chunkCount > 36) {
                return Result.failure(IllegalArgumentException("Soubor překračuje maximální povolený počet částí ($chunkCount/36)."))
            }

            val prilohaId = "pr_${cleanTyp}_${System.currentTimeMillis()}_${(1000..9999).random()}"
            val cleanZakId = zakazkaId.trim().take(128)
            val cleanNazev = nazev.trim().ifBlank { "$cleanTyp.$cleanTyp" }.take(260)
            val cleanMime = mimeType.trim().ifBlank {
                when (cleanTyp) {
                    "foto" -> "image/jpeg"
                    "video" -> "video/mp4"
                    else -> "application/pdf"
                }
            }.take(120)

            val col = userCollection(uid, "zakazky_prilohy")
            for (idx in 0 until chunkCount) {
                val start = idx * chunkRawBytes
                val end = minOf(bytes.size, start + chunkRawBytes)
                val slice = bytes.copyOfRange(start, end)
                val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                val chunkDocId = "${prilohaId}_c$idx"
                val chunkRef = col.document(chunkDocId)
                path = chunkRef.path
                val payload = mapOf<String, Any>(
                    "zakazkaId" to cleanZakId,
                    "prilohaId" to prilohaId,
                    "typ" to cleanTyp,
                    "nazev" to cleanNazev,
                    "mimeType" to cleanMime,
                    "chunkIndex" to idx,
                    "chunkCount" to chunkCount,
                    "dataBase64" to b64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                awaitWriteWithOfflineFallback(chunkRef.set(payload), timeoutMs = 20_000L)
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(
                VyklizeniPrilohaRef(
                    id = prilohaId,
                    nazev = cleanNazev,
                    mimeType = cleanMime,
                    velikost = bytes.size.toLong(),
                    chunkCount = chunkCount,
                    nahledBase64 = nahledBase64.trim().takeIf { it.length <= 45_000 } ?: "",
                    pridanoKdy = Zakazka.nowShortDateTimeString()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun downloadZakazkaPrilohaBytes(ref: VyklizeniPrilohaRef): Result<ByteArray> {
        var path = "users/unauthenticated/zakazky_prilohy/${ref.id}"
        return try {
            val uid = requireUserId()
            if (ref.id.isBlank()) {
                return Result.failure(IllegalArgumentException("Příloha nemá cloudové ID."))
            }
            val total = ref.chunkCount.coerceIn(1, 36)
            val col = userCollection(uid, "zakazky_prilohy")
            val out = ByteArrayOutputStream()
            for (idx in 0 until total) {
                val docRef = col.document("${ref.id}_c$idx")
                path = docRef.path
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    return Result.failure(IllegalStateException("Chybí část souboru (${idx + 1}/$total) v cloudu."))
                }
                val b64 = snap.getString("dataBase64").orEmpty()
                if (b64.isBlank()) {
                    return Result.failure(IllegalStateException("Část souboru (${idx + 1}/$total) je poškozená."))
                }
                val decoded = Base64.decode(b64, Base64.DEFAULT)
                out.write(decoded)
            }
            Result.success(out.toByteArray())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteZakazkaPriloha(ref: VyklizeniPrilohaRef): Result<Unit> {
        var path = "users/unauthenticated/zakazky_prilohy/${ref.id}"
        return try {
            val uid = requireUserId()
            if (ref.id.isBlank()) return Result.success(Unit)
            val total = ref.chunkCount.coerceIn(1, 36)
            val col = userCollection(uid, "zakazky_prilohy")
            for (idx in 0 until total) {
                val docRef = col.document("${ref.id}_c$idx")
                path = docRef.path
                runCatching { awaitWriteWithOfflineFallback(docRef.delete(), timeoutMs = 8_000L) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Migrates any cached local data (from v2.4 SharedPreferences) or default starter data
     * into Firestore if the user's cloud collections are empty, or pushes missing local items.
     */
    suspend fun nahrajVychoziDataDoFirestore(onlyIfCloudEmpty: Boolean = false): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val existingSklady = userCollection(uid, "sklady").get().await()
            val existingKoje = userCollection(uid, "koje").get().await()
            val existingRez = userCollection(uid, "rezervace").get().await()

            if (onlyIfCloudEmpty && (!existingSklady.isEmpty || !existingKoje.isEmpty || !existingRez.isEmpty)) {
                FirebaseManager.updateFirestoreStatus(true, null)
                return Result.success(Unit)
            }

            val cached = loadLegacyLocalCache()
            val skladyToUpload = cached.sklady.ifEmpty {
                if (existingSklady.isEmpty) defaultSklady() else emptyList()
            }
            val kojeToUpload = cached.koje.filterNot(::isLegacyDemoStub).ifEmpty {
                if (existingKoje.isEmpty) defaultKoje() else emptyList()
            }
            val rezToUpload = cached.rezervace.ifEmpty {
                if (existingRez.isEmpty) defaultRezervace() else emptyList()
            }

            val existingSkladIds = existingSklady.documents.map { it.id }.toSet()
            val existingKojeIds = existingKoje.documents.map { it.id }.toSet()
            val existingRezIds = existingRez.documents.map { it.id }.toSet()

            val batch = db.batch()
            var ops = 0

            for (s in skladyToUpload) {
                val id = sanitizeDocId(s.id, "sklad")
                if (id !in existingSkladIds) {
                    batch.set(userCollection(uid, "sklady").document(id), skladCreatePayload(s))
                    ops++
                }
            }
            for (k in kojeToUpload) {
                val id = sanitizeDocId(k.id, "koje")
                if (id !in existingKojeIds) {
                    batch.set(userCollection(uid, "koje").document(id), kojeCreatePayload(k))
                    ops++
                }
            }
            for (r in rezToUpload) {
                val id = sanitizeDocId(r.id, "rez")
                if (id !in existingRezIds) {
                    batch.set(userCollection(uid, "rezervace").document(id), rezervaceCreatePayload(r))
                    ops++
                }
            }

            if (ops > 0) {
                batch.commit().await()
                zaznamenejUdalost(
                    "Synchronizace",
                    "Nahráno $ops lokálních záznamů do Firebase Firestore",
                    auth.currentUser?.displayName ?: "Správce"
                )
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Vynutí přímé načtení všech 7 agend ze serveru Firestore (se záložním fallbackem na mezipaměť při offline stavu)
     * a zaznamená přesné počty i případné chyby do FirebaseManager.agendaSyncStatuses.
     */
    suspend fun forceRefreshAllAgendas(): Result<Map<String, Int>> {
        return try {
            val uid = requireUserId()
            val collections = listOf("koje", "rezervace", "zakazky", "smlouvy", "dokumenty", "sklady", "udalosti")
            val counts = linkedMapOf<String, Int>()
            val errors = mutableListOf<String>()

            for (col in collections) {
                val path = "users/$uid/$col"
                try {
                    val snap = try {
                        userCollection(uid, col).get(Source.SERVER).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (srvErr: Exception) {
                        val fsErr = unwrapFirestoreError(srvErr)
                        if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            fsErr?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
                        ) {
                            throw srvErr
                        }
                        userCollection(uid, col).get().await()
                    }
                    when (col) {
                        "koje" -> saveKojeCache(snap.documents.mapNotNull { runCatching { parseKojeFromDoc(it) }.getOrNull() })
                        "rezervace" -> saveRezervaceCache(snap.documents.mapNotNull { runCatching { parseRezervaceFromDoc(it) }.getOrNull() })
                        "sklady" -> saveSkladyCache(snap.documents.mapNotNull { runCatching { parseSkladFromDoc(it) }.getOrNull() })
                        "zakazky" -> saveZakazkyCache(snap.documents.mapNotNull { runCatching { parseZakazkaFromDoc(it) }.getOrNull() })
                        "smlouvy" -> saveSmlouvyCache(snap.documents.mapNotNull { runCatching { parseUlozenaSmlouvaFromDoc(it) }.getOrNull() })
                    }
                    counts[col] = snap.size()
                    FirebaseManager.updateAgendaStatus(col, ok = true, count = snap.size())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, path)
                    val msg = e.localizedMessage ?: "Chyba načítání"
                    FirebaseManager.updateAgendaStatus(col, ok = false, errorMsg = msg)
                    errors.add("$col: $msg")
                }
            }

            if (errors.isEmpty()) {
                Result.success(counts)
            } else {
                Result.failure(IllegalStateException(errors.joinToString(" | ")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun overitSynchronizaciZakazniku(): Result<Int> {
        val allRes = forceRefreshAllAgendas()
        return if (allRes.isSuccess) {
            Result.success(allRes.getOrNull()?.get("rezervace") ?: 0)
        } else {
            Result.failure(allRes.exceptionOrNull() ?: IllegalStateException("Chyba synchronizace"))
        }
    }

    /**
     * Označí všechny aktuálně obsazené kóje (stav == "Obsazeno" nebo obsazeno == true) jako "Volná".
     * Kóje ve stavu "Oprava" ani již volné kóje nemění.
     * Při `onlyIfNotMigratedV219 = true` se provede maximálně jednou pro daného uživatele napříč všemi zařízeními
     * (hlídáno cloudovým dokumentem `udalosti/ud_v219_reset_volne`), aby nikdy nepřepsala později přiřazené nájemce.
     */
    suspend fun oznacitVsechnyObsazeneJakoVolne(
        onlyIfNotMigratedV219: Boolean = false,
        uzivatel: String = "Správce"
    ): Result<Int> {
        var path = "users/unauthenticated/koje"
        return try {
            val uid = requireUserId()
            path = "users/$uid/koje"
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            val localFlag = "koje_obsazeno_volne_v219_$uid"
            val markerRef = userCollection(uid, "udalosti").document("ud_v219_reset_volne")

            if (onlyIfNotMigratedV219) {
                if (prefs.getBoolean(localFlag, false)) {
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
                val markerExists = markerRef.get().await().exists()
                if (markerExists) {
                    prefs.edit().putBoolean(localFlag, true).apply()
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
            }

            val existingSnap = userCollection(uid, "koje").get().await()
            val todayCz = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            val occupiedDocs = existingSnap.documents.mapNotNull { doc ->
                val k = parseKojeFromDoc(doc)
                if (k.stav.equals("Obsazeno", ignoreCase = true) || k.obsazeno) {
                    doc to k
                } else {
                    null
                }
            }

            for (chunk in occupiedDocs.chunked(350)) {
                val batch = db.batch()
                for ((doc, k) in chunk) {
                    val updatedNajemci = k.najemci.mapNotNull { n ->
                        if (n.vraceno.isBlank()) {
                            if (n.predano.isBlank()) null else n.copy(vraceno = todayCz)
                        } else {
                            n
                        }
                    }
                    val updated = k.copy(
                        stav = "Volná",
                        obsazeno = false,
                        najemceJmeno = null,
                        najemceKontakt = null,
                        najemci = updatedNajemci
                    )
                    batch.update(doc.reference, kojeUpdatePayload(updated))
                }
                batch.commit().await()
            }

            val affected = occupiedDocs.size
            val actor = uzivatel.trim().ifBlank { auth.currentUser?.displayName ?: "Správce" }.take(200)
            if (onlyIfNotMigratedV219) {
                val markerPayload = mapOf(
                    "uzivatel" to actor,
                    "typZmeny" to "Hromadná změna",
                    "popis" to (if (affected > 0) {
                        "Všech $affected obsazených kójí bylo označeno jako Volná"
                    } else {
                        "Ověření: všechny obsazené kóje jsou již označeny jako Volná"
                    }),
                    "datumCas" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                try {
                    markerRef.set(markerPayload).await()
                } catch (_: Exception) {
                    // Marker could already be created concurrently by another device
                }
                prefs.edit().putBoolean(localFlag, true).apply()
            } else if (affected > 0) {
                zaznamenejUdalost(
                    "Hromadná změna",
                    "Všech $affected obsazených kójí bylo označeno jako Volná",
                    actor
                )
            }

            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(affected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Označí všechny zákazníky v kolekci `rezervace`, kteří ještě nemají stav "Nová", jako "Nová"
     * (protože zatím nemají přiřazenou kóji).
     * Při `onlyIfNotMigratedV223 = true` se provede maximálně jednou pro daného uživatele napříč všemi zařízeními
     * (hlídáno cloudovým dokumentem `udalosti/ud_v223_zakaznici_nove`), aby nikdy nepřepsala později přiřazené zákazníky.
     */
    suspend fun oznacitVsechnyZakaznikyJakoNove(
        onlyIfNotMigratedV223: Boolean = false,
        uzivatel: String = "Správce"
    ): Result<Int> {
        var path = "users/unauthenticated/rezervace"
        return try {
            val uid = requireUserId()
            path = "users/$uid/rezervace"
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            val localFlag = "zakaznici_nove_v223_$uid"
            val markerRef = userCollection(uid, "udalosti").document("ud_v223_zakaznici_nove")

            if (onlyIfNotMigratedV223) {
                if (prefs.getBoolean(localFlag, false)) {
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
                val markerExists = markerRef.get().await().exists()
                if (markerExists) {
                    prefs.edit().putBoolean(localFlag, true).apply()
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
            }

            val existingSnap = userCollection(uid, "rezervace").get().await()
            val toResetDocs = existingSnap.documents.mapNotNull { doc ->
                val r = parseRezervaceFromDoc(doc)
                if (!r.stav.trim().equals("Nová", ignoreCase = true)) {
                    doc to r
                } else {
                    null
                }
            }

            for (chunk in toResetDocs.chunked(350)) {
                val batch = db.batch()
                for ((doc, r) in chunk) {
                    val updated = r.copy(stav = "Nová")
                    batch.update(doc.reference, rezervaceUpdatePayload(updated))
                }
                batch.commit().await()
            }

            val affected = toResetDocs.size
            val actor = uzivatel.trim().ifBlank { auth.currentUser?.displayName ?: "Správce" }.take(200)
            if (onlyIfNotMigratedV223) {
                val markerPayload = mapOf(
                    "uzivatel" to actor,
                    "typZmeny" to "Hromadná změna",
                    "popis" to (if (affected > 0) {
                        "Všech $affected zákazníků bylo označeno jako Nová (čeká na přiřazení kóje)"
                    } else {
                        "Ověření: všichni zákazníci jsou již označeni jako Nová"
                    }),
                    "datumCas" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                try {
                    markerRef.set(markerPayload).await()
                } catch (_: Exception) {
                    // Marker could already be created concurrently by another device
                }
                prefs.edit().putBoolean(localFlag, true).apply()
            } else if (affected > 0) {
                zaznamenejUdalost(
                    "Hromadná změna",
                    "Všech $affected zákazníků bylo označeno jako Nová (čeká na přiřazení kóje)",
                    actor
                )
            }

            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(affected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Přiřadí zákazníky a parametry kójí (Typ, Označení "Koje <číslo>", Nájemce, Popis, Stav)
     * podle tabulky z přílohy a odpovídající zákazníky přesune do stavu Realizované.
     * - Při `onlyIfNotMigratedV239 = true` zpracuje 1. dávku (36 kójí) s markerem `ud_v239_prirazeni_koji`.
     * - Při ručním spuštění (`onlyIfNotMigratedV239 = false`) aplikuje všechny dávky (`KOJE_ASSIGNMENT_ALL`, 80 kójí).
     */
    suspend fun priraditZakaznikyDoKojiDlePrilohy(
        onlyIfNotMigratedV239: Boolean = false,
        uzivatel: String = "Správce"
    ): Result<Int> = priraditZakaznikyDoKojiBatch(
        entries = if (onlyIfNotMigratedV239) KOJE_ASSIGNMENT_BATCH_V239 else KOJE_ASSIGNMENT_ALL,
        markerDocId = "ud_v239_prirazeni_koji",
        localFlagPrefix = "koje_prirazeni_v239_",
        versionLabel = "v2.39",
        onlyIfNotMigrated = onlyIfNotMigratedV239,
        uzivatel = uzivatel
    )

    /**
     * Jednorázově (hlídáno cloudovým dokumentem `udalosti/ud_v240_prirazeni_koji_2`) přiřadí
     * 2. dávku 44 kójí a zákazníků dle druhé přílohy bez přepsání ručních změn z 1. dávky.
     */
    suspend fun priraditZakaznikyDoKojiDlePrilohyV240(
        onlyIfNotMigratedV240: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> = priraditZakaznikyDoKojiBatch(
        entries = KOJE_ASSIGNMENT_BATCH_V240,
        markerDocId = "ud_v240_prirazeni_koji_2",
        localFlagPrefix = "koje_prirazeni_v240_",
        versionLabel = "v2.40",
        onlyIfNotMigrated = onlyIfNotMigratedV240,
        uzivatel = uzivatel
    )

    /**
     * Jednorázově (hlídáno cloudovým dokumentem `udalosti/ud_v241_prirazeni_koji_3`) přiřadí
     * 3. dávku 24 červených (obsazených) řádků ze třetí přílohy bez přepsání předchozích úprav.
     */
    suspend fun priraditZakaznikyDoKojiDlePrilohyV241(
        onlyIfNotMigratedV241: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> = priraditZakaznikyDoKojiBatch(
        entries = KOJE_ASSIGNMENT_BATCH_V241,
        markerDocId = "ud_v241_prirazeni_koji_3",
        localFlagPrefix = "koje_prirazeni_v241_",
        versionLabel = "v2.41",
        onlyIfNotMigrated = onlyIfNotMigratedV241,
        uzivatel = uzivatel
    )

    /**
     * Jednorázově (hlídáno cloudovým dokumentem `udalosti/ud_v242_prirazeni_koji_4`) přiřadí
     * 4. dávku 31 červených (obsazených) řádků ze čtvrté přílohy bez přepsání předchozích úprav.
     */
    suspend fun priraditZakaznikyDoKojiDlePrilohyV242(
        onlyIfNotMigratedV242: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> = priraditZakaznikyDoKojiBatch(
        entries = KOJE_ASSIGNMENT_BATCH_V242,
        markerDocId = "ud_v242_prirazeni_koji_4",
        localFlagPrefix = "koje_prirazeni_v242_",
        versionLabel = "v2.42",
        onlyIfNotMigrated = onlyIfNotMigratedV242,
        uzivatel = uzivatel
    )

    private suspend fun priraditZakaznikyDoKojiBatch(
        entries: List<KojeAssignmentEntry>,
        markerDocId: String,
        localFlagPrefix: String,
        versionLabel: String,
        onlyIfNotMigrated: Boolean,
        uzivatel: String
    ): Result<Int> {
        var path = "users/unauthenticated/koje"
        return try {
            val uid = requireUserId()
            path = "users/$uid/koje"
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            val localFlag = "$localFlagPrefix$uid"
            val markerRef = userCollection(uid, "udalosti").document(markerDocId)

            if (onlyIfNotMigrated) {
                if (prefs.getBoolean(localFlag, false)) {
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
                val markerExists = markerRef.get().await().exists()
                if (markerExists) {
                    prefs.edit().putBoolean(localFlag, true).apply()
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
            }

            val existingKojeSnap = userCollection(uid, "koje").get().await()
            val existingRezSnap = userCollection(uid, "rezervace").get().await()

            val existingKojePairs = existingKojeSnap.documents.map { doc -> doc to parseKojeFromDoc(doc) }.toMutableList()
            val existingRezPairs = existingRezSnap.documents.map { doc -> doc to parseRezervaceFromDoc(doc) }

            val todayCz = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            val nowMs = System.currentTimeMillis()
            var nextKodNum = existingKojePairs.mapNotNull { it.second.kod.trim().toIntOrNull() }.filter { it in 1..9999 }.maxOrNull() ?: 0

            val rezByKey = linkedMapOf<String, MutableList<Pair<DocumentSnapshot, Rezervace>>>()
            for (pair in existingRezPairs) {
                val key = canonicalPersonMatchKey(pair.second.jmeno)
                if (key.isNotEmpty()) {
                    rezByKey.getOrPut(key) { mutableListOf() }.add(pair)
                }
            }

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            val promotedRezIds = mutableSetOf<String>()
            val createdRezKeys = mutableSetOf<String>()
            var updatedOrCreatedKoje = 0

            for (entry in entries) {
                val matchedKojePair = existingKojePairs.firstOrNull { (_, k) ->
                    kojeMatchesOznaceniCode(k, entry.oznaceniCislo)
                }
                val personKey = canonicalPersonMatchKey(entry.najemce)
                val matchingRezervace = if (entry.obsazeno && personKey.isNotEmpty()) {
                    rezByKey[personKey].orEmpty()
                } else {
                    emptyList()
                }
                val primaryRez = matchingRezervace.firstOrNull()?.second
                val contactFromRez = listOfNotNull(
                    primaryRez?.telefon?.trim()?.takeIf { it.isNotBlank() },
                    primaryRez?.email?.trim()?.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { null }

                val fallbackKod = if (matchedKojePair == null) {
                    nextKodNum++
                    nextKodNum.toString().padStart(3, '0')
                } else {
                    matchedKojePair.second.kod
                }

                val updatedKoje = applyAssignmentEntryToKoje(
                    existing = matchedKojePair?.second,
                    entry = entry,
                    todayCz = todayCz,
                    fallbackKod = fallbackKod,
                    matchedContact = contactFromRez
                )

                if (matchedKojePair != null) {
                    val docRef = matchedKojePair.first.reference
                    val payload = kojeUpdatePayload(updatedKoje)
                    operations.add { batch -> batch.update(docRef, payload) }
                } else {
                    val newDocId = sanitizeDocId(updatedKoje.id, "koje_imp")
                    val docRef = userCollection(uid, "koje").document(newDocId)
                    val payload = kojeCreatePayload(updatedKoje.copy(id = newDocId))
                    operations.add { batch -> batch.set(docRef, payload) }
                }
                updatedOrCreatedKoje++

                if (entry.obsazeno && personKey.isNotEmpty()) {
                    if (matchingRezervace.isNotEmpty()) {
                        for ((rDoc, r) in matchingRezervace) {
                            if (promotedRezIds.add(r.id) && !isRealizovaneRezervaceStatus(r.stav)) {
                                val updatedRez = r.copy(
                                    stav = STAV_REZERVACE_REALIZOVANE,
                                    pozadovanyTyp = r.pozadovanyTyp.ifBlank { entry.typ }
                                )
                                val rPayload = rezervaceUpdatePayload(updatedRez)
                                operations.add { batch -> batch.update(rDoc.reference, rPayload) }
                            }
                        }
                    } else if (createdRezKeys.add(personKey)) {
                        val newRezId = sanitizeDocId(buildImportRezervaceDocId(entry.najemce), "rez_imp")
                        val newRez = Rezervace(
                            id = newRezId,
                            jmeno = entry.najemce,
                            pozadovanyTyp = entry.typ,
                            stav = STAV_REZERVACE_REALIZOVANE,
                            platceDph = Rezervace(jmeno = entry.najemce).looksLikeCompany(),
                            datumVytvoreni = nowMs
                        )
                        val rRef = userCollection(uid, "rezervace").document(newRezId)
                        val rPayload = rezervaceCreatePayload(newRez)
                        operations.add { batch -> batch.set(rRef, rPayload) }
                    }
                }
            }

            for (chunk in operations.chunked(350)) {
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            val actor = uzivatel.trim().ifBlank { auth.currentUser?.displayName ?: "Správce" }.take(200)
            if (onlyIfNotMigrated) {
                val markerPayload = mapOf(
                    "uzivatel" to actor,
                    "typZmeny" to "Hromadná změna",
                    "popis" to "Přiřazeno $updatedOrCreatedKoje kójí a zákazníků dle přílohy ($versionLabel)",
                    "datumCas" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                try {
                    markerRef.set(markerPayload).await()
                } catch (_: Exception) {
                    // Marker could already be created concurrently by another device
                }
                prefs.edit().putBoolean(localFlag, true).apply()
            } else if (updatedOrCreatedKoje > 0) {
                zaznamenejUdalost(
                    "Hromadná změna",
                    "Přiřazeno $updatedOrCreatedKoje kójí a zákazníků dle přílohy",
                    actor
                )
            }

            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(updatedOrCreatedKoje)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Jednorázově (hlídáno cloudovým dokumentem `udalosti/ud_v247_zakazky_pair_and_strip_koje`):
     * 1) Odstraní samostatné slovo "Koje" / "Kóje" z označení a popisů kójí (`koje.znaceni`, `koje.popis`, `koje.najemci[*].kontejner`),
     *    položek zakázek (`zakazky[*].polozky[*].popis`) a uložených smluv (`smlouvy[*].kojeOznaceni`).
     * 2) Vytvoří všech 114 zakázek dle přílohy ve stavu Aktuální (pokud ještě neexistují),
     *    spáruje je dle jména/názvu se zákazníky (`rezervace`) a přiřazenými kójemi (`koje`),
     *    a pro dosud neevidované zákazníky z přílohy vytvoří chybějící záznamy v `rezervace`.
     */
    suspend fun syncZakazkyAndStripKojeV247(
        onlyIfNotMigrated: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> {
        var path = "users/unauthenticated/zakazky"
        return try {
            val uid = requireUserId()
            path = "users/$uid/zakazky"
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            val localFlag = "zakazky_pair_strip_v247_$uid"
            val markerRef = userCollection(uid, "udalosti").document("ud_v247_zakazky_pair_and_strip_koje")

            if (onlyIfNotMigrated) {
                if (prefs.getBoolean(localFlag, false)) {
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
                val markerExists = markerRef.get().await().exists()
                if (markerExists) {
                    prefs.edit().putBoolean(localFlag, true).apply()
                    FirebaseManager.updateFirestoreStatus(true, null)
                    return Result.success(0)
                }
            }

            val existingZakazkySnap = userCollection(uid, "zakazky").get().await()
            val existingKojeSnap = userCollection(uid, "koje").get().await()
            val existingRezSnap = userCollection(uid, "rezervace").get().await()
            val existingSmlSnap = userCollection(uid, "smlouvy").get().await()

            val existingZakazkyPairs = existingZakazkySnap.documents.map { doc -> doc to parseZakazkaFromDoc(doc) }
            val existingKojePairs = existingKojeSnap.documents.map { doc -> doc to parseKojeFromDoc(doc) }
            val existingRezPairs = existingRezSnap.documents.map { doc -> doc to parseRezervaceFromDoc(doc) }
            val existingSmlPairs = existingSmlSnap.documents.map { doc -> doc to parseUlozenaSmlouvaFromDoc(doc) }

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            var affectedCount = 0

            // Krok A1: Odstranit samostatné slovo "Koje" z kójí
            val cleanedKojeList = mutableListOf<Koje>()
            for ((doc, k) in existingKojePairs) {
                val cleanZnaceni = stripWordKojeFromText(k.znaceni)
                    .ifBlank { k.znaceni.trim().ifBlank { k.kod.trim().ifBlank { "Kóje" } } }
                val cleanPopis = stripWordKojeFromText(k.popis)
                val cleanNajemci = k.najemci.map { row ->
                    val cleanKontejner = stripWordKojeFromText(row.kontejner)
                    if (cleanKontejner != row.kontejner) row.copy(kontejner = cleanKontejner) else row
                }
                if (cleanZnaceni != k.znaceni || cleanPopis != k.popis || cleanNajemci != k.najemci) {
                    val updatedKoje = k.copy(
                        znaceni = cleanZnaceni,
                        popis = cleanPopis,
                        najemci = cleanNajemci
                    )
                    val payload = kojeUpdatePayload(updatedKoje)
                    operations.add { batch -> batch.update(doc.reference, payload) }
                    cleanedKojeList.add(updatedKoje)
                    affectedCount++
                } else {
                    cleanedKojeList.add(k)
                }
            }

            // Krok A2: Odstranit samostatné slovo "Koje" z označení kójí na uložených smlouvách
            for ((doc, s) in existingSmlPairs) {
                val cleanOznaceni = stripWordKojeFromText(s.kojeOznaceni).ifBlank { s.kojeOznaceni.trim() }
                if (cleanOznaceni != s.kojeOznaceni) {
                    val updatedSml = s.copy(kojeOznaceni = cleanOznaceni)
                    val payload = smlouvaUpdatePayload(updatedSml)
                    operations.add { batch -> batch.update(doc.reference, payload) }
                    affectedCount++
                }
            }

            // Index zákazníků (rezervace) dle ID, přesného klíče i klíče seřazených slov
            val rezDocRefById = linkedMapOf<String, com.google.firebase.firestore.DocumentReference>()
            val rezById = linkedMapOf<String, Rezervace>()
            val rezByExactKey = linkedMapOf<String, MutableList<Rezervace>>()
            val rezBySortedKey = linkedMapOf<String, MutableList<Rezervace>>()

            fun sortRezBucket(list: MutableList<Rezervace>) {
                list.sortByDescending { r ->
                    (if (isRealizovaneRezervaceStatus(r.stav)) 10 else 0) +
                        (if (r.email.isNotBlank()) 3 else 0) +
                        (if (r.telefon.isNotBlank()) 3 else 0) +
                        (if (r.ico.isNotBlank()) 2 else 0) +
                        (if (r.datumZahajeni != null) 1 else 0)
                }
            }

            fun registerRez(r: Rezervace, docRef: com.google.firebase.firestore.DocumentReference? = null) {
                if (r.id.isNotBlank()) {
                    rezById[r.id] = r
                    if (docRef != null) rezDocRefById[r.id] = docRef
                }
                val ek = canonicalPersonMatchKey(r.jmeno)
                if (ek.isNotEmpty()) {
                    val bucket = rezByExactKey.getOrPut(ek) { mutableListOf() }
                    bucket.removeAll { it.id == r.id }
                    bucket.add(r)
                    sortRezBucket(bucket)
                }
                val sk = canonicalPersonSortedKey(r.jmeno)
                if (sk.isNotEmpty()) {
                    val bucket = rezBySortedKey.getOrPut(sk) { mutableListOf() }
                    bucket.removeAll { it.id == r.id }
                    bucket.add(r)
                    sortRezBucket(bucket)
                }
            }

            for ((doc, r) in existingRezPairs) {
                registerRez(r, doc.reference)
            }

            fun findBestRez(name: String): Rezervace? {
                val ek = canonicalPersonMatchKey(name)
                if (ek.isNotEmpty()) {
                    rezByExactKey[ek]?.firstOrNull()?.let { return it }
                }
                val sk = canonicalPersonSortedKey(name)
                if (sk.isNotEmpty()) {
                    rezBySortedKey[sk]?.firstOrNull()?.let { return it }
                }
                return null
            }

            val existingZakByNum = linkedMapOf<String, Pair<DocumentSnapshot, Zakazka>>()
            val existingZakById = linkedMapOf<String, Pair<DocumentSnapshot, Zakazka>>()
            for (pair in existingZakazkyPairs) {
                val num = pair.second.cisloZakazky.trim()
                if (num.isNotEmpty() && !existingZakByNum.containsKey(num)) {
                    existingZakByNum[num] = pair
                }
                existingZakById[pair.first.id] = pair
            }

            val nowMs = System.currentTimeMillis()
            val updatedRezIds = mutableSetOf<String>()
            val createdRezIds = mutableSetOf<String>()
            val processedZakIds = mutableSetOf<String>()

            // Krok B: Všech 114 zakázek dle přílohy vytvořit / spárovat se zákazníky a kójemi
            for (entry in ZAKAZKY_IMPORT_BATCH_V243) {
                val docId = sanitizeDocId(buildImportZakazkaDocId(entry.cisloZakazky), "zak_imp")
                val existingPair = existingZakByNum[entry.cisloZakazky.trim()] ?: existingZakById[docId]
                val matchedKoje = findAssignedKojeForCustomer(entry.zakaznikJmeno, cleanedKojeList)
                val odMillis = WebOrderParser.parseOrderDateToMillis(entry.obdobiOd)
                val doMillis = WebOrderParser.parseOrderDateToMillis(entry.obdobiDo)

                var matchedRez = findBestRez(entry.zakaznikJmeno)
                if (matchedRez == null) {
                    val newRezId = sanitizeDocId(buildImportRezervaceDocId(entry.zakaznikJmeno), "rez_imp")
                    val created = Rezervace(
                        id = newRezId,
                        jmeno = entry.zakaznikJmeno,
                        pozadovanyTyp = matchedKoje.firstOrNull()?.typ?.trim()?.ifBlank { "M" } ?: "M",
                        datumZahajeni = odMillis,
                        ukonceniPronajmu = doMillis,
                        stav = STAV_REZERVACE_REALIZOVANE,
                        platceDph = Rezervace(jmeno = entry.zakaznikJmeno).looksLikeCompany(),
                        datumVytvoreni = odMillis ?: nowMs
                    )
                    val rezRef = userCollection(uid, "rezervace").document(newRezId)
                    if (createdRezIds.add(newRezId) && !rezById.containsKey(newRezId)) {
                        val rPayload = rezervaceCreatePayload(created)
                        operations.add { batch -> batch.set(rezRef, rPayload) }
                        affectedCount++
                    }
                    registerRez(created, rezRef)
                    matchedRez = created
                } else if (!updatedRezIds.contains(matchedRez.id)) {
                    val shouldPromote = !isRealizovaneRezervaceStatus(matchedRez.stav) &&
                        !isStornoRezervaceStatus(matchedRez.stav)
                    val needsStart = matchedRez.datumZahajeni == null && odMillis != null
                    val needsEnd = matchedRez.ukonceniPronajmu == null && doMillis != null
                    val needsTyp = matchedRez.pozadovanyTyp.isBlank() && matchedKoje.isNotEmpty()
                    if (shouldPromote || needsStart || needsEnd || needsTyp) {
                        val patchedRez = matchedRez.copy(
                            stav = if (shouldPromote) STAV_REZERVACE_REALIZOVANE else matchedRez.stav,
                            datumZahajeni = matchedRez.datumZahajeni ?: odMillis,
                            ukonceniPronajmu = matchedRez.ukonceniPronajmu ?: doMillis,
                            pozadovanyTyp = matchedRez.pozadovanyTyp.ifBlank {
                                matchedKoje.firstOrNull()?.typ?.trim().orEmpty()
                            }
                        )
                        val rRef = rezDocRefById[patchedRez.id]
                            ?: userCollection(uid, "rezervace").document(sanitizeDocId(patchedRez.id, "rez"))
                        val rPayload = rezervaceUpdatePayload(patchedRez)
                        operations.add { batch -> batch.update(rRef, rPayload) }
                        updatedRezIds.add(patchedRez.id)
                        registerRez(patchedRez, rRef)
                        matchedRez = patchedRez
                        affectedCount++
                    }
                }

                if (existingPair == null) {
                    val newZakazka = buildZakazkaFromImportEntry(
                        entry = entry,
                        matchedKojeList = matchedKoje,
                        matchedRezervace = matchedRez,
                        nowMs = nowMs
                    ).copy(id = docId)
                    val docRef = userCollection(uid, "zakazky").document(docId)
                    val payload = zakazkaCreatePayload(newZakazka)
                    operations.add { batch -> batch.set(docRef, payload) }
                    processedZakIds.add(docId)
                    affectedCount++
                } else {
                    processedZakIds.add(existingPair.first.id)
                    val cur = existingPair.second
                    val cleanedExistingPolozky = cur.polozky.map { p ->
                        val cleanPopis = stripWordKojeFromText(p.popis).ifBlank { p.popis.trim() }
                        if (cleanPopis != p.popis) p.copy(popis = cleanPopis) else p
                    }
                    val polozkyWereCleaned = cleanedExistingPolozky != cur.polozky
                    val needsPolozky = cleanedExistingPolozky.isEmpty() && matchedKoje.isNotEmpty()
                    val needsKojeId = cur.kojeId.isNullOrBlank() && matchedKoje.isNotEmpty()
                    val validCurrentRezId = cur.rezervaceId?.takeIf { it.isNotBlank() && rezById.containsKey(it) }
                    val targetRezId = validCurrentRezId ?: matchedRez.id.takeIf { it.isNotBlank() }
                    val needsRezId = targetRezId != null && cur.rezervaceId != targetRezId
                    val fallbackPhone = matchedRez.telefon.trim().ifBlank {
                        matchedKoje.firstOrNull()?.najemceKontakt?.trim().orEmpty()
                    }
                    val resolvedEmail = cur.zakaznikEmail.ifBlank { matchedRez.email.trim() }
                    val resolvedInvoiceEmail = cur.zakaznikEmailFaktura.ifBlank { resolvedEmail }
                    val resolvedPhone = cur.zakaznikTelefon.ifBlank { fallbackPhone }
                    val resolvedKontakt = cur.kontakt.ifBlank { resolvedPhone }
                    val resolvedIco = cur.zakaznikIco.ifBlank { matchedRez.ico.trim() }
                    val resolvedDic = cur.zakaznikDic.ifBlank { matchedRez.dic.trim() }
                    val resolvedLokalita = cur.lokalita.ifBlank { matchedRez.adresa.trim() }
                    val resolvedPoznamka = cur.poznamkaObjednavka.ifBlank { matchedRez.zprava.trim() }
                    val resolvedOd = cur.obdobiOd.ifBlank { entry.obdobiOd }
                    val resolvedDo = cur.obdobiDo.ifBlank { entry.obdobiDo }
                    val resolvedDodano = cur.dodano.ifBlank { resolvedOd }
                    val resolvedFakt = cur.fakturaceDatum.ifBlank { resolvedOd }
                    val resolvedKauce = cur.kauceDatum.ifBlank { resolvedOd }

                    val needsFieldBackfill = resolvedEmail != cur.zakaznikEmail ||
                        resolvedInvoiceEmail != cur.zakaznikEmailFaktura ||
                        resolvedPhone != cur.zakaznikTelefon ||
                        resolvedKontakt != cur.kontakt ||
                        resolvedIco != cur.zakaznikIco ||
                        resolvedDic != cur.zakaznikDic ||
                        resolvedLokalita != cur.lokalita ||
                        resolvedPoznamka != cur.poznamkaObjednavka ||
                        resolvedOd != cur.obdobiOd ||
                        resolvedDo != cur.obdobiDo ||
                        resolvedDodano != cur.dodano ||
                        resolvedFakt != cur.fakturaceDatum ||
                        resolvedKauce != cur.kauceDatum

                    if (polozkyWereCleaned || needsPolozky || needsKojeId || needsRezId || needsFieldBackfill) {
                        val patched = cur.copy(
                            rezervaceId = targetRezId,
                            kojeId = cur.kojeId?.takeIf { it.isNotBlank() } ?: matchedKoje.firstOrNull()?.id?.takeIf { it.isNotBlank() },
                            zakaznikEmail = resolvedEmail,
                            zakaznikEmailFaktura = resolvedInvoiceEmail,
                            zakaznikTelefon = resolvedPhone,
                            kontakt = resolvedKontakt,
                            zakaznikIco = resolvedIco,
                            zakaznikDic = resolvedDic,
                            lokalita = resolvedLokalita,
                            poznamkaObjednavka = resolvedPoznamka,
                            obdobiOd = resolvedOd,
                            obdobiDo = resolvedDo,
                            dodano = resolvedDodano,
                            fakturaceDatum = resolvedFakt,
                            kauceDatum = resolvedKauce,
                            polozky = if (needsPolozky) {
                                buildZakazkaPolozkyFromKoje(
                                    matchedKojeList = matchedKoje,
                                    matchedRezervace = matchedRez,
                                    obdobiOd = resolvedOd,
                                    obdobiDo = resolvedDo
                                )
                            } else {
                                cleanedExistingPolozky
                            }
                        )
                        val payload = zakazkaUpdatePayload(patched)
                        val docRef = existingPair.first.reference
                        operations.add { batch -> batch.update(docRef, payload) }
                        affectedCount++
                    }
                }
            }

            // Krok C: Zbývající zakázky v cloudu (mimo přílohu) — odstranit slovo "Koje" z položek a doplnit chybějící vazbu na zákazníka
            for ((doc, cur) in existingZakazkyPairs) {
                if (processedZakIds.contains(doc.id)) continue
                val cleanedPolozky = cur.polozky.map { p ->
                    val cleanPopis = stripWordKojeFromText(p.popis).ifBlank { p.popis.trim() }
                    if (cleanPopis != p.popis) p.copy(popis = cleanPopis) else p
                }
                val polozkyChanged = cleanedPolozky != cur.polozky
                val validRezId = cur.rezervaceId?.takeIf { it.isNotBlank() && rezById.containsKey(it) }
                val fallbackRez = if (validRezId == null) findBestRez(cur.zakaznikJmeno) else null
                val targetRezId = validRezId ?: fallbackRez?.id?.takeIf { it.isNotBlank() }
                val needsRezId = targetRezId != null && cur.rezervaceId != targetRezId
                val fallbackKoje = if (cur.kojeId.isNullOrBlank()) {
                    findAssignedKojeForCustomer(cur.zakaznikJmeno, cleanedKojeList).firstOrNull()
                } else {
                    null
                }
                val targetKojeId = cur.kojeId?.takeIf { it.isNotBlank() } ?: fallbackKoje?.id?.takeIf { it.isNotBlank() }
                val needsKojeId = targetKojeId != null && cur.kojeId != targetKojeId

                if (polozkyChanged || needsRezId || needsKojeId) {
                    val patched = cur.copy(
                        rezervaceId = targetRezId,
                        kojeId = targetKojeId,
                        zakaznikEmail = cur.zakaznikEmail.ifBlank { fallbackRez?.email?.trim().orEmpty() },
                        zakaznikEmailFaktura = cur.zakaznikEmailFaktura.ifBlank { fallbackRez?.email?.trim().orEmpty() },
                        zakaznikTelefon = cur.zakaznikTelefon.ifBlank { fallbackRez?.telefon?.trim().orEmpty() },
                        kontakt = cur.kontakt.ifBlank { fallbackRez?.telefon?.trim().orEmpty() },
                        zakaznikIco = cur.zakaznikIco.ifBlank { fallbackRez?.ico?.trim().orEmpty() },
                        zakaznikDic = cur.zakaznikDic.ifBlank { fallbackRez?.dic?.trim().orEmpty() },
                        lokalita = cur.lokalita.ifBlank { fallbackRez?.adresa?.trim().orEmpty() },
                        polozky = cleanedPolozky
                    )
                    val payload = zakazkaUpdatePayload(patched)
                    operations.add { batch -> batch.update(doc.reference, payload) }
                    affectedCount++
                }
            }

            for (chunk in operations.chunked(300)) {
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            val actor = uzivatel.trim().ifBlank { auth.currentUser?.displayName ?: "Správce" }.take(200)
            if (onlyIfNotMigrated) {
                val markerPayload = mapOf(
                    "uzivatel" to actor,
                    "typZmeny" to "Hromadná změna",
                    "popis" to "Vytvořeno/spárováno zakázek a upraveno označení bez slova Koje ($affectedCount změn, v2.47)",
                    "datumCas" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                try {
                    markerRef.set(markerPayload).await()
                } catch (_: Exception) {
                    // Marker could already be created concurrently by another device
                }
                prefs.edit().putBoolean(localFlag, true).apply()
            } else if (affectedCount > 0) {
                zaznamenejUdalost(
                    "Hromadná změna",
                    "Vytvořeno / spárováno zakázek dle přílohy a odstraněno slovo Koje ($affectedCount změn)",
                    actor
                )
            }

            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(affectedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
        }
    }

    /**
     * Původní metoda importu zakázek z přílohy — nyní sjednocena se spárováním zákazníků a odstraněním slova Koje.
     */
    suspend fun vytvoritZakazkyDlePrilohyV243(
        onlyIfNotMigratedV243: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> = syncZakazkyAndStripKojeV247(
        onlyIfNotMigrated = onlyIfNotMigratedV243,
        uzivatel = uzivatel
    )

    // --- Safe Snapshot Parsers (type-tolerant so mixed Firestore field types never crash a collection Flow) ---

    private fun safeStr(data: Map<String, Any>, key: String, default: String = ""): String {
        val v = data[key] ?: return default
        return when (v) {
            is String -> v
            is Number -> {
                val d = v.toDouble()
                if (d % 1.0 == 0.0) v.toLong().toString() else v.toString()
            }
            is Boolean -> v.toString()
            else -> v.toString()
        }
    }

    private fun safeNullableStr(data: Map<String, Any>, key: String): String? {
        val s = safeStr(data, key, "").trim()
        return s.ifEmpty { null }
    }

    private fun safeBool(data: Map<String, Any>, key: String, default: Boolean = false): Boolean {
        val v = data[key] ?: return default
        return when (v) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true) || v == "1"
            is Number -> v.toInt() != 0
            else -> default
        }
    }

    private fun safeInt(data: Map<String, Any>, key: String, default: Int = 0): Int {
        val v = data[key] ?: return default
        return when (v) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull() ?: default
            else -> default
        }
    }

    private fun safeLong(data: Map<String, Any>, key: String, default: Long = 0L): Long {
        val v = data[key] ?: return default
        return when (v) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull() ?: default
            else -> default
        }
    }

    private fun safeNullableLong(data: Map<String, Any>, key: String): Long? {
        val v = data[key] ?: return null
        return when (v) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull()
            else -> null
        }
    }

    private fun safeNullableInt(data: Map<String, Any>, key: String): Int? {
        val v = data[key] ?: return null
        return when (v) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull()
            else -> null
        }
    }

    private fun parseSkladFromDoc(doc: DocumentSnapshot): Sklad {
        val data = doc.data ?: emptyMap()
        return Sklad(
            id = doc.id,
            oznaceni = safeStr(data, "oznaceni"),
            barva = safeStr(data, "barva", "#B71C1C"),
            popis = safeStr(data, "popis"),
            obrazekUri = safeNullableStr(data, "obrazekUri")
        )
    }

    private fun parseNajemciFromDoc(doc: DocumentSnapshot): List<NajemceZaznam> {
        val raw = doc.get("najemci") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            NajemceZaznam(
                nazev = m["nazev"]?.toString() ?: "",
                predano = m["predano"]?.toString() ?: "",
                vraceno = m["vraceno"]?.toString() ?: "",
                kontejner = m["kontejner"]?.toString() ?: "",
                zakazka = m["zakazka"]?.toString() ?: ""
            )
        }
    }

    private fun parseFotografieFromDoc(doc: DocumentSnapshot): List<String> {
        val data = doc.data ?: emptyMap()
        val raw = data["fotografie"] as? List<*>
        val parsed = raw?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }?.take(4) ?: emptyList()
        if (parsed.isNotEmpty()) return parsed
        val single = safeNullableStr(data, "obrazekUri")
        return if (single != null) listOf(single) else emptyList()
    }

    private fun parseKojeFromDoc(doc: DocumentSnapshot): Koje {
        val data = doc.data ?: emptyMap()
        val stav = safeStr(data, "stav", "Volná")
        val obsazeno = safeBool(data, "obsazeno", stav.equals("Obsazeno", ignoreCase = true))
        val fotos = parseFotografieFromDoc(doc)
        return Koje(
            id = doc.id,
            znaceni = safeStr(data, "znaceni"),
            kod = safeStr(data, "kod"),
            typ = safeStr(data, "typ", "M"),
            popis = safeStr(data, "popis"),
            stav = stav,
            obsazeno = obsazeno,
            najemceJmeno = safeNullableStr(data, "najemceJmeno"),
            najemceKontakt = safeNullableStr(data, "najemceKontakt"),
            najemci = parseNajemciFromDoc(doc),
            fotografie = fotos,
            obrazekUri = safeNullableStr(data, "obrazekUri") ?: fotos.firstOrNull(),
            skladId = safeStr(data, "skladId"),
            mapaX = safeNullableInt(data, "mapaX"),
            mapaY = safeNullableInt(data, "mapaY"),
            mapaSirka = safeNullableInt(data, "mapaSirka"),
            mapaVyska = safeNullableInt(data, "mapaVyska")
        )
    }

    private fun parseRezervaceFromDoc(doc: DocumentSnapshot): Rezervace {
        val data = doc.data ?: emptyMap()
        return Rezervace(
            id = doc.id,
            jmeno = safeStr(data, "jmeno"),
            adresa = safeStr(data, "adresa"),
            ico = safeStr(data, "ico"),
            dic = safeStr(data, "dic"),
            email = safeStr(data, "email"),
            telefon = safeStr(data, "telefon"),
            pozadovanyTyp = safeStr(data, "pozadovanyTyp", "M"),
            delkaNajmu = safeStr(data, "delkaNajmu"),
            cena = safeStr(data, "cena"),
            zprava = safeStr(data, "zprava"),
            datumZahajeni = safeNullableLong(data, "datumZahajeni"),
            ukonceniPronajmu = safeNullableLong(data, "ukonceniPronajmu"),
            datumSchuzky = safeNullableLong(data, "datumSchuzky"),
            op = safeStr(data, "op"),
            platceDph = safeBool(data, "platceDph", false),
            smlouvaOdeslana = safeBool(data, "smlouvaOdeslana", false),
            stav = safeStr(data, "stav", "Nová"),
            datumVytvoreni = safeLong(data, "datumVytvoreni", System.currentTimeMillis())
        )
    }

    private fun parseUdalostFromDoc(doc: DocumentSnapshot): Udalost {
        val data = doc.data ?: emptyMap()
        return Udalost(
            id = doc.id,
            uzivatel = safeStr(data, "uzivatel", "Správce"),
            typZmeny = safeStr(data, "typZmeny", "Změna"),
            popis = safeStr(data, "popis"),
            datumCas = safeLong(data, "datumCas", System.currentTimeMillis())
        )
    }

    private fun parseDokumentFromDoc(doc: DocumentSnapshot): DokumentSablona {
        val data = doc.data ?: emptyMap()
        return DokumentSablona(
            id = doc.id,
            typ = safeStr(data, "typ", doc.id),
            nazev = safeStr(data, "nazev"),
            obsahJson = safeStr(data, "obsahJson", "{}"),
            upraveno = safeBool(data, "upraveno", false)
        )
    }

    private fun parseOdeslaniFromRaw(raw: Any?): List<OdeslaniZaznam> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            OdeslaniZaznam(
                datumCas = m["datumCas"]?.toString() ?: "",
                kanal = m["kanal"]?.toString() ?: "E-mail",
                prijemce = m["prijemce"]?.toString() ?: "",
                prilozenyVop = (m["prilozenyVop"] as? Boolean) ?: false,
                poznamka = m["poznamka"]?.toString() ?: ""
            )
        }
    }

    private fun parseUlozenaSmlouvaFromDoc(doc: DocumentSnapshot): UlozenaSmlouva {
        val data = doc.data ?: emptyMap()
        return UlozenaSmlouva(
            id = doc.id,
            cisloSmlouvy = safeStr(data, "cisloSmlouvy"),
            kojeId = safeNullableStr(data, "kojeId"),
            kojeOznaceni = safeStr(data, "kojeOznaceni"),
            kojeTyp = safeStr(data, "kojeTyp"),
            rezervaceId = safeNullableStr(data, "rezervaceId"),
            najemceJmeno = safeStr(data, "najemceJmeno"),
            najemceAdresa = safeNullableStr(data, "najemceAdresa"),
            najemceIco = safeNullableStr(data, "najemceIco"),
            najemceTelefon = safeNullableStr(data, "najemceTelefon"),
            najemceEmail = safeNullableStr(data, "najemceEmail"),
            cipCislo = safeNullableStr(data, "cipCislo"),
            cipPocetKs = safeNullableStr(data, "cipPocetKs"),
            dobaNajmu = safeStr(data, "dobaNajmu"),
            cenaNajmu = safeStr(data, "cenaNajmu"),
            kauce = safeStr(data, "kauce", "5.000,- Kč"),
            datumPodpisu = safeStr(data, "datumPodpisu"),
            smsCode = safeNullableStr(data, "smsCode"),
            includeLetterhead = safeBool(data, "includeLetterhead", true),
            attachVop = safeBool(data, "attachVop", false),
            podepsano = safeBool(data, "podepsano", false),
            podpisBase64 = safeNullableStr(data, "podpisBase64"),
            podpisPronajimateleBase64 = safeNullableStr(data, "podpisPronajimateleBase64"),
            podepsalZaPronajimatele = safeNullableStr(data, "podepsalZaPronajimatele"),
            souhlasVop = safeBool(data, "souhlasVop", false),
            podpisToken = safeNullableStr(data, "podpisToken"),
            podpisStav = safeNullableStr(data, "podpisStav"),
            stav = safeStr(data, "stav", "Uložena"),
            poznamka = safeNullableStr(data, "poznamka"),
            vzorSmlouvyJson = safeNullableStr(data, "vzorSmlouvyJson"),
            vzorVopJson = safeNullableStr(data, "vzorVopJson"),
            zakazkaId = safeNullableStr(data, "zakazkaId"),
            odeslanoKdy = safeNullableStr(data, "odeslanoKdy"),
            odeslanoKanal = safeNullableStr(data, "odeslanoKanal"),
            odeslanoKam = safeNullableStr(data, "odeslanoKam"),
            podepsanoKdy = safeNullableStr(data, "podepsanoKdy"),
            historieOdeslani = parseOdeslaniFromRaw(data["historieOdeslani"]),
            datumVytvoreni = safeLong(data, "datumVytvoreni", System.currentTimeMillis())
        )
    }

    private fun parsePodpisovaZadostFromDoc(doc: DocumentSnapshot): PodpisovaZadost {
        val data = doc.data ?: emptyMap()
        return PodpisovaZadost(
            id = doc.id,
            ownerId = safeStr(data, "ownerId"),
            smlouvaId = safeNullableStr(data, "smlouvaId"),
            zakazkaId = safeNullableStr(data, "zakazkaId"),
            cisloSmlouvy = safeStr(data, "cisloSmlouvy"),
            kojeOznaceni = safeStr(data, "kojeOznaceni"),
            kojeTyp = safeStr(data, "kojeTyp"),
            najemceJmeno = safeStr(data, "najemceJmeno"),
            najemceAdresa = safeNullableStr(data, "najemceAdresa"),
            najemceIco = safeNullableStr(data, "najemceIco"),
            najemceTelefon = safeNullableStr(data, "najemceTelefon"),
            najemceEmail = safeNullableStr(data, "najemceEmail"),
            cipCislo = safeNullableStr(data, "cipCislo"),
            cipPocetKs = safeNullableStr(data, "cipPocetKs"),
            dobaNajmu = safeStr(data, "dobaNajmu"),
            cenaNajmu = safeStr(data, "cenaNajmu"),
            kauce = safeStr(data, "kauce", "5.000,- Kč"),
            datumPodpisu = safeStr(data, "datumPodpisu"),
            attachVop = safeBool(data, "attachVop", true),
            includeLetterhead = safeBool(data, "includeLetterhead", true),
            vzorSmlouvyJson = safeNullableStr(data, "vzorSmlouvyJson"),
            vzorVopJson = safeNullableStr(data, "vzorVopJson"),
            podpisPronajimateleBase64 = safeNullableStr(data, "podpisPronajimateleBase64"),
            podepsalZaPronajimatele = safeNullableStr(data, "podepsalZaPronajimatele"),
            stav = safeStr(data, "stav", "ceka"),
            souhlasVop = safeBool(data, "souhlasVop", false),
            podpisNajemceBase64 = safeNullableStr(data, "podpisNajemceBase64"),
            podepsalJmeno = safeNullableStr(data, "podepsalJmeno"),
            podepsanoKdy = safeNullableStr(data, "podepsanoKdy"),
            platnostDoMs = safeLong(data, "platnostDoMs", System.currentTimeMillis())
        )
    }

    private fun parseZakazkaFromDoc(doc: DocumentSnapshot): Zakazka {
        val data = doc.data ?: emptyMap()
        val polozkyRaw = data["polozky"] as? List<*> ?: emptyList<Any>()
        val polozky = polozkyRaw.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            ZakazkaPolozka(
                kojeId = m["kojeId"]?.toString() ?: "",
                popis = m["popis"]?.toString() ?: "",
                pocet = (m["pocet"] as? Number)?.toDouble() ?: m["pocet"]?.toString()?.toDoubleOrNull() ?: 1.0,
                jednotka = m["jednotka"]?.toString() ?: "ks",
                jednotkovaCena = (m["jednotkovaCena"] as? Number)?.toDouble() ?: m["jednotkovaCena"]?.toString()?.toDoubleOrNull() ?: 0.0,
                dph = (m["dph"] as? Number)?.toInt() ?: m["dph"]?.toString()?.toIntOrNull() ?: 21,
                sleva = (m["sleva"] as? Number)?.toDouble() ?: m["sleva"]?.toString()?.toDoubleOrNull() ?: 0.0,
                komentar = m["komentar"]?.toString() ?: "",
                stav = m["stav"]?.toString() ?: "Předán",
                datumPredani = m["datumPredani"]?.toString() ?: "",
                datumVraceni = m["datumVraceni"]?.toString() ?: "",
                predkontace = m["predkontace"]?.toString() ?: "minisklady"
            )
        }
        val faktRaw = data["fakturaceZaznamy"] as? List<*> ?: emptyList<Any>()
        val fakturace = faktRaw.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            ZakazkaFakturace(
                datum = m["datum"]?.toString() ?: "",
                obdobi = m["obdobi"]?.toString() ?: "",
                castka = m["castka"]?.toString() ?: "",
                poznamka = m["poznamka"]?.toString() ?: ""
            )
        }
        return Zakazka(
            id = doc.id,
            cisloZakazky = safeStr(data, "cisloZakazky"),
            stav = Zakazka.normalizeStav(safeStr(data, "stav")),
            rezervaceId = safeNullableStr(data, "rezervaceId"),
            kojeId = safeNullableStr(data, "kojeId"),
            smlouvaId = safeNullableStr(data, "smlouvaId"),
            smlouvaCislo = safeNullableStr(data, "smlouvaCislo"),
            zakaznikJmeno = safeStr(data, "zakaznikJmeno"),
            zakaznikEmail = safeStr(data, "zakaznikEmail"),
            zakaznikEmailFaktura = safeStr(data, "zakaznikEmailFaktura"),
            zakaznikTelefon = safeStr(data, "zakaznikTelefon"),
            zakaznikIco = safeStr(data, "zakaznikIco"),
            zakaznikDic = safeStr(data, "zakaznikDic"),
            lokalita = safeStr(data, "lokalita"),
            osobaKPrevzeti = safeStr(data, "osobaKPrevzeti"),
            kontakt = safeStr(data, "kontakt"),
            poznamkaObjednavka = safeStr(data, "poznamkaObjednavka"),
            interniPoznamka = safeStr(data, "interniPoznamka"),
            splatnostDni = safeInt(data, "splatnostDni", 14),
            obdobiOd = safeStr(data, "obdobiOd"),
            obdobiDo = safeStr(data, "obdobiDo"),
            dodano = safeStr(data, "dodano"),
            vraceno = safeStr(data, "vraceno"),
            preprava1 = safeStr(data, "preprava1"),
            zpet1 = safeStr(data, "zpet1"),
            fakturaceDatum = safeStr(data, "fakturaceDatum"),
            cipCislo = safeStr(data, "cipCislo"),
            cipPocetKs = safeStr(data, "cipPocetKs", "1"),
            cenovaNabidka = safeStr(data, "cenovaNabidka"),
            protokolTam = safeStr(data, "protokolTam"),
            protokolZpet = safeStr(data, "protokolZpet"),
            kauceDatum = safeStr(data, "kauceDatum"),
            kauceCastka = safeStr(data, "kauceCastka", "5000"),
            kauceVraceniDatum = safeStr(data, "kauceVraceniDatum"),
            kauceVraceniCastka = safeStr(data, "kauceVraceniCastka"),
            smlouvaOdeslana = safeBool(data, "smlouvaOdeslana", false),
            smlouvaOdeslanaKdy = safeNullableStr(data, "smlouvaOdeslanaKdy"),
            smlouvaOdeslanaKanal = safeNullableStr(data, "smlouvaOdeslanaKanal"),
            smlouvaOdeslanaKam = safeNullableStr(data, "smlouvaOdeslanaKam"),
            smlouvaPodepsana = safeBool(data, "smlouvaPodepsana", false),
            smlouvaPodepsanaKdy = safeNullableStr(data, "smlouvaPodepsanaKdy"),
            vopPrilozeny = safeBool(data, "vopPrilozeny", false),
            includeLetterhead = safeBool(data, "includeLetterhead", true),
            cipPredan = safeBool(data, "cipPredan", false),
            kauceSlozena = safeBool(data, "kauceSlozena", false),
            polozky = polozky,
            fakturaceZaznamy = fakturace,
            historieOdeslani = parseOdeslaniFromRaw(data["historieOdeslani"]),
            vyklizeni = parseVyklizeniFromRaw(data["vyklizeni"]),
            datumVytvoreni = safeLong(data, "datumVytvoreni", System.currentTimeMillis())
        )
    }

    private fun parseVyklizeniPrilohaFromRaw(raw: Any?): VyklizeniPrilohaRef {
        val m = raw as? Map<*, *> ?: return VyklizeniPrilohaRef()
        return VyklizeniPrilohaRef(
            id = m["id"]?.toString()?.trim().orEmpty(),
            nazev = m["nazev"]?.toString()?.trim().orEmpty(),
            mimeType = m["mimeType"]?.toString()?.trim().orEmpty(),
            velikost = (m["velikost"] as? Number)?.toLong() ?: m["velikost"]?.toString()?.toLongOrNull() ?: 0L,
            chunkCount = (m["chunkCount"] as? Number)?.toInt() ?: m["chunkCount"]?.toString()?.toIntOrNull() ?: 0,
            nahledBase64 = m["nahledBase64"]?.toString()?.trim().orEmpty(),
            pridanoKdy = m["pridanoKdy"]?.toString()?.trim().orEmpty()
        )
    }

    private fun parseVyklizeniFromRaw(raw: Any?): ZakazkaVyklizeni {
        val m = raw as? Map<*, *> ?: return ZakazkaVyklizeni()
        val pritomniRaw = (m["pritomni"] as? List<*>)?.map { it?.toString()?.trim().orEmpty() } ?: emptyList()
        val pritomniTelefonyRaw = (m["pritomniTelefony"] as? List<*>)?.map { it?.toString()?.trim().orEmpty() } ?: emptyList()
        val fotoRaw = (m["fotografie"] as? List<*>)?.map { parseVyklizeniPrilohaFromRaw(it) } ?: emptyList()
        val videaRaw = (m["videa"] as? List<*>)?.map { parseVyklizeniPrilohaFromRaw(it) } ?: emptyList()
        val pdfRaw = (m["dokumentyPdf"] as? List<*>)?.map { parseVyklizeniPrilohaFromRaw(it) } ?: emptyList()
        return ZakazkaVyklizeni(
            datumVyklizeni = m["datumVyklizeni"]?.toString()?.trim().orEmpty(),
            pritomni = pritomniRaw,
            pritomniTelefony = pritomniTelefonyRaw,
            fotografie = fotoRaw,
            videa = videaRaw,
            dokumentyPdf = pdfRaw,
            poznamka = m["poznamka"]?.toString()?.trim().orEmpty()
        ).normalized()
    }

    // --- Local cache helpers (for smooth migration & offline snapshot backup) ---

    private data class LegacyCache(
        val sklady: List<Sklad>,
        val koje: List<Koje>,
        val rezervace: List<Rezervace>
    )

    private fun loadLegacyLocalCache(): LegacyCache {
        val sklady = mutableListOf<Sklad>()
        val koje = mutableListOf<Koje>()
        val rezervace = mutableListOf<Rezervace>()
        try {
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            prefs.getString("cached_sklady", null)?.let { str ->
                val arr = JSONArray(str)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    sklady.add(
                        Sklad(
                            id = o.optString("id"),
                            oznaceni = o.optString("oznaceni"),
                            barva = o.optString("barva", "#B71C1C"),
                            popis = o.optString("popis", ""),
                            obrazekUri = o.optString("obrazekUri").ifEmpty { null }
                        )
                    )
                }
            }
            prefs.getString("cached_koje", null)?.let { str ->
                val arr = JSONArray(str)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val najemciList = mutableListOf<NajemceZaznam>()
                    o.optJSONArray("najemci")?.let { nArr ->
                        for (j in 0 until nArr.length()) {
                            val no = nArr.optJSONObject(j) ?: continue
                            najemciList.add(
                                NajemceZaznam(
                                    nazev = no.optString("nazev", ""),
                                    predano = no.optString("predano", ""),
                                    vraceno = no.optString("vraceno", ""),
                                    kontejner = no.optString("kontejner", ""),
                                    zakazka = no.optString("zakazka", "")
                                )
                            )
                        }
                    }
                    val fotosList = mutableListOf<String>()
                    o.optJSONArray("fotografie")?.let { fArr ->
                        for (j in 0 until fArr.length()) {
                            val u = fArr.optString(j, "").trim()
                            if (u.isNotEmpty() && fotosList.size < 4) fotosList.add(u)
                        }
                    }
                    val singleImg = o.optString("obrazekUri").ifEmpty { null }
                    if (fotosList.isEmpty() && singleImg != null) fotosList.add(singleImg)
                    koje.add(
                        Koje(
                            id = o.optString("id"),
                            znaceni = o.optString("znaceni"),
                            kod = o.optString("kod", ""),
                            typ = o.optString("typ", "M"),
                            popis = o.optString("popis", ""),
                            stav = o.optString("stav", "Volná"),
                            obsazeno = o.optBoolean("obsazeno", false),
                            najemceJmeno = o.optString("najemceJmeno").ifEmpty { null },
                            najemceKontakt = o.optString("najemceKontakt").ifEmpty { null },
                            najemci = najemciList,
                            fotografie = fotosList,
                            skladId = o.optString("skladId", ""),
                            obrazekUri = singleImg ?: fotosList.firstOrNull(),
                            mapaX = if (o.has("mapaX") && !o.isNull("mapaX")) o.optInt("mapaX") else null,
                            mapaY = if (o.has("mapaY") && !o.isNull("mapaY")) o.optInt("mapaY") else null,
                            mapaSirka = if (o.has("mapaSirka") && !o.isNull("mapaSirka")) o.optInt("mapaSirka") else null,
                            mapaVyska = if (o.has("mapaVyska") && !o.isNull("mapaVyska")) o.optInt("mapaVyska") else null
                        )
                    )
                }
            }
            prefs.getString("cached_rezervace", null)?.let { str ->
                val arr = JSONArray(str)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    rezervace.add(
                        Rezervace(
                            id = o.optString("id"),
                            jmeno = o.optString("jmeno"),
                            adresa = o.optString("adresa", ""),
                            ico = o.optString("ico", ""),
                            dic = o.optString("dic", ""),
                            email = o.optString("email"),
                            telefon = o.optString("telefon"),
                            pozadovanyTyp = o.optString("pozadovanyTyp", "M"),
                            delkaNajmu = o.optString("delkaNajmu", ""),
                            cena = o.optString("cena", ""),
                            zprava = o.optString("zprava", ""),
                            datumZahajeni = if (o.has("datumZahajeni") && !o.isNull("datumZahajeni")) o.optLong("datumZahajeni") else null,
                            ukonceniPronajmu = if (o.has("ukonceniPronajmu") && !o.isNull("ukonceniPronajmu")) o.optLong("ukonceniPronajmu") else null,
                            platceDph = o.optBoolean("platceDph", false),
                            stav = o.optString("stav", "Nová"),
                            datumVytvoreni = o.optLong("datumVytvoreni", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("MiniskladyRepo", "Could not read legacy local cache: ${e.message}")
        }
        return LegacyCache(sklady, koje, rezervace)
    }

    private fun saveSkladyCache(list: List<Sklad>) {
        try {
            val arr = JSONArray()
            for (s in list) {
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("oznaceni", s.oznaceni)
                    put("barva", s.barva)
                    put("popis", s.popis)
                    put("obrazekUri", s.obrazekUri ?: "")
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_sklady", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun saveKojeCache(list: List<Koje>) {
        try {
            val arr = JSONArray()
            for (k in list) {
                arr.put(JSONObject().apply {
                    put("id", k.id)
                    put("znaceni", k.znaceni)
                    put("kod", k.kod)
                    put("typ", k.typ)
                    put("popis", k.popis)
                    put("stav", k.stav)
                    put("obsazeno", k.obsazeno)
                    put("najemceJmeno", k.najemceJmeno ?: "")
                    put("najemceKontakt", k.najemceKontakt ?: "")
                    put("najemci", JSONArray().apply {
                        for (n in k.najemci) {
                            put(JSONObject().apply {
                                put("nazev", n.nazev)
                                put("predano", n.predano)
                                put("vraceno", n.vraceno)
                                put("kontejner", n.kontejner)
                                put("zakazka", n.zakazka)
                            })
                        }
                    })
                    put("fotografie", JSONArray().apply {
                        for (u in k.fotografie.take(4)) {
                            if (u.length <= 4096) put(u)
                        }
                    })
                    put("skladId", k.skladId)
                    put("obrazekUri", k.obrazekUri?.takeIf { it.length <= 4096 } ?: "")
                    if (k.mapaX != null) put("mapaX", k.mapaX)
                    if (k.mapaY != null) put("mapaY", k.mapaY)
                    if (k.mapaSirka != null) put("mapaSirka", k.mapaSirka)
                    if (k.mapaVyska != null) put("mapaVyska", k.mapaVyska)
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_koje", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun saveRezervaceCache(list: List<Rezervace>) {
        try {
            val arr = JSONArray()
            for (r in list) {
                arr.put(JSONObject().apply {
                    put("id", r.id)
                    put("jmeno", r.jmeno)
                    put("adresa", r.adresa)
                    put("ico", r.ico)
                    put("dic", r.dic)
                    put("email", r.email)
                    put("telefon", r.telefon)
                    put("pozadovanyTyp", r.pozadovanyTyp)
                    put("delkaNajmu", r.delkaNajmu)
                    put("cena", r.cena)
                    put("zprava", r.zprava)
                    if (r.datumZahajeni != null) put("datumZahajeni", r.datumZahajeni)
                    if (r.ukonceniPronajmu != null) put("ukonceniPronajmu", r.ukonceniPronajmu)
                    put("platceDph", r.platceDph)
                    put("stav", r.stav)
                    put("datumVytvoreni", r.datumVytvoreni)
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_rezervace", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun saveZakazkyCache(list: List<Zakazka>) {
        try {
            val arr = JSONArray()
            for (z in list.take(500)) {
                arr.put(JSONObject().apply {
                    put("id", z.id)
                    put("cisloZakazky", z.cisloZakazky)
                    put("stav", z.stav)
                    put("rezervaceId", z.rezervaceId ?: "")
                    put("kojeId", z.kojeId ?: "")
                    put("smlouvaId", z.smlouvaId ?: "")
                    put("smlouvaCislo", z.smlouvaCislo ?: "")
                    put("zakaznikJmeno", z.zakaznikJmeno)
                    put("zakaznikEmail", z.zakaznikEmail)
                    put("zakaznikTelefon", z.zakaznikTelefon)
                    put("obdobiOd", z.obdobiOd)
                    put("obdobiDo", z.obdobiDo)
                    put("smlouvaOdeslana", z.smlouvaOdeslana)
                    put("smlouvaPodepsana", z.smlouvaPodepsana)
                    put("datumVytvoreni", z.datumVytvoreni)
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_zakazky", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun loadCachedZakazky(): List<Zakazka> {
        val out = mutableListOf<Zakazka>()
        try {
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            prefs.getString("cached_zakazky", null)?.let { str ->
                val arr = JSONArray(str)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(
                        Zakazka(
                            id = o.optString("id"),
                            cisloZakazky = o.optString("cisloZakazky"),
                            stav = Zakazka.normalizeStav(o.optString("stav")),
                            rezervaceId = o.optString("rezervaceId").ifEmpty { null },
                            kojeId = o.optString("kojeId").ifEmpty { null },
                            smlouvaId = o.optString("smlouvaId").ifEmpty { null },
                            smlouvaCislo = o.optString("smlouvaCislo").ifEmpty { null },
                            zakaznikJmeno = o.optString("zakaznikJmeno"),
                            zakaznikEmail = o.optString("zakaznikEmail"),
                            zakaznikTelefon = o.optString("zakaznikTelefon"),
                            obdobiOd = o.optString("obdobiOd"),
                            obdobiDo = o.optString("obdobiDo"),
                            smlouvaOdeslana = o.optBoolean("smlouvaOdeslana", false),
                            smlouvaPodepsana = o.optBoolean("smlouvaPodepsana", false),
                            datumVytvoreni = o.optLong("datumVytvoreni", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return out
    }

    private fun saveSmlouvyCache(list: List<UlozenaSmlouva>) {
        try {
            val arr = JSONArray()
            for (s in list.take(300)) {
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("cisloSmlouvy", s.cisloSmlouvy)
                    put("kojeId", s.kojeId ?: "")
                    put("kojeOznaceni", s.kojeOznaceni)
                    put("kojeTyp", s.kojeTyp)
                    put("najemceJmeno", s.najemceJmeno)
                    put("najemceTelefon", s.najemceTelefon ?: "")
                    put("najemceEmail", s.najemceEmail ?: "")
                    put("dobaNajmu", s.dobaNajmu)
                    put("cenaNajmu", s.cenaNajmu)
                    put("stav", s.stav)
                    put("podepsano", s.podepsano)
                    put("datumVytvoreni", s.datumVytvoreni)
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_smlouvy", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun loadCachedKoje(): List<Koje> = loadLegacyLocalCache().koje
    fun loadCachedRezervace(): List<Rezervace> = loadLegacyLocalCache().rezervace
    fun loadCachedSklady(): List<Sklad> = loadLegacyLocalCache().sklady

    private fun defaultSklady() = listOf(
        Sklad(id = DEFAULT_SKLAD_ID, oznaceni = DEFAULT_SKLAD_NAME, barva = "#8c1435", popis = "Hlavní skladovací areál Minisklady")
    )

    private fun defaultKoje(): List<Koje> = emptyList()

    private fun defaultRezervace(): List<Rezervace> = emptyList()
}
