package com.example.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.FirebaseManager
import com.example.data.GitHubVersionChecker
import com.example.data.Koje
import com.example.data.UpdateNetworkType
import com.example.data.resolveActiveTenantNameForKoje
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (String?) -> Unit,
    onNavigateToUdalosti: () -> Unit,
    onNavigateToRezervace: () -> Unit,
    onNavigateToSklady: () -> Unit,
    onNavigateToFloorPlan: () -> Unit = {},
    onNavigateToSmlouvy: (String?) -> Unit = {},
    onNavigateToZakazky: () -> Unit = {},
    onSelectAgenda: (MainAgendaTab) -> Unit = { tab ->
        when (tab) {
            MainAgendaTab.ZAKAZNICI -> onNavigateToRezervace()
            MainAgendaTab.KOJE -> Unit
            MainAgendaTab.ZAKAZKY -> onNavigateToZakazky()
            MainAgendaTab.MAPA -> onNavigateToFloorPlan()
            MainAgendaTab.SMLOUVY -> onNavigateToSmlouvy(null)
        }
    },
    onLogout: () -> Unit = {}
) {
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val zakazkyList by viewModel.vsechnyZakazky.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val agendaSyncStatuses by viewModel.agendaSyncStatuses.collectAsStateWithLifecycle()
    val isSyncRefreshing by viewModel.isSyncRefreshing.collectAsStateWithLifecycle()

    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("VŠE", "VOLNÉ", "OBSAZENO", "OPRAVA")
    var searchQuery by remember { mutableStateOf("") }

    val filteredList = remember(kojeList, rezervaceList, selectedSubTab, searchQuery) {
        val statusFiltered = when (selectedSubTab) {
            1 -> kojeList.filter { it.stav.equals("Volná", ignoreCase = true) }
            2 -> kojeList.filter { it.stav.equals("Obsazeno", ignoreCase = true) }
            3 -> kojeList.filter { it.stav.equals("Oprava", ignoreCase = true) }
            else -> kojeList
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            statusFiltered
        } else {
            statusFiltered.filter { k ->
                val activeTenant = resolveActiveTenantNameForKoje(k)
                val matchedRez = findMatchingRezervaceForKoje(k, rezervaceList)
                val phone = extractPhoneForKoje(k, matchedRez).orEmpty()
                k.znaceni.lowercase().contains(q) ||
                    k.kod.lowercase().contains(q) ||
                    k.typ.lowercase().contains(q) ||
                    k.popis.lowercase().contains(q) ||
                    activeTenant.lowercase().contains(q) ||
                    k.najemceJmeno.orEmpty().lowercase().contains(q) ||
                    phone.lowercase().contains(q)
            }
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var showPcVersionDialog by remember { mutableStateOf(false) }
    var showFirebaseConfigDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var kojeToDelete by remember { mutableStateOf<Koje?>(null) }

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val isConnected by viewModel.isFirebaseConnected.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()
    val githubUpdate by viewModel.githubUpdateState.collectAsStateWithLifecycle()
    val latestGithubUpdate by rememberUpdatedState(githubUpdate)
    val lifecycleOwner = LocalLifecycleOwner.current

    var canInstallUnknownApps by remember { mutableStateOf(GitHubVersionChecker.canInstallPackages(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallUnknownApps = GitHubVersionChecker.canInstallPackages(context)
                if (latestGithubUpdate.needsInstallPermission && canInstallUnknownApps) {
                    viewModel.retryPendingApkInstall(context)
                } else {
                    viewModel.checkGitHubLatestVersion(manual = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Mandatory 2-step deletion for Koje
    kojeToDelete?.let { targetKoje ->
        TwoStepDeleteDialog(
            itemTitle = "kóji ${targetKoje.znaceni.ifBlank { targetKoje.kod }}",
            detailText = "Chcete trvale smazat celou kartu kóje ${targetKoje.znaceni} (${targetKoje.typ}) včetně její historie a fotek z Firebase Firestore?",
            onConfirmDelete = {
                kojeToDelete = null
                viewModel.deleteKoje(targetKoje) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Kóje ${targetKoje.znaceni} byla smazána"
                        else "Chyba při mazání: ${err ?: "selhalo"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { kojeToDelete = null }
        )
    }

    if (showFirebaseConfigDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseConfigDialog = false },
            title = { Text("Synchronizace & Wi-Fi aktualizace") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Cloud Status
                    Surface(
                        color = if (isConnected) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isConnected) "Firebase Firestore Online" else "Synchronizace Offline / Chyba",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = firestoreError ?: "PC aplikace je hlavní evidence. Android zobrazuje a synchronizuje všechny agendy živě.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    // 2. Per-agenda sync audit (all 7 agendas)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Stav synchronizace agend",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val signedUid = currentUser?.uid.orEmpty()
                            val isExpectedUid = signedUid == FirebaseManager.EXPECTED_FIREBASE_UID
                            Text(
                                text = "Účet: ${currentUser?.email?.ifBlank { "Google" } ?: "Nepřihlášen"} • " +
                                    if (isExpectedUid) "UID shodné s PC" else "Jiné UID",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isExpectedUid) Color(0xFF1B5E20) else Color(0xFFB45309),
                                fontWeight = FontWeight.SemiBold
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            val agendaOrder = listOf(
                                "koje" to "Kóje",
                                "rezervace" to "Zákazníci",
                                "zakazky" to "Zakázky",
                                "smlouvy" to "Smlouvy",
                                "dokumenty" to "Šablony / VOP",
                                "sklady" to "Sklady",
                                "udalosti" to "Události"
                            )
                            agendaOrder.forEach { (key, fallbackLabel) ->
                                val st = agendaSyncStatuses[key]
                                val label = st?.label ?: fallbackLabel
                                val stateText = when {
                                    st == null -> "Načítám..."
                                    !st.error.isNullOrBlank() -> "Chyba"
                                    st.synced -> "OK (${st.count})"
                                    else -> "Načítám..."
                                }
                                val stateColor = when {
                                    st?.error != null -> MaterialTheme.colorScheme.error
                                    st?.synced == true -> Color(0xFF1B5E20)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = stateText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = stateColor
                                        )
                                    }
                                    if (!st?.error.isNullOrBlank()) {
                                        Text(
                                            text = st!!.error!!,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.forceRefreshAllAgendas(silent = false) { ok, counts, err ->
                                val zakCount = counts["zakazky"] ?: zakazkyList.size
                                val kojeCount = counts["koje"] ?: kojeList.size
                                Toast.makeText(
                                    context,
                                    if (ok) "Obnoveno z cloudu: $kojeCount kójí, $zakCount zakázek"
                                    else "Chyba obnovy: ${err ?: "selhalo"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        enabled = !isSyncRefreshing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_now_button")
                    ) {
                        Text(if (isSyncRefreshing) "Obnovuji z cloudu..." else "Obnovit vše z cloudu")
                    }

                    HorizontalDivider()

                    // 3. Wi-Fi Android Update Diagnostics (GitHub Releases)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Diagnostika Wi-Fi aktualizace (GitHub)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Nainstalováno: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall
                            )
                            val netStatusLabel = when (githubUpdate.networkType) {
                                UpdateNetworkType.WIFI -> "Wi-Fi (automatické načítání zapnuto)"
                                UpdateNetworkType.MOBILE -> "Mobilní data (ruční stažení)"
                                UpdateNetworkType.OFFLINE -> "Offline"
                            }
                            Text(
                                text = "Připojení: $netStatusLabel",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = when (githubUpdate.networkType) {
                                    UpdateNetworkType.WIFI -> Color(0xFF1B5E20)
                                    UpdateNetworkType.MOBILE -> Color(0xFFB45309)
                                    UpdateNetworkType.OFFLINE -> MaterialTheme.colorScheme.error
                                }
                            )
                            val latest = githubUpdate.latestInfo
                            if (latest != null) {
                                Text(
                                    text = "Nejnovější v repozitáři: ${latest.version} (${latest.sourceLabel})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                val apkLabel = when {
                                    githubUpdate.downloadedApkPath != null ->
                                        "APK ${latest.version} je staženo v telefonu a připraveno k instalaci"
                                    latest.apkReady -> {
                                        val sizeMb = if (latest.apkSizeBytes > 0L) {
                                            String.format(" • %.1f MB", latest.apkSizeBytes / (1024.0 * 1024.0))
                                        } else ""
                                        "APK připraveno (${latest.apkVersionName.ifBlank { latest.version }}$sizeMb)"
                                    }
                                    else -> "APK pro ${latest.version} zatím není na GitHub Releases"
                                }
                                Text(
                                    text = apkLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (latest.apkReady || githubUpdate.downloadedApkPath != null) Color(0xFF1B5E20) else Color(0xFFB45309)
                                )
                            }
                            Text(
                                text = "Oprávnění Instalovat neznámé aplikace: " +
                                    if (canInstallUnknownApps) "POVOLENO" else "NEPOVOLENO",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (canInstallUnknownApps) Color(0xFF1B5E20) else MaterialTheme.colorScheme.error
                            )
                            if (!canInstallUnknownApps) {
                                OutlinedButton(
                                    onClick = {
                                        GitHubVersionChecker.openInstallUnknownAppsSettings(context)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grant_unknown_apps_permission_button")
                                ) {
                                    Text("Povolit instalaci APK v Androidu")
                                }
                            }
                            Text(
                                text = "Nastavení pro funkční Wi-Fi aktualizaci:\n" +
                                    "1. Telefon: Povolit „Instalovat neznámé aplikace“ pro Minisklady.\n" +
                                    "2. GitHub: Settings → Actions → Workflow permissions: Read and write.\n" +
                                    "3. GitHub Secrets: DEBUG_KEYSTORE_BASE64 (stejný podpis) a GOOGLE_SERVICES_JSON_BASE64.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.checkGitHubLatestVersion(manual = true) },
                        enabled = !githubUpdate.isChecking && !githubUpdate.isDownloadingApk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_github_version_button")
                    ) {
                        Text(
                            when {
                                githubUpdate.isChecking -> "Kontroluji GitHub..."
                                githubUpdate.isUpdateAvailable -> "Nová verze (${githubUpdate.latestInfo?.version ?: ""}) • Zkontrolovat znovu"
                                githubUpdate.latestInfo != null -> "Aktuální (${githubUpdate.latestInfo?.version ?: ""}) • Zkontrolovat"
                                else -> "Zkontrolovat aktualizaci"
                            }
                        )
                    }

                    if (!githubUpdate.statusMessage.isNullOrBlank()) {
                        Text(
                            text = githubUpdate.statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!githubUpdate.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = githubUpdate.errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    if (githubUpdate.isDownloadingApk) {
                        LinearProgressIndicator(
                            progress = { (githubUpdate.downloadProgress.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Stahování APK: ${githubUpdate.downloadProgress} %",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (githubUpdate.isUpdateAvailable && githubUpdate.latestInfo != null) {
                        val latest = githubUpdate.latestInfo!!
                        Button(
                            onClick = {
                                when {
                                    githubUpdate.needsInstallPermission || githubUpdate.downloadedApkPath != null ->
                                        viewModel.retryPendingApkInstall(context)
                                    latest.apkReady -> viewModel.downloadAndInstallGitHubUpdate(context)
                                    else -> uriHandler.openUri(latest.preferredUpdateUrl)
                                }
                            },
                            enabled = !githubUpdate.isDownloadingApk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_github_update_from_dialog_button")
                        ) {
                            Text(
                                when {
                                    githubUpdate.isDownloadingApk -> "Stahuji ${latest.version} (${githubUpdate.downloadProgress} %)..."
                                    githubUpdate.needsInstallPermission -> "Povolit a dokončit instalaci ${latest.version}"
                                    githubUpdate.downloadedApkPath != null -> "Nainstalovat ${latest.version} (staženo)"
                                    latest.apkReady -> "Stáhnout a nainstalovat ${latest.version}"
                                    else -> "Otevřít GitHub Releases"
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { uriHandler.openUri(GitHubVersionChecker.GITHUB_RELEASES_URL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_github_releases_fallback_dialog")
                        ) {
                            Text("Releases")
                        }
                        TextButton(
                            onClick = { uriHandler.openUri(GitHubVersionChecker.GITHUB_ACTIONS_URL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_github_actions_dialog")
                        ) {
                            Text("Actions")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFirebaseConfigDialog = false }) {
                    Text("Zavřít")
                }
            }
        )
    }

    if (showPcVersionDialog) {
        AlertDialog(
            onDismissRequest = { showPcVersionDialog = false },
            title = { Text("PC Verze (hlavní evidence)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Soubor minisklady_pc.html (v${BuildConfig.VERSION_NAME}) pro Google Chrome.")
                    OutlinedButton(
                        onClick = { uriHandler.openUri(GitHubVersionChecker.GITHUB_PAGES_BASE_URL) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_pc_github_pages_button")
                    ) {
                        Text("Otevřít živou PC verzi")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    try {
                        val file = File(context.cacheDir, "minisklady_pc.html")
                        context.assets.open("minisklady_pc.html").use { input ->
                            FileOutputStream(file).use { output -> input.copyTo(output) }
                        }
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Minisklady PC Verze (HTML)")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Sdílet minisklady_pc.html"))
                    } catch (_: Exception) {
                        Toast.makeText(context, "Soubor: minisklady_pc.html", Toast.LENGTH_LONG).show()
                    }
                }) {
                    Text("Sdílet do PC")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPcVersionDialog = false }) {
                    Text("Zavřít")
                }
            }
        )
    }

    if (showProfileDialog) {
        var isBioEnabled by remember { mutableStateOf(currentUser?.isBiometricEnabled ?: true) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Účet") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = currentUser?.displayName ?: "Správce",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = currentUser?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Biometrické přihlášení",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = isBioEnabled,
                            onCheckedChange = { checked ->
                                isBioEnabled = checked
                                viewModel.setBiometricEnabled(checked)
                            }
                        )
                    }

                    Text(
                        text = "Verze: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            onLogout()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Odhlásit se")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Zavřít")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Kóje")
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isConnected) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { showFirebaseConfigDialog = true }
                                    .testTag("dashboard_cloud_status_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isConnected) Color(0xFF2E7D32) else Color(0xFFC62828))
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isConnected) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showProfileDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Účet"
                            )
                        }
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("UDÁLOSTI") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToUdalosti()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("SKLADY") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToSklady()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("SYNCHRONIZACE & AKTUALIZACE") },
                                onClick = {
                                    menuExpanded = false
                                    showFirebaseConfigDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PC VERZE") },
                                onClick = {
                                    menuExpanded = false
                                    showPcVersionDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ÚČET") },
                                onClick = {
                                    menuExpanded = false
                                    showProfileDialog = true
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )

                // Shared 2-row horizontal menu
                TwoRowAgendaNavBar(
                    activeAgenda = MainAgendaTab.KOJE,
                    subTabs = subTabs,
                    selectedSubIndex = selectedSubTab,
                    onSelectAgenda = onSelectAgenda,
                    onSelectSubTab = { selectedSubTab = it }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToDetail(null) },
                modifier = Modifier.testTag("dashboard_add_koje_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Přidat kóji")
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "koje_search_bar") {
                Spacer(modifier = Modifier.height(6.dp))
                CompactSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    testTag = "koje_search_input"
                )
            }

            if (githubUpdate.isUpdateAvailable && !githubUpdate.isDismissed && githubUpdate.latestInfo != null) {
                val info = githubUpdate.latestInfo!!
                item(key = "github_update_banner") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_update_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Nová verze: ${info.version}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.dismissGitHubUpdateBanner() },
                                    modifier = Modifier.testTag("dismiss_github_update_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Zavřít",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (!githubUpdate.statusMessage.isNullOrBlank()) {
                                Text(
                                    text = githubUpdate.statusMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (githubUpdate.isDownloadingApk) {
                                LinearProgressIndicator(
                                    progress = { (githubUpdate.downloadProgress.coerceIn(0, 100)) / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        when {
                                            githubUpdate.needsInstallPermission || githubUpdate.downloadedApkPath != null ->
                                                viewModel.retryPendingApkInstall(context)
                                            info.apkReady -> viewModel.downloadAndInstallGitHubUpdate(context)
                                            else -> showFirebaseConfigDialog = true
                                        }
                                    },
                                    enabled = !githubUpdate.isDownloadingApk,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_github_update_button")
                                ) {
                                    Text(
                                        when {
                                            githubUpdate.isDownloadingApk -> "Stahuji ${githubUpdate.downloadProgress} %"
                                            githubUpdate.needsInstallPermission -> "Povolit a nainstalovat"
                                            githubUpdate.downloadedApkPath != null -> "Nainstalovat ${info.version}"
                                            info.apkReady -> "Aktualizovat"
                                            else -> "Diagnostika"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(
                items = filteredList,
                key = { it.id.ifBlank { "${it.znaceni}_${it.kod}" } }
            ) { koje ->
                val matchedRez = remember(koje, rezervaceList) {
                    findMatchingRezervaceForKoje(koje, rezervaceList)
                }
                KojeCard(
                    koje = koje,
                    matchedRezervace = matchedRez,
                    zakazkyList = zakazkyList,
                    onOpenDetail = { onNavigateToDetail(koje.id) },
                    onStatusChange = { newStatus ->
                        viewModel.updateKoje(
                            koje.copy(
                                stav = newStatus,
                                obsazeno = newStatus.equals("Obsazeno", ignoreCase = true)
                            )
                        ) { ok, err ->
                            Toast.makeText(
                                context,
                                if (ok) "Kóje ${koje.znaceni}: $newStatus"
                                else "Chyba: ${err ?: "selhalo"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onOpenMap = onNavigateToFloorPlan,
                    onCallPhone = { phone ->
                        try {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                "Nelze vytočit číslo: ${e.localizedMessage ?: "chyba"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onDelete = { kojeToDelete = koje }
                )
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}
