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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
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
                    }.sortedBy { it.znaceni }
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

    private fun kojeCreatePayload(koje: Koje): Map<String, Any> {
        val stav = koje.stav.trim().ifBlank { "Volná" }.take(50)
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
            "obrazekUri" to koje.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 },
            "skladId" to koje.skladId.trim().take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun kojeUpdatePayload(koje: Koje): Map<String, Any?> {
        val stav = koje.stav.trim().ifBlank { "Volná" }.take(50)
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
            "obrazekUri" to koje.obrazekUri?.takeIf { it.isNotBlank() && it.length <= 600000 },
            "skladId" to koje.skladId.trim().take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun rezervaceCreatePayload(rezervace: Rezervace): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "jmeno" to rezervace.jmeno.trim().ifBlank { "Zákazník" }.take(200),
            "email" to rezervace.email.trim().take(200),
            "telefon" to rezervace.telefon.trim().take(100),
            "pozadovanyTyp" to rezervace.pozadovanyTyp.trim().take(50),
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
            "email" to rezervace.email.trim().take(200),
            "telefon" to rezervace.telefon.trim().take(100),
            "pozadovanyTyp" to rezervace.pozadovanyTyp.trim().take(50),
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
            docRef.set(kojeCreatePayload(koje)).await()
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Vložení", "Přidána kóje ${koje.znaceni}", uzivatel)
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
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(kojeUpdatePayload(koje)).await()
            } else {
                docRef.set(kojeCreatePayload(koje)).await()
            }
            FirebaseManager.updateFirestoreStatus(true, null)
            zaznamenejUdalost("Úprava", "Upravena kóje ${koje.znaceni}", uzivatel)
            Result.success(Unit)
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
            val kojeToUpload = cached.koje.ifEmpty {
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

    private fun parseKojeFromDoc(doc: DocumentSnapshot): Koje {
        val stav = doc.getString("stav") ?: "Volná"
        val obsazeno = doc.getBoolean("obsazeno") ?: stav.equals("Obsazeno", ignoreCase = true)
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
            obrazekUri = doc.getString("obrazekUri"),
            skladId = doc.getString("skladId") ?: ""
        )
    }

    private fun parseRezervaceFromDoc(doc: DocumentSnapshot): Rezervace {
        val data = doc.data ?: emptyMap()
        return Rezervace(
            id = doc.id,
            jmeno = doc.getString("jmeno") ?: "",
            email = doc.getString("email") ?: "",
            telefon = doc.getString("telefon") ?: "",
            pozadovanyTyp = doc.getString("pozadovanyTyp") ?: "M",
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
                            skladId = o.optString("skladId", ""),
                            obrazekUri = o.optString("obrazekUri").ifEmpty { null }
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
                            email = o.optString("email"),
                            telefon = o.optString("telefon"),
                            pozadovanyTyp = o.optString("pozadovanyTyp", "M"),
                            zprava = o.optString("zprava", ""),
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
                    put("skladId", k.skladId)
                    put("obrazekUri", k.obrazekUri ?: "")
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
                    put("email", r.email)
                    put("telefon", r.telefon)
                    put("pozadovanyTyp", r.pozadovanyTyp)
                    put("zprava", r.zprava)
                    put("stav", r.stav)
                    put("datumVytvoreni", r.datumVytvoreni)
                })
            }
            context.applicationContext.getSharedPreferences("minisklady_local_cache", Context.MODE_PRIVATE)
                .edit().putString("cached_rezervace", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun defaultSklady() = listOf(
        Sklad(id = "sklad_1", oznaceni = "Sklad A - Centrální", barva = "#8c1435", popis = "Průmyslová 12, Praha"),
        Sklad(id = "sklad_2", oznaceni = "Sklad B - Sever", barva = "#581c45", popis = "Severní 44, Praha")
    )

    private fun defaultKoje() = listOf(
        Koje(id = "koje_1", znaceni = "A01", kod = "1011", typ = "M", popis = "Přízemí, plocha 4 m²", stav = "Volná", skladId = "sklad_1"),
        Koje(id = "koje_2", znaceni = "A02", kod = "1012", typ = "S", popis = "Plocha 2 m², na nářadí", stav = "Obsazeno", obsazeno = true, najemceJmeno = "Jan Novák", najemceKontakt = "+420 777 111 222", skladId = "sklad_1"),
        Koje(id = "koje_3", znaceni = "B01", kod = "2021", typ = "L", popis = "Plocha 8 m², prostorná kóje", stav = "Volná", skladId = "sklad_2")
    )

    private fun defaultRezervace() = listOf(
        Rezervace(id = "rez_1", jmeno = "Petr Svoboda", email = "petr@svoboda.cz", telefon = "+420 721 333 444", pozadovanyTyp = "M", zprava = "Zájem o pronájem na 3 měsíce", stav = "Nová")
    )
}
