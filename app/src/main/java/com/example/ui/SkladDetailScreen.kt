package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Sklad
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkladDetailScreen(
    skladId: String?,
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit
) {
    val isNew = (skladId == null || skladId == "-1" || skladId == "new" || skladId.isBlank())
    val sklad by (if (!isNew) viewModel.getSkladById(skladId!!) else kotlinx.coroutines.flow.flowOf(null)).collectAsStateWithLifecycle(initialValue = null)
    var isLoaded by remember { mutableStateOf(false) }

    var oznaceni by remember { mutableStateOf("") }
    var barva by remember { mutableStateOf("#E65100") }
    var popis by remember { mutableStateOf("") }
    var obrazekUri by remember { mutableStateOf<String?>(null) }

    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showDeleteSkladDialog by remember { mutableStateOf(false) }
    var showDeletePhotoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(sklad) {
        if (sklad != null && !isLoaded) {
            oznaceni = sklad!!.oznaceni
            barva = sklad!!.barva.ifBlank { "#E65100" }
            popis = sklad!!.popis
            obrazekUri = sklad!!.obrazekUri
            isLoaded = true
        } else if (isNew) {
            isLoaded = true
        }
    }

    val photoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val dataUri = viewModel.processAndCompressImageToDataUri(context, uri)
                if (dataUri != null) {
                    obrazekUri = dataUri
                    Toast.makeText(context, "Fotografie skladu načtena", Toast.LENGTH_SHORT).show()
                    viewModel.parseImageToSkladPopis(context, uri) { extOznaceni, extBarva, extPopis ->
                        if (extOznaceni.isNotEmpty()) oznaceni = extOznaceni
                        if (extBarva.isNotEmpty()) barva = extBarva
                        if (extPopis.isNotEmpty()) popis = extPopis
                    }
                } else {
                    Toast.makeText(context, "Nepodařilo se zpracovat obrázek", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun saveSkladAction() {
        val finalOznaceni = oznaceni.trim().ifEmpty { "Sklad" }
        val generatedId = if (isNew) "sklad_${System.currentTimeMillis()}" else (skladId ?: "sklad_${System.currentTimeMillis()}")
        val item = Sklad(
            id = generatedId,
            oznaceni = finalOznaceni,
            barva = barva.trim().ifEmpty { "#E65100" },
            popis = popis.trim(),
            obrazekUri = obrazekUri
        )

        if (isNew) {
            viewModel.insertSklad(item)
            Toast.makeText(context, "Nový sklad vytvořen a uložen", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.updateSklad(item)
            Toast.makeText(context, "Sklad byl uložen a synchronizován", Toast.LENGTH_SHORT).show()
        }
        onNavigateBack()
    }

    if (showDeleteSkladDialog && sklad != null) {
        TwoStepDeleteDialog(
            itemTitle = "sklad ${sklad!!.oznaceni.ifBlank { sklad!!.id }}",
            detailText = "Chcete trvale smazat sklad ${sklad!!.oznaceni} z databáze Firebase?",
            onConfirmDelete = {
                showDeleteSkladDialog = false
                sklad?.let { viewModel.deleteSklad(it) }
                Toast.makeText(context, "Sklad smazán", Toast.LENGTH_SHORT).show()
                onNavigateBack()
            },
            onDismiss = { showDeleteSkladDialog = false }
        )
    }

    if (showDeletePhotoDialog) {
        TwoStepDeleteDialog(
            itemTitle = "fotografii skladu",
            detailText = "Chcete odstranit fotografii skladu?",
            onConfirmDelete = {
                showDeletePhotoDialog = false
                obrazekUri = null
            },
            onDismiss = { showDeletePhotoDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Nový Sklad" else "Detail Skladu") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    if (!isNew && sklad != null) {
                        IconButton(onClick = { showDeleteSkladDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Smazat")
                        }
                    }
                    IconButton(onClick = { saveSkladAction() }) {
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Photo Section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = !isLoading) { photoLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (!obrazekUri.isNullOrBlank()) {
                        AppAsyncImage(
                            model = obrazekUri,
                            contentDescription = "Fotografie skladu / půdorys",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Klepnutím přidáte foto budovy / půdorys",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Synchronizuje se živě s PC",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (!obrazekUri.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { showDeletePhotoDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Odstranit fotografii")
                    }
                }
            }

            OutlinedTextField(
                value = oznaceni,
                onValueChange = { oznaceni = it },
                label = { Text("Název / Označení skladu (např. Sklad A - Centrální)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = barva,
                onValueChange = { barva = it },
                label = { Text("Barva (Hex, např. #E65100, #2563EB)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = popis,
                onValueChange = { popis = it },
                label = { Text("Adresa a popis skladu") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { saveSkladAction() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Uložit Sklad a synchronizovat")
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
