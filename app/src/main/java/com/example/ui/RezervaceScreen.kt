package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Rezervace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RezervaceScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit
) {
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                viewModel.processImageUriForRezervace(context, it)
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(context, "Chyba při zpracování obrázku", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    var showAddOptionsDialog by remember { mutableStateOf(false) }
    var showAiScanner by remember { mutableStateOf(false) }
    var showManualAddDialog by remember { mutableStateOf(false) }
    var emailText by remember { mutableStateOf("") }
    
    // AI Text Scanner Dialog
    if (showAiScanner) {
        AlertDialog(
            onDismissRequest = { showAiScanner = false },
            title = { Text("Zákazník z textu (AI)") },
            text = {
                Column {
                    Text("Zkopírujte text e-mailu z vašeho formuláře a vložte jej sem. Umělá inteligence z něj vytvoří zákazníka/rezervaci.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = emailText,
                        onValueChange = { emailText = it },
                        modifier = Modifier.fillMaxWidth().height(200.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.parseEmailToRezervace(emailText)
                    showAiScanner = false
                    emailText = ""
                }) {
                    Text("Naskenovat e-mail")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiScanner = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    // Manual Add Dialog
    if (showManualAddDialog) {
        var mJmeno by remember { mutableStateOf("") }
        var mEmail by remember { mutableStateOf("") }
        var mTelefon by remember { mutableStateOf("") }
        var mTyp by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showManualAddDialog = false },
            title = { Text("Nový zákazník ručně") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = mJmeno, onValueChange = { mJmeno = it }, label = { Text("Jméno") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mEmail, onValueChange = { mEmail = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mTelefon, onValueChange = { mTelefon = it }, label = { Text("Telefon") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mTyp, onValueChange = { mTyp = it }, label = { Text("Požadovaný typ (např. S, M)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    showManualAddDialog = false
                    viewModel.addRezervace(Rezervace(
                        jmeno = mJmeno.trim().ifBlank { "Neznámé jméno" },
                        email = mEmail.trim(),
                        telefon = mTelefon.trim(),
                        pozadovanyTyp = mTyp.trim().ifBlank { "M" },
                        zprava = ""
                    ))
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
            title = { Text("Přidat zákazníka / rezervaci") },
            text = {
                Column {
                    Button(onClick = { 
                        showAddOptionsDialog = false
                        try {
                            imagePickerLauncher.launch("image/*")
                        } catch (e: Exception) {
                            e.printStackTrace()
                            android.widget.Toast.makeText(context, "Nelze otevřít galerii: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Z Galerie pomocí AI")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { 
                        showAddOptionsDialog = false
                        showAiScanner = true 
                    }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Z Textu pomocí AI")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { 
                        showAddOptionsDialog = false
                        showManualAddDialog = true 
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Zadat ručně")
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
    val tabs = listOf("Nové", "Vyřízeno", "Storno")

    val filteredRezervace = when (selectedTabIndex) {
        0 -> rezervaceList.filter { it.stav == "Nová" || it.stav == "Vyřizuje se" }
        1 -> rezervaceList.filter { it.stav == "Vyřízeno" || it.stav == "Zpracováno" || it.stav == "Dokončena" }
        2 -> rezervaceList.filter { it.stav == "Storno" || it.stav == "Zamítnuto" || it.stav == "Stornována" }
        else -> rezervaceList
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
                            text = { Text(title) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddOptionsDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Přidat zákazníka")
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (filteredRezervace.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text("V této sekci nejsou žádní zákazníci", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp), // padding for FAB
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredRezervace) { rezervace ->
                        RezervaceCard(rezervace, dateFormat) {
                            onNavigateToDetail(rezervace.id)
                        }
                    }
                }
            }
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("AI zpracovává data...")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RezervaceCard(
    rezervace: Rezervace, 
    dateFormat: SimpleDateFormat, 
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
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = rezervace.jmeno,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isNova) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = if (isNova) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = rezervace.stav,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onError,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Mobil: ${rezervace.telefon}", style = MaterialTheme.typography.bodyMedium)
            Text(text = "Velikost kóje: ${rezervace.pozadovanyTyp}", style = MaterialTheme.typography.bodyMedium)
            
            val odData = rezervace.datumZahajeni?.takeIf { it > 0L }?.let { dateFormat.format(Date(it)) } ?: "..."
            val doData = rezervace.ukonceniPronajmu?.takeIf { it > 0L }?.let { dateFormat.format(Date(it)) } ?: "Neurčito"
            Text(text = "Doba nájmu: od $odData do $doData", style = MaterialTheme.typography.bodyMedium)

            if (rezervace.datumSchuzky != null && rezervace.datumSchuzky != 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Schůzka: ${dateFormat.format(Date(rezervace.datumSchuzky))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (rezervace.smlouvaOdeslana) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Smlouva odeslána", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}
