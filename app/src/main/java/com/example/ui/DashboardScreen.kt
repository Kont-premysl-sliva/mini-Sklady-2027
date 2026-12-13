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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje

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
    onLogout: () -> Unit = {}
) {
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("VŠE", "VOLNÉ", "OBSAZENO", "OPRAVA")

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
    val context = androidx.compose.ui.platform.LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val isConnected by viewModel.isFirebaseConnected.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()

    if (showFirebaseConfigDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseConfigDialog = false },
            title = { Text("Firebase Synchronizace") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                            Text("Aktuálně synchronizováno: ${kojeList.size} kójí", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
            title = { Text("PC Verze ke stažení") },
            text = {
                Column {
                    Text("Samostatný soubor minisklady_pc.html je připraven.")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Můžete jej otevřít v jakémkoliv prohlížeči (Chrome, Edge, Firefox) na PC bez nutnosti cokoliv instalovat. Podporuje správu kójí, skladů, rezervací i offline ukládání.")
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Kliknutím na tlačítko níže si soubor můžete poslat e-mailem, na Disk nebo sdílet do PC.", style = MaterialTheme.typography.bodySmall)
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
                                imageVector = Icons.Default.GridView,
                                contentDescription = "Půdorys areálu"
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
                                text = { Text("ÚČET & BIOMETRIKA") },
                                onClick = {
                                    menuExpanded = false
                                    showProfileDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("KOJE") },
                                onClick = { menuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("PŮDORYS AREÁLU") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToFloorPlan()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ZÁKAZNÍCI") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToRezervace()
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
                                text = { Text("UDÁLOSTI") },
                                onClick = {
                                    menuExpanded = false
                                    onNavigateToUdalosti()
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
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title) }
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            items(filteredList) { koje ->
                KojeKartaZkracena(koje = koje, onClick = { onNavigateToDetail(koje.id) })
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun KojeKartaZkracena(koje: Koje, onClick: () -> Unit) {
    val stavColor = when (koje.stav) {
        "Volná" -> Color(0xFF4CAF50)
        "Obsazeno" -> Color(0xFFF44336)
        "Oprava" -> Color(0xFFFF9800)
        else -> Color.Gray
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!koje.obrazekUri.isNullOrBlank()) {
                AppAsyncImage(
                    model = koje.obrazekUri,
                    contentDescription = "Foto kóje",
                    modifier = Modifier
                        .width(80.dp)
                        .height(108.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier
                        .width(80.dp)
                        .height(108.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Foto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${koje.znaceni} (${koje.typ})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = stavColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = koje.stav,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = stavColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (koje.kod.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Kód / PIN: ${koje.kod}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
                if (koje.popis.isNotBlank()) {
                    Text(
                        text = "Popis: ${koje.popis}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (koje.stav == "Obsazeno") {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Nájemce: ${koje.najemceJmeno ?: "-"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = "Kontakt: ${koje.najemceKontakt ?: "-"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
