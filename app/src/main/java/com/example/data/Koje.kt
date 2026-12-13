package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class NajemceZaznam(
    val nazev: String = "",
    val predano: String = "",
    val vraceno: String = "",
    val kontejner: String = ""
)

@Keep
@IgnoreExtraProperties
data class Koje(
    @DocumentId var id: String = "",
    val znaceni: String = "",
    val kod: String = "",
    val typ: String = "",
    val popis: String = "",
    val stav: String = "Volná",
    val obsazeno: Boolean = false,
    val najemceJmeno: String? = null,
    val najemceKontakt: String? = null,
    val najemci: List<NajemceZaznam> = emptyList(),
    val obrazekUri: String? = null,
    val skladId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
