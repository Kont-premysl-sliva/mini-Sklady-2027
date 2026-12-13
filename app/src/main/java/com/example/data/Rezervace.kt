package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Rezervace(
    @DocumentId var id: String = "",
    val jmeno: String = "",
    val email: String = "",
    val telefon: String = "",
    val pozadovanyTyp: String = "",
    val zprava: String = "",
    val datumZahajeni: Long? = null,
    val ukonceniPronajmu: Long? = null,
    val datumSchuzky: Long? = null,
    val op: String = "",
    val platceDph: Boolean = false,
    val smlouvaOdeslana: Boolean = false,
    val stav: String = "Nová",
    val datumVytvoreni: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
