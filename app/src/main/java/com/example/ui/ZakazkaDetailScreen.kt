package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.STAV_ZAKAZKY_AKTUALNI
import com.example.data.STAV_ZAKAZKY_NOVA
import com.example.data.STAV_ZAKAZKY_UKONCENA
import com.example.data.Zakazka
import com.example.data.ZakazkaPolozka
import com.example.utils.OnlineSigningHelper
import com.example.utils.PdfGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakazkaDetailScreen(
    zakazkaId: String?,
    initialKojeId: String? = null,
    initialRezervaceId: String? = null,
    viewModel: AppViewModel,
    onNavigateToMap: () -> Unit,
    onNavigateToSmlouvy: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val zakazkyList by viewModel.vsechnyZakazky.collectAsStateWithLifecycle()
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val contractTemplate by viewModel.contractTemplate.collectAsStateWithLifecycle()
    val vopTemplate by viewModel.vopTemplate.collectAsStateWithLifecycle()
    val podpisyPronajimatele by viewModel.podpisyPronajimatele.collectAsStateWithLifecycle()
    val savedContracts by viewModel.ulozeneSmlouvy.collectAsStateWithLifecycle()

    var initialized by remember(zakazkaId, initialKojeId, initialRezervaceId) { mutableStateOf(false) }
    var draft by remember { mutableStateOf(Zakazka()) }

    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showItemDialog by remember { mutableStateOf(false) }
    var showBillingDialog by remember { mutableStateOf(false) }
    var showConfirmSignatureDialog by remember { mutableStateOf(false) }
    var showDigitalSignaturePad by remember { mutableStateOf(false) }
    var showOnlineSigningDialog by remember { mutableStateOf(false) }
    var showLandlordManager by remember { mutableStateOf(false) }
    var isCreatingOnlineLink by remember { mutableStateOf(false) }
    var promoteOnDigitalSign by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showVyklizeniSection by rememberSaveable(zakazkaId) { mutableStateOf(false) }

    BackHandler(enabled = showVyklizeniSection) {
        showVyklizeniSection = false
    }

    LaunchedEffect(zakazkaId, zakazkyList, kojeList, rezervaceList) {
        if (!initialized) {
            if (!zakazkaId.isNullOrBlank()) {
                val found = zakazkyList.firstOrNull { it.id == zakazkaId }
                if (found != null) {
                    draft = found
                    initialized = true
                }
            } else {
                val initKoje = initialKojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                val initRez = initialRezervaceId?.let { rid -> rezervaceList.firstOrNull { it.id == rid } }
                draft = Zakazka.fromKojeAndRezervace(zakazkyList, initKoje, initRez)
                initialized = true
            }
        } else if (draft.id.isNotBlank()) {
            val remote = zakazkyList.firstOrNull { it.id == draft.id }
            if (remote != null && (
                    remote.smlouvaPodepsana != draft.smlouvaPodepsana ||
                    remote.smlouvaPodepsanaKdy != draft.smlouvaPodepsanaKdy ||
                    remote.smlouvaId != draft.smlouvaId ||
                    remote.smlouvaCislo != draft.smlouvaCislo
                )
            ) {
                draft = draft.copy(
                    smlouvaId = remote.smlouvaId ?: draft.smlouvaId,
                    smlouvaCislo = remote.smlouvaCislo ?: draft.smlouvaCislo,
                    smlouvaOdeslana = remote.smlouvaOdeslana || draft.smlouvaOdeslana,
                    smlouvaOdeslanaKdy = remote.smlouvaOdeslanaKdy ?: draft.smlouvaOdeslanaKdy,
                    smlouvaOdeslanaKanal = remote.smlouvaOdeslanaKanal ?: draft.smlouvaOdeslanaKanal,
                    smlouvaOdeslanaKam = remote.smlouvaOdeslanaKam ?: draft.smlouvaOdeslanaKam,
                    smlouvaPodepsana = remote.smlouvaPodepsana,
                    smlouvaPodepsanaKdy = remote.smlouvaPodepsanaKdy ?: draft.smlouvaPodepsanaKdy,
                    stav = if (remote.smlouvaPodepsana && !draft.smlouvaPodepsana) remote.stav else draft.stav,
                    historieOdeslani = if (remote.historieOdeslani.size > draft.historieOdeslani.size) remote.historieOdeslani else draft.historieOdeslani
                )
            }
        }
    }

    fun saveDraft(showToast: Boolean = true, onDone: (Zakazka) -> Unit = {}) {
        val toSave = draft.copy(
            cisloZakazky = draft.cisloZakazky.ifBlank { Zakazka.nextOrderNumber(zakazkyList) },
            zakaznikJmeno = draft.zakaznikJmeno.trim().ifBlank { "Nový zákazník" }
        )
        viewModel.saveZakazka(toSave) { ok, idOrErr ->
            if (ok && !idOrErr.isNullOrBlank()) {
                val updated = toSave.copy(id = idOrErr)
                draft = updated
                if (showToast) {
                    Toast.makeText(context, "Zakázka č. ${updated.cisloZakazky} uložena", Toast.LENGTH_SHORT).show()
                }
                onDone(updated)
            } else if (!ok) {
                Toast.makeText(context, "Chyba uložení: ${idOrErr ?: ""}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun dispatchContract(mode: String, channelLabel: String) {
        val email = draft.zakaznikEmail.ifBlank { draft.zakaznikEmailFaktura }
        val phone = draft.zakaznikTelefon.ifBlank { draft.kontakt }
        val recipient = when (mode) {
            "email" -> email.ifBlank { draft.zakaznikJmeno }
            "whatsapp" -> phone.ifBlank { draft.zakaznikJmeno }
            else -> draft.zakaznikJmeno
        }
        viewModel.generateAndSaveContractForZakazka(
            zakazka = draft.copy(cisloZakazky = draft.cisloZakazky.ifBlank { Zakazka.nextOrderNumber(zakazkyList) }),
            dispatchChannel = if (channelLabel.isNotBlank()) channelLabel else null,
            dispatchRecipient = recipient
        ) { ok, updatedZak, savedSml, err ->
            if (ok && updatedZak != null) {
                draft = updatedZak
                Toast.makeText(
                    context,
                    if (channelLabel.isNotBlank()) "Smlouva uložena a připravena k odeslání ($channelLabel)" else "Smlouva vygenerována a uložena do sekce Smlouvy",
                    Toast.LENGTH_SHORT
                ).show()
            } else if (!ok) {
                Toast.makeText(context, "Chyba: ${err ?: ""}", Toast.LENGTH_SHORT).show()
            }
            val target = updatedZak ?: draft
            val matchedKoje = target.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                ?: target.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
            val linkedSml = savedSml ?: target.smlouvaId?.let { sid -> savedContracts.firstOrNull { it.id == sid } }
            val activeSigner = podpisyPronajimatele.activeSigner()
            PdfGenerator.generateRentalContractPdf(
                context = context,
                data = target.toRentalContractData(matchedKoje),
                signatureBitmap = PdfGenerator.base64ToBitmap(linkedSml?.podpisBase64),
                landlordSignatureBitmap = PdfGenerator.base64ToBitmap(
                    linkedSml?.podpisPronajimateleBase64 ?: activeSigner?.podpisBase64
                ),
                landlordSignerName = linkedSml?.podepsalZaPronajimatele.orEmpty().ifBlank { activeSigner?.displayLabel.orEmpty() },
                vopAccepted = linkedSml?.souhlasVop == true,
                signedTimestamp = linkedSml?.podepsanoKdy.orEmpty().ifBlank { target.smlouvaPodepsanaKdy.orEmpty() },
                includeLetterhead = target.includeLetterhead,
                attachVop = target.vopPrilozeny,
                contractTemplate = contractTemplate,
                vopTemplate = vopTemplate,
                deliveryMode = mode,
                recipientEmail = email,
                recipientPhone = phone,
                emailSubject = "Nájemní smlouva MiniSklady – zakázka č. ${target.cisloZakazky}",
                messageBody = "Dobrý den,\n\nv příloze zasíláme nájemní smlouvu k zakázce č. ${target.cisloZakazky}${if (target.vopPrilozeny) " včetně VOP" else ""}.\n\nS pozdravem\nmini SKLADY, s.r.o."
            )
        }
    }

    // --- Dialogs ---
    if (showItemDialog) {
        ZakazkaPolozkaEditorDialog(
            initialItem = editingItemIndex?.let { draft.polozky.getOrNull(it) },
            kojeList = kojeList,
            defaultStartDate = draft.obdobiOd.ifBlank { Zakazka.todayDateString() },
            defaultEndDate = draft.obdobiDo,
            onDismiss = { showItemDialog = false; editingItemIndex = null },
            onSave = { item ->
                val list = draft.polozky.toMutableList()
                val idx = editingItemIndex
                if (idx != null && idx in list.indices) {
                    list[idx] = item
                } else {
                    list.add(item)
                }
                draft = draft.copy(
                    polozky = list,
                    kojeId = draft.kojeId ?: item.kojeId.takeIf { it.isNotBlank() }
                )
                showItemDialog = false
                editingItemIndex = null
            }
        )
    }

    if (showBillingDialog) {
        ZakazkaFakturaceDialog(
            defaultAmount = if (draft.celkemSDph > 0.0) "${Zakazka.formatCzMoney(draft.celkemSDph)} Kč" else "",
            onDismiss = { showBillingDialog = false },
            onAdd = { entry ->
                draft = draft.copy(fakturaceZaznamy = listOf(entry) + draft.fakturaceZaznamy)
                showBillingDialog = false
            }
        )
    }

    if (showConfirmSignatureDialog) {
        ConfirmSignatureOptionDialog(
            zakazkaCislo = draft.cisloZakazky.ifBlank { "—" },
            isCurrentlyNova = Zakazka.normalizeStav(draft.stav) == STAV_ZAKAZKY_NOVA,
            onDismiss = { showConfirmSignatureDialog = false },
            onConfirmWithoutCanvas = { promote ->
                showConfirmSignatureDialog = false
                viewModel.generateAndSaveContractForZakazka(
                    zakazka = draft,
                    markSigned = true,
                    promoteToAktualni = promote
                ) { ok, updatedZak, _, err ->
                    if (ok && updatedZak != null) {
                        draft = updatedZak
                        Toast.makeText(context, "Podpis smlouvy potvrzen a uložen", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Chyba: ${err ?: ""}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenDigitalSignature = { promote ->
                promoteOnDigitalSign = promote
                showConfirmSignatureDialog = false
                showDigitalSignaturePad = true
            }
        )
    }

    if (showLandlordManager) {
        LandlordSignatureManagerDialog(
            catalog = podpisyPronajimatele,
            onDismiss = { showLandlordManager = false },
            onSaveSigner = { signerId, jmeno, role, bitmap ->
                viewModel.saveLandlordSignerProfile(signerId, jmeno, role, bitmap) { ok, err ->
                    if (ok) {
                        Toast.makeText(context, "Podpis pronajímatele ($jmeno) uložen", Toast.LENGTH_SHORT).show()
                        showLandlordManager = false
                    } else {
                        Toast.makeText(context, "Chyba uložení podpisu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showOnlineSigningDialog) {
        val matchedKoje = draft.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
            ?: draft.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
        val contractData = draft.toRentalContractData(matchedKoje)
        val targetPhone = draft.zakaznikTelefon.ifBlank { draft.kontakt }
        val targetEmail = draft.zakaznikEmail.ifBlank { draft.zakaznikEmailFaktura }
        val preparedZak = draft.copy(
            cisloZakazky = draft.cisloZakazky.ifBlank { Zakazka.nextOrderNumber(zakazkyList) },
            zakaznikJmeno = draft.zakaznikJmeno.trim().ifBlank { "Nový zákazník" }
        )
        OnlineSigningDispatchDialog(
            customerName = contractData.najemceJmeno,
            kojeLabel = contractData.oznaceniKontejneru,
            priceLabel = contractData.cenaNajmu,
            phone = targetPhone,
            email = targetEmail,
            catalog = podpisyPronajimatele,
            isSending = isCreatingOnlineLink,
            onSelectSigner = { viewModel.selectLandlordSigner(it) },
            onOpenLandlordManager = { showLandlordManager = true },
            onSendWhatsApp = { activeSigner ->
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = contractData,
                    koje = matchedKoje,
                    rezervace = draft.rezervaceId?.let { rid -> rezervaceList.firstOrNull { it.id == rid } },
                    zakazka = preparedZak,
                    includeLetterhead = preparedZak.includeLetterhead,
                    attachVop = true,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (WhatsApp)",
                    recipientLabel = targetPhone.ifBlank { contractData.najemceJmeno }
                ) { ok, url, updatedZak, savedSml, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (updatedZak != null) draft = updatedZak
                        val msg = OnlineSigningHelper.buildSigningMessage(
                            customerName = contractData.najemceJmeno,
                            contractNo = savedSml?.cisloSmlouvy.orEmpty().ifBlank { "zakázka č. ${preparedZak.cisloZakazky}" },
                            kojeLabel = contractData.oznaceniKontejneru,
                            signingUrl = url
                        )
                        OnlineSigningHelper.sendLinkViaWhatsApp(context, targetPhone, msg)
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onSendEmail = { activeSigner ->
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = contractData,
                    koje = matchedKoje,
                    rezervace = draft.rezervaceId?.let { rid -> rezervaceList.firstOrNull { it.id == rid } },
                    zakazka = preparedZak,
                    includeLetterhead = preparedZak.includeLetterhead,
                    attachVop = true,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (E-mail)",
                    recipientLabel = targetEmail.ifBlank { contractData.najemceJmeno }
                ) { ok, url, updatedZak, savedSml, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (updatedZak != null) draft = updatedZak
                        val cNo = savedSml?.cisloSmlouvy.orEmpty().ifBlank { "zakázka č. ${preparedZak.cisloZakazky}" }
                        val msg = OnlineSigningHelper.buildSigningMessage(
                            customerName = contractData.najemceJmeno,
                            contractNo = cNo,
                            kojeLabel = contractData.oznaceniKontejneru,
                            signingUrl = url
                        )
                        OnlineSigningHelper.sendLinkViaEmail(
                            context = context,
                            email = targetEmail,
                            subject = "Nájemní smlouva MiniSklady k podpisu – $cNo",
                            body = msg
                        )
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onCopyLink = { activeSigner ->
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = contractData,
                    koje = matchedKoje,
                    rezervace = draft.rezervaceId?.let { rid -> rezervaceList.firstOrNull { it.id == rid } },
                    zakazka = preparedZak,
                    includeLetterhead = preparedZak.includeLetterhead,
                    attachVop = true,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (Odkaz)",
                    recipientLabel = contractData.najemceJmeno
                ) { ok, url, updatedZak, _, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (updatedZak != null) draft = updatedZak
                        OnlineSigningHelper.copyToClipboard(context, "MiniSklady podpis", url)
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { showOnlineSigningDialog = false }
        )
    }

    if (showDigitalSignaturePad) {
        val matchedKojePreview = draft.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
            ?: draft.polozky.firstOrNull()?.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
        val previewData = draft.toRentalContractData(matchedKojePreview)
        SignatureDialog(
            telefon = draft.zakaznikTelefon.ifBlank { draft.kontakt },
            tenantName = draft.zakaznikJmeno,
            contractSummary = "Zakázka č. ${draft.cisloZakazky} • Kóje ${previewData.oznaceniKontejneru} • Cena: ${previewData.cenaNajmu}",
            landlordCatalog = podpisyPronajimatele,
            onSelectLandlordSigner = { viewModel.selectLandlordSigner(it) },
            onOpenLandlordManager = { showLandlordManager = true },
            onDismiss = { showDigitalSignaturePad = false },
            onConfirm = { sigBitmap, _ ->
                showDigitalSignaturePad = false
                val activeSigner = podpisyPronajimatele.activeSigner()
                val signedAt = Zakazka.nowShortDateTimeString()
                viewModel.generateAndSaveContractForZakazka(
                    zakazka = draft,
                    signatureBitmap = sigBitmap,
                    landlordSignatureBase64 = activeSigner?.podpisBase64,
                    landlordSignerName = activeSigner?.displayLabel,
                    souhlasVop = true,
                    markSigned = true,
                    promoteToAktualni = promoteOnDigitalSign
                ) { ok, updatedZak, _, err ->
                    if (ok && updatedZak != null) {
                        draft = updatedZak
                        Toast.makeText(context, "Smlouva podepsána a uložena do sekce Smlouvy", Toast.LENGTH_SHORT).show()
                        val matchedKoje = updatedZak.kojeId?.let { kid -> kojeList.firstOrNull { it.id == kid } }
                        PdfGenerator.generateRentalContractPdf(
                            context = context,
                            data = updatedZak.toRentalContractData(matchedKoje),
                            signatureBitmap = sigBitmap,
                            landlordSignatureBitmap = PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64),
                            landlordSignerName = activeSigner?.displayLabel.orEmpty(),
                            vopAccepted = true,
                            signedTimestamp = signedAt,
                            includeLetterhead = updatedZak.includeLetterhead,
                            attachVop = updatedZak.vopPrilozeny,
                            contractTemplate = contractTemplate,
                            vopTemplate = vopTemplate
                        )
                    } else {
                        Toast.makeText(context, "Chyba: ${err ?: ""}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    var pendingDeleteItemIndex by remember { mutableStateOf<Int?>(null) }
    var pendingDeleteBillingIndex by remember { mutableStateOf<Int?>(null) }

    if (showDeleteDialog) {
        TwoStepDeleteDialog(
            itemTitle = "zakázku č. ${draft.cisloZakazky.ifBlank { draft.id }}",
            detailText = "Chcete trvale odstranit zakázku č. ${draft.cisloZakazky} (${draft.zakaznikJmeno})? Uložené smlouvy zůstanou v sekci Smlouvy.",
            onConfirmDelete = {
                showDeleteDialog = false
                viewModel.deleteZakazka(draft) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Zakázka smazána" else "Chyba: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (ok) onNavigateBack()
                }
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    pendingDeleteItemIndex?.let { delIdx ->
        val itemLabel = draft.polozky.getOrNull(delIdx)?.popis?.ifBlank { "položku #${delIdx + 1}" } ?: "položku"
        TwoStepDeleteDialog(
            itemTitle = itemLabel,
            detailText = "Chcete smazat položku „$itemLabel“ ze zakázky č. ${draft.cisloZakazky}?",
            onConfirmDelete = {
                if (delIdx in draft.polozky.indices) {
                    val updated = draft.polozky.toMutableList().apply { removeAt(delIdx) }
                    draft = draft.copy(polozky = updated)
                }
                pendingDeleteItemIndex = null
            },
            onDismiss = { pendingDeleteItemIndex = null }
        )
    }

    pendingDeleteBillingIndex?.let { delIdx ->
        val billLabel = draft.fakturaceZaznamy.getOrNull(delIdx)?.obdobi?.ifBlank { "fakturaci #${delIdx + 1}" } ?: "fakturaci"
        TwoStepDeleteDialog(
            itemTitle = "fakturaci $billLabel",
            detailText = "Chcete smazat záznam fakturace „$billLabel“?",
            onConfirmDelete = {
                if (delIdx in draft.fakturaceZaznamy.indices) {
                    val next = draft.fakturaceZaznamy.toMutableList().apply { removeAt(delIdx) }
                    draft = draft.copy(fakturaceZaznamy = next)
                }
                pendingDeleteBillingIndex = null
            },
            onDismiss = { pendingDeleteBillingIndex = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Zakázka č. ${draft.cisloZakazky.ifBlank { "nová" }}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    if (draft.id.isNotBlank()) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Smazat zakázku")
                        }
                    }
                    IconButton(
                        onClick = { saveDraft() },
                        modifier = Modifier.testTag("zakazka_top_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Uložit zakázku")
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ERP Top Action Bar (matching screenshot blue/purple action strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { saveDraft() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D62C2)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_save"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Uložit")
                }
                Button(
                    onClick = { editingItemIndex = null; showItemDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D62C2)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_add_koje"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kóje")
                }
                Button(
                    onClick = { showOnlineSigningDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_online_sign"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Online podpis")
                }
                Button(
                    onClick = { dispatchContract("share", "") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D28D9)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_contract"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Smlouva")
                }
                Button(
                    onClick = { dispatchContract("email", "E-mail") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_email"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("E-mail")
                }
                Button(
                    onClick = { dispatchContract("whatsapp", "WhatsApp") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_whatsapp"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
                Button(
                    onClick = { showConfirmSignatureDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (draft.smlouvaPodepsana) Color(0xFF15803D) else Color(0xFFB45309)
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_sign"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        if (draft.smlouvaPodepsana) Icons.Default.CheckCircle else Icons.Default.Draw,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (draft.smlouvaPodepsana) "Podepsáno" else "Potvrdit podpis")
                }
                Button(
                    onClick = { showVyklizeniSection = !showVyklizeniSection },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showVyklizeniSection) Color(0xFF5A0A20) else Color(0xFF8C1435)
                    ),
                    border = if (showVyklizeniSection) BorderStroke(2.dp, Color(0xFFFDE68A)) else null,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("zakazka_action_vyklizeni"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("VYKLIZENÍ")
                }
            }

            if (showVyklizeniSection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showVyklizeniSection = false },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("zakazka_vyklizeni_back_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Zpět na detail zakázky")
                    }
                }
                ZakazkaVyklizeniSection(
                    zakazkaId = draft.id.ifBlank { draft.cisloZakazky },
                    vyklizeniRaw = draft.vyklizeni,
                    viewModel = viewModel,
                    onVyklizeniChange = { updatedVyklizeni, autoPersist ->
                        val nextDraft = draft.copy(vyklizeni = updatedVyklizeni)
                        draft = nextDraft
                        if (autoPersist) {
                            val toSave = nextDraft.copy(
                                cisloZakazky = nextDraft.cisloZakazky.ifBlank { Zakazka.nextOrderNumber(zakazkyList) },
                                zakaznikJmeno = nextDraft.zakaznikJmeno.trim().ifBlank { "Nový zákazník" }
                            )
                            viewModel.saveZakazka(toSave) { ok, idOrErr ->
                                if (ok && !idOrErr.isNullOrBlank()) {
                                    draft = toSave.copy(id = idOrErr)
                                }
                            }
                        }
                    }
                )
            } else {
            // Status switcher (NOVÉ / AKTUÁLNÍ / UKONČENÉ)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    STAV_ZAKAZKY_NOVA to "NOVÉ",
                    STAV_ZAKAZKY_AKTUALNI to "AKTUÁLNÍ",
                    STAV_ZAKAZKY_UKONCENA to "UKONČENÉ"
                ).forEach { (value, label) ->
                    val active = Zakazka.normalizeStav(draft.stav) == value
                    if (active) {
                        Button(
                            onClick = { draft = draft.copy(stav = value) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text(label, maxLines = 1) }
                    } else {
                        OutlinedButton(
                            onClick = { draft = draft.copy(stav = value) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }

            // Responsive 2-column ERP form (side-by-side on wide screens, stacked on phones)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 720.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ZakazkaLeftCustomerCard(
                            draft = draft,
                            onDraftChange = { draft = it },
                            modifier = Modifier.weight(1f)
                        )
                        ZakazkaRightOrderCard(
                            draft = draft,
                            onDraftChange = { draft = it },
                            onOpenSmlouvy = onNavigateToSmlouvy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ZakazkaLeftCustomerCard(
                            draft = draft,
                            onDraftChange = { draft = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ZakazkaRightOrderCard(
                            draft = draft,
                            onDraftChange = { draft = it },
                            onOpenSmlouvy = onNavigateToSmlouvy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Middle ERP Items Table (Popis | Počet | Jedn. | J. cena | Cena bez DPH | DPH | Sleva | Cena s DPH | Komentář | Stav | Předání | Vrácení | Předkontace | Akce)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kóje a ceník zakázky (${draft.polozky.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalButton(
                            onClick = { editingItemIndex = null; showItemDialog = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Přidat kóji")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Column {
                            // Header row matching ERP screenshot
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableCell("Popis", 150.dp, bold = true)
                                TableCell("Počet", 54.dp, bold = true)
                                TableCell("Jedn.", 50.dp, bold = true)
                                TableCell("J. cena", 86.dp, bold = true)
                                TableCell("Bez DPH", 92.dp, bold = true)
                                TableCell("DPH", 48.dp, bold = true)
                                TableCell("Sleva", 54.dp, bold = true)
                                TableCell("S DPH", 96.dp, bold = true)
                                TableCell("Stav", 84.dp, bold = true)
                                TableCell("Předání", 92.dp, bold = true)
                                TableCell("Vrácení", 92.dp, bold = true)
                                TableCell("Předkont.", 92.dp, bold = true)
                                TableCell("Akce", 156.dp, bold = true)
                            }
                            HorizontalDivider()

                            if (draft.polozky.isEmpty()) {
                                Text(
                                    text = "Zatím bez položky – klepněte na „Přidat kóji“ pro stanovení ceny.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            } else {
                                draft.polozky.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TableCell(item.popis, 150.dp, bold = true)
                                        TableCell(item.pocet.toString().removeSuffix(".0"), 54.dp)
                                        TableCell(item.jednotka, 50.dp)
                                        TableCell(Zakazka.formatCzMoney(item.jednotkovaCena), 86.dp)
                                        TableCell(Zakazka.formatCzMoney(item.cenaBezDph), 92.dp, bold = true)
                                        TableCell("${item.dph}%", 48.dp)
                                        TableCell("${item.sleva.toString().removeSuffix(".0")}%", 54.dp)
                                        TableCell(Zakazka.formatCzMoney(item.cenaSDph), 96.dp, bold = true)
                                        TableCell(item.stav, 84.dp)
                                        TableCell(item.datumPredani.ifBlank { "—" }, 92.dp)
                                        TableCell(item.datumVraceni.ifBlank { "—" }, 92.dp)
                                        TableCell(item.predkontace, 92.dp)
                                        Row(modifier = Modifier.width(156.dp), verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = onNavigateToMap) {
                                                Icon(Icons.Default.LocationOn, contentDescription = "Mapa", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(onClick = { editingItemIndex = idx; showItemDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Upravit položku")
                                            }
                                            IconButton(onClick = {
                                                pendingDeleteItemIndex = idx
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Smazat položku", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }

                    // Totals summary bar
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Celkem bez DPH: ${Zakazka.formatCzMoney(draft.celkemBezDph)} Kč",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "S DPH: ${Zakazka.formatCzMoney(draft.celkemSDph)} Kč",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Dispatch history & signature card (persisted info about sent contracts)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Smlouva, odeslání a potvrzení podpisu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (draft.smlouvaCislo != null) {
                        Text(
                            text = "Uložená smlouva: ${draft.smlouvaCislo}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (draft.smlouvaOdeslana) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(18.dp))
                            Text(
                                text = "Poslední odeslání: ${draft.smlouvaOdeslanaKdy.orEmpty()} • ${draft.smlouvaOdeslanaKanal.orEmpty()} (${draft.smlouvaOdeslanaKam.orEmpty()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0369A1),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (draft.smlouvaPodepsana) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(18.dp))
                            Text(
                                text = "Smlouva podepsána: ${draft.smlouvaPodepsanaKdy.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF15803D),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (draft.historieOdeslani.isEmpty()) {
                        Text(
                            text = "Smlouva zatím nebyla odeslána. Každé odeslání e-mailem nebo přes WhatsApp se zde trvale uloží.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        HorizontalDivider()
                        draft.historieOdeslani.forEach { entry ->
                            Text(
                                text = "• ${entry.datumCas} — ${entry.kanal}: ${entry.prijemce}${if (entry.prilozenyVop) " (+ VOP)" else ""}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Bottom ERP Billing table: Fakturace - datum | Fakturace - období
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fakturace (${draft.fakturaceZaznamy.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val generated = Zakazka.generateMonthlyBillingSchedule(
                                        obdobiOd = draft.obdobiOd.ifBlank { Zakazka.todayDateString() },
                                        obdobiDo = draft.obdobiDo,
                                        monthlyAmountLabel = if (draft.celkemSDph > 0.0) "${Zakazka.formatCzMoney(draft.celkemSDph)} Kč" else ""
                                    )
                                    if (generated.isEmpty()) {
                                        Toast.makeText(context, "Vyplňte Období Od ve formátu dd.MM.rrrr", Toast.LENGTH_SHORT).show()
                                    } else {
                                        draft = draft.copy(fakturaceZaznamy = generated)
                                        Toast.makeText(context, "Vygenerováno ${generated.size} fakturačních období", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Měsíce", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { showBillingDialog = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Přidat", maxLines = 1)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Fakturace - datum", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Fakturace - období", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }

                    if (draft.fakturaceZaznamy.isEmpty()) {
                        Text(
                            text = "Žádné záznamy fakturace.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    } else {
                        draft.fakturaceZaznamy.forEachIndexed { idx, f ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(f.datum, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = if (f.castka.isNotBlank()) "${f.obdobi} (${f.castka})" else f.obdobi,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                IconButton(
                                    onClick = { pendingDeleteBillingIndex = idx }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Smazat fakturaci", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TableCell(text: String, width: androidx.compose.ui.unit.Dp, bold: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.width(width).padding(end = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ZakazkaLeftCustomerCard(
    draft: Zakazka,
    onDraftChange: (Zakazka) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Objednávka / Zákazník",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = draft.zakaznikJmeno,
                onValueChange = { onDraftChange(draft.copy(zakaznikJmeno = it)) },
                label = { Text("Zákazník (jméno / firma)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.zakaznikEmail,
                onValueChange = { onDraftChange(draft.copy(zakaznikEmail = it)) },
                label = { Text("E-mail") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.zakaznikEmailFaktura,
                onValueChange = { onDraftChange(draft.copy(zakaznikEmailFaktura = it)) },
                label = { Text("E-mail faktura") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.zakaznikTelefon,
                    onValueChange = { onDraftChange(draft.copy(zakaznikTelefon = it)) },
                    label = { Text("Telefon") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.zakaznikIco,
                    onValueChange = { onDraftChange(draft.copy(zakaznikIco = it)) },
                    label = { Text("IČO") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = draft.lokalita,
                onValueChange = { onDraftChange(draft.copy(lokalita = it)) },
                label = { Text("Lokalita / Adresa") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.osobaKPrevzeti,
                    onValueChange = { onDraftChange(draft.copy(osobaKPrevzeti = it)) },
                    label = { Text("Osoba k převzetí") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.kontakt,
                    onValueChange = { onDraftChange(draft.copy(kontakt = it)) },
                    label = { Text("Kontakt") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Status checkboxes grid (replaces ERP OB/SK/SA/MA flags with clear operational toggles)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FlagCheckbox("Přiložit VOP", draft.vopPrilozeny, { onDraftChange(draft.copy(vopPrilozeny = it)) }, Modifier.weight(1f))
                FlagCheckbox("Hlavičkový papír", draft.includeLetterhead, { onDraftChange(draft.copy(includeLetterhead = it)) }, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FlagCheckbox("Čip předán", draft.cipPredan, { onDraftChange(draft.copy(cipPredan = it)) }, Modifier.weight(1f))
                FlagCheckbox("Kauce složena", draft.kauceSlozena, { onDraftChange(draft.copy(kauceSlozena = it)) }, Modifier.weight(1f))
            }

            OutlinedTextField(
                value = draft.poznamkaObjednavka,
                onValueChange = { onDraftChange(draft.copy(poznamkaObjednavka = it)) },
                label = { Text("Poznámka z objednávky – Text do faktury") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FlagCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ZakazkaRightOrderCard(
    draft: Zakazka,
    onDraftChange: (Zakazka) -> Unit,
    onOpenSmlouvy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.cisloZakazky,
                    onValueChange = { onDraftChange(draft.copy(cisloZakazky = it)) },
                    label = { Text("Zakázka č.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.splatnostDni.toString(),
                    onValueChange = { onDraftChange(draft.copy(splatnostDni = it.toIntOrNull() ?: 14)) },
                    label = { Text("Splatnost (dny)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Období", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.obdobiOd,
                    onValueChange = { onDraftChange(draft.copy(obdobiOd = it)) },
                    label = { Text("Od") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.obdobiDo,
                    onValueChange = { onDraftChange(draft.copy(obdobiDo = it)) },
                    label = { Text("Do") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.dodano,
                    onValueChange = { onDraftChange(draft.copy(dodano = it)) },
                    label = { Text("Dodáno") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.vraceno,
                    onValueChange = { onDraftChange(draft.copy(vraceno = it)) },
                    label = { Text("Vráceno") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.preprava1,
                    onValueChange = { onDraftChange(draft.copy(preprava1 = it)) },
                    label = { Text("Přeprava 1") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.zpet1,
                    onValueChange = { onDraftChange(draft.copy(zpet1 = it)) },
                    label = { Text("Zpět 1") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.fakturaceDatum,
                    onValueChange = { onDraftChange(draft.copy(fakturaceDatum = it)) },
                    label = { Text("Fakturace") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.cipCislo,
                    onValueChange = { onDraftChange(draft.copy(cipCislo = it)) },
                    label = { Text("Čip") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = draft.cipPocetKs,
                    onValueChange = { onDraftChange(draft.copy(cipPocetKs = it)) },
                    label = { Text("Ks") },
                    singleLine = true,
                    modifier = Modifier.weight(0.5f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dokumenty", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onOpenSmlouvy) { Text("Sekce Smlouvy") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.cenovaNabidka,
                    onValueChange = { onDraftChange(draft.copy(cenovaNabidka = it)) },
                    label = { Text("Cenová nabídka") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.protokolTam,
                    onValueChange = { onDraftChange(draft.copy(protokolTam = it)) },
                    label = { Text("Protokol TAM") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.smlouvaCislo.orEmpty(),
                    onValueChange = { onDraftChange(draft.copy(smlouvaCislo = it.takeIf { s -> s.isNotBlank() })) },
                    label = { Text("Smlouva") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.protokolZpet,
                    onValueChange = { onDraftChange(draft.copy(protokolZpet = it)) },
                    label = { Text("Protokol ZPĚT") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Kauce", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.kauceDatum,
                    onValueChange = { onDraftChange(draft.copy(kauceDatum = it)) },
                    label = { Text("Datum") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.kauceCastka,
                    onValueChange = { onDraftChange(draft.copy(kauceCastka = it)) },
                    label = { Text("Částka") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.kauceVraceniDatum,
                    onValueChange = { onDraftChange(draft.copy(kauceVraceniDatum = it)) },
                    label = { Text("Vrácení") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.kauceVraceniCastka,
                    onValueChange = { onDraftChange(draft.copy(kauceVraceniCastka = it)) },
                    label = { Text("Částka vrácení") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = draft.interniPoznamka,
                onValueChange = { onDraftChange(draft.copy(interniPoznamka = it)) },
                label = { Text("Interní poznámka – POHODA") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
