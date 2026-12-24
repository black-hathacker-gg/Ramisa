package com.example.features.contacts

import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import com.example.ui.design.Core
import com.example.ui.design.LinkState
import com.example.ui.design.Orbiter
import com.example.ui.design.PlanetIcon
import com.example.ui.design.PlanetSystem
import com.example.ui.theme.LocalMood
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.AppSessionManager
import com.example.domain.model.EmergencyContact
import com.example.ui.design.SectionLabel
import com.example.ui.theme.Ramisa

@Composable
fun EmergencyContactsScreen(
  viewModel: ContactsViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val uiState by viewModel.uiState.collectAsState()
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
  CircleLayout(
    contacts = uiState.contacts,
    max = uiState.maxContactsLimit,
    isBangla = isBangla,
    modifier = modifier,
    showAdd = uiState.isAddDialogVisible,
    saving = uiState.isSavingContact,
    feedback = uiState.feedbackMessage,
    onShowAdd = viewModel::showAddDialog,
    onSave = viewModel::addContact,
    onDelete = viewModel::deleteContact,
    onToggleSms = viewModel::toggleSms,
    onToggleCall = viewModel::toggleCall
  )
}

/** The same planets as Home, with the controls for each person beneath them. */
@Composable
fun CircleLayout(
  contacts: List<EmergencyContact>,
  max: Int,
  isBangla: Boolean,
  modifier: Modifier = Modifier,
  showAdd: Boolean = false,
  saving: Boolean = false,
  feedback: String? = null,
  onShowAdd: (Boolean) -> Unit = {},
  onSave: (String, String, String) -> Unit = { _, _, _ -> },
  onDelete: (String) -> Unit = {},
  onToggleSms: (String) -> Unit = {},
  onToggleCall: (String) -> Unit = {}
) {
  val space = Ramisa.space
  val signals = Ramisa.signals
  var toRemove by rememberSaveable { mutableStateOf<String?>(null) }
  val alerting = contacts.count { it.smsEnabled }

  Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Box(contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        Modifier.widthIn(max = 560.dp).fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = space.gutter, end = space.gutter, top = space.gutter, bottom = space.section)
      ) {
        item {
          Row(verticalAlignment = Alignment.Bottom) {
            Text(
              if (isBangla) "আপনার মানুষ" else "Your people",
              style = MaterialTheme.typography.headlineLarge,
              modifier = Modifier.weight(1f).semantics { heading() }
            )
            Text("${contacts.size}/$max", style = MaterialTheme.typography.titleMedium, color = signals.ink2)
          }
          Text(
            when {
              contacts.isEmpty() -> if (isBangla) "যাঁদের আপনি বিশ্বাস করেন" else "The people you trust"
              else -> if (isBangla) "$alerting জন SOS SMS পাবেন" else "$alerting will get your SOS by SMS"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = signals.ink2
          )
          PlanetSystem(
            people = contacts.mapIndexed { i, c -> Orbiter(c.id, c.name, i, if (c.smsEnabled) LinkState.Sent else LinkState.Off) },
            description = contacts.joinToString { it.name }, core = Core.You,
            onAdd = { onShowAdd(true) }, openLabel = if (isBangla) "কাউকে যোগ করুন" else "Add someone",
            modifier = Modifier.fillMaxWidth().height(270.dp)
          )
          if (contacts.size < max) {
            Button(
              onClick = { onShowAdd(true) },
              shape = CircleShape,
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("fab_add_contact")
            ) {
              Icon(Icons.Filled.Add, null, Modifier.size(20.dp))
              Text(if (isBangla) "  কাউকে যোগ করুন" else "  Add someone", style = MaterialTheme.typography.titleSmall)
            }
          }
          if (contacts.isNotEmpty()) SectionLabel(if (isBangla) "কারা আছেন" else "Who’s here", Modifier.padding(top = space.section))
        }
        if (contacts.isNotEmpty()) item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            contacts.forEachIndexed { i, contact ->
              MemberRow(
                contact, i, isBangla,
                onToggleSms = { onToggleSms(contact.id) },
                onToggleCall = { onToggleCall(contact.id) },
                onDelete = { toRemove = contact.id }
              )
            }
          }
          Text(
            if (isBangla) "তালিকা শুধু এই ফোনে সংরক্ষিত।" else "Saved only on this phone.",
            style = MaterialTheme.typography.bodySmall, color = signals.ink2,
            modifier = Modifier.padding(top = space.row)
          )
        }
      }
    }
  }

  contacts.firstOrNull { it.id == toRemove }?.let { contact ->
    AlertDialog(
      onDismissRequest = { toRemove = null },
      title = { Text(if (isBangla) "${contact.name} কে সরাবেন?" else "Remove ${contact.name}?") },
      text = { Text(if (isBangla) "ভবিষ্যতের SOS-এ আর থাকবেন না।" else "They won't be part of future alerts.") },
      confirmButton = { TextButton(onClick = { toRemove = null; onDelete(contact.id) }) { Text(if (isBangla) "সরান" else "Remove", color = signals.alarmInk) } },
      dismissButton = { TextButton(onClick = { toRemove = null }) { Text(if (isBangla) "বাতিল" else "Cancel") } }
    )
  }
  if (showAdd) AddMemberSheet(isBangla, saving, feedback, onDismiss = { onShowAdd(false) }, onSave = onSave)
}

@Composable
private fun MemberRow(contact: EmergencyContact, kind: Int, isBangla: Boolean, onToggleSms: () -> Unit, onToggleCall: () -> Unit, onDelete: () -> Unit) {
  val signals = Ramisa.signals
  Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalMood.current.card).heightIn(min = 76.dp).padding(start = 10.dp, end = 4.dp).testTag("contact_item_${contact.id}"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    PlanetIcon(kind, size = 58.dp, link = if (contact.smsEnabled) LinkState.Sent else LinkState.Off)
    Column(Modifier.weight(1f).padding(start = 8.dp)) {
      Text(contact.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text("${contact.relationship} · ${contact.phone}", style = MaterialTheme.typography.bodySmall, color = signals.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    // Capability toggles as icons: filled ink = on, faint = off. Labels live in contentDescription.
    IconToggleButton(checked = contact.smsEnabled, onCheckedChange = { onToggleSms() }) {
      Icon(
        Icons.Outlined.Sms,
        contentDescription = if (isBangla) "SOS SMS" else "SOS SMS ${if (contact.smsEnabled) "on" else "off"}",
        tint = if (contact.smsEnabled) MaterialTheme.colorScheme.onSurface else signals.ink3.copy(alpha = 0.6f)
      )
    }
    IconToggleButton(checked = contact.callEnabled, onCheckedChange = { onToggleCall() }) {
      Icon(
        Icons.Outlined.Call,
        contentDescription = if (isBangla) "কল শর্টকাট" else "Call shortcut ${if (contact.callEnabled) "on" else "off"}",
        tint = if (contact.callEnabled) MaterialTheme.colorScheme.onSurface else signals.ink3.copy(alpha = 0.6f)
      )
    }
    IconButton(onClick = onDelete) {
      Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isBangla) "সরান" else "Remove", tint = signals.ink2)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddMemberSheet(isBangla: Boolean, saving: Boolean, feedback: String?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
  var name by rememberSaveable { mutableStateOf("") }
  var phone by rememberSaveable { mutableStateOf("") }
  var relationship by rememberSaveable { mutableStateOf("Mother") }
  val relationships = listOf(
    "Mother" to "মা", "Father" to "বাবা", "Sister" to "বোন", "Brother" to "ভাই",
    "Friend" to "বন্ধু", "Partner" to "সঙ্গী", "Guardian" to "অভিভাবক", "Other" to "অন্য"
  )
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(if (isBangla) "কাকে বিশ্বাস করেন?" else "Who do you trust?", style = MaterialTheme.typography.headlineSmall)
      OutlinedTextField(
        name, { name = it }, singleLine = true,
        label = { Text(if (isBangla) "নাম" else "Name") },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("dialog_input_name")
      )
      OutlinedTextField(
        phone, { phone = it }, singleLine = true,
        label = { Text(if (isBangla) "ফোন নম্বর" else "Phone number") },
        placeholder = { Text("+880 17XX-XXXXXX") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("dialog_input_phone")
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        relationships.forEach { (en, bn) ->
          val selected = relationship == en
          Surface(
            onClick = { relationship = en },
            shape = MaterialTheme.shapes.medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.heightIn(min = 40.dp)
          ) {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
              Text(if (isBangla) bn else en, style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
      feedback?.let { Text(it, color = Ramisa.signals.alarmInk, style = MaterialTheme.typography.bodySmall) }
      Button(
        onClick = { onSave(name, phone, relationship) },
        enabled = name.isNotBlank() && phone.isNotBlank() && !saving,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("dialog_btn_save")
      ) { Text(if (saving) "…" else if (isBangla) "গ্রহ যোগ করুন" else "Add their planet", style = MaterialTheme.typography.titleSmall) }
    }
  }
}

