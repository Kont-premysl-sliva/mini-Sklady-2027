package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AresClient
import com.example.data.PAYING_CUSTOMERS_CATALOG
import com.example.data.Rezervace
import com.example.data.WebOrderParser
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val WEB_ORDER_PLACEHOLDER =
    "REZERVACE SKLADU - miniSKLADY.cz\n" +
        "--------------------------------------\n" +
        "Kóje: Kóje L+\n" +
        "Délka nájmu: 6 měsíců\n" +
        "Cena: 2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)\n" +
        "--------------------------------------\n" +
        "Zákazník: Sýkorová Eva\n" +
        "Adresa: Veverková 15/12, Ostrava 700 30\n" +
        "Telefon: +420 736 476 215\n" +
        "E-mail: evule13.v@seznam.cz\n" +
        "Datum zahájení: 2026-12-09\n" +
        "Ukončení pronájmu: 2027-06-09\n" +
        "Poznámka: Možné prodloužení"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RezervaceScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit
) {
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val dateTimeFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                viewModel.processImageUriForRezervace(context, it)
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Chyba při zpracování obrázku", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var showAddOptionsDialog by remember { mutableStateOf(false) }
    var showWebOrderDialog by remember { mutableStateOf(false) }
    var showManualAddDialog by remember { mutableStateOf(false) }
    var showConfirmMarkAllNewDialog by remember { mutableStateOf(false) }

    // Direct Web Order Import Dialog (miniSKLADY.cz)
    if (showWebOrderDialog) {
        WebOrderImportDialog(
            title = "Načíst z objednávky webu",
            confirmLabel = "Načíst a uložit",
            onDismiss = { showWebOrderDialog = false },
            onParsedConfirm = { parsed ->
                showWebOrderDialog = false
                viewModel.addRezervace(parsed)
                Toast.makeText(
                    context,
                    "Zákazník ${parsed.jmeno} načten z objednávky webu",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // Manual Add Dialog (full customer structure + ARES for companies)
    if (showManualAddDialog) {
        var mIsCompany by remember { mutableStateOf(false) }
        var mIco by remember { mutableStateOf("") }
        var mDic by remember { mutableStateOf("") }
        var mPlatceDph by remember { mutableStateOf(false) }
        var mAresLoading by remember { mutableStateOf(false) }
        var mAresStatus by remember { mutableStateOf<String?>(null) }
        var mAresIsError by remember { mutableStateOf(false) }
        var mJmeno by remember { mutableStateOf("") }
        var mAdresa by remember { mutableStateOf("") }
        var mEmail by remember { mutableStateOf("") }
        var mTelefon by remember { mutableStateOf("") }
        var mTyp by remember { mutableStateOf("M") }
        var mDelka by remember { mutableStateOf("") }
        var mCena by remember { mutableStateOf("") }
        var mZahajeni by remember { mutableStateOf("") }
        var mUkonceni by remember { mutableStateOf("") }
        var mPoznamka by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showManualAddDialog = false },
            title = { Text("Nový zákazník ručně") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Firma s IČO (ARES)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                Switch(
                                    checked = mIsCompany,
                                    onCheckedChange = {
                                        mIsCompany = it
                                        mAresStatus = null
                                    },
                                    modifier = Modifier.testTag("manual_is_company_switch")
                                )
                            }
                            if (mIsCompany) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = mIco,
                                        onValueChange = {
                                            mIco = it.replace(Regex("[^0-9]"), "").take(8)
                                            mAresStatus = null
                                        },
                                        label = { Text("IČO") },
                                        placeholder = { Text("27082440") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_ico_input"),
                                        singleLine = true
                                    )
                                    Button(
                                        onClick = {
                                            val norm = AresClient.normalizeIco(mIco)
                                            if (norm == null) {
                                                mAresIsError = true
                                                mAresStatus = "Zadejte platné 8místné IČO."
                                                return@Button
                                            }
                                            mIco = norm
                                            mAresLoading = true
                                            mAresStatus = null
                                            viewModel.fetchAresByIco(norm) { res ->
                                                mAresLoading = false
                                                res.onSuccess { subj ->
                                                    mIco = subj.ico
                                                    if (subj.obchodniJmeno.isNotBlank()) mJmeno = subj.obchodniJmeno
                                                    if (subj.sidloAdresa.isNotBlank()) mAdresa = subj.sidloAdresa
                                                    mDic = subj.dic
                                                    mPlatceDph = subj.platceDph
                                                    mAresIsError = false
                                                    mAresStatus = "Načteno z ARES: ${subj.obchodniJmeno}"
                                                }.onFailure { err ->
                                                    mAresIsError = true
                                                    mAresStatus = err.message ?: "Chyba při načítání z ARES."
                                                }
                                            }
                                        },
                                        enabled = !mAresLoading && mIco.isNotBlank(),
                                        modifier = Modifier.testTag("manual_ares_fetch_button")
                                    ) {
                                        if (mAresLoading) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ARES")
                                    }
                                }
                                OutlinedTextField(
                                    value = mDic,
                                    onValueChange = { mDic = it.uppercase(Locale.ROOT).take(30) },
                                    label = { Text("DIČ") },
                                    placeholder = { Text("CZ27082440") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = mPlatceDph, onCheckedChange = { mPlatceDph = it })
                                    Text("Plátce DPH", style = MaterialTheme.typography.bodySmall)
                                }
                                if (mAresStatus != null) {
                                    Text(
                                        text = mAresStatus!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (mAresIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = mJmeno,
                        onValueChange = { mJmeno = it },
                        label = { Text(if (mIsCompany) "Obchodní jméno firmy*" else "Zákazník (jméno a příjmení)*") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mAdresa,
                        onValueChange = { mAdresa = it },
                        label = { Text(if (mIsCompany) "Sídlo firmy" else "Adresa") },
                        placeholder = { Text("Veverková 15/12, Ostrava 700 30") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mTelefon,
                        onValueChange = { mTelefon = it },
                        label = { Text("Telefon") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mEmail,
                        onValueChange = { mEmail = it },
                        label = { Text("E-mail") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mTyp,
                        onValueChange = { mTyp = it },
                        label = { Text("Kóje (např. S, M, L, L+, XL)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mDelka,
                        onValueChange = { mDelka = it },
                        label = { Text("Délka nájmu (např. 6 měsíců)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mCena,
                        onValueChange = { mCena = it },
                        label = { Text("Cena") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mZahajeni,
                        onValueChange = { mZahajeni = it },
                        label = { Text("Datum zahájení (RRRR-MM-DD)") },
                        placeholder = { Text("2026-12-09") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mUkonceni,
                        onValueChange = { mUkonceni = it },
                        label = { Text("Ukončení pronájmu (RRRR-MM-DD)") },
                        placeholder = { Text("2027-06-09") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mPoznamka,
                        onValueChange = { mPoznamka = it },
                        label = { Text("Poznámka") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showManualAddDialog = false
                    viewModel.addRezervace(
                        Rezervace(
                            jmeno = mJmeno.trim().ifBlank { "Neznámé jméno" },
                            adresa = mAdresa.trim(),
                            ico = if (mIsCompany) mIco.replace(Regex("[^0-9]"), "").take(20) else "",
                            dic = if (mIsCompany) mDic.trim().uppercase(Locale.ROOT).take(30) else "",
                            platceDph = mPlatceDph,
                            email = mEmail.trim(),
                            telefon = mTelefon.trim(),
                            pozadovanyTyp = WebOrderParser.normalizeKojeTyp(mTyp).ifBlank { "M" },
                            delkaNajmu = mDelka.trim(),
                            cena = mCena.trim(),
                            datumZahajeni = WebOrderParser.parseOrderDateToMillis(mZahajeni),
                            ukonceniPronajmu = WebOrderParser.parseOrderDateToMillis(mUkonceni),
                            zprava = mPoznamka.trim()
                        )
                    )
                }) {
                    Text("Uložit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualAddDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    // Add Options Dialog
    if (showAddOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showAddOptionsDialog = false },
            title = { Text("Přidat zákazníka") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showAddOptionsDialog = false
                            showWebOrderDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_web_order_option_button")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Načíst z objednávky webu")
                    }
                    FilledTonalButton(
                        onClick = {
                            showAddOptionsDialog = false
                            showManualAddDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_add_customer_option_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Zadat ručně")
                    }
                    OutlinedButton(
                        onClick = {
                            showAddOptionsDialog = false
                            try {
                                imagePickerLauncher.launch("image/*")
                            } catch (e: Exception) {
                                e.printStackTrace()
                                Toast.makeText(context, "Nelze otevřít galerii: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ze snímku obrazovky (AI)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddOptionsDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    var selectedTabIndex by remember { mutableStateOf(0) }
    var hasAutoPickedTab by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val missingPayingCount by viewModel.missingPayingCustomersCount.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()
    val czechCollator = remember { Collator.getInstance(Locale("cs", "CZ")).apply { strength = Collator.PRIMARY } }

    fun normalizedStatus(raw: String): String = raw.trim().lowercase(Locale.ROOT)
    fun isRealizovaneStatus(raw: String): Boolean = normalizedStatus(raw) in setOf(
        "vyřízeno", "zpracováno", "dokončena", "dokončeno", "realizována", "realizováno"
    )
    fun isStornoStatus(raw: String): Boolean = normalizedStatus(raw) in setOf(
        "storno", "zamítnuto", "stornována", "stornováno", "zrušena", "zrušeno"
    )

    val realizovaneList = remember(rezervaceList, czechCollator) {
        rezervaceList
            .filter { isRealizovaneStatus(it.stav) }
            .sortedWith { a, b -> czechCollator.compare(a.jmeno, b.jmeno) }
    }
    val stornoList = remember(rezervaceList) {
        rezervaceList.filter { isStornoStatus(it.stav) }
    }
    val noveList = remember(rezervaceList) {
        rezervaceList.filter { !isRealizovaneStatus(it.stav) && !isStornoStatus(it.stav) }
    }

    val nonNewCount = remember(rezervaceList) {
        rezervaceList.count { !it.stav.trim().equals("Nová", ignoreCase = true) }
    }

    if (showConfirmMarkAllNewDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmMarkAllNewDialog = false },
            title = { Text("Označit všechny zákazníky jako Nové?") },
            text = {
                Text("Všichni zákazníci, kteří zatím nejsou ve stavu Nová ($nonNewCount), budou označeni jako Nová a synchronizováni do Firebase Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmMarkAllNewDialog = false
                        viewModel.oznacitVsechnyZakaznikyJakoNove { ok, count, err ->
                            Toast.makeText(
                                context,
                                if (ok) {
                                    if (count > 0) "Označeno $count zákazníků jako Nová"
                                    else "Všichni zákazníci jsou již označeni jako Nová"
                                } else {
                                    "Chyba: ${err ?: "selhalo"}"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                            if (ok) selectedTabIndex = 0
                        }
                    },
                    modifier = Modifier.testTag("confirm_mark_all_customers_new_button")
                ) {
                    Text("Označit jako Nové")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmMarkAllNewDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    LaunchedEffect(noveList.size, realizovaneList.size) {
        if (!hasAutoPickedTab && (noveList.isNotEmpty() || realizovaneList.isNotEmpty())) {
            if (noveList.isEmpty() && realizovaneList.isNotEmpty()) {
                selectedTabIndex = 1
            }
            hasAutoPickedTab = true
        }
    }

    val tabs = listOf(
        "Nové (${noveList.size})",
        "Realizované (${realizovaneList.size})",
        "Storno (${stornoList.size})"
    )

    val tabFiltered = when (selectedTabIndex) {
        0 -> noveList
        1 -> realizovaneList
        2 -> stornoList
        else -> rezervaceList
    }

    val filteredRezervace = remember(tabFiltered, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) tabFiltered
        else tabFiltered.filter { r ->
            r.jmeno.lowercase(Locale.getDefault()).contains(q) ||
                r.adresa.lowercase(Locale.getDefault()).contains(q) ||
                r.ico.lowercase(Locale.getDefault()).contains(q) ||
                r.dic.lowercase(Locale.getDefault()).contains(q) ||
                r.telefon.lowercase(Locale.getDefault()).contains(q) ||
                r.email.lowercase(Locale.getDefault()).contains(q) ||
                r.pozadovanyTyp.lowercase(Locale.getDefault()).contains(q) ||
                r.cena.lowercase(Locale.getDefault()).contains(q) ||
                r.zprava.lowercase(Locale.getDefault()).contains(q)
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Zákazníci") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.obnovitSynchronizaciZakazniku { ok, count, err ->
                                    Toast.makeText(
                                        context,
                                        if (ok) "Synchronizováno z Firebase: $count zákazníků"
                                        else "Chyba synchronizace: ${err ?: "nepodařilo se připojit"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("refresh_customers_sync_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Synchronizovat zákazníky z Firebase")
                        }
                        IconButton(
                            onClick = { showWebOrderDialog = true },
                            modifier = Modifier.testTag("import_web_order_top_button")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Načíst z objednávky webu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                TabRow(selectedTabIndex = selectedTabIndex) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddOptionsDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Přidat zákazníka")
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Hledat zákazníka, firmu, IČO, telefon, e-mail…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Vymazat hledání")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("customers_search_field")
                )

                if (!firestoreError.isNullOrBlank()) {
                    Surface(
                        onClick = {
                            viewModel.obnovitSynchronizaciZakazniku { ok, count, err ->
                                Toast.makeText(
                                    context,
                                    if (ok) "Synchronizováno z Firebase: $count zákazníků"
                                    else "Chyba synchronizace: ${err ?: "nepodařilo se připojit"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("customers_firestore_error_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = "Chyba synchronizace Firebase: $firestoreError (klepnutím zkusíte znovu)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (selectedTabIndex == 0 && missingPayingCount > 0) {
                    Surface(
                        onClick = {
                            viewModel.nahrajPlatciZakazniky(forceRestoreMissing = true) { ok, count, err ->
                                if (ok) {
                                    Toast.makeText(
                                        context,
                                        "Nahráno $count platících zákazníků do sekce Nové",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(context, "Chyba: ${err ?: "selhalo"}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("seed_paying_customers_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = "Doplnit $missingPayingCount chybějících platících zákazníků do Nových",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else if (selectedTabIndex != 0 && nonNewCount > 0) {
                    OutlinedButton(
                        onClick = { showConfirmMarkAllNewDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("mark_all_customers_new_tab_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Označit všechny zákazníky jako Nové ($nonNewCount)")
                    }
                } else {
                    // Quick banner to import customer directly from miniSKLADY.cz web order
                    Surface(
                        onClick = { showWebOrderDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("import_web_order_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Načíst zákazníka z objednávky webu",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Vložte text objednávky z miniSKLADY.cz (Kóje, cena, adresa, termín)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (filteredRezervace.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (searchQuery.isNotBlank()) "Hledání neodpovídají žádní zákazníci" else "V této sekci nejsou žádní zákazníci",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredRezervace, key = { it.id.ifBlank { it.datumVytvoreni.toString() } }) { rezervace ->
                            RezervaceCard(rezervace, dateTimeFormat) {
                                onNavigateToDetail(rezervace.id)
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Zpracovávám data...")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WebOrderImportDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onParsedConfirm: (Rezervace) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var rawText by remember { mutableStateOf("") }
    val parsed = remember(rawText) { WebOrderParser.parse(rawText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Zkopírujte text objednávky z webu miniSKLADY.cz a vložte jej níže. Všechna pole se automaticky rozparsují.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                            if (clip.isBlank()) {
                                Toast.makeText(context, "Schránka neobsahuje žádný text", Toast.LENGTH_SHORT).show()
                            } else {
                                rawText = clip
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paste_web_order_clipboard_button")
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vložit ze schránky")
                    }
                    if (rawText.isNotBlank()) {
                        OutlinedButton(onClick = { rawText = "" }) {
                            Text("Smazat")
                        }
                    }
                }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Text objednávky z webu") },
                    placeholder = { Text(WEB_ORDER_PLACEHOLDER, style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 210.dp)
                        .testTag("web_order_input_field"),
                    textStyle = MaterialTheme.typography.bodySmall
                )

                if (rawText.isNotBlank()) {
                    val r = parsed.rezervace
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Náhled načtených údajů (${parsed.matchedFieldsCount} polí)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            ParsedPreviewRow("Kóje", r.pozadovanyTyp)
                            if (r.delkaNajmu.isNotBlank()) ParsedPreviewRow("Délka nájmu", r.delkaNajmu)
                            if (r.cena.isNotBlank()) ParsedPreviewRow("Cena", r.cena)
                            ParsedPreviewRow("Zákazník", r.jmeno.ifBlank { "—" })
                            if (r.ico.isNotBlank()) ParsedPreviewRow("IČO", r.ico)
                            if (r.dic.isNotBlank()) ParsedPreviewRow("DIČ", r.dic)
                            if (r.adresa.isNotBlank()) ParsedPreviewRow("Adresa", r.adresa)
                            if (r.telefon.isNotBlank()) ParsedPreviewRow("Telefon", r.telefon)
                            if (r.email.isNotBlank()) ParsedPreviewRow("E-mail", r.email)
                            if (parsed.datumZahajeniIso.isNotBlank()) ParsedPreviewRow("Datum zahájení", parsed.datumZahajeniIso)
                            if (parsed.ukonceniPronajmuIso.isNotBlank()) ParsedPreviewRow("Ukončení pronájmu", parsed.ukonceniPronajmuIso)
                            if (r.zprava.isNotBlank()) ParsedPreviewRow("Poznámka", r.zprava)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalRez = parsed.rezervace.copy(
                        jmeno = parsed.rezervace.jmeno.trim().ifBlank { "Nový zákazník" }
                    )
                    onParsedConfirm(finalRez)
                },
                enabled = rawText.isNotBlank() && parsed.matchedFieldsCount > 0,
                modifier = Modifier.testTag("confirm_web_order_import_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Zrušit")
            }
        }
    )
}

@Composable
private fun ParsedPreviewRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun RezervaceCard(
    rezervace: Rezervace,
    dateTimeFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val isNova = rezervace.stav == "Nová"

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isNova) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rezervace.jmeno,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isNova) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (rezervace.pozadovanyTyp.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Kóje ${rezervace.pozadovanyTyp}",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = if (isNova) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (rezervace.stav == "Dokončena") "Realizovaná" else rezervace.stav,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            color = MaterialTheme.colorScheme.onError,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (rezervace.delkaNajmu.isNotBlank() || rezervace.cena.isNotBlank()) {
                val rentalSummary = listOfNotNull(
                    rezervace.delkaNajmu.takeIf { it.isNotBlank() },
                    rezervace.cena.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                Text(
                    text = rentalSummary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (rezervace.ico.isNotBlank()) {
                val companyLine = buildString {
                    append("IČO: ${rezervace.ico}")
                    if (rezervace.dic.isNotBlank()) append(" • DIČ: ${rezervace.dic}")
                    if (rezervace.platceDph) append(" • Plátce DPH")
                }
                Text(
                    text = companyLine,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (rezervace.adresa.isNotBlank()) {
                Text(text = "Adresa: ${rezervace.adresa}", style = MaterialTheme.typography.bodyMedium)
            }
            if (rezervace.telefon.isNotBlank()) {
                Text(text = "Telefon: ${rezervace.telefon}", style = MaterialTheme.typography.bodyMedium)
            }
            if (rezervace.email.isNotBlank()) {
                Text(text = "E-mail: ${rezervace.email}", style = MaterialTheme.typography.bodyMedium)
            }

            val odData = WebOrderParser.formatMillisToIsoDate(rezervace.datumZahajeni)
            val doData = WebOrderParser.formatMillisToIsoDate(rezervace.ukonceniPronajmu)
            if (odData.isNotBlank() || doData.isNotBlank()) {
                Text(
                    text = "Pronájem: ${odData.ifBlank { "..." }} → ${doData.ifBlank { "neurčito" }}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (rezervace.zprava.isNotBlank()) {
                Text(
                    text = "Poznámka: ${rezervace.zprava}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (rezervace.datumSchuzky != null && rezervace.datumSchuzky != 0L) {
                Text(
                    text = "Schůzka: ${dateTimeFormat.format(Date(rezervace.datumSchuzky))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (rezervace.smlouvaOdeslana) {
                Text(
                    text = "Smlouva odeslána",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
