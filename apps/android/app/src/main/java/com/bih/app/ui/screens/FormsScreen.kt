package com.bih.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bih.app.data.PaperworkChecklist
import com.bih.app.data.PaperworkDocument
import com.bih.app.data.PaperworkTemplate
import com.bih.app.data.Repository
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Standard "My details" keys — anything saved here auto-fills matching
// form fields, so the user only ever types it once.
private val DETAIL_FIELDS = listOf(
    "full_name" to "Full name",
    "dob" to "Date of birth",
    "address" to "Home address",
    "phone" to "Phone number",
    "email" to "Email address",
    "doctor_name" to "Doctor's name",
    "doctor_phone" to "Doctor's phone",
    "emergency_contact_name" to "Emergency contact name",
    "emergency_contact_phone" to "Emergency contact phone",
    "allergies" to "Allergies",
    "conditions" to "Medical conditions",
    "medications" to "Current medications",
)

// The paperwork wizard. Three views in one screen, switched by [mode]:
// list of forms + saved documents, filling one form, viewing one document.
@Composable
fun FormsScreen(
    repo: Repository,
    onOpenSignature: () -> Unit = {},
    startDetailsToken: Int = 0,
) {
    var profile by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var templates by remember { mutableStateOf<List<PaperworkTemplate>>(emptyList()) }
    var documents by remember { mutableStateOf<List<PaperworkDocument>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var fillingId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingId by rememberSaveable { mutableStateOf(-1) }
    var checklists by remember { mutableStateOf<List<PaperworkChecklist>>(emptyList()) }
    var checklistId by rememberSaveable { mutableStateOf<String?>(null) }
    val filling = templates.firstOrNull { it.id == fillingId }
    val viewing = documents.firstOrNull { it.id == viewingId }
    val viewingChecklist = checklists.firstOrNull { it.id == checklistId }
    val scope = rememberCoroutineScope()
    var showDetails by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(startDetailsToken) {
        if (startDetailsToken > 0) {
            fillingId = null
            viewingId = -1
            checklistId = null
            showDetails = true
        }
    }

    BackHandler(enabled = fillingId != null || viewingId >= 0 || checklistId != null) {
        when {
            fillingId != null -> fillingId = null
            viewingId >= 0 -> viewingId = -1
            else -> checklistId = null
        }
    }

    fun refresh() {
        scope.launch {
            try {
                profile = repo.loadProfile()
                templates = repo.paperworkTemplates()
                documents = repo.listDocuments()
                checklists = repo.paperworkChecklists()
                error = null
            } catch (e: Exception) {
                error = e.message ?: "Couldn't open your forms. They're stored on this phone."
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    when {
        filling != null -> FillForm(
            template = filling,
            profile = profile,
            onDone = { doc ->
                fillingId = null
                viewingId = doc.id
                refresh()
            },
            onCancel = { fillingId = null },
            repo = repo,
        )
        viewing != null -> DocumentView(doc = viewing, onClose = { viewingId = -1 })
        viewingChecklist != null -> ChecklistView(
            checklist = viewingChecklist,
            repo = repo,
            onClose = { checklistId = null },
        )
        else -> FormsList(
            templates = templates,
            checklists = checklists,
            documents = documents,
            profile = profile,
            error = error,
            showDetails = showDetails,
            onShowDetails = { showDetails = it },
            onPick = { fillingId = it.id },
            onView = { viewingId = it.id },
            onDelete = { id ->
                scope.launch {
                    try { repo.deleteDocument(id); refresh() }
                    catch (e: Exception) { error = e.message }
                }
            },
            onSaveProfile = { fields ->
                scope.launch {
                    try {
                        // A cleared field must actually clear — blanks used
                        // to be dropped, so the old value silently came back.
                        profile = repo.saveProfile(fields)
                    } catch (e: Exception) { error = e.message }
                }
            },
            onOpenSignature = onOpenSignature,
            onPickChecklist = { checklistId = it.id },
        )
    }
}

@Composable
private fun FormsList(
    templates: List<PaperworkTemplate>,
    checklists: List<PaperworkChecklist>,
    documents: List<PaperworkDocument>,
    profile: Map<String, String>,
    error: String?,
    showDetails: Boolean,
    onShowDetails: (Boolean) -> Unit,
    onPick: (PaperworkTemplate) -> Unit,
    onView: (PaperworkDocument) -> Unit,
    onDelete: (Int) -> Unit,
    onSaveProfile: (Map<String, String>) -> Unit,
    onOpenSignature: () -> Unit,
    onPickChecklist: (PaperworkChecklist) -> Unit = {},
) {
    var editsJson by rememberSaveable { mutableStateOf("") }
    val edits = remember {
        mutableStateMapOf<String, String>().apply {
            if (editsJson.isNotBlank()) {
                runCatching { putAll(Json.decodeFromString<Map<String, String>>(editsJson)) }
            }
        }
    }
    fun keepEdits() {
        editsJson = Json.encodeToString(edits.toMap())
    }
    LaunchedEffect(showDetails, profile) {
        if (!showDetails) return@LaunchedEffect
        DETAIL_FIELDS.forEach { (key, _) ->
            if (edits[key].isNullOrEmpty() && !profile[key].isNullOrEmpty()) {
                edits[key] = profile[key].orEmpty()
            }
        }
        keepEdits()
    }
    BackHandler(enabled = showDetails) { onShowDetails(false) }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("Paperwork", style = MaterialTheme.typography.titleLarge)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(
                "Pick a form. Anything saved in My details is filled in for you. " +
                    "Then copy each line into the online form, one box at a time.",
                Modifier.padding(vertical = 8.dp),
            )
        }

        item {
            Row {
                TextButton(onClick = {
                    if (!showDetails) {
                        edits.clear()
                        DETAIL_FIELDS.forEach { (k, _) -> edits[k] = profile[k] ?: "" }
                        keepEdits()
                    }
                    onShowDetails(!showDetails)
                }) { Text(if (showDetails) "Close My details" else "My details (auto-fill)") }
                // User's e-signature idea: draw once, reuse for paperwork.
                TextButton(onClick = onOpenSignature) { Text("My signature") }
            }
        }

        if (showDetails) {
            item {
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        DETAIL_FIELDS.forEach { (key, label) ->
                            OutlinedTextField(
                                value = edits[key] ?: "",
                                onValueChange = {
                                    edits[key] = it
                                    keepEdits()
                                },
                                label = { Text(label) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            )
                        }
                        Button(
                            onClick = {
                                onSaveProfile(edits.toMap())
                                onShowDetails(false)
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("Save details") }
                    }
                }
            }
        }

        // "What form do I need, and what must I gather?" (2026-11-11)
        item { Text("Which form? What to gather?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
        items(checklists, key = { it.id }) { cl ->
            Card(
                onClick = { onPickChecklist(cl) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(cl.title, style = MaterialTheme.typography.titleSmall)
                    Text("${cl.gathers.size} things to gather · tap to see",
                         style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text(
                "Tip: save copies of your verification papers in the Notes tab " +
                    "under a 'Verification documents' folder — everything in one place.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item { Text("Forms", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
        items(templates, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                    Text(t.description, Modifier.padding(top = 4.dp))
                    Button(onClick = { onPick(t) }, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Start")
                    }
                }
            }
        }

        item { Text("Finished documents", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
        if (documents.isEmpty()) {
            item { Text("None yet.", Modifier.padding(vertical = 8.dp)) }
        }
        items(documents, key = { it.id }) { doc ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(doc.title)
                        Text(doc.created_at, style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { onView(doc) }) { Text("View") }
                    TextButton(onClick = { onDelete(doc.id) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun FillForm(
    template: PaperworkTemplate,
    profile: Map<String, String>,
    onDone: (PaperworkDocument) -> Unit,
    onCancel: () -> Unit,
    repo: Repository,
) {
    // Pre-fill auto fields from the profile so the user only answers what's new.
    var answersJson by rememberSaveable(template.id) { mutableStateOf("") }
    val answers = remember(template.id) {
        val restored = if (answersJson.isBlank()) emptyMap()
        else runCatching { Json.decodeFromString<Map<String, String>>(answersJson) }.getOrElse { emptyMap() }
        mutableStateMapOf<String, String>().apply {
            template.fields.forEach { f ->
                put(f.key, restored[f.key] ?: if (f.auto) profile[f.key] ?: "" else "")
            }
        }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text(template.title, style = MaterialTheme.typography.titleLarge)
            Text(
                "One question at a time. Leave a box empty if you don't know it yet.",
                Modifier.padding(vertical = 8.dp),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        items(template.fields, key = { it.key }) { field ->
            OutlinedTextField(
                value = answers[field.key] ?: "",
                onValueChange = {
                    answers[field.key] = it
                    answersJson = Json.encodeToString(answers.toMap())
                },
                label = { Text(field.label) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .heightIn(min = if (field.label.length > 30) 72.dp else 56.dp),
                maxLines = if (field.label.length > 30) 4 else 1,
            )
        }
        item {
            Row(Modifier.padding(top = 8.dp)) {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                onDone(repo.fillPaperwork(template.id, answers.toMap()))
                            } catch (e: Exception) {
                                error = e.message ?: "Couldn't save that document."
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Working…" else "Finish document") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onCancel) { Text("Back") }
            }
        }
    }
}

@Composable
private fun DocumentView(doc: PaperworkDocument, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(doc.title, style = MaterialTheme.typography.titleLarge)
        if (doc.missing_fields.isNotEmpty()) {
            Text(
                "Still needed: ${doc.missing_fields.joinToString()}",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Text(
            "Long-press to select and copy each line into the online form.",
            Modifier.padding(vertical = 8.dp),
        )
        Card(Modifier.weight(1f).fillMaxWidth()) {
            SelectionContainer {
                Text(doc.content, Modifier.padding(12.dp))
            }
        }
        Button(onClick = onClose, modifier = Modifier.padding(top = 8.dp)) { Text("Done") }
    }
}


@Composable
private fun ChecklistView(
    checklist: PaperworkChecklist,
    repo: Repository,
    onClose: () -> Unit,
) {
    var checked by remember(checklist.id) { mutableStateOf(setOf<String>()) }
    var answers by remember(checklist.id) { mutableStateOf(mapOf<String, String>()) }
    LaunchedEffect(checklist.id) {
        checked = repo.checklistChecked(checklist.id)
        answers = repo.loadProfile()
    }
    fun toggle(item: String) {
        val now = item !in checked
        checked = if (now) checked + item else checked - item
        repo.setChecklistChecked(checklist.id, item, now)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(checklist.title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f)) {
            item { Text("The form to ask for:", style = MaterialTheme.typography.titleSmall) }
            items(checklist.forms, key = { "form-$it" }) { item ->
                CheckRow(item, item in checked) { toggle(item) }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text("Gather first:", style = MaterialTheme.typography.titleSmall)
            }
            items(checklist.gathers, key = { "gather-$it" }) { item ->
                CheckRow(item, item in checked) { toggle(item) }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Answers this form will ask for",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "Saved on this phone. Nothing is sent away.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
            items(checklist.asks, key = { it.key }) { field ->
                OutlinedTextField(
                    value = answers[field.key].orEmpty(),
                    onValueChange = { value ->
                        answers = answers + (field.key to value)
                        // Saved before the next tap, so leaving the page keeps it.
                        runBlocking { repo.saveProfile(mapOf(field.key to value)) }
                    },
                    label = { Text(field.label) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .heightIn(min = 56.dp, max = 72.dp),
                    singleLine = true,
                    maxLines = 1,
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text(checklist.note, style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back")
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox) { onToggle() }
            .semantics {
                contentDescription = if (checked) "$label, checked" else "$label, not checked"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.size(48.dp),
        )
        Text(label, modifier = Modifier.weight(1f))
    }
}
