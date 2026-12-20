package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EditableContractTemplate
import com.example.data.EditableVopTemplate
import com.example.utils.VopSection

@Composable
fun ContractTemplateEditorDialog(
    initialTemplate: EditableContractTemplate,
    onDismiss: () -> Unit,
    onSave: (EditableContractTemplate) -> Unit,
    onResetDefault: () -> Unit
) {
    var headerTitle by remember(initialTemplate) { mutableStateOf(initialTemplate.headerTitle) }
    var headerSubtitle by remember(initialTemplate) { mutableStateOf(initialTemplate.headerSubtitle) }
    var headerLaw by remember(initialTemplate) { mutableStateOf(initialTemplate.headerLaw) }
    var landlordText by remember(initialTemplate) { mutableStateOf(initialTemplate.landlordLines.joinToString("\n")) }
    var art1Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article1Title) }
    var art1P1 by remember(initialTemplate) { mutableStateOf(initialTemplate.article1P1) }
    var art1P2 by remember(initialTemplate) { mutableStateOf(initialTemplate.article1P2Template) }
    var art2Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article2Title) }
    var art2P1 by remember(initialTemplate) { mutableStateOf(initialTemplate.article2P1) }
    var art2P2 by remember(initialTemplate) { mutableStateOf(initialTemplate.article2P2Template) }
    var art3Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article3Title) }
    var art3Body by remember(initialTemplate) { mutableStateOf(initialTemplate.article3Paragraphs.joinToString("\n\n")) }
    var art4Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article4Title) }
    var art4Body by remember(initialTemplate) { mutableStateOf(initialTemplate.article4Paragraphs.joinToString("\n\n")) }
    var art5Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article5Title) }
    var art5Body by remember(initialTemplate) { mutableStateOf(initialTemplate.article5Paragraphs.joinToString("\n\n")) }
    var art6Title by remember(initialTemplate) { mutableStateOf(initialTemplate.article6Title) }
    var art6Body by remember(initialTemplate) { mutableStateOf(initialTemplate.article6Paragraphs.joinToString("\n\n")) }
    var showConfirmReset by remember { mutableStateOf(false) }

    fun splitParagraphs(raw: String, fallback: List<String>): List<String> {
        val parts = raw.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        return parts.ifEmpty { fallback }
    }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            title = { Text("Obnovit výchozí vzor smlouvy?") },
            text = { Text("Všechny vaše úpravy textu nájemní smlouvy budou nahrazeny původním oficiálním 2stránkovým zněním MiniSklady Ostrava.") },
            confirmButton = {
                Button(onClick = {
                    showConfirmReset = false
                    onResetDefault()
                }) {
                    Text("Obnovit výchozí")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) { Text("Zrušit") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Upravit vzor nájemní smlouvy",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tip: Odstavce v článcích 3–6 oddělujte prázdným řádkem. Zástupné znaky {CIP_KS} a {KAUCE} se doplňují automaticky.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = headerTitle,
                    onValueChange = { headerTitle = it },
                    label = { Text("Nadpis smlouvy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_contract_header_title")
                )
                OutlinedTextField(
                    value = headerSubtitle,
                    onValueChange = { headerSubtitle = it },
                    label = { Text("Podnadpis") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headerLaw,
                    onValueChange = { headerLaw = it },
                    label = { Text("Zákonný odkaz") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = landlordText,
                    onValueChange = { landlordText = it },
                    label = { Text("Údaje pronajímatele (každý řádek zvlášť)") },
                    minLines = 4,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                OutlinedTextField(value = art1Title, onValueChange = { art1Title = it }, label = { Text("Název článku 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art1P1, onValueChange = { art1P1 = it }, label = { Text("Čl. 1 odst. 1") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art1P2, onValueChange = { art1P2 = it }, label = { Text("Čl. 1 odst. 2 ({CIP_KS})") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                OutlinedTextField(value = art2Title, onValueChange = { art2Title = it }, label = { Text("Název článku 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art2P1, onValueChange = { art2P1 = it }, label = { Text("Čl. 2 odst. 1 (úvod nad tabulkou)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art2P2, onValueChange = { art2P2 = it }, label = { Text("Čl. 2 odst. 2 ({KAUCE})") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                OutlinedTextField(value = art3Title, onValueChange = { art3Title = it }, label = { Text("Název článku 3") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art3Body, onValueChange = { art3Body = it }, label = { Text("Článek 3 – odstavce (oddělené prázdným řádkem)") }, minLines = 4, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                OutlinedTextField(value = art4Title, onValueChange = { art4Title = it }, label = { Text("Název článku 4 (strana 2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art4Body, onValueChange = { art4Body = it }, label = { Text("Článek 4 – odstavce") }, minLines = 4, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                OutlinedTextField(value = art5Title, onValueChange = { art5Title = it }, label = { Text("Název článku 5") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art5Body, onValueChange = { art5Body = it }, label = { Text("Článek 5 – odstavce") }, minLines = 4, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                OutlinedTextField(value = art6Title, onValueChange = { art6Title = it }, label = { Text("Název článku 6") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = art6Body, onValueChange = { art6Body = it }, label = { Text("Článek 6 – odstavce") }, minLines = 4, modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { showConfirmReset = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("reset_contract_template_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Obnovit výchozí oficiální vzor")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val def = EditableContractTemplate.default()
                    val updated = EditableContractTemplate(
                        headerTitle = headerTitle.trim().ifBlank { def.headerTitle },
                        headerSubtitle = headerSubtitle.trim(),
                        headerLaw = headerLaw.trim(),
                        landlordLines = landlordText.lines(),
                        article1Title = art1Title.trim().ifBlank { def.article1Title },
                        article1P1 = art1P1.trim(),
                        article1P2Template = art1P2.trim(),
                        article2Title = art2Title.trim().ifBlank { def.article2Title },
                        article2P1 = art2P1.trim(),
                        article2P2Template = art2P2.trim(),
                        article3Title = art3Title.trim().ifBlank { def.article3Title },
                        article3Paragraphs = splitParagraphs(art3Body, def.article3Paragraphs),
                        article4Title = art4Title.trim().ifBlank { def.article4Title },
                        article4Paragraphs = splitParagraphs(art4Body, def.article4Paragraphs),
                        article5Title = art5Title.trim().ifBlank { def.article5Title },
                        article5Paragraphs = splitParagraphs(art5Body, def.article5Paragraphs),
                        article6Title = art6Title.trim().ifBlank { def.article6Title },
                        article6Paragraphs = splitParagraphs(art6Body, def.article6Paragraphs)
                    )
                    onSave(updated)
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("save_contract_template_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Uložit vzor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}

@Composable
fun VopTemplateEditorDialog(
    initialTemplate: EditableVopTemplate,
    onDismiss: () -> Unit,
    onSave: (EditableVopTemplate) -> Unit,
    onResetDefault: () -> Unit
) {
    var title by remember(initialTemplate) { mutableStateOf(initialTemplate.title) }
    var subtitle by remember(initialTemplate) { mutableStateOf(initialTemplate.subtitle) }
    var website by remember(initialTemplate) { mutableStateOf(initialTemplate.website) }
    var effectiveDate by remember(initialTemplate) { mutableStateOf(initialTemplate.effectiveDate) }
    val sectionTitles = remember(initialTemplate) {
        mutableStateListOf(*initialTemplate.sections.map { it.title }.toTypedArray())
    }
    val sectionBodies = remember(initialTemplate) {
        mutableStateListOf(*initialTemplate.sections.map { it.paragraphs.joinToString("\n\n") }.toTypedArray())
    }
    var showConfirmReset by remember { mutableStateOf(false) }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            title = { Text("Obnovit výchozí VOP?") },
            text = { Text("Vaše úpravy textu VOP budou nahrazeny původním oficiálním 9stránkovým zněním MiniSklady Ostrava.") },
            confirmButton = {
                Button(onClick = {
                    showConfirmReset = false
                    onResetDefault()
                }) {
                    Text("Obnovit výchozí")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) { Text("Zrušit") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Upravit Všeobecné obchodní podmínky (VOP)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Odstavce v jednotlivých článcích VOP oddělujte prázdným řádkem. Upravené VOP se automaticky použijí v PDF i při odesílání smlouvy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Název dokumentu VOP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_vop_title")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Podnadpis") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = effectiveDate,
                        onValueChange = { effectiveDate = it },
                        label = { Text("Účinnost od") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text("Webová adresa v patičce") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                initialTemplate.sections.forEachIndexed { idx, original ->
                    HorizontalDivider()
                    OutlinedTextField(
                        value = sectionTitles[idx],
                        onValueChange = { sectionTitles[idx] = it },
                        label = { Text("Nadpis sekce ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sectionBodies[idx],
                        onValueChange = { sectionBodies[idx] = it },
                        label = { Text("Text sekce ${idx + 1} (${original.id})") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { showConfirmReset = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("reset_vop_template_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Obnovit výchozí oficiální VOP")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val def = EditableVopTemplate.default()
                    val newSections = initialTemplate.sections.mapIndexed { idx, sec ->
                        val paragraphs = sectionBodies[idx]
                            .split(Regex("\\n\\s*\\n"))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .ifEmpty { sec.paragraphs }
                        VopSection(
                            id = sec.id,
                            title = sectionTitles[idx].trim().ifBlank { sec.title },
                            paragraphs = paragraphs
                        )
                    }
                    onSave(
                        EditableVopTemplate(
                            title = title.trim().ifBlank { def.title },
                            subtitle = subtitle.trim().ifBlank { def.subtitle },
                            website = website.trim().ifBlank { def.website },
                            effectiveDate = effectiveDate.trim().ifBlank { def.effectiveDate },
                            sections = newSections
                        )
                    )
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("save_vop_template_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Uložit VOP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}
