package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Koje
import com.example.data.Rezervace
import com.example.data.STAV_ZAKAZKY_AKTUALNI
import com.example.data.STAV_ZAKAZKY_NOVA
import com.example.data.WebOrderParser
import com.example.data.Zakazka
import com.example.data.personNamesMatch
import com.example.data.resolveActiveTenantNameForKoje

private val KojeBurgundy = Color(0xFF7F102F)
private val KojeBlushBg = Color(0xFFFFF3F5)
private val KojeDividerColor = Color(0xFFF1D5DC)
private val KojeStatusFreeBg = Color(0xFF14532D)
private val KojeStatusFreeBorder = Color(0xFF0A2E19)
private val KojeStatusOccupiedBg = Color(0xFF991B1B)
private val KojeStatusOccupiedBorder = Color(0xFF5C0F0F)
private val KojeStatusRepairBg = Color(0xFF92400E)
private val KojeStatusRepairBorder = Color(0xFF5C2606)
private val KojeActionBlue = Color(0xFF0284C7)
private val KojeActionDark = Color(0xFF1E293B)
private val KojeDeleteBg = Color(0xFFFEF2F2)
private val KojeDeleteBorder = Color(0xFFFCA5A5)
private val KojeDeleteText = Color(0xFFDC2626)

fun findMatchingRezervaceForKoje(koje: Koje, rezervaceList: List<Rezervace>): Rezervace? {
    val activeName = resolveActiveTenantNameForKoje(koje)
        .ifBlank { koje.najemceJmeno.orEmpty() }
        .trim()
    if (activeName.isEmpty()) return null
    return rezervaceList.firstOrNull { r ->
        r.jmeno.trim().equals(activeName, ignoreCase = true) ||
            personNamesMatch(r.jmeno, activeName)
    }
}

fun extractPhoneForKoje(koje: Koje, matchedRezervace: Rezervace?): String? {
    val rezPhone = matchedRezervace?.telefon?.trim().orEmpty()
    if (rezPhone.isNotEmpty()) return rezPhone
    val contact = koje.najemceKontakt.orEmpty()
    val match = Regex("""(?:\+?\d{1,3}[\s\-]?)?(?:\d[\s\-]?){9,12}""").find(contact)
    return match?.value?.trim()?.takeIf { it.replace(Regex("[^0-9]"), "").length >= 9 }
}

fun extractEmailForKoje(koje: Koje, matchedRezervace: Rezervace?): String? {
    val rezEmail = matchedRezervace?.email?.trim().orEmpty()
    if (rezEmail.contains("@")) return rezEmail
    val contact = koje.najemceKontakt.orEmpty()
    val match = Regex("""[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}""").find(contact)
    return match?.value?.trim()
}

fun formatWhatsAppDigits(rawPhone: String): String? {
    var digits = rawPhone.replace(Regex("[^0-9]"), "")
    if (digits.startsWith("00")) digits = digits.drop(2)
    if (digits.length == 9) digits = "420$digits"
    return digits.takeIf { it.length >= 9 }
}

/**
 * Resolves expected rental end date for the compact Koje card:
 * 1) Active Zakazka (`Aktuální` preferred over `Nová`) matching kojeId, item kojeId, or tenant canonical key -> `obdobiDo`
 * 2) Matched Rezervace -> `ukonceniPronajmu` formatted as dd.MM.yyyy
 * 3) Fallback "—"
 */
fun resolveExpectedRentalEndDate(
    koje: Koje,
    zakazkyList: List<Zakazka>,
    matchedRezervace: Rezervace?
): String {
    val activeTenant = resolveActiveTenantNameForKoje(koje)
        .ifBlank { koje.najemceJmeno.orEmpty().trim() }

    val activeOrders = zakazkyList.filter { z ->
        val norm = Zakazka.normalizeStav(z.stav)
        norm == STAV_ZAKAZKY_AKTUALNI || norm == STAV_ZAKAZKY_NOVA
    }

    val matchedOrders = activeOrders.filter { z ->
        val byKojeId = koje.id.isNotBlank() && (
            z.kojeId == koje.id || z.polozky.any { it.kojeId == koje.id }
            )
        val byTenant = activeTenant.isNotEmpty() && personNamesMatch(z.zakaznikJmeno, activeTenant)
        byKojeId || byTenant
    }

    val bestOrder = matchedOrders
        .sortedWith(
            compareByDescending<Zakazka> { Zakazka.normalizeStav(it.stav) == STAV_ZAKAZKY_AKTUALNI }
                .thenByDescending { it.obdobiDo.isNotBlank() }
                .thenByDescending { it.datumVytvoreni }
        )
        .firstOrNull()

    val orderEnd = bestOrder?.obdobiDo?.trim().orEmpty()
    if (orderEnd.isNotEmpty()) return orderEnd

    val rezEnd = WebOrderParser.formatMillisToCzDate(matchedRezervace?.ukonceniPronajmu).trim()
    if (rezEnd.isNotEmpty()) return rezEnd

    return "—"
}

/**
 * Resolves rental start date for the compact Koje card:
 * 1) Active Zakazka (`Aktuální` preferred over `Nová`) matching kojeId, item kojeId, or tenant canonical key -> `obdobiOd`
 * 2) Active tenant row on the Koje (`najemci` without `vraceno`) -> `predano`
 * 3) Matched Rezervace -> `datumZahajeni` formatted as dd.MM.yyyy
 * 4) Fallback "—"
 */
fun resolveRentalStartDate(
    koje: Koje,
    zakazkyList: List<Zakazka>,
    matchedRezervace: Rezervace?
): String {
    val activeTenant = resolveActiveTenantNameForKoje(koje)
        .ifBlank { koje.najemceJmeno.orEmpty().trim() }

    val activeOrders = zakazkyList.filter { z ->
        val norm = Zakazka.normalizeStav(z.stav)
        norm == STAV_ZAKAZKY_AKTUALNI || norm == STAV_ZAKAZKY_NOVA
    }

    val matchedOrders = activeOrders.filter { z ->
        val byKojeId = koje.id.isNotBlank() && (
            z.kojeId == koje.id || z.polozky.any { it.kojeId == koje.id }
            )
        val byTenant = activeTenant.isNotEmpty() && personNamesMatch(z.zakaznikJmeno, activeTenant)
        byKojeId || byTenant
    }

    val bestOrder = matchedOrders
        .sortedWith(
            compareByDescending<Zakazka> { Zakazka.normalizeStav(it.stav) == STAV_ZAKAZKY_AKTUALNI }
                .thenByDescending { it.obdobiOd.isNotBlank() }
                .thenByDescending { it.datumVytvoreni }
        )
        .firstOrNull()

    val orderStart = bestOrder?.obdobiOd?.trim().orEmpty()
    if (orderStart.isNotEmpty()) return orderStart

    val activeNajemceStart = com.example.data.verifyActiveTenant(
        koje.najemci,
        koje.najemceJmeno.orEmpty(),
        koje.stav
    ).activeTenant?.predano?.trim().orEmpty()
    if (activeNajemceStart.isNotEmpty()) return activeNajemceStart

    val rezStart = WebOrderParser.formatMillisToCzDate(matchedRezervace?.datumZahajeni).trim()
    if (rezStart.isNotEmpty()) return rezStart

    return "—"
}

@Composable
fun KojeCard(
    koje: Koje,
    matchedRezervace: Rezervace?,
    zakazkyList: List<Zakazka> = emptyList(),
    onOpenDetail: () -> Unit,
    onStatusChange: (String) -> Unit,
    onOpenMap: () -> Unit,
    onCallPhone: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }

    val activeTenantName = remember(koje) {
        resolveActiveTenantNameForKoje(koje).ifBlank { koje.najemceJmeno.orEmpty().trim() }
    }
    val primaryPhoto = remember(koje.obrazekUri, koje.fotografie) {
        koje.obrazekUri?.takeIf { it.isNotBlank() }
            ?: koje.fotografie.firstOrNull { it.isNotBlank() }
    }
    val phone = remember(koje, matchedRezervace) { extractPhoneForKoje(koje, matchedRezervace) }
    val rentalStartDate = remember(koje, zakazkyList, matchedRezervace) {
        resolveRentalStartDate(koje, zakazkyList, matchedRezervace)
    }
    val expectedEndDate = remember(koje, zakazkyList, matchedRezervace) {
        resolveExpectedRentalEndDate(koje, zakazkyList, matchedRezervace)
    }
    val popisDisplay = remember(koje.popis) {
        koje.popis.trim().ifBlank { "—" }
    }

    val statusNormalized = koje.stav.trim()
    val (statusBg, statusBorder, statusLabel) = when {
        statusNormalized.equals("Obsazeno", ignoreCase = true) ->
            Triple(KojeStatusOccupiedBg, KojeStatusOccupiedBorder, "OBSAZENO")
        statusNormalized.equals("Oprava", ignoreCase = true) ->
            Triple(KojeStatusRepairBg, KojeStatusRepairBorder, "OPRAVA")
        else ->
            Triple(KojeStatusFreeBg, KojeStatusFreeBorder, "VOLNÁ")
    }

    val tenantDisplay = when {
        activeTenantName.isNotBlank() -> activeTenantName
        statusNormalized.equals("Oprava", ignoreCase = true) -> "Oprava"
        else -> "Volná"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("koje_card_${koje.id}")
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, KojeBurgundy),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Burgundy Header: Size + Marking + Status Dropdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KojeBurgundy)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = com.example.data.shortKojeSizeCode(koje.typ),
                                color = KojeBurgundy,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = koje.znaceni.trim().ifBlank { "KÓJE" }.uppercase(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, statusBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("koje_status_dropdown_${koje.id}")
                            .clickable { statusMenuExpanded = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Změnit stav kóje",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false }
                    ) {
                        listOf("Volná", "Obsazeno", "Oprava").forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontWeight = if (option.equals(koje.stav, ignoreCase = true)) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    )
                                },
                                onClick = {
                                    statusMenuExpanded = false
                                    if (!option.equals(koje.stav, ignoreCase = true)) {
                                        onStatusChange(option)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Middle Compact Body: Left Square Photo (preserved 104.dp) + Right 3 Lines ONLY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KojeBlushBg)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, KojeBurgundy, RoundedCornerShape(10.dp))
                        .background(Color(0xFFFCE7EB)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!primaryPhoto.isNullOrBlank()) {
                        AppAsyncImage(
                            model = primaryPhoto,
                            contentDescription = "Foto kóje ${koje.znaceni}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = "Bez fotky",
                            fontSize = 11.sp,
                            color = KojeBurgundy.copy(alpha = 0.72f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Right column: strictly 5 compact lines with single line spacing (řádkování 1, zero gap)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    // 1. NÁZEV NÁJEMCE (tučně)
                    Text(
                        text = tenantDisplay,
                        color = KojeBurgundy,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        ).singleLineSpaced(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // 2. Telefonní číslo s možností prozvonění (přímo pod jménem bez mezery)
                    if (!phone.isNullOrBlank()) {
                        Text(
                            text = phone,
                            color = KojeActionBlue,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline
                            ).singleLineSpaced(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clickable { onCallPhone(phone) }
                                .testTag("koje_phone_call_${koje.id}")
                        )
                    } else {
                        Text(
                            text = "Bez telefonu",
                            color = Color(0xFF64748B),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ).singleLineSpaced(),
                            maxLines = 1
                        )
                    }

                    // 3. Datum zahájení pronájmu (Od)
                    Text(
                        text = "Od: $rentalStartDate",
                        color = Color(0xFF1E293B),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ).singleLineSpaced(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("koje_start_date_${koje.id}")
                    )

                    // 4. Datum ukončení nájmu (předpokládaný)
                    Text(
                        text = "Do: $expectedEndDate",
                        color = Color(0xFF1E293B),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ).singleLineSpaced(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("koje_end_date_${koje.id}")
                    )

                    // 5. Popis kóje
                    Text(
                        text = "Popis: $popisDisplay",
                        color = Color(0xFF475569),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ).singleLineSpaced(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("koje_popis_${koje.id}")
                    )
                }
            }

            // Bottom Action Bar: Strictly 40% MAPA | 40% DETAIL | 20% X (all >= 48dp height, no icons)
            HorizontalDivider(thickness = 1.dp, color = KojeDividerColor)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = KojeActionBlue,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .testTag("koje_action_mapa_${koje.id}")
                        .clickable(onClick = onOpenMap)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "MAPA",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = KojeActionDark,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .testTag("koje_action_detail_${koje.id}")
                        .clickable(onClick = onOpenDetail)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "DETAIL",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = KojeDeleteBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KojeDeleteBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("koje_action_delete_${koje.id}")
                        .clickable(onClick = onDelete)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "X",
                            color = KojeDeleteText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
