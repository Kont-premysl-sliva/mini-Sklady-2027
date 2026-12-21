package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * Enforces single-line spacing ("řádkování 1") with no extra font padding
 * so consecutive rows sit directly underneath each other with zero vertical gap.
 */
fun TextStyle.singleLineSpaced(): TextStyle {
    val compactLineHeight = if (fontSize.isSpecified) fontSize * 1.05f else lineHeight
    return copy(
        lineHeight = compactLineHeight,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both
        )
    )
}

enum class MainAgendaTab(val label: String, val tagSuffix: String) {
    ZAKAZNICI("ZÁKAZNÍCI", "zakaznici"),
    KOJE("KÓJE", "koje"),
    ZAKAZKY("ZAKÁZKY", "zakazky"),
    MAPA("MAPA", "mapa"),
    SMLOUVY("SMLOUVY", "smlouvy")
}

/**
 * Unified 2-row horizontal navigation menu for Android:
 * Row 1: ZÁKAZNÍCI | KÓJE | ZAKÁZKY | MAPA | SMLOUVY (pure text, no decorative icons)
 * Row 2: Contextual submenu for the active agenda directly below Row 1.
 */
@Composable
fun TwoRowAgendaNavBar(
    activeAgenda: MainAgendaTab,
    subTabs: List<String>,
    selectedSubIndex: Int,
    onSelectAgenda: (MainAgendaTab) -> Unit,
    onSelectSubTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val subBarBg = MaterialTheme.colorScheme.surfaceVariant
    val onSubBar = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Row 1: Primary agenda bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(primaryColor)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MainAgendaTab.entries.forEach { tab ->
                val selected = tab == activeAgenda
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(if (selected) onPrimary.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelectAgenda(tab) }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("agenda_nav_${tab.tagSuffix}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = tab.label,
                            color = if (selected) onPrimary else onPrimary.copy(alpha = 0.78f),
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (selected) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(2.5.dp)
                                    .background(onPrimary, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Contextual submenu directly below Row 1
        if (subTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(subBarBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subTabs.forEachIndexed { idx, label ->
                    val selected = idx == selectedSubIndex
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSelectSubTab(idx) }
                            .padding(vertical = 6.dp)
                            .testTag("agenda_subnav_${activeAgenda.tagSuffix}_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) primaryColor else Color.Transparent,
                            border = if (selected) null else BorderStroke(1.dp, onSubBar.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = label,
                                color = if (selected) onPrimary else onSubBar,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Single-line minimal search bar with magnifying glass icon and 1-word "HLEDAT" placeholder.
 */
@Composable
fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "compact_search_input"
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Hledat",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "HLEDAT",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Vymazat hledání",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Mandatory 2-step confirmation dialog for all destructive delete / cancellation actions.
 * Step 1: Confirm intent ("Pokračovat" / "Zrušit")
 * Step 2: Final irreversible confirmation ("Potvrdit smazání" / "Zpět")
 */
@Composable
fun TwoStepDeleteDialog(
    itemTitle: String,
    detailText: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
    confirmButtonLabel: String = "Potvrdit smazání"
) {
    var step by remember(itemTitle) { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (step == 1) {
                    "Krok 1/2: Smazat $itemTitle?"
                } else {
                    "Krok 2/2: Potvrdit smazání"
                },
                fontWeight = FontWeight.Bold,
                color = if (step == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step == 1) {
                    Text(text = detailText, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Pro pokračování klikněte na Pokračovat. Následuje konečné potvrzení.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "POZOR: Položka „$itemTitle“ bude trvale smazána z databáze Firebase. Tuto akci nelze vrátit zpět.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("two_step_delete_next_button")
                ) {
                    Text("Pokračovat")
                }
            } else {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("two_step_delete_confirm_button")
                ) {
                    Text(confirmButtonLabel)
                }
            }
        },
        dismissButton = {
            if (step == 1) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("two_step_delete_cancel_button")
                ) {
                    Text("Zrušit")
                }
            } else {
                TextButton(
                    onClick = { step = 1 },
                    modifier = Modifier.testTag("two_step_delete_back_button")
                ) {
                    Text("Zpět")
                }
            }
        }
    )
}
