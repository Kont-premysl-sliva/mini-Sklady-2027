package com.example.ui

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    var telefon by remember(rezervace.id) { mutableStateOf(rezervace.telefon) }
    var email by remember(rezervace.id) { mutableStateOf(rezervace.email) }
    var pozadovanyTyp by remember(rezervace.id) { mutableStateOf(rezervace.pozadovanyTyp) }
    var datumZahajeni by remember(rezervace.id) { mutableStateOf(rezervace.datumZahajeni) }
    var ukonceniPronajmu by remember(rezervace.id) { mutableStateOf(rezervace.ukonceniPronajmu) }
    var zprava by remember(rezervace.id) { mutableStateOf(rezervace.zprava) }
    var op by remember(rezervace.id) { mutableStateOf(rezervace.op) }
    var platceDph by remember(rezervace.id) { mutableStateOf(rezervace.platceDph) }
    var stav by remember(rezervace.id) { mutableStateOf(rezervace.stav) }
    var datumSchuzky by remember(rezervace.id) { mutableStateOf(rezervace.datumSchuzky) }
    var smlouvaOdeslana by remember(rezervace.id) { mutableStateOf(rezervace.smlouvaOdeslana) }

    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    fun saveChanges() {
        val updated = rezervace.copy(
            jmeno = jmeno.trim().ifBlank { "Zákazník" },
            telefon = telefon.trim(),
            email = email.trim(),
            pozadovanyTyp = pozadovanyTyp.trim().ifBlank { "M" },
            datumZahajeni = datumZahajeni?.takeIf { it > 0L },
            ukonceniPronajmu = ukonceniPronajmu?.takeIf { it > 0L },
            zprava = zprava.trim(),
            op = op.trim(),
            platceDph = platceDph,
            stav = stav.trim().ifBlank { "Nová" },
            datumSchuzky = datumSchuzky?.takeIf { it > 0L },
            smlouvaOdeslana = smlouvaOdeslana
        )
        viewModel.updateRezervace(updated)
        Toast.makeText(context, "Zákazník uložen a synchronizován", Toast.LENGTH_SHORT).show()
        onNavigateBack()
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
                        onClick = { PdfGenerator.generatePdf(context, rezervace) },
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
            OutlinedTextField(
                value = jmeno,
                onValueChange = { jmeno = it },
                label = { Text("Jméno a příjmení") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = telefon,
                onValueChange = { telefon = it },
                label = { Text("Mobil") },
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
                value = op,
                onValueChange = { if (it.length <= 4) op = it },
                label = { Text("Poslední 4 čísla z OP") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = pozadovanyTyp,
                onValueChange = { pozadovanyTyp = it },
                label = { Text("Zvolená velikost kóje (např. S, M, L, XL)") },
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

            OutlinedTextField(
                value = zprava,
                onValueChange = { zprava = it },
                label = { Text("Poznámka / Zpráva") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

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
                        value = stav,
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
                        listOf("Nová", "Vyřizuje se", "Dokončena", "Vyřízeno", "Stornována", "Storno").forEach { stavOption ->
                            DropdownMenuItem(
                                text = { Text(stavOption) },
                                onClick = {
                                    stav = stavOption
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
