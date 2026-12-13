package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Udalost(
    @DocumentId var id: String = "",
    val uzivatel: String = "",
    val typZmeny: String = "",
    val popis: String = "",
    val datumCas: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
