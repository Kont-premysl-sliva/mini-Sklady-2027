package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AgendaSyncStatus(
    val key: String,
    val label: String,
    val state: String = "Načítám",
    val count: Int = 0,
    val lastSyncAtMs: Long = 0L,
    val errorMessage: String? = null
) {
    val synced: Boolean get() = state == "OK"
    val error: String? get() = errorMessage
}

object FirebaseManager {
    const val EXPECTED_FIREBASE_UID = "8ca5hFqacLbZpdqhD2ArV8klsBj2"

    private val defaultAgendaLabels = linkedMapOf(
        "koje" to "Kóje",
        "rezervace" to "Zákazníci",
        "zakazky" to "Zakázky",
        "smlouvy" to "Smlouvy",
        "dokumenty" to "Šablony / VOP",
        "sklady" to "Sklady",
        "udalosti" to "Události"
    )

    private fun initialAgendaMap(): Map<String, AgendaSyncStatus> =
        defaultAgendaLabels.mapValues { (k, label) -> AgendaSyncStatus(key = k, label = label) }

    private val _isFirestoreConnected = MutableStateFlow(false)
    val isFirestoreConnected: StateFlow<Boolean> = _isFirestoreConnected.asStateFlow()

    private val _firestoreError = MutableStateFlow<String?>(null)
    val firestoreError: StateFlow<String?> = _firestoreError.asStateFlow()

    private val _agendaSyncStatuses = MutableStateFlow<Map<String, AgendaSyncStatus>>(initialAgendaMap())
    val agendaSyncStatuses: StateFlow<Map<String, AgendaSyncStatus>> = _agendaSyncStatuses.asStateFlow()

    fun updateFirestoreStatus(connected: Boolean, errorMsg: String? = null) {
        _isFirestoreConnected.value = connected
        _firestoreError.value = errorMsg
    }

    fun updateAgendaStatus(
        key: String,
        ok: Boolean,
        count: Int? = null,
        errorMsg: String? = null
    ) {
        val current = _agendaSyncStatuses.value.toMutableMap()
        val prev = current[key] ?: AgendaSyncStatus(key = key, label = defaultAgendaLabels[key] ?: key)
        current[key] = prev.copy(
            state = if (ok) "OK" else "Chyba",
            count = count ?: prev.count,
            lastSyncAtMs = if (ok) System.currentTimeMillis() else prev.lastSyncAtMs,
            errorMessage = if (ok) null else (errorMsg ?: "Chyba synchronizace")
        )
        _agendaSyncStatuses.value = current
        val anyErr = current.values.firstOrNull { it.state == "Chyba" }?.let { "${it.label}: ${it.errorMessage}" }
        val anyOk = current.values.any { it.state == "OK" }
        _isFirestoreConnected.value = anyOk && anyErr == null
        _firestoreError.value = anyErr
    }

    fun resetAgendaStatuses() {
        _agendaSyncStatuses.value = initialAgendaMap()
        _isFirestoreConnected.value = false
        _firestoreError.value = null
    }

    fun getDatabaseId(context: Context): String {
        return context.applicationContext.getString(R.string.firestore_database_id)
    }

    fun getProjectId(context: Context): String {
        return try {
            FirebaseApp.getInstance().options.projectId ?: "gen-lang-client-0922742151"
        } catch (_: Exception) {
            "gen-lang-client-0922742151"
        }
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        val dbId = getDatabaseId(context)
        return FirebaseFirestore.getInstance(dbId)
    }

    fun getAuth(): FirebaseAuth {
        return Firebase.auth
    }

    fun ensureInitialized(context: Context): Boolean {
        return try {
            if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
                FirebaseApp.initializeApp(context.applicationContext)
            }
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } catch (e: Exception) {
            Log.e("FirebaseManager", "Firebase initialization check failed: ${e.message}", e)
            false
        }
    }
}
