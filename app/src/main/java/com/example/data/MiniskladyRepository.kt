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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    val list = snapshot.documents.map { doc ->
                        try {
                            doc.toObject(Sklad::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseSkladFromDoc(doc)
                        } catch (_: Exception) {
                            parseSkladFromDoc(doc)
                        }
                    }.sortedBy { it.oznaceni }
                    saveSkladyCache(list)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateFirestoreStatus(false, ex.localizedMessage ?: "Chyba čtení skladů")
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    val list = snapshot.documents.map { doc ->
                        try {
                            doc.toObject(Koje::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseKojeFromDoc(doc)
                        } catch (_: Exception) {
                            parseKojeFromDoc(doc)
                        }
                    }.sortedWith(
                        compareBy<Koje>({ it.kod.trim().toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni })
                    )
                    saveKojeCache(list)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateFirestoreStatus(false, ex.localizedMessage ?: "Chyba čtení kójí")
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    val list = snapshot.documents.map { doc ->
                        try {
                            doc.toObject(Rezervace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseRezervaceFromDoc(doc)
                        } catch (_: Exception) {
                            parseRezervaceFromDoc(doc)
                        }
                    }.sortedByDescending { it.datumVytvoreni }
                    saveRezervaceCache(list)
                    list
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateFirestoreStatus(false, ex.localizedMessage ?: "Chyba čtení rezervací")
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    snapshot.documents.map { doc ->
                        try {
                            doc.toObject(Udalost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseUdalostFromDoc(doc)
                        } catch (_: Exception) {
                            parseUdalostFromDoc(doc)
                        }
                    }.sortedByDescending { it.datumCas }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                        FirebaseManager.updateFirestoreStatus(false, ex.localizedMessage ?: "Chyba čtení událostí")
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    snapshot.documents.map { doc ->
                        try {
                            doc.toObject(DokumentSablona::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseDokumentFromDoc(doc)
                        } catch (_: Exception) {
                            parseDokumentFromDoc(doc)
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    snapshot.documents.map { doc ->
                        try {
                            doc.toObject(UlozenaSmlouva::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                                ?: parseUlozenaSmlouvaFromDoc(doc)
                        } catch (_: Exception) {
                            parseUlozenaSmlouvaFromDoc(doc)
                        }
                    }.sortedByDescending { it.datumVytvoreni }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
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
                    FirebaseManager.updateFirestoreStatus(true, null)
                    snapshot.documents.map { doc ->
                        parseZakazkaFromDoc(doc)
                    }.sortedByDescending { it.datumVytvoreni }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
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
            if (nazev.isEmpty() && predano.isEmpty() && vraceno.isEmpty() && kontejner.isEmpty()) {
                null
            } else {
                mapOf(
                    "nazev" to nazev,
                    "predano" to predano,
                    "vraceno" to vraceno,
                    "kontejner" to kontejner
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
            "obsahJson" to obsahJson.take(200_000),
            "upraveno" to upraveno,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

    private fun dokumentUpdatePayload(docId: String, nazev: String, obsahJson: String, upraveno: Boolean): Map<String, Any> =
        mapOf(
            "typ" to docId.trim().take(50),
            "nazev" to nazev.trim().ifBlank { "Šablona" }.take(200),
            "obsahJson" to obsahJson.take(200_000),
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
     * Vynutí přímé načtení kolekce `rezervace` ze serveru Firestore (se záložním fallbackem na mezipaměť při offline stavu).
     */
    suspend fun overitSynchronizaciZakazniku(): Result<Int> {
        var path = "users/unauthenticated/rezervace"
        return try {
            val uid = requireUserId()
            path = "users/$uid/rezervace"
            val snap = try {
                userCollection(uid, "rezervace").get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                userCollection(uid, "rezervace").get().await()
            }
            val list = snap.documents.map { doc ->
                try {
                    doc.toObject(Rezervace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                        ?: parseRezervaceFromDoc(doc)
                } catch (_: Exception) {
                    parseRezervaceFromDoc(doc)
                }
            }.sortedByDescending { it.datumVytvoreni }
            saveRezervaceCache(list)
            FirebaseManager.updateFirestoreStatus(true, null)
            Result.success(list.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            FirebaseManager.updateFirestoreStatus(false, e.localizedMessage)
            Result.failure(e)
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
     * Jednorázově (hlídáno cloudovým dokumentem `udalosti/ud_v243_zakazky_import`) vytvoří
     * 114 zakázek dle přílohy Zakázky.pdf ve stavu Aktuální a automaticky je propojí
     * s odpovídajícími zákazníky (rezervace) a přiřazenými kójemi.
     * Existující zakázky se stejným číslem nepřepisuje; při ručním spuštění doplní chybějící vazby/položky.
     */
    suspend fun vytvoritZakazkyDlePrilohyV243(
        onlyIfNotMigratedV243: Boolean = true,
        uzivatel: String = "Správce"
    ): Result<Int> {
        var path = "users/unauthenticated/zakazky"
        return try {
            val uid = requireUserId()
            path = "users/$uid/zakazky"
            val prefs = context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
            val localFlag = "zakazky_import_v243_$uid"
            val markerRef = userCollection(uid, "udalosti").document("ud_v243_zakazky_import")

            if (onlyIfNotMigratedV243) {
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

            val existingZakazkyPairs = existingZakazkySnap.documents.map { doc -> doc to parseZakazkaFromDoc(doc) }
            val allKoje = existingKojeSnap.documents.map { doc -> parseKojeFromDoc(doc) }
            val allRez = existingRezSnap.documents.map { doc -> parseRezervaceFromDoc(doc) }

            val existingByNum = linkedMapOf<String, Pair<DocumentSnapshot, Zakazka>>()
            val existingById = linkedMapOf<String, Pair<DocumentSnapshot, Zakazka>>()
            for (pair in existingZakazkyPairs) {
                val num = pair.second.cisloZakazky.trim()
                if (num.isNotEmpty() && !existingByNum.containsKey(num)) {
                    existingByNum[num] = pair
                }
                existingById[pair.first.id] = pair
            }

            val rezByKey = linkedMapOf<String, MutableList<Rezervace>>()
            for (r in allRez) {
                val key = canonicalPersonMatchKey(r.jmeno)
                if (key.isNotEmpty()) {
                    rezByKey.getOrPut(key) { mutableListOf() }.add(r)
                }
            }
            for ((_, list) in rezByKey) {
                list.sortByDescending { r ->
                    (if (isRealizovaneRezervaceStatus(r.stav)) 10 else 0) +
                        (if (r.email.isNotBlank()) 3 else 0) +
                        (if (r.telefon.isNotBlank()) 3 else 0) +
                        (if (r.ico.isNotBlank()) 2 else 0)
                }
            }

            val nowMs = System.currentTimeMillis()
            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            var affectedCount = 0

            for (entry in ZAKAZKY_IMPORT_BATCH_V243) {
                val docId = sanitizeDocId(buildImportZakazkaDocId(entry.cisloZakazky), "zak_imp")
                val existingPair = existingByNum[entry.cisloZakazky.trim()] ?: existingById[docId]
                val matchedKoje = findAssignedKojeForCustomer(entry.zakaznikJmeno, allKoje)
                val matchedRez = rezByKey[canonicalPersonMatchKey(entry.zakaznikJmeno)]?.firstOrNull()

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
                    affectedCount++
                } else if (!onlyIfNotMigratedV243) {
                    val cur = existingPair.second
                    val needsPolozky = cur.polozky.isEmpty() && matchedKoje.isNotEmpty()
                    val needsKojeId = cur.kojeId.isNullOrBlank() && matchedKoje.isNotEmpty()
                    val needsRezId = cur.rezervaceId.isNullOrBlank() && matchedRez != null
                    val needsContact = (cur.zakaznikEmail.isBlank() && !matchedRez?.email.isNullOrBlank()) ||
                        (cur.zakaznikTelefon.isBlank() && (!matchedRez?.telefon.isNullOrBlank() || !matchedKoje.firstOrNull()?.najemceKontakt.isNullOrBlank())) ||
                        (cur.zakaznikIco.isBlank() && !matchedRez?.ico.isNullOrBlank())
                    if (needsPolozky || needsKojeId || needsRezId || needsContact) {
                        val fallbackPhone = matchedRez?.telefon?.trim().orEmpty().ifBlank {
                            matchedKoje.firstOrNull()?.najemceKontakt?.trim().orEmpty()
                        }
                        val patched = cur.copy(
                            rezervaceId = cur.rezervaceId?.takeIf { it.isNotBlank() } ?: matchedRez?.id?.takeIf { it.isNotBlank() },
                            kojeId = cur.kojeId?.takeIf { it.isNotBlank() } ?: matchedKoje.firstOrNull()?.id?.takeIf { it.isNotBlank() },
                            zakaznikEmail = cur.zakaznikEmail.ifBlank { matchedRez?.email?.trim().orEmpty() },
                            zakaznikEmailFaktura = cur.zakaznikEmailFaktura.ifBlank { matchedRez?.email?.trim().orEmpty() },
                            zakaznikTelefon = cur.zakaznikTelefon.ifBlank { fallbackPhone },
                            kontakt = cur.kontakt.ifBlank { fallbackPhone },
                            zakaznikIco = cur.zakaznikIco.ifBlank { matchedRez?.ico?.trim().orEmpty() },
                            zakaznikDic = cur.zakaznikDic.ifBlank { matchedRez?.dic?.trim().orEmpty() },
                            lokalita = cur.lokalita.ifBlank { matchedRez?.adresa?.trim().orEmpty() },
                            polozky = if (needsPolozky) {
                                buildZakazkaPolozkyFromKoje(
                                    matchedKojeList = matchedKoje,
                                    matchedRezervace = matchedRez,
                                    obdobiOd = cur.obdobiOd.ifBlank { entry.obdobiOd },
                                    obdobiDo = cur.obdobiDo.ifBlank { entry.obdobiDo }
                                )
                            } else {
                                cur.polozky
                            }
                        )
                        val payload = zakazkaUpdatePayload(patched)
                        val docRef = existingPair.first.reference
                        operations.add { batch -> batch.update(docRef, payload) }
                        affectedCount++
                    }
                }
            }

            for (chunk in operations.chunked(300)) {
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            val actor = uzivatel.trim().ifBlank { auth.currentUser?.displayName ?: "Správce" }.take(200)
            if (onlyIfNotMigratedV243) {
                val markerPayload = mapOf(
                    "uzivatel" to actor,
                    "typZmeny" to "Hromadná změna",
                    "popis" to "Importováno $affectedCount zakázek dle přílohy (v2.43)",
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
                    "Vytvořeno / doplněno $affectedCount zakázek dle přílohy",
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

    // --- Safe Snapshot Parsers ---

    private fun parseSkladFromDoc(doc: DocumentSnapshot): Sklad {
        return Sklad(
            id = doc.id,
            oznaceni = doc.getString("oznaceni") ?: "",
            barva = doc.getString("barva") ?: "#B71C1C",
            popis = doc.getString("popis") ?: "",
            obrazekUri = doc.getString("obrazekUri")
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
                kontejner = m["kontejner"]?.toString() ?: ""
            )
        }
    }

    private fun parseFotografieFromDoc(doc: DocumentSnapshot): List<String> {
        val raw = doc.get("fotografie") as? List<*>
        val parsed = raw?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }?.take(4) ?: emptyList()
        if (parsed.isNotEmpty()) return parsed
        val single = doc.getString("obrazekUri")?.trim()?.takeIf { it.isNotEmpty() }
        return if (single != null) listOf(single) else emptyList()
    }

    private fun parseKojeFromDoc(doc: DocumentSnapshot): Koje {
        val data = doc.data ?: emptyMap()
        val stav = doc.getString("stav") ?: "Volná"
        val obsazeno = doc.getBoolean("obsazeno") ?: stav.equals("Obsazeno", ignoreCase = true)
        val fotos = parseFotografieFromDoc(doc)
        return Koje(
            id = doc.id,
            znaceni = doc.getString("znaceni") ?: "",
            kod = doc.getString("kod") ?: "",
            typ = doc.getString("typ") ?: "M",
            popis = doc.getString("popis") ?: "",
            stav = stav,
            obsazeno = obsazeno,
            najemceJmeno = doc.getString("najemceJmeno"),
            najemceKontakt = doc.getString("najemceKontakt"),
            najemci = parseNajemciFromDoc(doc),
            fotografie = fotos,
            obrazekUri = doc.getString("obrazekUri") ?: fotos.firstOrNull(),
            skladId = doc.getString("skladId") ?: "",
            mapaX = (data["mapaX"] as? Number)?.toInt(),
            mapaY = (data["mapaY"] as? Number)?.toInt(),
            mapaSirka = (data["mapaSirka"] as? Number)?.toInt(),
            mapaVyska = (data["mapaVyska"] as? Number)?.toInt()
        )
    }

    private fun parseRezervaceFromDoc(doc: DocumentSnapshot): Rezervace {
        val data = doc.data ?: emptyMap()
        return Rezervace(
            id = doc.id,
            jmeno = doc.getString("jmeno") ?: "",
            adresa = doc.getString("adresa") ?: "",
            ico = doc.getString("ico") ?: "",
            dic = doc.getString("dic") ?: "",
            email = doc.getString("email") ?: "",
            telefon = doc.getString("telefon") ?: "",
            pozadovanyTyp = doc.getString("pozadovanyTyp") ?: "M",
            delkaNajmu = doc.getString("delkaNajmu") ?: "",
            cena = doc.getString("cena") ?: "",
            zprava = doc.getString("zprava") ?: "",
            datumZahajeni = (data["datumZahajeni"] as? Number)?.toLong(),
            ukonceniPronajmu = (data["ukonceniPronajmu"] as? Number)?.toLong(),
            datumSchuzky = (data["datumSchuzky"] as? Number)?.toLong(),
            op = doc.getString("op") ?: "",
            platceDph = doc.getBoolean("platceDph") ?: false,
            smlouvaOdeslana = doc.getBoolean("smlouvaOdeslana") ?: false,
            stav = doc.getString("stav") ?: "Nová",
            datumVytvoreni = (data["datumVytvoreni"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun parseUdalostFromDoc(doc: DocumentSnapshot): Udalost {
        val data = doc.data ?: emptyMap()
        return Udalost(
            id = doc.id,
            uzivatel = doc.getString("uzivatel") ?: "Správce",
            typZmeny = doc.getString("typZmeny") ?: "Změna",
            popis = doc.getString("popis") ?: "",
            datumCas = (data["datumCas"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun parseDokumentFromDoc(doc: DocumentSnapshot): DokumentSablona = DokumentSablona(
        id = doc.id,
        typ = doc.getString("typ") ?: doc.id,
        nazev = doc.getString("nazev") ?: "",
        obsahJson = doc.getString("obsahJson") ?: "{}",
        upraveno = doc.getBoolean("upraveno") ?: false
    )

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
            cisloSmlouvy = doc.getString("cisloSmlouvy") ?: "",
            kojeId = doc.getString("kojeId"),
            kojeOznaceni = doc.getString("kojeOznaceni") ?: "",
            kojeTyp = doc.getString("kojeTyp") ?: "",
            rezervaceId = doc.getString("rezervaceId"),
            najemceJmeno = doc.getString("najemceJmeno") ?: "",
            najemceAdresa = doc.getString("najemceAdresa"),
            najemceIco = doc.getString("najemceIco"),
            najemceTelefon = doc.getString("najemceTelefon"),
            najemceEmail = doc.getString("najemceEmail"),
            cipCislo = doc.getString("cipCislo"),
            cipPocetKs = doc.getString("cipPocetKs"),
            dobaNajmu = doc.getString("dobaNajmu") ?: "",
            cenaNajmu = doc.getString("cenaNajmu") ?: "",
            kauce = doc.getString("kauce") ?: "5.000,- Kč",
            datumPodpisu = doc.getString("datumPodpisu") ?: "",
            smsCode = doc.getString("smsCode"),
            includeLetterhead = doc.getBoolean("includeLetterhead") ?: true,
            attachVop = doc.getBoolean("attachVop") ?: false,
            podepsano = doc.getBoolean("podepsano") ?: false,
            podpisBase64 = doc.getString("podpisBase64"),
            stav = doc.getString("stav") ?: "Uložena",
            poznamka = doc.getString("poznamka"),
            vzorSmlouvyJson = doc.getString("vzorSmlouvyJson"),
            vzorVopJson = doc.getString("vzorVopJson"),
            zakazkaId = doc.getString("zakazkaId"),
            odeslanoKdy = doc.getString("odeslanoKdy"),
            odeslanoKanal = doc.getString("odeslanoKanal"),
            odeslanoKam = doc.getString("odeslanoKam"),
            podepsanoKdy = doc.getString("podepsanoKdy"),
            historieOdeslani = parseOdeslaniFromRaw(data["historieOdeslani"]),
            datumVytvoreni = (data["datumVytvoreni"] as? Number)?.toLong() ?: System.currentTimeMillis()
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
                pocet = (m["pocet"] as? Number)?.toDouble() ?: 1.0,
                jednotka = m["jednotka"]?.toString() ?: "ks",
                jednotkovaCena = (m["jednotkovaCena"] as? Number)?.toDouble() ?: 0.0,
                dph = (m["dph"] as? Number)?.toInt() ?: 21,
                sleva = (m["sleva"] as? Number)?.toDouble() ?: 0.0,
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
            cisloZakazky = doc.getString("cisloZakazky") ?: "",
            stav = Zakazka.normalizeStav(doc.getString("stav")),
            rezervaceId = doc.getString("rezervaceId"),
            kojeId = doc.getString("kojeId"),
            smlouvaId = doc.getString("smlouvaId"),
            smlouvaCislo = doc.getString("smlouvaCislo"),
            zakaznikJmeno = doc.getString("zakaznikJmeno") ?: "",
            zakaznikEmail = doc.getString("zakaznikEmail") ?: "",
            zakaznikEmailFaktura = doc.getString("zakaznikEmailFaktura") ?: "",
            zakaznikTelefon = doc.getString("zakaznikTelefon") ?: "",
            zakaznikIco = doc.getString("zakaznikIco") ?: "",
            zakaznikDic = doc.getString("zakaznikDic") ?: "",
            lokalita = doc.getString("lokalita") ?: "",
            osobaKPrevzeti = doc.getString("osobaKPrevzeti") ?: "",
            kontakt = doc.getString("kontakt") ?: "",
            poznamkaObjednavka = doc.getString("poznamkaObjednavka") ?: "",
            interniPoznamka = doc.getString("interniPoznamka") ?: "",
            splatnostDni = (data["splatnostDni"] as? Number)?.toInt() ?: 14,
            obdobiOd = doc.getString("obdobiOd") ?: "",
            obdobiDo = doc.getString("obdobiDo") ?: "",
            dodano = doc.getString("dodano") ?: "",
            vraceno = doc.getString("vraceno") ?: "",
            preprava1 = doc.getString("preprava1") ?: "",
            zpet1 = doc.getString("zpet1") ?: "",
            fakturaceDatum = doc.getString("fakturaceDatum") ?: "",
            cipCislo = doc.getString("cipCislo") ?: "",
            cipPocetKs = doc.getString("cipPocetKs") ?: "1",
            cenovaNabidka = doc.getString("cenovaNabidka") ?: "",
            protokolTam = doc.getString("protokolTam") ?: "",
            protokolZpet = doc.getString("protokolZpet") ?: "",
            kauceDatum = doc.getString("kauceDatum") ?: "",
            kauceCastka = doc.getString("kauceCastka") ?: "5000",
            kauceVraceniDatum = doc.getString("kauceVraceniDatum") ?: "",
            kauceVraceniCastka = doc.getString("kauceVraceniCastka") ?: "",
            smlouvaOdeslana = doc.getBoolean("smlouvaOdeslana") ?: false,
            smlouvaOdeslanaKdy = doc.getString("smlouvaOdeslanaKdy"),
            smlouvaOdeslanaKanal = doc.getString("smlouvaOdeslanaKanal"),
            smlouvaOdeslanaKam = doc.getString("smlouvaOdeslanaKam"),
            smlouvaPodepsana = doc.getBoolean("smlouvaPodepsana") ?: false,
            smlouvaPodepsanaKdy = doc.getString("smlouvaPodepsanaKdy"),
            vopPrilozeny = doc.getBoolean("vopPrilozeny") ?: false,
            includeLetterhead = doc.getBoolean("includeLetterhead") ?: true,
            cipPredan = doc.getBoolean("cipPredan") ?: false,
            kauceSlozena = doc.getBoolean("kauceSlozena") ?: false,
            polozky = polozky,
            fakturaceZaznamy = fakturace,
            historieOdeslani = parseOdeslaniFromRaw(data["historieOdeslani"]),
            datumVytvoreni = (data["datumVytvoreni"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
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
                                    kontejner = no.optString("kontejner", "")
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

    private fun defaultSklady() = listOf(
        Sklad(id = DEFAULT_SKLAD_ID, oznaceni = DEFAULT_SKLAD_NAME, barva = "#8c1435", popis = "Hlavní skladovací areál Minisklady")
    )

    private fun defaultKoje(): List<Koje> = emptyList()

    private fun defaultRezervace(): List<Rezervace> = emptyList()
}
