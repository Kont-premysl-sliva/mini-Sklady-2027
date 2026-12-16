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

object FirebaseManager {
    const val EXPECTED_FIREBASE_UID = "8ca5hFqacLbZpdqhD2ArV8klsBj2"

    private val _isFirestoreConnected = MutableStateFlow(false)
    val isFirestoreConnected: StateFlow<Boolean> = _isFirestoreConnected.asStateFlow()

    private val _firestoreError = MutableStateFlow<String?>(null)
    val firestoreError: StateFlow<String?> = _firestoreError.asStateFlow()

    fun updateFirestoreStatus(connected: Boolean, errorMsg: String? = null) {
        _isFirestoreConnected.value = connected
        _firestoreError.value = errorMsg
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
