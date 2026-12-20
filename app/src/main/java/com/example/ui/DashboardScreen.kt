package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GitHubVersionChecker
import com.example.data.Koje

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag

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
    onLogout: () -> Unit = {}
) {
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("VŠE", "VOLNÉ", "OBSAZENO", "OPRAVA", "ZAKÁZKY", "SMLOUVY", "MAPA")

    val filteredList = when (selectedTabIndex) {
        1 -> kojeList.filter { it.stav.equals("Volná", ignoreCase = true) }
        2 -> kojeList.filter { it.stav.equals("Obsazeno", ignoreCase = true) }
        3 -> kojeList.filter { it.stav.equals("Oprava", ignoreCase = true) }
        else -> kojeList
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var showPcVersionDialog by remember { mutableStateOf(false) }
    var showFirebaseConfigDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showConfirmFreeAllDialog by remember { mutableStateOf(false) }
    var showConfirmAllCustomersNewDialog by remember { mutableStateOf(false) }
    var kojeToDelete by remember { mutableStateOf<Koje?>(null) }
    val occupiedCount = remember(kojeList) {
        kojeList.count { it.stav.equals("Obsazeno", ignoreCase = true) || it.obsazeno }
    }
    val nonNewCustomersCount = remember(rezervaceList) {
        rezervaceList.count { !it.stav.trim().equals("Nová", ignoreCase = true) }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val isConnected by viewModel.isFirebaseConnected.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()
    val githubUpdate by viewModel.githubUpdateState.collectAsStateWithLifecycle()
    val latestGithubUpdate by rememberUpdatedState(githubUpdate)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (latestGithubUpdate.needsInstallPermission && GitHubVersionChecker.canInstallPackages(context)) {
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

    kojeToDelete?.let { targetKoje ->
        AlertDialog(
            onDismissRequest = { kojeToDelete = null },
            title = { Text("Smazat kóji ${targetKoje.znaceni}?") },
            text = {
                Text("Opravdu chcete trvale odstranit kóji ${targetKoje.znaceni} (${targetKoje.typ}) včetně její historie a fotek z Firebase Firestore?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        kojeToDelete = null
                        viewModel.deleteKoje(targetKoje) { ok, err ->
                            android.widget.Toast.makeText(
                                context,
                                if (ok) "Kóje ${targetKoje.znaceni} byla smazána"
                                else "Chyba při mazání: ${err ?: "selhalo"}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_koje_button")
                ) {
                    Text("Smazat")
                }
            },
            dismissButton = {
                TextButton(onClick = { kojeToDelete = null }) {
                    Text("Zrušit")
                }
            }
        )
    }

    if (showConfirmFreeAllDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmFreeAllDialog = false },
            title = { Text("Označit obsazené jako volné?") },
            text = {
                Text("Všechny aktuálně obsazené kóje ($occupiedCount) budou označeny jako Volná a synchronizovány do Firebase Firestore. Kóje ve stavu Oprava zůstanou beze změny.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmFreeAllDialog = false
                        viewModel.oznacitVsechnyObsazeneJakoVolne { ok, count, err ->
                            android.widget.Toast.makeText(
                                context,
                                if (ok) {
                                    if (count > 0) "Označeno $count obsazených kójí jako Volná"
                                    else "Žádné obsazené kóje k uvolnění"
                                } else {
                                    "Chyba: ${err ?: "selhalo"}"
                                },
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_free_all_occupied_button")
                ) {
                    Text("Označit jako volné")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmFreeAllDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    if (showConfirmAllCustomersNewDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmAllCustomersNewDialog = false },
            title = { Text("Označit všechny zákazníky jako Nové?") },
            text = {
                Text("Všichni zákazníci, kteří zatím nejsou ve stavu Nová ($nonNewCustomersCount), budou označeni jako Nová (čekají na přiřazení kóje) a synchronizováni do Firebase Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAllCustomersNewDialog = false
                        viewModel.oznacitVsechnyZakaznikyJakoNove { ok, count, err ->
                            android.widget.Toast.makeText(
                                context,
                                if (ok) {
                                    if (count > 0) "Označeno $count zákazníků jako Nová"
                                    else "Všichni zákazníci jsou již označeni jako Nová"
                                } else {
                                    "Chyba: ${err ?: "selhalo"}"
                                },
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_mark_all_customers_new_dashboard_button")
                ) {
                    Text("Označit jako Nové")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAllCustomersNewDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    if (showFirebaseConfigDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseConfigDialog = false },
            title = { Text("Firebase Synchronizace") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Surface(
                        color = if (isConnected) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isConnected) "Firebase Firestore Online" else "Synchronizace Offline / Chyba",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = firestoreError
                                    ?: "Živá obousměrná synchronizace s PC probíhá okamžitě přes Cloud Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Firebase projekt:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(viewModel.firebaseProjectId, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Firestore databáze:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(viewModel.firestoreDatabaseId, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Přihlášený Google účet:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(currentUser?.email?.ifBlank { "Google účet" } ?: "Nepřihlášen", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Firebase User ID (UID):", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val signedUid = currentUser?.uid.orEmpty()
                            val isExpectedUid = signedUid == com.example.data.FirebaseManager.EXPECTED_FIREBASE_UID
                            Text(
                                text = signedUid.ifBlank { "Nepřihlášen" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (signedUid.isNotBlank()) {
                                Text(
                                    text = if (isExpectedUid) {
                                        "✓ Shodný synchronizační účet s PC"
                                    } else {
                                        "⚠ Jiné UID než očekávané (${com.example.data.FirebaseManager.EXPECTED_FIREBASE_UID})"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isExpectedUid) Color(0xFF1B5E20) else Color(0xFFB45309)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Aktuálně synchronizováno: ${kojeList.size} kójí • ${rezervaceList.size} zákazníků", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            viewModel.nahrajVychoziData { ok, err ->
                                if (ok) {
                                    android.widget.Toast.makeText(context, "Synchronizace s Firebase dokončena!", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(context, "Chyba: ${err ?: "selhalo"}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("sync_now_button")
                    ) {
                        Text("Nahrát lokální data / Synchronizovat")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.priraditZakaznikyDoKojiDlePrilohy { ok, count, err ->
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "Přiřazeno $count kójí a zákazníků dle přílohy"
                                    else "Chyba: ${err ?: "selhalo"}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("apply_koje_assignments_button")
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Přiřadit zákazníky do kójí dle přílohy (${com.example.data.KOJE_ASSIGNMENT_ALL.size})")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.vytvoritZakazkyDlePrilohy { ok, count, err ->
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "Vytvořeno / doplněno $count zakázek dle přílohy"
                                    else "Chyba: ${err ?: "selhalo"}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("import_zakazky_button")
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vytvořit / doplnit zakázky dle přílohy (${com.example.data.ZAKAZKY_IMPORT_BATCH_V243.size})")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            showFirebaseConfigDialog = false
                            showConfirmAllCustomersNewDialog = true
                        },
                        enabled = nonNewCustomersCount > 0,
                        modifier = Modifier.fillMaxWidth().testTag("mark_all_customers_new_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Označit všechny zákazníky jako Nové ($nonNewCustomersCount)")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            showFirebaseConfigDialog = false
                            showConfirmFreeAllDialog = true
                        },
                        enabled = occupiedCount > 0,
                        modifier = Modifier.fillMaxWidth().testTag("mark_all_obsazeno_free_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Označit všechny obsazené jako volné ($occupiedCount)")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "GitHub repozitář: ${GitHubVersionChecker.GITHUB_REPO_SLUG} (větev ${GitHubVersionChecker.GITHUB_BRANCH})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = { viewModel.checkGitHubLatestVersion(manual = true) },
                        enabled = !githubUpdate.isChecking && !githubUpdate.isDownloadingApk,
                        modifier = Modifier.fillMaxWidth().testTag("check_github_version_button")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                githubUpdate.isChecking -> "Kontroluji GitHub..."
                                githubUpdate.isUpdateAvailable -> "Nová verze na GitHubu (${githubUpdate.latestInfo?.version ?: ""})"
                                githubUpdate.latestInfo != null -> "GitHub aktuální (${githubUpdate.latestInfo?.version ?: ""}) • Zkontrolovat"
                                else -> "Zkontrolovat nejnovější verzi na GitHubu"
                            }
                        )
                    }

                    if (!githubUpdate.statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = githubUpdate.statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!githubUpdate.errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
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
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (githubUpdate.downloadProgress.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Stahování APK: ${githubUpdate.downloadProgress} %",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (githubUpdate.isUpdateAvailable && githubUpdate.latestInfo != null) {
                        val latest = githubUpdate.latestInfo!!
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                when {
                                    githubUpdate.needsInstallPermission -> viewModel.retryPendingApkInstall(context)
                                    latest.apkReady -> viewModel.downloadAndInstallGitHubUpdate(context)
                                    else -> uriHandler.openUri(latest.preferredUpdateUrl)
                                }
                            },
                            enabled = !githubUpdate.isDownloadingApk,
                            modifier = Modifier.fillMaxWidth().testTag("open_github_update_from_dialog_button")
                        ) {
                            Text(
                                when {
                                    githubUpdate.isDownloadingApk -> "Stahuji ${latest.version} (${githubUpdate.downloadProgress} %)..."
                                    githubUpdate.needsInstallPermission -> "Dokončit instalaci ${latest.version} (APK)"
                                    latest.apkReady -> "Stáhnout a nainstalovat ${latest.version} (APK)"
                                    else -> "Otevřít nejnovější verzi (${latest.version})"
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { uriHandler.openUri(GitHubVersionChecker.GITHUB_RELEASES_URL) },
                            modifier = Modifier.fillMaxWidth().testTag("open_github_releases_fallback_dialog")
                        ) {
                            Text("Otevřít GitHub Releases v prohlížeči")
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
            title = { Text("PC Verze pro Google Chrome") },
            text = {
                Column {
                    Text("Samostatný soubor minisklady_pc.html (v${com.example.BuildConfig.VERSION_NAME}) je připraven pro Google Chrome.")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Pro neblokované Google přihlášení a živou synchronizaci s Firebase spusťte PC verzi přes online HTTPS adresu (lze nainstalovat jako ikonu na plochu Chrome PWA), nebo si přímo v aplikaci jedním kliknutím stáhněte lokální spouštěč Spustit_Minisklady.bat (Windows) do stejné složky.")
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Kliknutím na tlačítko níže si soubor minisklady_pc.html pošlete e-mailem, na Disk nebo nasdílíte do PC, případně otevřete přímo nejnovější verzi na GitHub Pages.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            uriHandler.openUri(com.example.data.GitHubVersionChecker.GITHUB_PAGES_BASE_URL)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("open_pc_github_pages_button")
                    ) {
                        Text("Otevřít živou PC verzi na GitHubu")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    try {
                        val file = java.io.File(context.cacheDir, "minisklady_pc.html")
                        context.assets.open("minisklady_pc.html").use { input ->
                            java.io.FileOutputStream(file).use { output ->
                                input.copyTo(output)
                            }
                        }
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "Minisklady PC Verze (HTML)")
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Sdílet minisklady_pc.html do PC"))
                    } catch (e: Exception) {
                        e.printStackTrace()
                        android.widget.Toast.makeText(context, "Soubor je uložen v projektu: minisklady_pc.html", android.widget.Toast.LENGTH_LONG).show()
                    }
                }) {
                    Text("Sdílet / Poslat do PC")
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
        var isBioEnabled by remember {
            mutableStateOf(currentUser?.isBiometricEnabled ?: true)
        }

        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uživatelský účet")
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = currentUser?.displayName ?: "Přemysl Slíva",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = currentUser?.email ?: "premysl.sliva@gmail.com",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Přihlášen přes: ${(currentUser?.provider ?: "Google").replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Biometrické přihlášení",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Otisk prstu / Obličej",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isBioEnabled,
                            onCheckedChange = { checked ->
                                isBioEnabled = checked
                                viewModel.setBiometricEnabled(checked)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Verze aplikace: v${com.example.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            onLogout()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Odhlásit se z aplikace")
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
                            Text("Přehled Kójí")
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isConnected) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                                modifier = Modifier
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
                                        text = if (isConnected) {
                                            "v${com.example.BuildConfig.VERSION_NAME} • Cloud Online"
                                        } else {
                                            "v${com.example.BuildConfig.VERSION_NAME} • Offline"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isConnected) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onNavigateToFloorPlan,
                            modifier = Modifier.testTag("dashboard_floor_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "Mapa areálu"
                            )
                        }
                        IconButton(onClick = { showProfileDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Uživatelský profil"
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
                                text = { Text("1. ZÁKAZNÍCI") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToRezervace()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("2. KÓJE") },
                                onClick = { menuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("3. ZAKÁZKY") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToZakazky()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("4. SMLOUVY & VOP") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToSmlouvy(null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("5. MAPA") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToFloorPlan()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("UDÁLOSTI") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToUdalosti()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ÚČET & BIOMETRIKA") },
                                onClick = {
                                    menuExpanded = false
                                    showProfileDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("NASTAVENÍ & FIREBASE") },
                                onClick = {
                                    menuExpanded = false
                                    showFirebaseConfigDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PC VERZE (HTML)") },
                                onClick = {
                                    menuExpanded = false
                                    showPcVersionDialog = true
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
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    edgePadding = 0.dp
                ) {
                    tabs.forEachIndexed { index, title ->
                        val isMapaTab = title == "MAPA"
                        val isSmlouvyTab = title == "SMLOUVY"
                        val isZakazkyTab = title == "ZAKÁZKY"
                        Tab(
                            selected = !isMapaTab && !isSmlouvyTab && !isZakazkyTab && selectedTabIndex == index,
                            onClick = {
                                when {
                                    isMapaTab -> onNavigateToFloorPlan()
                                    isSmlouvyTab -> onNavigateToSmlouvy(null)
                                    isZakazkyTab -> onNavigateToZakazky()
                                    else -> selectedTabIndex = index
                                }
                            },
                            modifier = when {
                                isMapaTab -> Modifier.testTag("dashboard_tab_mapa")
                                isSmlouvyTab -> Modifier.testTag("dashboard_tab_smlouvy")
                                isZakazkyTab -> Modifier.testTag("dashboard_tab_zakazky")
                                else -> Modifier
                            },
                            text = {
                                if (isMapaTab) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Map,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(title, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(
                                        title,
                                        fontWeight = if (isSmlouvyTab || isZakazkyTab) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNavigateToDetail(null) }) {
                Icon(Icons.Default.Add, contentDescription = "Přidat Kóji")
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            if (githubUpdate.isUpdateAvailable && !githubUpdate.isDismissed && githubUpdate.latestInfo != null) {
                val info = githubUpdate.latestInfo!!
                item(key = "github_update_banner") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_update_banner")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = "Aktualizace z GitHubu",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Nová verze na GitHubu: ${info.version}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        if (info.sourceLabel.isNotBlank()) {
                                            Text(
                                                text = "Zdroj: ${info.sourceLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.dismissGitHubUpdateBanner() },
                                    modifier = Modifier.testTag("dismiss_github_update_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Zavřít upozornění",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (info.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = info.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2
                                )
                            }
                            if (!githubUpdate.statusMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = githubUpdate.statusMessage!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (!githubUpdate.errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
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
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (githubUpdate.downloadProgress.coerceIn(0, 100)) / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Stahuji APK balíček: ${githubUpdate.downloadProgress} %",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    when {
                                        githubUpdate.needsInstallPermission -> viewModel.retryPendingApkInstall(context)
                                        info.apkReady -> viewModel.downloadAndInstallGitHubUpdate(context)
                                        else -> uriHandler.openUri(info.preferredUpdateUrl)
                                    }
                                },
                                enabled = !githubUpdate.isDownloadingApk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_github_update_button")
                            ) {
                                Text(
                                    when {
                                        githubUpdate.isDownloadingApk -> "Stahuji ${info.version} (${githubUpdate.downloadProgress} %)..."
                                        githubUpdate.needsInstallPermission -> "Dokončit instalaci APK (${info.version})"
                                        info.apkReady -> "Stáhnout a nainstalovat ${info.version} (APK)"
                                        else -> "Otevřít nejnovější verzi z GitHubu"
                                    }
                                )
                            }
                            if (!githubUpdate.errorMessage.isNullOrBlank() || !info.apkReady) {
                                TextButton(
                                    onClick = { uriHandler.openUri(GitHubVersionChecker.GITHUB_RELEASES_URL) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_github_releases_fallback_banner")
                                ) {
                                    Text("Otevřít GitHub Releases v prohlížeči")
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTabIndex == 2 && occupiedCount > 0) {
                item {
                    OutlinedButton(
                        onClick = { showConfirmFreeAllDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("obsazeno_tab_free_all_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Označit všechny obsazené kóje jako volné ($occupiedCount)")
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
                    onClick = { onNavigateToDetail(koje.id) },
                    onStatusChange = { newStatus ->
                        viewModel.updateKoje(
                            koje.copy(
                                stav = newStatus,
                                obsazeno = newStatus.equals("Obsazeno", ignoreCase = true)
                            )
                        ) { ok, err ->
                            android.widget.Toast.makeText(
                                context,
                                if (ok) "Kóje ${koje.znaceni}: stav změněn na $newStatus"
                                else "Chyba změny stavu: ${err ?: "selhalo"}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onOpenMap = onNavigateToFloorPlan,
                    onOpenContract = { onNavigateToSmlouvy(koje.id) },
                    onWhatsApp = {
                        val rawPhone = extractPhoneForKoje(koje, matchedRez)
                        val waDigits = rawPhone?.let { formatWhatsAppDigits(it) }
                        if (waDigits != null) {
                            try {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://wa.me/$waDigits")
                                )
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Nelze otevřít WhatsApp: ${e.localizedMessage ?: "chyba"}",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "U kóje ${koje.znaceni} není vyplněno telefonní číslo nájemce.",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onEmail = {
                        val email = extractEmailForKoje(koje, matchedRez)
                        if (!email.isNullOrBlank()) {
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                                    data = android.net.Uri.parse("mailto:$email")
                                    putExtra(
                                        android.content.Intent.EXTRA_SUBJECT,
                                        "MiniSklady Ostrava – Kóje ${koje.znaceni}"
                                    )
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Nelze otevřít e-mail: ${e.localizedMessage ?: "chyba"}",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "U kóje ${koje.znaceni} není vyplněn e-mail nájemce.",
                                android.widget.Toast.LENGTH_SHORT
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

