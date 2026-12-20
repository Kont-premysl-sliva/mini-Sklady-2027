package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Koje
import com.example.data.Rezervace
import com.example.data.hasMapPosition
import com.example.data.photoCount
import com.example.data.resolveActiveTenantNameForKoje
import com.example.data.verifyActiveTenant

private val KojeBurgundy = Color(0xFF7F102F)
private val KojeBurgundyDark = Color(0xFF630A23)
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
private val KojeActionGreen = Color(0xFF16A34A)
private val KojeDeleteBg = Color(0xFFFEF2F2)
private val KojeDeleteBorder = Color(0xFFFCA5A5)
private val KojeDeleteIcon = Color(0xFFDC2626)

fun findMatchingRezervaceForKoje(koje: Koje, rezervaceList: List<Rezervace>): Rezervace? {
    val activeName = resolveActiveTenantNameForKoje(koje)
        .ifBlank { koje.najemceJmeno.orEmpty() }
        .trim()
        .lowercase()
    if (activeName.isEmpty()) return null
    return rezervaceList.firstOrNull { it.jmeno.trim().lowercase() == activeName }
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

@Composable
fun KojeCard(
    koje: Koje,
    matchedRezervace: Rezervace?,
    onClick: () -> Unit,
    onStatusChange: (String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenContract: () -> Unit,
    onWhatsApp: () -> Unit,
    onEmail: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }

    val activeCheck = remember(koje.najemci, koje.najemceJmeno, koje.stav) {
        verifyActiveTenant(koje.najemci, koje.najemceJmeno.orEmpty(), koje.stav)
    }
    val activeTenantName = remember(koje, activeCheck) {
        resolveActiveTenantNameForKoje(koje).ifBlank { koje.najemceJmeno.orEmpty().trim() }
    }
    val primaryPhoto = remember(koje.obrazekUri, koje.fotografie) {
        koje.obrazekUri?.takeIf { it.isNotBlank() }
            ?: koje.fotografie.firstOrNull { it.isNotBlank() }
    }
    val photoTotal = remember(koje.obrazekUri, koje.fotografie) { koje.photoCount() }
    val phone = remember(koje, matchedRezervace) { extractPhoneForKoje(koje, matchedRezervace) }
    val email = remember(koje, matchedRezervace) { extractEmailForKoje(koje, matchedRezervace) }

    val statusNormalized = koje.stav.trim()
    val (statusBg, statusBorder, statusLabel) = when {
        statusNormalized.equals("Obsazeno", ignoreCase = true) ->
            Triple(KojeStatusOccupiedBg, KojeStatusOccupiedBorder, "OBSAZENO")
        statusNormalized.equals("Oprava", ignoreCase = true) ->
            Triple(KojeStatusRepairBg, KojeStatusRepairBorder, "OPRAVA")
        else ->
            Triple(KojeStatusFreeBg, KojeStatusFreeBorder, "VOLNÁ")
    }

    val headerMetaText = remember(activeCheck, koje.kod) {
        val predano = activeCheck.activeTenant?.predano?.trim().orEmpty()
        when {
            predano.isNotEmpty() -> predano
            koje.kod.isNotBlank() -> "#${koje.kod}"
            else -> ""
        }
    }

    val line1Title = when {
        activeTenantName.isNotBlank() -> activeTenantName
        statusNormalized.equals("Oprava", ignoreCase = true) -> "Kóje v opravě"
        else -> "Volná kóje"
    }
    val line2Code = buildString {
        append(koje.znaceni.ifBlank { "Bez značení" })
        if (koje.kod.isNotBlank()) append(" • #${koje.kod}")
    }
    val line3TypeDesc = buildString {
        val rawTyp = koje.typ.trim()
        append(if (rawTyp.startsWith("Skladový", ignoreCase = true)) rawTyp else "Typ ${rawTyp.ifBlank { "-" }}")
        if (koje.popis.isNotBlank()) append(" • ${koje.popis.trim()}")
    }
    val line4Contact = when {
        !phone.isNullOrBlank() && !email.isNullOrBlank() -> "$phone • $email"
        !phone.isNullOrBlank() -> phone
        !email.isNullOrBlank() -> email
        !koje.najemceKontakt.isNullOrBlank() -> koje.najemceKontakt.trim()
        else -> "Kontakt neuveden"
    }
    val line5Summary = when {
        !activeCheck.activeTenant?.predano.isNullOrBlank() ->
            "Předáno: ${activeCheck.activeTenant?.predano}"
        koje.najemci.isNotEmpty() ->
            "Historie nájemců: ${koje.najemci.size}"
        koje.hasMapPosition() ->
            "Umístěno na mapě areálu"
        else ->
            "Čeká na umístění na mapu"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("koje_card_${koje.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, KojeBurgundy),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Burgundy Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KojeBurgundy)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // White square unit type badge
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = com.example.data.shortKojeSizeCode(koje.typ),
                                color = KojeBurgundy,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }

                    // White pill marking badge
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = koje.znaceni.trim().ifBlank { "KÓJE" }.uppercase(),
                            color = KojeBurgundy,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    // Handover date or system code
                    if (headerMetaText.isNotEmpty()) {
                        Text(
                            text = headerMetaText,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Interactive status dropdown pill (>= 48dp touch target)
                Box {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, statusBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("koje_status_dropdown_${koje.id}")
                            .clickable { statusMenuExpanded = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Změnit stav kóje",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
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

            // 2. Light Blush-Rose Middle Body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KojeBlushBg)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Square photo thumbnail with top-left icon badge & bottom-right camera count badge
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, KojeBurgundy, RoundedCornerShape(10.dp))
                        .background(Color(0xFFFCE7EB))
                ) {
                    if (!primaryPhoto.isNullOrBlank()) {
                        AppAsyncImage(
                            model = primaryPhoto,
                            contentDescription = "Foto kóje ${koje.znaceni}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    tint = KojeBurgundy.copy(alpha = 0.5f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Bez fotky",
                                    fontSize = 10.sp,
                                    color = KojeBurgundy.copy(alpha = 0.7f),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Top-left dark translucent quick badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC111827)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    // Bottom-right dark translucent photo count badge
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xBF111827))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = photoTotal.toString(),
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Right 5-line stacked info column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = line1Title,
                        color = KojeBurgundy,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = line2Code,
                        color = KojeBurgundyDark,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = line3TypeDesc,
                        color = Color(0xFF1E293B),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = line4Contact,
                        color = Color(0xFF475569),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = line5Summary,
                        color = Color(0xFF881337),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. White Bottom Action Bar (5 rounded buttons, all >= 48dp touch target)
            HorizontalDivider(thickness = 1.dp, color = KojeDividerColor)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KojeCardActionButton(
                    label = "MAPA",
                    icon = Icons.Default.Navigation,
                    containerColor = KojeActionBlue,
                    contentColor = Color.White,
                    onClick = onOpenMap,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("koje_action_mapa_${koje.id}")
                )
                KojeCardActionButton(
                    label = "SMLOUVA",
                    icon = Icons.Default.Description,
                    containerColor = KojeActionDark,
                    contentColor = Color.White,
                    onClick = onOpenContract,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("koje_action_smlouva_${koje.id}")
                )
                KojeCardActionButton(
                    label = "WhatsApp",
                    icon = Icons.Default.Chat,
                    containerColor = KojeActionGreen,
                    contentColor = Color.White,
                    onClick = onWhatsApp,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("koje_action_whatsapp_${koje.id}")
                )
                KojeCardActionButton(
                    label = "EMAIL",
                    icon = Icons.Default.Email,
                    containerColor = KojeActionBlue,
                    contentColor = Color.White,
                    onClick = onEmail,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("koje_action_email_${koje.id}")
                )
                Surface(
                    color = KojeDeleteBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KojeDeleteBorder),
                    modifier = Modifier
                        .width(48.dp)
                        .height(48.dp)
                        .testTag("koje_action_delete_${koje.id}")
                        .clickable(onClick = onDelete)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Smazat kóji ${koje.znaceni}",
                            tint = KojeDeleteIcon,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KojeCardActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}
