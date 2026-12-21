package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje
import com.example.data.Rezervace
import com.example.data.STAV_ZAKAZKY_AKTUALNI
import com.example.data.STAV_ZAKAZKY_NOVA
import com.example.data.STAV_ZAKAZKY_UKONCENA
import com.example.data.Zakazka
import com.example.data.zakazkaNumberSortKey
import com.example.utils.PdfGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakazkyScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToNewZakazka: (String?, String?) -> Unit,
    onNavigateBack: () -> Unit,
    onSelectAgenda: (MainAgendaTab) -> Unit = {}
) {
    val context = LocalContext.current
    val zakazkyList by viewModel.vsechnyZakazky.collectAsStateWithLifecycle()
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val contractTemplate by viewModel.contractTemplate.collectAsStateWithLifecycle()
    val vopTemplate by viewModel.vopTemplate.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var autoSwitchedTab by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var zakazkaToDelete by remember { mutableStateOf<Zakazka?>(null) }

    val orderComparator = remember {
        compareByDescending<Zakazka> { zakazkaNumberSortKey(it.cisloZakazky) }
            .thenByDescending { it.datumVytvoreni }
    }

    val noveList = remember(zakazkyList) {
        zakazkyList
            .filter { Zakazka.normalizeStav(it.stav) == STAV_ZAKAZKY_NOVA }
            .sortedWith(orderComparator)
    }
    val aktualniList = remember(zakazkyList) {
        zakazkyList
            .filter { Zakazka.normalizeStav(it.stav) == STAV_ZAKAZKY_AKTUALNI }
            .sortedWith(orderComparator)
    }
    val ukonceneList = remember(zakazkyList) {
        zakazkyList
            .filter { Zakazka.normalizeStav(it.stav) == STAV_ZAKAZKY_UKONCENA }
            .sortedWith(orderComparator)
    }

    LaunchedEffect(noveList.size, aktualniList.size) {
        if (!autoSwitchedTab && noveList.isEmpty() && aktualniList.isNotEmpty()) {
            selectedTabIndex = 1
            autoSwitchedTab = true
        }
    }

    val activeList = when (selectedTabIndex) {
        0 -> noveList
        1 -> aktualniList
        else -> ukonceneList
    }

    val filteredList = remember(activeList, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) activeList
        else activeList.filter { z ->
            z.cisloZakazky.lowercase().contains(q) ||
                z.zakaznikJmeno.lowercase().contains(q) ||
                z.zakaznikTelefon.lowercase().contains(q) ||
                z.zakaznikEmail.lowercase().contains(q) ||
                z.polozky.any { it.popis.lowercase().contains(q) } ||
                z.smlouvaCislo.orEmpty().lowercase().contains(q)
        }
    }

    if (showCreateDialog) {
        NewZakazkaPickerDialog(
            rezervaceList = rezervaceList,
            kojeList = kojeList,
            onDismiss = { showCreateDialog = false },
            onCreateBlank = {
                showCreateDialog = false
                onNavigateToNewZakazka(null, null)
            },
            onCreateFromSelection = { kojeId, rezId ->
                showCreateDialog = false
                onNavigateToNewZakazka(kojeId, rezId)
            }
        )
    }

    zakazkaToDelete?.let { target ->
        TwoStepDeleteDialog(
            itemTitle = "zakázku č. ${target.cisloZakazky.ifBlank { target.id }}",
            detailText = "Chcete trvale smazat zakázku č. ${target.cisloZakazky} (${target.zakaznikJmeno}) z databáze Firebase?",
            onConfirmDelete = {
                zakazkaToDelete = null
                viewModel.deleteZakazka(target) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Zakázka smazána" else "Chyba: ${err ?: "selhalo"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { zakazkaToDelete = null }
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Zakázky") },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("zakazky_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                TwoRowAgendaNavBar(
                    activeAgenda = MainAgendaTab.ZAKAZKY,
                    subTabs = listOf(
                        "NOVÉ (${noveList.size})",
                        "AKTUÁLNÍ (${aktualniList.size})",
                        "UKONČENÉ (${ukonceneList.size})"
                    ),
                    selectedSubIndex = selectedTabIndex,
                    onSelectAgenda = onSelectAgenda,
                    onSelectSubTab = { selectedTabIndex = it }
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nová zakázka") },
                modifier = Modifier.testTag("zakazky_fab_new")
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                CompactSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    testTag = "zakazky_search_field"
                )
            }

            if (filteredList.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(38.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when (selectedTabIndex) {
                                    0 -> "Žádné nové zakázky"
                                    1 -> "Žádné aktuální zakázky"
                                    else -> "Žádné ukončené zakázky"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vytvořte novou zakázku tlačítkem níže nebo přímo z detailu zákazníka či kóje.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredList, key = { it.id.ifBlank { it.cisloZakazky } }) { zakazka ->
                    ZakazkaCard(
                        zakazka = zakazka,
                        onOpenDetail = { onNavigateToDetail(zakazka.id) },
                        onSendEmail = {
                            val email = zakazka.zakaznikEmail.ifBlank { zakazka.zakaznikEmailFaktura }
                            viewModel.generateAndSaveContractForZakazka(
                                zakazka = zakazka,
                                dispatchChannel = "E-mail",
                                dispatchRecipient = email.ifBlank { zakazka.zakaznikJmeno }
                            ) { ok, updatedZak, _, err ->
                                if (!ok) {
                                    Toast.makeText(context, "Chyba uložení: ${err ?: ""}", Toast.LENGTH_SHORT).show()
                                }
                                val target = updatedZak ?: zakazka
                                val matchedKoje = target.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                                    ?: target.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                                PdfGenerator.generateRentalContractPdf(
                                    context = context,
                                    data = target.toRentalContractData(matchedKoje),
                                    signatureBitmap = null,
                                    includeLetterhead = target.includeLetterhead,
                                    attachVop = target.vopPrilozeny,
                                    contractTemplate = contractTemplate,
                                    vopTemplate = vopTemplate,
                                    deliveryMode = "email",
                                    recipientEmail = email,
                                    emailSubject = "Nájemní smlouva MiniSklady – zakázka č. ${target.cisloZakazky}",
                                    messageBody = "Dobrý den,\n\nv příloze zasíláme nájemní smlouvu k zakázce č. ${target.cisloZakazky}${if (target.vopPrilozeny) " včetně VOP" else ""}.\n\nS pozdravem\nmini SKLADY, s.r.o."
                                )
                            }
                        },
                        onSendWhatsApp = {
                            val phone = zakazka.zakaznikTelefon.ifBlank { zakazka.kontakt }
                            viewModel.generateAndSaveContractForZakazka(
                                zakazka = zakazka,
                                dispatchChannel = "WhatsApp",
                                dispatchRecipient = phone.ifBlank { zakazka.zakaznikJmeno }
                            ) { ok, updatedZak, _, err ->
                                if (!ok) {
                                    Toast.makeText(context, "Chyba uložení: ${err ?: ""}", Toast.LENGTH_SHORT).show()
                                }
                                val target = updatedZak ?: zakazka
                                val matchedKoje = target.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                                    ?: target.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                                PdfGenerator.generateRentalContractPdf(
                                    context = context,
                                    data = target.toRentalContractData(matchedKoje),
                                    signatureBitmap = null,
                                    includeLetterhead = target.includeLetterhead,
                                    attachVop = target.vopPrilozeny,
                                    contractTemplate = contractTemplate,
                                    vopTemplate = vopTemplate,
                                    deliveryMode = "whatsapp",
                                    recipientPhone = phone,
                                    messageBody = "Dobrý den, zasíláme nájemní smlouvu MiniSklady k zakázce č. ${target.cisloZakazky}."
                                )
                            }
                        },
                        onOpenPdf = {
                            val matchedKoje = zakazka.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                                ?: zakazka.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                            PdfGenerator.generateRentalContractPdf(
                                context = context,
                                data = zakazka.toRentalContractData(matchedKoje),
                                signatureBitmap = null,
                                includeLetterhead = zakazka.includeLetterhead,
                                attachVop = zakazka.vopPrilozeny,
                                contractTemplate = contractTemplate,
                                vopTemplate = vopTemplate
                            )
                        },
                        onDelete = { zakazkaToDelete = zakazka }
                    )
                }
            }
        }
    }
}

@Composable
private fun ZakazkaCard(
    zakazka: Zakazka,
    onOpenDetail: () -> Unit,
    onSendEmail: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onOpenPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val normalized = Zakazka.normalizeStav(zakazka.stav)
    val statusColor = when (normalized) {
        STAV_ZAKAZKY_AKTUALNI -> Color(0xFF15803D)
        STAV_ZAKAZKY_UKONCENA -> Color(0xFF64748B)
        else -> Color(0xFF1D4ED8)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .testTag("zakazka_card_${zakazka.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zakázka č. ${zakazka.cisloZakazky.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelLarge.singleLineSpaced(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = normalized.uppercase(),
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = zakazka.zakaznikJmeno.ifBlank { "Bez jména zákazníka" },
                style = MaterialTheme.typography.titleMedium.singleLineSpaced(),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val kojeSummary = zakazka.polozky.joinToString(", ") { it.popis.ifBlank { "Kóje" } }
                .ifBlank { "Bez přiřazené kóje" }
            Text(
                text = "Kóje: $kojeSummary",
                style = MaterialTheme.typography.bodySmall.singleLineSpaced(),
                color = MaterialTheme.colorScheme.onSurface
            )

            val periodStr = when {
                zakazka.obdobiOd.isNotBlank() && zakazka.obdobiDo.isNotBlank() -> "${zakazka.obdobiOd} – ${zakazka.obdobiDo}"
                zakazka.obdobiOd.isNotBlank() -> "od ${zakazka.obdobiOd}"
                else -> "Období nevyplněno"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Období: $periodStr",
                    style = MaterialTheme.typography.bodySmall.singleLineSpaced(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (zakazka.celkemSDph > 0.0) {
                        "${Zakazka.formatCzMoney(zakazka.celkemSDph)} Kč s DPH"
                    } else {
                        "Cena neuvedena"
                    },
                    style = MaterialTheme.typography.labelMedium.singleLineSpaced(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Contract dispatch, signature & Vyklizení badges
            if (zakazka.smlouvaOdeslana || zakazka.smlouvaPodepsana || zakazka.vyklizeni.hasAnyContent()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (zakazka.vyklizeni.hasAnyContent()) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Vyklizení${zakazka.vyklizeni.datumVyklizeni.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""} (${zakazka.vyklizeni.photoCount}F/${zakazka.vyklizeni.videoCount}V/${zakazka.vyklizeni.pdfCount}P)",
                                style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (zakazka.smlouvaOdeslana) {
                        Surface(
                            color = Color(0xFFE0F2FE),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.MarkEmailRead,
                                    contentDescription = null,
                                    tint = Color(0xFF0369A1),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Odesláno ${zakazka.smlouvaOdeslanaKdy.orEmpty()} (${zakazka.smlouvaOdeslanaKanal.orEmpty()})",
                                    style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                    color = Color(0xFF0369A1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (zakazka.smlouvaPodepsana) {
                        Surface(
                            color = Color(0xFFDCFCE7),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Podepsáno ${zakazka.smlouvaPodepsanaKdy.orEmpty().take(10)}",
                                    style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                    color = Color(0xFF15803D),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    modifier = Modifier
                        .weight(1.2f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("DETAIL", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onSendEmail,
                    modifier = Modifier
                        .weight(1.2f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("E-MAIL", maxLines = 1)
                }
                Button(
                    onClick = onSendWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier
                        .weight(0.9f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("WA", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenPdf,
                    modifier = Modifier
                        .weight(0.9f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("zakazka_delete_${zakazka.id}"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("X", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun NewZakazkaPickerDialog(
    rezervaceList: List<Rezervace>,
    kojeList: List<Koje>,
    onDismiss: () -> Unit,
    onCreateBlank: () -> Unit,
    onCreateFromSelection: (kojeId: String?, rezId: String?) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = zákazník, 1 = kóje
    var search by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vytvořit novou zakázku") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mode == 0) {
                        Button(
                            onClick = { mode = 0 },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Zákazník", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { mode = 0 },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Zákazník", maxLines = 1)
                        }
                    }

                    if (mode == 1) {
                        Button(
                            onClick = { mode = 1 },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kóje", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { mode = 1 },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kóje", maxLines = 1)
                        }
                    }
                }

                CompactSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    testTag = "new_zakazka_picker_search"
                )

                val q = search.trim().lowercase()
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    if (mode == 0) {
                        val filtered = rezervaceList.filter {
                            q.isBlank() ||
                                it.jmeno.lowercase().contains(q) ||
                                it.telefon.lowercase().contains(q) ||
                                it.email.lowercase().contains(q)
                        }.sortedByDescending { it.datumVytvoreni }
                        items(filtered, key = { it.id }) { r ->
                            val matchedKoje = kojeList.firstOrNull {
                                it.najemceJmeno.orEmpty().trim().equals(r.jmeno.trim(), ignoreCase = true)
                            }
                            ListItem(
                                headlineContent = { Text(r.jmeno, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    val kojeHint = matchedKoje?.let { " • Kóje ${it.znaceni}" }.orEmpty()
                                    Text("${r.telefon.ifBlank { r.email }}$kojeHint")
                                },
                                modifier = Modifier.clickable {
                                    onCreateFromSelection(matchedKoje?.id, r.id)
                                }
                            )
                            HorizontalDivider()
                        }
                    } else {
                        val filtered = kojeList.filter {
                            q.isBlank() ||
                                it.znaceni.lowercase().contains(q) ||
                                it.kod.lowercase().contains(q) ||
                                it.najemceJmeno.orEmpty().lowercase().contains(q)
                        }.sortedWith(compareBy({ it.kod.toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni }))
                        items(filtered, key = { it.id }) { k ->
                            val matchedRez = k.najemceJmeno?.trim()?.takeIf { it.isNotEmpty() }?.let { tenant ->
                                rezervaceList.firstOrNull { it.jmeno.trim().equals(tenant, ignoreCase = true) }
                            }
                            ListItem(
                                headlineContent = {
                                    Text(
                                        if (k.kod.isNotBlank()) "#${k.kod} • ${k.znaceni} (${k.typ})" else "${k.znaceni} (${k.typ})",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                supportingContent = {
                                    Text(k.najemceJmeno.orEmpty().ifBlank { "Volná kóje" })
                                },
                                modifier = Modifier.clickable {
                                    onCreateFromSelection(k.id, matchedRez?.id)
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onCreateBlank,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Prázdná zakázka")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}
