package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Sklad

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkladyScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (String?) -> Unit,
    onNavigateToKoje: () -> Unit,
    onNavigateToRezervace: () -> Unit,
    onNavigateToUdalosti: () -> Unit
) {
    val skladyList by viewModel.vsechnySklady.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Přehled Skladů") },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("KOJE") },
                            onClick = {
                                menuExpanded = false
                                onNavigateToKoje()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("SKLADY") },
                            onClick = { menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("ZÁKAZNÍCI") },
                            onClick = {
                                menuExpanded = false
                                onNavigateToRezervace()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("UDÁLOSTI") },
                            onClick = {
                                menuExpanded = false
                                onNavigateToUdalosti()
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
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNavigateToDetail(null) }) {
                Icon(Icons.Default.Add, contentDescription = "Přidat Sklad")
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
            item { Spacer(modifier = Modifier.height(8.dp)) }
            items(skladyList) { sklad ->
                SkladKartaZkracena(sklad = sklad, onClick = { onNavigateToDetail(sklad.id) })
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun SkladKartaZkracena(sklad: Sklad, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!sklad.obrazekUri.isNullOrBlank()) {
                AppAsyncImage(
                    model = sklad.obrazekUri,
                    contentDescription = "Foto skladu",
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = try {
                        Color(android.graphics.Color.parseColor(sklad.barva.ifBlank { "#E65100" })).copy(alpha = 0.2f)
                    } catch (e: Exception) {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = sklad.oznaceni.take(2).uppercase().ifBlank { "SK" },
                            style = MaterialTheme.typography.titleMedium,
                            color = try {
                                Color(android.graphics.Color.parseColor(sklad.barva.ifBlank { "#E65100" }))
                            } catch (e: Exception) {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = sklad.oznaceni.ifBlank { "Sklad bez názvu" },
                    style = MaterialTheme.typography.titleMedium.singleLineSpaced(),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                if (sklad.popis.isNotBlank()) {
                    Text(
                        text = sklad.popis,
                        style = MaterialTheme.typography.bodyMedium.singleLineSpaced(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Barva: ${sklad.barva.ifBlank { "Výchozí" }}",
                    style = MaterialTheme.typography.bodySmall.singleLineSpaced(),
                    color = Color.Gray
                )
            }
        }
    }
}
