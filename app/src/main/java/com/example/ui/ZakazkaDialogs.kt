package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Koje
import com.example.data.Zakazka
import com.example.data.ZakazkaFakturace
import com.example.data.ZakazkaPolozka

@Composable
internal fun ZakazkaPolozkaEditorDialog(
    initialItem: ZakazkaPolozka?,
    kojeList: List<Koje>,
    defaultStartDate: String,
    defaultEndDate: String,
    onDismiss: () -> Unit,
    onSave: (ZakazkaPolozka) -> Unit
) {
    var kojeId by remember { mutableStateOf(initialItem?.kojeId.orEmpty()) }
    var popis by remember { mutableStateOf(initialItem?.popis.orEmpty()) }
    var pocetStr by remember { mutableStateOf((initialItem?.pocet ?: 1.0).toString()) }
    var jednotka by remember { mutableStateOf(initialItem?.jednotka ?: "ks") }
    var jednotkovaCenaStr by remember { mutableStateOf(if ((initialItem?.jednotkovaCena ?: 0.0) > 0.0) initialItem!!.jednotkovaCena.toString() else "2388.43") }
    var dphStr by remember { mutableStateOf((initialItem?.dph ?: 21).toString()) }
    var slevaStr by remember { mutableStateOf((initialItem?.sleva ?: 0.0).toString()) }
    var komentar by remember { mutableStateOf(initialItem?.komentar.orEmpty()) }
    var stav by remember { mutableStateOf(initialItem?.stav ?: "Předán") }
    var datumPredani by remember { mutableStateOf(initialItem?.datumPredani?.ifBlank { defaultStartDate } ?: defaultStartDate) }
    var datumVraceni by remember { mutableStateOf(initialItem?.datumVraceni?.ifBlank { defaultEndDate } ?: defaultEndDate) }
    var predkontace by remember { mutableStateOf(initialItem?.predkontace ?: "minisklady") }
    var showKojeSelect by remember { mutableStateOf(false) }
    var kojeSearch by remember { mutableStateOf("") }

    val previewItem = ZakazkaPolozka(
        kojeId = kojeId,
        popis = popis,
        pocet = pocetStr.replace(",", ".").toDoubleOrNull() ?: 1.0,
        jednotka = jednotka.ifBlank { "ks" },
        jednotkovaCena = jednotkovaCenaStr.replace(",", ".").toDoubleOrNull() ?: 0.0,
        dph = dphStr.toIntOrNull() ?: 21,
        sleva = slevaStr.replace(",", ".").toDoubleOrNull() ?: 0.0,
        komentar = komentar,
        stav = stav,
        datumPredani = datumPredani,
        datumVraceni = datumVraceni,
        predkontace = predkontace.ifBlank { "minisklady" }
    )

    if (showKojeSelect) {
        val q = kojeSearch.trim().lowercase()
        val filtered = kojeList.filter {
            q.isBlank() ||
                it.znaceni.lowercase().contains(q) ||
                it.kod.lowercase().contains(q) ||
                it.typ.lowercase().contains(q)
        }.sortedWith(compareBy({ it.kod.toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni }))

        AlertDialog(
            onDismissRequest = { showKojeSelect = false },
            title = { Text("Vybrat kóji do položky") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kojeSearch,
                        onValueChange = { kojeSearch = it },
                        label = { Text("Hledat kód nebo označení kóje") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.id }) { k ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = if (k.kod.isNotBlank()) "#${k.kod} • ${k.znaceni} (${k.typ})" else "${k.znaceni} (${k.typ})",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                supportingContent = {
                                    Text("${k.stav}${k.najemceJmeno?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}")
                                },
                                modifier = Modifier.clickable {
                                    kojeId = k.id
                                    popis = "Skladový ${k.typ} ${k.znaceni}".trim()
                                    jednotkovaCenaStr = Zakazka.parseMonthlyPriceExclVat(null, k.typ).toString()
                                    if (komentar.isBlank() && k.kod.isNotBlank()) komentar = "#${k.kod}"
                                    showKojeSelect = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKojeSelect = false }) { Text("Zavřít") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Přidat kóji / položku" else "Upravit položku zakázky") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { kojeSearch = ""; showKojeSelect = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (kojeId.isBlank()) "Vybrat ze seznamu kójí" else "Změnit přiřazenou kóji")
                }

                OutlinedTextField(
                    value = popis,
                    onValueChange = { popis = it },
                    label = { Text("Popis (např. Skladový S 24084)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = pocetStr,
                        onValueChange = { pocetStr = it },
                        label = { Text("Počet") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = jednotka,
                        onValueChange = { jednotka = it },
                        label = { Text("Jedn.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = jednotkovaCenaStr,
                        onValueChange = { jednotkovaCenaStr = it },
                        label = { Text("J. cena bez DPH") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = dphStr,
                        onValueChange = { dphStr = it },
                        label = { Text("DPH %") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = slevaStr,
                        onValueChange = { slevaStr = it },
                        label = { Text("Sleva %") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Cena bez DPH: ${Zakazka.formatCzMoney(previewItem.cenaBezDph)} Kč",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Cena s DPH (${previewItem.dph}%): ${Zakazka.formatCzMoney(previewItem.cenaSDph)} Kč",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Předán", "Rezervován", "Vrácen").forEach { st ->
                        if (stav == st) {
                            Button(
                                onClick = { stav = st },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text(st, maxLines = 1) }
                        } else {
                            OutlinedButton(
                                onClick = { stav = st },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text(st, maxLines = 1) }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = datumPredani,
                        onValueChange = { datumPredani = it },
                        label = { Text("Datum předání") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = datumVraceni,
                        onValueChange = { datumVraceni = it },
                        label = { Text("Datum vrácení") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = komentar,
                        onValueChange = { komentar = it },
                        label = { Text("Komentář") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = predkontace,
                        onValueChange = { predkontace = it },
                        label = { Text("Předkontace") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewItem.copy(popis = previewItem.popis.ifBlank { "Skladová kóje" })) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Uložit položku")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}

@Composable
internal fun ZakazkaFakturaceDialog(
    defaultAmount: String,
    onDismiss: () -> Unit,
    onAdd: (ZakazkaFakturace) -> Unit
) {
    var datum by remember { mutableStateOf(Zakazka.nowDateTimeString()) }
    var obdobi by remember { mutableStateOf("") }
    var castka by remember { mutableStateOf(defaultAmount) }
    var poznamka by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Přidat záznam fakturace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = datum,
                    onValueChange = { datum = it },
                    label = { Text("Fakturace – datum a čas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = obdobi,
                    onValueChange = { obdobi = it },
                    label = { Text("Fakturace – období (např. 01.07.2026 - 31.07.2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = castka,
                    onValueChange = { castka = it },
                    label = { Text("Částka (volitelné)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = poznamka,
                    onValueChange = { poznamka = it },
                    label = { Text("Poznámka") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        ZakazkaFakturace(
                            datum = datum.trim().ifBlank { Zakazka.nowDateTimeString() },
                            obdobi = obdobi.trim().ifBlank { Zakazka.todayDateString() },
                            castka = castka.trim(),
                            poznamka = poznamka.trim()
                        )
                    )
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Přidat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}

@Composable
internal fun ConfirmSignatureOptionDialog(
    zakazkaCislo: String,
    isCurrentlyNova: Boolean,
    onDismiss: () -> Unit,
    onConfirmWithoutCanvas: (promoteToAktualni: Boolean) -> Unit,
    onOpenDigitalSignature: (promoteToAktualni: Boolean) -> Unit
) {
    var promoteToAktualni by remember { mutableStateOf(isCurrentlyNova) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Potvrzení podpisu smlouvy") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Potvrďte, že smlouva k zakázce č. $zakazkaCislo byla podepsána. Informace o podpisu se uloží k zakázce i do sekce Smlouvy.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (isCurrentlyNova) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { promoteToAktualni = !promoteToAktualni },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = promoteToAktualni,
                            onCheckedChange = { promoteToAktualni = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Přesunout zakázku z NOVÉ do AKTUÁLNÍ",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onOpenDigitalSignature(promoteToAktualni) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Podepsat prstem")
                }
                Button(
                    onClick = { onConfirmWithoutCanvas(promoteToAktualni) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Potvrdit podpis")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}
