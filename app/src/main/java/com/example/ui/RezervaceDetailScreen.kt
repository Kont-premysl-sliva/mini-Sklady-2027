package com.example.ui

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AresClient
import com.example.data.AresSubject
import com.example.data.WebOrderParser
import com.example.utils.PdfGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RezervaceDetailScreen(
    rezervaceId: String?,
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit
) {
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val rezervace = rezervaceList.find { it.id == rezervaceId }

    if (rezervace == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Zákazník nenalezen")
        }
        return
    }

    var jmeno by remember(rezervace.id) { mutableStateOf(rezervace.jmeno) }
    var adresa by remember(rezervace.id) { mutableStateOf(rezervace.adresa) }
    var ico by remember(rezervace.id) { mutableStateOf(rezervace.ico) }
    var dic by remember(rezervace.id) { mutableStateOf(rezervace.dic) }
    var isCompany by remember(rezervace.id) { mutableStateOf(rezervace.looksLikeCompany()) }
    var telefon by remember(rezervace.id) { mutableStateOf(rezervace.telefon) }
    var email by remember(rezervace.id) { mutableStateOf(rezervace.email) }
    var pozadovanyTyp by remember(rezervace.id) { mutableStateOf(rezervace.pozadovanyTyp) }
    var delkaNajmu by remember(rezervace.id) { mutableStateOf(rezervace.delkaNajmu) }
    var cena by remember(rezervace.id) { mutableStateOf(rezervace.cena) }
    var datumZahajeniText by remember(rezervace.id) {
        mutableStateOf(WebOrderParser.formatMillisToIsoDate(rezervace.datumZahajeni))
    }
    var ukonceniPronajmuText by remember(rezervace.id) {
        mutableStateOf(WebOrderParser.formatMillisToIsoDate(rezervace.ukonceniPronajmu))
    }
    var zprava by remember(rezervace.id) { mutableStateOf(rezervace.zprava) }
    var op by remember(rezervace.id) { mutableStateOf(rezervace.op) }
    var platceDph by remember(rezervace.id) { mutableStateOf(rezervace.platceDph) }
    var stav by remember(rezervace.id) { mutableStateOf(rezervace.stav) }
    var datumSchuzky by remember(rezervace.id) { mutableStateOf(rezervace.datumSchuzky) }
    var smlouvaOdeslana by remember(rezervace.id) { mutableStateOf(rezervace.smlouvaOdeslana) }
    var showWebOrderDialog by remember { mutableStateOf(false) }

    var aresLoading by remember { mutableStateOf(false) }
    var aresError by remember { mutableStateOf<String?>(null) }
    var aresPreview by remember { mutableStateOf<AresSubject?>(null) }

    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    fun buildUpdatedRezervace() = rezervace.copy(
        jmeno = jmeno.trim().ifBlank { "Zákazník" },
        adresa = adresa.trim(),
        ico = if (isCompany) ico.replace(Regex("[^0-9]"), "").take(20) else "",
        dic = if (isCompany) dic.trim().uppercase(Locale.ROOT).take(30) else "",
        telefon = telefon.trim(),
        email = email.trim(),
        pozadovanyTyp = WebOrderParser.normalizeKojeTyp(pozadovanyTyp),
        delkaNajmu = delkaNajmu.trim(),
        cena = cena.trim(),
        datumZahajeni = WebOrderParser.parseOrderDateToMillis(datumZahajeniText),
        ukonceniPronajmu = WebOrderParser.parseOrderDateToMillis(ukonceniPronajmuText),
        zprava = zprava.trim(),
        op = op.trim(),
        platceDph = platceDph,
        stav = stav.trim().ifBlank { "Nová" },
        datumSchuzky = datumSchuzky?.takeIf { it > 0L },
        smlouvaOdeslana = smlouvaOdeslana
    )

    fun saveChanges() {
        val updated = buildUpdatedRezervace()
        viewModel.updateRezervace(updated)
        Toast.makeText(context, "Zákazník uložen a synchronizován", Toast.LENGTH_SHORT).show()
        onNavigateBack()
    }

    fun applyAresSubject(subject: AresSubject, saveImmediately: Boolean) {
        isCompany = true
        ico = subject.ico
        if (subject.obchodniJmeno.isNotBlank()) jmeno = subject.obchodniJmeno
        if (subject.sidloAdresa.isNotBlank()) adresa = subject.sidloAdresa
        dic = subject.dic
        platceDph = subject.platceDph
        aresPreview = null
        aresError = null
        viewModel.logAresUpdate(subject.obchodniJmeno.ifBlank { jmeno }, subject.ico)
        if (saveImmediately) {
            val updated = rezervace.copy(
                jmeno = subject.obchodniJmeno.ifBlank { jmeno.trim().ifBlank { "Zákazník" } },
                adresa = subject.sidloAdresa.ifBlank { adresa.trim() },
                ico = subject.ico,
                dic = subject.dic,
                telefon = telefon.trim(),
                email = email.trim(),
                pozadovanyTyp = WebOrderParser.normalizeKojeTyp(pozadovanyTyp),
                delkaNajmu = delkaNajmu.trim(),
                cena = cena.trim(),
                datumZahajeni = WebOrderParser.parseOrderDateToMillis(datumZahajeniText),
                ukonceniPronajmu = WebOrderParser.parseOrderDateToMillis(ukonceniPronajmuText),
                zprava = zprava.trim(),
                op = op.trim(),
                platceDph = subject.platceDph,
                stav = stav.trim().ifBlank { "Nová" },
                datumSchuzky = datumSchuzky?.takeIf { it > 0L },
                smlouvaOdeslana = smlouvaOdeslana
            )
            viewModel.updateRezervace(updated)
            Toast.makeText(context, "Údaje firmy z ARES vloženy a uloženy", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Správná data z ARES vložena do formuláře", Toast.LENGTH_SHORT).show()
        }
    }

    if (aresPreview != null) {
        val subj = aresPreview!!
        AlertDialog(
            onDismissRequest = { aresPreview = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Ověřená data z ARES") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nalezen subjekt v registru ARES. Zkontrolujte údaje a vložte je do zákazníka:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Název: ${subj.obchodniJmeno}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("IČO: ${subj.ico}", style = MaterialTheme.typography.bodyMedium)
                    Text("DIČ: ${subj.dic.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Plátce DPH: ${if (subj.platceDph) "Ano" else "Ne"}", style = MaterialTheme.typography.bodyMedium)
                    if (subj.sidloAdresa.isNotBlank()) {
                        Text("Sídlo: ${subj.sidloAdresa}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (subj.datumVzniku.isNotBlank()) {
                        Text("Vznik subjektu: ${subj.datumVzniku}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { applyAresSubject(subj, saveImmediately = false) },
                        modifier = Modifier.testTag("ares_apply_button")
                    ) {
                        Text("Vložit")
                    }
                    Button(
                        onClick = { applyAresSubject(subj, saveImmediately = true) },
                        modifier = Modifier.testTag("ares_apply_and_save_button")
                    ) {
                        Text("Vložit a uložit")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { aresPreview = null }) {
                    Text("Zrušit")
                }
            }
        )
    }

    if (showWebOrderDialog) {
        WebOrderImportDialog(
            title = "Doplnit z objednávky webu",
            confirmLabel = "Vyplnit formulář",
            onDismiss = { showWebOrderDialog = false },
            onParsedConfirm = { parsed ->
                showWebOrderDialog = false
                if (parsed.jmeno.isNotBlank()) jmeno = parsed.jmeno
                if (parsed.adresa.isNotBlank()) adresa = parsed.adresa
                if (parsed.ico.isNotBlank()) {
                    ico = parsed.ico
                    isCompany = true
                }
                if (parsed.dic.isNotBlank()) {
                    dic = parsed.dic
                    platceDph = true
                    isCompany = true
                }
                if (parsed.telefon.isNotBlank()) telefon = parsed.telefon
                if (parsed.email.isNotBlank()) email = parsed.email
                if (parsed.pozadovanyTyp.isNotBlank()) pozadovanyTyp = parsed.pozadovanyTyp
                if (parsed.delkaNajmu.isNotBlank()) delkaNajmu = parsed.delkaNajmu
                if (parsed.cena.isNotBlank()) cena = parsed.cena
                parsed.datumZahajeni?.let { datumZahajeniText = WebOrderParser.formatMillisToIsoDate(it) }
                parsed.ukonceniPronajmu?.let { ukonceniPronajmuText = WebOrderParser.formatMillisToIsoDate(it) }
                if (parsed.zprava.isNotBlank()) zprava = parsed.zprava
                Toast.makeText(context, "Údaje z objednávky načteny do detailu", Toast.LENGTH_SHORT).show()
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Zákazníka") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showWebOrderDialog = true },
                        modifier = Modifier.testTag("detail_import_web_order_button")
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Načíst z objednávky webu")
                    }
                    IconButton(
                        onClick = { PdfGenerator.generatePdf(context, buildUpdatedRezervace()) },
                        modifier = Modifier.testTag("export_customer_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Exportovat PDF")
                    }
                    IconButton(
                        onClick = { saveChanges() },
                        modifier = Modifier.testTag("save_customer_top_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Uložit")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Web Order Import shortcut
            FilledTonalButton(
                onClick = { showWebOrderDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_fill_from_web_order_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Language, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Načíst / doplnit z objednávky webu (miniSKLADY.cz)")
            }

            // Section 1: Rezervace skladu (Kóje, Délka nájmu, Cena, Termín)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Rezervace skladu",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = pozadovanyTyp,
                        onValueChange = { pozadovanyTyp = it },
                        label = { Text("Kóje (např. S, M, L, L+, XL)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("XS", "S", "M", "L", "L+", "XL").forEach { sizeOption ->
                            FilterChip(
                                selected = pozadovanyTyp.equals(sizeOption, ignoreCase = true),
                                onClick = { pozadovanyTyp = sizeOption },
                                label = { Text("Kóje $sizeOption") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = delkaNajmu,
                        onValueChange = { delkaNajmu = it },
                        label = { Text("Délka nájmu") },
                        placeholder = { Text("např. 6 měsíců") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = cena,
                        onValueChange = { cena = it },
                        label = { Text("Cena") },
                        placeholder = { Text("2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = datumZahajeniText,
                            onValueChange = { datumZahajeniText = it },
                            label = { Text("Datum zahájení") },
                            placeholder = { Text("2026-12-09") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = ukonceniPronajmuText,
                            onValueChange = { ukonceniPronajmuText = it },
                            label = { Text("Ukončení pronájmu") },
                            placeholder = { Text("2027-06-09") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            }

            // Section 2: Zákazník
            Text(
                text = "Údaje zákazníka",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // Company & ARES verification panel
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Firma s IČO (ARES)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = isCompany,
                            onCheckedChange = {
                                isCompany = it
                                aresError = null
                            },
                            modifier = Modifier.testTag("customer_is_company_switch")
                        )
                    }

                    if (isCompany) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = ico,
                                onValueChange = { raw ->
                                    ico = raw.replace(Regex("[^0-9]"), "").take(8)
                                    aresError = null
                                },
                                label = { Text("IČO (8 číslic)") },
                                placeholder = { Text("27082440") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("customer_ico_input"),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val normalized = AresClient.normalizeIco(ico)
                                    if (normalized == null) {
                                        aresError = "Zadejte platné IČO (1–8 číslic)."
                                        return@Button
                                    }
                                    ico = normalized
                                    aresError = null
                                    aresLoading = true
                                    viewModel.fetchAresByIco(normalized) { result ->
                                        aresLoading = false
                                        result.onSuccess { subject ->
                                            aresPreview = subject
                                        }.onFailure { err ->
                                            aresError = err.message ?: "Chyba při dotazu do ARES."
                                        }
                                    }
                                },
                                enabled = !aresLoading && ico.replace(Regex("[^0-9]"), "").isNotEmpty(),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("customer_ares_fetch_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (aresLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (aresLoading) "ARES..." else "Aktualizovat ARES")
                            }
                        }

                        OutlinedTextField(
                            value = dic,
                            onValueChange = { dic = it.uppercase(Locale.ROOT).take(30) },
                            label = { Text("DIČ") },
                            placeholder = { Text("CZ27082440") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_dic_input"),
                            singleLine = true
                        )

                        if (aresError != null) {
                            Text(
                                text = aresError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = "Načte přesný název firmy, sídlo, DIČ a plátcovství DPH z registru ARES.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = jmeno,
                onValueChange = { jmeno = it },
                label = { Text(if (isCompany) "Obchodní jméno firmy" else "Zákazník (jméno a příjmení)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = adresa,
                onValueChange = { adresa = it },
                label = { Text(if (isCompany) "Sídlo firmy" else "Adresa") },
                placeholder = { Text("Veverková 15/12, Ostrava 700 30") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = telefon,
                onValueChange = { telefon = it },
                label = { Text("Telefon") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("E-mail") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = zprava,
                onValueChange = { zprava = it },
                label = { Text("Poznámka") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            OutlinedTextField(
                value = op,
                onValueChange = { if (it.length <= 4) op = it },
                label = { Text("Poslední 4 čísla z OP") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Plátce DPH", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = platceDph,
                    onCheckedChange = { platceDph = it }
                )
            }

            HorizontalDivider()

            Text("Schůzka a komunikace", style = MaterialTheme.typography.titleMedium)

            if (datumSchuzky != null && datumSchuzky!! > 0L) {
                Text(
                    text = "Termín schůzky: ${dateFormat.format(Date(datumSchuzky!!))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        type = ContactsContract.RawContacts.CONTENT_TYPE
                        putExtra(ContactsContract.Intents.Insert.NAME, jmeno)
                        putExtra(ContactsContract.Intents.Insert.PHONE, telefon)
                        putExtra(ContactsContract.Intents.Insert.EMAIL, email)
                        if (adresa.isNotBlank()) {
                            putExtra(ContactsContract.Intents.Insert.POSTAL, adresa)
                        }
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "Nelze otevřít aplikaci Kontakty", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Nový kontakt")
            }

            Button(
                onClick = {
                    val cleanPhone = telefon.replace(Regex("[^0-9]"), "")
                    if (cleanPhone.isBlank()) {
                        Toast.makeText(context, "Chybí telefonní číslo", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone"))
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "WhatsApp není nainstalován", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("WhatsApp zpráva")
            }

            Button(
                onClick = {
                    val begin = datumSchuzky?.takeIf { it > 0L } ?: System.currentTimeMillis()
                    val intent = Intent(Intent.ACTION_INSERT)
                        .setData(CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE, "miniSKLADY smlouva | $jmeno | $telefon")
                        .putExtra(CalendarContract.Events.ALL_DAY, false)
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 1800000L)
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "V zařízení není dostupný kalendář", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kalendář")
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = smlouvaOdeslana, onCheckedChange = { smlouvaOdeslana = it })
                Text("Smlouva odeslána")
            }

            HorizontalDivider()

            var stavExpanded by remember { mutableStateOf(false) }
            Column {
                Text("Stav rezervace", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (stav == "Dokončena") "Realizovaná (Dokončena)" else stav,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { stavExpanded = true },
                        trailingIcon = {
                            IconButton(onClick = { stavExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Vybrat stav")
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = stavExpanded,
                        onDismissRequest = { stavExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        listOf(
                            "Nová" to "Nová",
                            "Vyřizuje se" to "Vyřizuje se",
                            "Dokončena" to "Realizovaná (Dokončena)",
                            "Vyřízeno" to "Vyřízeno",
                            "Stornována" to "Stornována",
                            "Storno" to "Storno"
                        ).forEach { (stavValue, stavLabel) ->
                            DropdownMenuItem(
                                text = { Text(stavLabel) },
                                onClick = {
                                    stav = stavValue
                                    stavExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { saveChanges() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_customer_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Uložit změny a synchronizovat")
            }

            Button(
                onClick = {
                    viewModel.deleteRezervace(rezervace)
                    Toast.makeText(context, "Zákazník smazán", Toast.LENGTH_SHORT).show()
                    onNavigateBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Smazat zákazníka")
            }
        }
    }
}
