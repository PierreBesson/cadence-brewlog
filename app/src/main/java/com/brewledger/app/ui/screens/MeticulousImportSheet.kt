package com.brewledger.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousHistoryEntry
import com.brewledger.app.meticulous.MeticulousPourOverEntry
import com.brewledger.app.meticulous.MeticulousProfilePatcher
import com.brewledger.app.meticulous.MeticulousShotMapper
import com.brewledger.app.ui.components.MeticulousLogoIcon
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.theme.DialedInGreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeticulousImportSheet(
    config: MeticulousConfigState,
    history: List<MeticulousHistoryEntry>,
    pourOverHistory: List<MeticulousPourOverEntry> = emptyList(),
    importedShotIds: Set<String>,
    shotProfiles: List<ShotProfileEntity> = emptyList(),
    selectedProfileKey: String = "",
    currentDoseGrams: Double = 20.0,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefreshHistory: () -> Unit,
    onRefreshPourOverHistory: () -> Unit = {},
    onSyncProfiles: () -> Unit,
    onImportShotToLog: (MeticulousHistoryEntry) -> Unit,
    onImportAllShots: () -> Unit,
    onLoadShotIntoBrew: (MeticulousHistoryEntry) -> Unit,
    onImportPourOverToLog: (MeticulousPourOverEntry) -> Unit = {},
    onLoadPourOverIntoBrew: (MeticulousPourOverEntry) -> Unit = {},
    onPickShotJsonFile: () -> Unit,
    onSelectProfile: (ShotProfileEntity) -> Unit = {},
    onSaveProfile: (ShotProfileEntity, Boolean, MeticulousProfilePatcher.MeticulousProfileEdits?) -> Unit = { _, _, _ -> },
    onDeleteProfile: (ShotProfileEntity) -> Unit = {},
    onPushProfileToMachine: (ShotProfileEntity) -> Unit = {},
    onPickProfileJsonFile: () -> Unit = {},
    onImportMetProfilesUuid: suspend (String, Boolean) -> Result<ShotProfileEntity> = { _, _ ->
        Result.failure(UnsupportedOperationException("Not configured"))
    }
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showPourOverTab by remember { mutableStateOf(false) }
    var showCommunityBrowser by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ShotProfileEntity?>(null) }
    var showLinkImport by remember { mutableStateOf(false) }
    var linkInput by remember { mutableStateOf("") }
    var pushLinkToMachine by remember(config.baseUrl) { mutableStateOf(config.baseUrl.isNotBlank()) }
    var isImportingLink by remember { mutableStateOf(false) }

    val unimportedCount = history.count { entry ->
        val key = entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }
        key.isBlank() || key !in importedShotIds
    }
    val metProfiles = remember(shotProfiles) {
        shotProfiles.filter {
            !it.meticulousProfileId.isNullOrBlank() || !it.meticulousProfileJson.isNullOrBlank()
        }
    }

    LaunchedEffect(config.baseUrl) {
        if (config.baseUrl.isNotBlank()) {
            onRefreshHistory()
            onRefreshPourOverHistory()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Meticulous",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = config.machineName.ifBlank {
                            config.baseUrl.ifBlank { "Logs & Profiles" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (config.baseUrl.isNotBlank()) {
                    IconButton(
                        onClick = {
                            if (selectedTab == 0) {
                                onRefreshHistory()
                                onRefreshPourOverHistory()
                            } else {
                                onSyncProfiles()
                            }
                        },
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = strings.meticulousLogsTab,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "${strings.meticulousProfilesTab} (${metProfiles.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (selectedTab == 0) {
                // === TAB 0: EXTRACTION LOGS ===
                OutlinedButton(
                    onClick = onPickShotJsonFile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.meticulousImportShotJsonCta, maxLines = 1)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.weight(1f)
                    ) {
                        val tabs = listOf(
                            false to "Espresso (${history.size})",
                            true to "Pour-Over (${pourOverHistory.size})"
                        )
                        tabs.forEachIndexed { idx, (isPourOver, label) ->
                            SegmentedButton(
                                selected = showPourOverTab == isPourOver,
                                onClick = { showPourOverTab = isPourOver },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                    if (!showPourOverTab && config.baseUrl.isNotBlank() && unimportedCount > 0) {
                        Button(
                            onClick = onImportAllShots,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "All ($unimportedCount)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                if (showPourOverTab) {
                    when {
                        config.baseUrl.isBlank() -> {
                            Text(
                                text = "Configure your Meticulous Wi-Fi address in Beans & Gear to browse Dial Pour-Over sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        pourOverHistory.isEmpty() -> {
                            Text(
                                text = "No Pour-Over sessions found on Meticulous Dial. You can also record Filter curves live in Cadence using the Meticulous scale!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = pourOverHistory,
                                    key = { it.id.ifBlank { (it.dbKey ?: it.time).toString() } }
                                ) { po ->
                                    val poKey = po.id.takeIf { it.isNotBlank() }?.let { "pourover:$it" }
                                        ?: po.dbKey?.let { "pourover:$it" }.orEmpty()
                                    val alreadyImported = poKey.isNotBlank() && poKey in importedShotIds
                                    MeticulousPourOverRow(
                                        entry = po,
                                        alreadyImported = alreadyImported,
                                        isLoading = isLoading,
                                        onImportToLog = { onImportPourOverToLog(po) },
                                        onLoadIntoBrew = {
                                            onLoadPourOverIntoBrew(po)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when {
                        config.baseUrl.isBlank() -> {
                            Text(
                                text = "Configure your Meticulous machine Wi-Fi address in Beans & Gear to browse machine history, or use “${strings.meticulousImportShotJsonCta}” above for local log files.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        isLoading && history.isEmpty() -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Loading shots from Meticulous…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        history.isEmpty() -> {
                            Text(
                                text = "No shots returned from machine. Verify your phone and Meticulous are on the same Wi-Fi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = history,
                                    key = { it.id.ifBlank { (it.dbKey ?: it.time).toString() } }
                                ) { entry ->
                                    val shotKey = entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }
                                    val alreadyImported = shotKey.isNotBlank() && shotKey in importedShotIds
                                    MeticulousHistoryRow(
                                        entry = entry,
                                        alreadyImported = alreadyImported,
                                        isLoading = isLoading,
                                        onImportToLog = { onImportShotToLog(entry) },
                                        onLoadIntoBrew = {
                                            onLoadShotIntoBrew(entry)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // === TAB 1: PROFILES & METPROFILES.LINK COMMUNITY ===
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "community_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "metprofiles.link",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = strings.meticulousCommunitySubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showCommunityBrowser = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.meticulousBrowseCommunityCta, maxLines = 1)
                                }

                                val linkToggleLabel = when (strings.language) {
                                    AppLanguage.FRENCH -> "Importer par lien / UUID"
                                    AppLanguage.CHINESE -> "通过链接 / UUID 导入"
                                    AppLanguage.ENGLISH -> "Import by link / UUID"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showLinkImport = !showLinkImport }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = linkToggleLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = if (showLinkImport) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                AnimatedVisibility(visible = showLinkImport) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = linkInput,
                                            onValueChange = { linkInput = it },
                                            label = { Text(strings.meticulousImportByLinkHint) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (config.baseUrl.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { pushLinkToMachine = !pushLinkToMachine },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Checkbox(
                                                    checked = pushLinkToMachine,
                                                    onCheckedChange = { pushLinkToMachine = it }
                                                )
                                                Text(
                                                    text = strings.meticulousSaveToMachineLabel,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                scope.launch {
                                                    isImportingLink = true
                                                    val res = onImportMetProfilesUuid(
                                                        linkInput.trim(),
                                                        pushLinkToMachine && config.baseUrl.isNotBlank()
                                                    )
                                                    isImportingLink = false
                                                    if (res.isSuccess) {
                                                        linkInput = ""
                                                    }
                                                }
                                            },
                                            enabled = linkInput.isNotBlank() && !isImportingLink && !isLoading,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (isImportingLink) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(strings.meticulousImportProfileCta, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "machine_and_file_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onSyncProfiles,
                                enabled = config.baseUrl.isNotBlank() && !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.meticulousSyncMachineCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onPickProfileJsonFile,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.meticulousImportProfileJsonCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (metProfiles.isEmpty()) {
                        item(key = "empty_profiles") {
                            val emptyText = when (strings.language) {
                                AppLanguage.FRENCH ->
                                    "Aucun profil Meticulous enregistré. Parcourez metprofiles.link, importez un fichier .json ou synchronisez depuis votre machine."
                                AppLanguage.CHINESE ->
                                    "暂无已保存的 Meticulous 配方。请浏览 metprofiles.link、导入 .json 文件或从机器同步。"
                                AppLanguage.ENGLISH ->
                                    "No Meticulous profiles saved yet. Browse metprofiles.link, import a profile .json file, or sync from your machine."
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(
                            items = metProfiles,
                            key = { it.profileKey.ifBlank { it.id.toString() } }
                        ) { profile ->
                            MeticulousProfileCard(
                                profile = profile,
                                isSelected = profile.profileKey == selectedProfileKey,
                                machineConfigured = config.baseUrl.isNotBlank(),
                                isLoading = isLoading,
                                canDelete = shotProfiles.size > 1,
                                onUse = {
                                    onSelectProfile(profile)
                                    onDismiss()
                                },
                                onEdit = { editingProfile = profile },
                                onPushToMachine = { onPushProfileToMachine(profile) },
                                onDelete = { onDeleteProfile(profile) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showCommunityBrowser) {
        MetProfilesBrowserDialog(
            meticulousConfigured = config.baseUrl.isNotBlank(),
            onDismiss = { showCommunityBrowser = false },
            onImportProfile = onImportMetProfilesUuid,
            onEditProfile = { imported ->
                showCommunityBrowser = false
                editingProfile = imported
            },
            onUseProfile = { imported ->
                onSelectProfile(imported)
                showCommunityBrowser = false
                onDismiss()
            }
        )
    }

    editingProfile?.let { profileToEdit ->
        ShotProfileEditorSheet(
            initialProfile = profileToEdit,
            currentDoseGrams = currentDoseGrams,
            meticulousConfigured = config.baseUrl.isNotBlank(),
            onDismiss = { editingProfile = null },
            onSave = { updated, sync, edits ->
                onSaveProfile(updated, sync, edits)
                editingProfile = null
            },
            onDelete = if (profileToEdit.id != 0L && shotProfiles.size > 1) {
                {
                    onDeleteProfile(profileToEdit)
                    editingProfile = null
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun MeticulousProfileCard(
    profile: ShotProfileEntity,
    isSelected: Boolean,
    machineConfigured: Boolean,
    isLoading: Boolean,
    canDelete: Boolean,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onPushToMachine: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    val summary = remember(profile.meticulousProfileJson) {
        MeticulousShotMapper.extractProfileSummary(profile.meticulousProfileJson)
    }
    val useLabel = when (strings.language) {
        AppLanguage.FRENCH -> "Utiliser"
        AppLanguage.CHINESE -> "使用"
        AppLanguage.ENGLISH -> "Use"
    }
    val editLabel = when (strings.language) {
        AppLanguage.FRENCH -> "Modifier"
        AppLanguage.CHINESE -> "编辑"
        AppLanguage.ENGLISH -> "Edit"
    }
    val activeLabel = when (strings.language) {
        AppLanguage.FRENCH -> "Actif"
        AppLanguage.CHINESE -> "当前"
        AppLanguage.ENGLISH -> "Active"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MeticulousLogoIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSelected) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = DialedInGreen.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = activeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DialedInGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val specParts = buildList {
                        summary?.temperatureC?.let { add(BrewMath.formatTemp(it)) }
                        summary?.finalWeightG?.let { add("${BrewMath.formatGrams(it)}") }
                        summary?.stageCount?.takeIf { it > 0 }?.let { count ->
                            val unit = when (strings.language) {
                                AppLanguage.FRENCH -> if (count == 1) "étape" else "étapes"
                                AppLanguage.CHINESE -> "阶段"
                                AppLanguage.ENGLISH -> if (count == 1) "stage" else "stages"
                            }
                            add("$count $unit")
                        }
                        if (summary == null) {
                            add("1:${String.format(Locale.US, "%.1f", profile.defaultRatio)}")
                        }
                    }
                    Text(
                        text = specParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.description.isNotBlank()) {
                        Text(
                            text = profile.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onUse,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(useLabel, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(editLabel, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onPushToMachine,
                    enabled = machineConfigured && !profile.meticulousProfileJson.isNullOrBlank() && !isLoading,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = strings.meticulousPushToMachineCta,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = strings.deleteLabel,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeticulousPourOverRow(
    entry: MeticulousPourOverEntry,
    alreadyImported: Boolean,
    isLoading: Boolean,
    onImportToLog: () -> Unit,
    onLoadIntoBrew: () -> Unit
) {
    val title = entry.recipe?.profileName?.takeIf { it.isNotBlank() }
        ?: entry.name.ifBlank { "Pour-Over Session" }
    val timeMillis = if (entry.time in 1.0..10_000_000_000.0) {
        (entry.time * 1000.0).toLong()
    } else {
        entry.time.toLong()
    }
    val dateLabel = if (timeMillis > 0L) {
        SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timeMillis))
    } else {
        ""
    }
    val waterG = entry.measurements?.waterPouredG ?: entry.recipe?.targetWaterG
    val meta = buildList {
        if (dateLabel.isNotBlank()) add(dateLabel)
        waterG?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0fg water", it)) }
        if (entry.pours.isNotEmpty()) add("${entry.pours.size} pours")
    }.joinToString(" • ")

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (alreadyImported) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DialedInGreen.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = DialedInGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Imported",
                                style = MaterialTheme.typography.labelSmall,
                                color = DialedInGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLoadIntoBrew,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load in Filter", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onImportToLog,
                    enabled = !isLoading && !alreadyImported,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (alreadyImported) "Saved" else "Import",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MeticulousHistoryRow(
    entry: MeticulousHistoryEntry,
    alreadyImported: Boolean,
    isLoading: Boolean,
    onImportToLog: () -> Unit,
    onLoadIntoBrew: () -> Unit
) {
    val title = entry.profile?.name?.takeIf { it.isNotBlank() }
        ?: entry.name.ifBlank { "Espresso Shot" }
    val timeMillis = if (entry.time in 1.0..10_000_000_000.0) {
        (entry.time * 1000.0).toLong()
    } else {
        entry.time.toLong()
    }
    val dateLabel = if (timeMillis > 0L) {
        SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timeMillis))
    } else {
        ""
    }
    val meta = buildList {
        if (dateLabel.isNotBlank()) add(dateLabel)
        entry.profile?.temperature?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0f°C", it)) }
        entry.profile?.finalWeight?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0fg target", it)) }
    }.joinToString(" • ")

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (alreadyImported) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DialedInGreen.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = DialedInGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Imported",
                                style = MaterialTheme.typography.labelSmall,
                                color = DialedInGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLoadIntoBrew,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load in Brew", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onImportToLog,
                    enabled = !isLoading && !alreadyImported,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (alreadyImported) "Saved" else "Import",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
