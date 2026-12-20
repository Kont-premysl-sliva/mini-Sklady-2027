package com.example.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje
import com.example.data.Rezervace
import com.example.utils.PdfGenerator
import com.example.utils.RentalContractData
import com.example.utils.VopDocument

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmlouvyScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedKoje by remember { mutableStateOf<Koje?>(null) }
    var selectedRezervace by remember { mutableStateOf<Rezervace?>(null) }

    var includeLetterheadBg by remember { mutableStateOf(true) }
    var attachVop by remember { mutableStateOf(false) }

    var showKojePicker by remember { mutableStateOf(false) }
    var kojeSearch by remember { mutableStateOf("") }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var customerSearch by remember { mutableStateOf("") }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var vopSearch by remember { mutableStateOf("") }

    LaunchedEffect(kojeList) {
        if (selectedKoje == null && kojeList.isNotEmpty()) {
            selectedKoje = kojeList.firstOrNull { it.obsazeno || it.stav.equals("Obsazeno", ignoreCase = true) }
                ?: kojeList.firstOrNull()
        }
    }

    LaunchedEffect(selectedKoje, rezervaceList) {
        val k = selectedKoje ?: return@LaunchedEffect
        val tenantName = k.najemceJmeno.orEmpty().trim()
        if (selectedRezervace == null && tenantName.isNotEmpty()) {
            selectedRezervace = rezervaceList.firstOrNull {
                it.jmeno.trim().equals(tenantName, ignoreCase = true)
            }
        }
    }

    val contractData = remember(selectedKoje, selectedRezervace) {
        RentalContractData.from(koje = selectedKoje, rezervace = selectedRezervace)
    }

    if (showKojePicker) {
        val filtered = remember(kojeList, kojeSearch) {
            val q = kojeSearch.trim().lowercase()
            kojeList.filter {
                q.isBlank() ||
                    it.znaceni.lowercase().contains(q) ||
                    it.kod.lowercase().contains(q) ||
                    it.najemceJmeno.orEmpty().lowercase().contains(q)
            }.sortedWith(compareBy({ it.kod.toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni }))
        }
        AlertDialog(
            onDismissRequest = { showKojePicker = false },
            title = { Text("Vybrat kóji ke smlouvě") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kojeSearch,
                        onValueChange = { kojeSearch = it },
                        label = { Text("Hledat kód, název nebo nájemce") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { k ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = if (k.kod.isNotBlank()) "#${k.kod} • ${k.znaceni}" else k.znaceni,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                supportingContent = {
                                    val tenant = k.najemceJmeno.orEmpty().ifBlank { "Volná" }
                                    Text("Typ ${k.typ} • $tenant")
                                },
                                modifier = Modifier.clickable {
                                    selectedKoje = k
                                    val tenantName = k.najemceJmeno.orEmpty().trim()
                                    val matched = if (tenantName.isNotEmpty()) {
                                        rezervaceList.firstOrNull {
                                            it.jmeno.trim().equals(tenantName, ignoreCase = true)
                                        }
                                    } else {
                                        null
                                    }
                                    if (matched != null) selectedRezervace = matched
                                    showKojePicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKojePicker = false }) { Text("Zavřít") }
            }
        )
    }

    if (showCustomerPicker) {
        val filtered = remember(rezervaceList, customerSearch) {
            val q = customerSearch.trim().lowercase()
            rezervaceList.filter {
                q.isBlank() ||
                    it.jmeno.lowercase().contains(q) ||
                    it.telefon.lowercase().contains(q) ||
                    it.email.lowercase().contains(q)
            }.sortedBy { it.jmeno.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Vybrat zákazníka") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerSearch,
                        onValueChange = { customerSearch = it },
                        label = { Text("Hledat jméno, telefon, e-mail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { r ->
                            ListItem(
                                headlineContent = { Text(r.jmeno, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    Text("${r.telefon} • ${r.email.ifBlank { r.stav }}")
                                },
                                modifier = Modifier.clickable {
                                    selectedRezervace = r
                                    showCustomerPicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("Zavřít") }
            }
        )
    }

    if (showSignatureDialog) {
        SignatureDialog(
            telefon = contractData.najemceTelefon,
            onDismiss = { showSignatureDialog = false },
            onConfirm = { sigBitmap, smsCode ->
                showSignatureDialog = false
                PdfGenerator.generateRentalContractPdf(
                    context = context,
                    data = contractData.copy(smsCode = smsCode.trim()),
                    signatureBitmap = sigBitmap,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVop
                )
            }
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Smlouvy & VOP") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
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
                        modifier = Modifier.testTag("smlouvy_tab_contract"),
                        text = { Text("NÁJEMNÍ SMLOUVA") }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        modifier = Modifier.testTag("smlouvy_tab_vop"),
                        text = { Text("VOP (${VopDocument.PAGE_COUNT} STRAN)") }
                    )
                }
            }
        }
    ) { paddingValues ->
        if (selectedTabIndex == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Parametry nájemní smlouvy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { kojeSearch = ""; showKojePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_pick_koje_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = selectedKoje?.let { "Kóje: ${it.znaceni}" } ?: "Vybrat kóji",
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { customerSearch = ""; showCustomerPicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_pick_customer_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = selectedRezervace?.jmeno?.ifBlank { "Zákazník" } ?: "Vybrat zákazníka",
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "SMLOUVA O PRONÁJMU (MiniSklady Ostrava)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Nájemce: ${contractData.najemceJmeno.ifBlank { "— nevybrán —" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (contractData.najemceTelefon.isNotBlank() || contractData.najemceEmail.isNotBlank()) {
                                    Text(
                                        text = listOf(contractData.najemceTelefon, contractData.najemceEmail)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Kontejner: ${contractData.oznaceniKontejneru} (${contractData.velikostKontejneru}) • Doba: ${contractData.dobaNajmu}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Nájemné: ${contractData.cenaNajmu} • Kauce: ${contractData.kauce} (ČSOB QR)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Nastavení exportu a odeslání smlouvy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { includeLetterheadBg = !includeLetterheadBg }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Grafika hlavičkového papíru",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Vypněte při tisku na fyzický hlavičkový papír",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            Switch(
                                checked = includeLetterheadBg,
                                onCheckedChange = { includeLetterheadBg = it },
                                modifier = Modifier.testTag("smlouvy_letterhead_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { attachVop = !attachVop }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Připojit VOP při odesílání (+${VopDocument.PAGE_COUNT} stran)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Přidá oficiální Všeobecné obchodní podmínky za 2stránkovou smlouvu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            Switch(
                                checked = attachVop,
                                onCheckedChange = { attachVop = it },
                                modifier = Modifier.testTag("smlouvy_attach_vop_switch")
                            )
                        }

                        Button(
                            onClick = { showSignatureDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("smlouvy_sign_send_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (attachVop) "Podepsat a odeslat smlouvu + VOP" else "Vytvořit a podepsat smlouvu")
                        }

                        OutlinedButton(
                            onClick = {
                                PdfGenerator.generateRentalContractPdf(
                                    context = context,
                                    data = contractData,
                                    signatureBitmap = null,
                                    includeLetterhead = includeLetterheadBg,
                                    attachVop = attachVop
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("smlouvy_send_pdf_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (attachVop) "Odeslat smlouvu + VOP (11 stran PDF)" else "Odeslat nájemní smlouvu (2 strany PDF)")
                        }
                    }
                }
            }
        } else {
            val filteredSections = remember(vopSearch) {
                val q = vopSearch.trim().lowercase()
                if (q.isBlank()) {
                    VopDocument.SECTIONS
                } else {
                    VopDocument.SECTIONS.filter { sec ->
                        sec.title.lowercase().contains(q) || sec.paragraphs.any { it.lowercase().contains(q) }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${VopDocument.TITLE} (${VopDocument.PAGE_COUNT} stran)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${VopDocument.SUBTITLE} • účinné od ${VopDocument.EFFECTIVE_DATE} • ${VopDocument.WEBSITE}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { VopDocument.openStandaloneVopPdf(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("vop_open_pdf_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Otevřít PDF")
                                }
                                OutlinedButton(
                                    onClick = { VopDocument.shareStandaloneVopPdf(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("vop_share_pdf_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Odeslat VOP")
                                }
                            }

                            Button(
                                onClick = {
                                    attachVop = true
                                    selectedTabIndex = 0
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("vop_attach_and_return_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Připojit VOP ke smlouvě a přejít na odeslání")
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = vopSearch,
                        onValueChange = { vopSearch = it },
                        label = { Text("Hledat v textu VOP (kauce, čip, výpověď, pokuta...)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(filteredSections, key = { it.id }) { section ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            section.paragraphs.forEach { p ->
                                Text(
                                    text = p,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
