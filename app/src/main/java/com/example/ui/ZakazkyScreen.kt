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
    onNavigateBack: () -> Unit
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
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        modifier = Modifier.testTag("zakazky_tab_nove"),
                        text = { Text("NOVÉ (${noveList.size})", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        modifier = Modifier.testTag("zakazky_tab_aktualni"),
                        text = { Text("AKTUÁLNÍ (${aktualniList.size})", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = { selectedTabIndex = 2 },
                        modifier = Modifier.testTag("zakazky_tab_ukoncene"),
                        text = { Text("UKONČENÉ (${ukonceneList.size})", maxLines = 1) }
                    )
                }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Hledat č. zakázky, zákazníka, kóji, telefon...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("zakazky_search_field")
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
                        }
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
    onOpenPdf: () -> Unit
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zakázka č. ${zakazka.cisloZakazky.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelLarge,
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
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = zakazka.zakaznikJmeno.ifBlank { "Bez jména zákazníka" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val kojeSummary = zakazka.polozky.joinToString(", ") { it.popis.ifBlank { "Kóje" } }
                .ifBlank { "Bez přiřazené kóje" }
            Text(
                text = "Kóje: $kojeSummary",
                style = MaterialTheme.typography.bodySmall,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (zakazka.celkemSDph > 0.0) {
                        "${Zakazka.formatCzMoney(zakazka.celkemSDph)} Kč s DPH"
                    } else {
                        "Cena neuvedena"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Contract dispatch & signature badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (zakazka.smlouvaOdeslana) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.MarkEmailRead,
                                contentDescription = null,
                                tint = Color(0xFF0369A1),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Odesláno ${zakazka.smlouvaOdeslanaKdy.orEmpty()} (${zakazka.smlouvaOdeslanaKanal.orEmpty()})",
                                style = MaterialTheme.typography.labelSmall,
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
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Podepsáno ${zakazka.smlouvaPodepsanaKdy.orEmpty().take(10)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF15803D),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Detail", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onSendEmail,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("E-mail", maxLines = 1)
                }
                Button(
                    onClick = onSendWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("WA", maxLines = 1)
                }
                IconButton(
                    onClick = onOpenPdf,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = "Náhled smlouvy PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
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

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(if (mode == 0) "Hledat zákazníka" else "Hledat kóji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
