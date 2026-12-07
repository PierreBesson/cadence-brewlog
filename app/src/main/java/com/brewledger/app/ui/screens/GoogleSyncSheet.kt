package com.brewledger.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.backup.AppBackupSnapshot
import com.brewledger.app.sync.SyncConfigState
import com.brewledger.app.sync.SyncStatus
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.theme.DialedInGreen
import com.brewledger.app.ui.theme.ExtractionOverColor
import com.brewledger.app.ui.theme.ExtractionUnderColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleSyncSheet(
    syncConfig: SyncConfigState,
    pendingSyncCount: Int,
    isBackupBusy: Boolean = false,
    pendingRestoreBackup: AppBackupSnapshot? = null,
    onDismiss: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onReconnect: () -> Unit,
    onSwitchAccount: () -> Unit = {},
    onRecreateSpreadsheet: () -> Unit,
    onLinkExistingSpreadsheet: (String) -> Unit = {},
    onOpenSpreadsheet: (String) -> Unit,
    onDisconnect: () -> Unit,
    onExportJson: () -> Unit = {},
    onImportJson: () -> Unit = {},
    onConfirmRestoreJson: (replaceExisting: Boolean) -> Unit = {},
    onCancelRestoreJson: () -> Unit = {},
    onExportBrewsCsv: () -> Unit = {},
    onExportBeansCsv: () -> Unit = {},
    onImportBrewsCsv: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isSyncing = syncConfig.syncStatus == SyncStatus.SYNCING
    val lang = LocalStrings.current.language
    var showLinkSheetSection by remember { mutableStateOf(false) }
    var sheetLinkInput by remember { mutableStateOf("") }

    val isFr = lang == AppLanguage.FRENCH
    val isZh = lang == AppLanguage.CHINESE

    // Restore JSON confirmation dialog
    if (pendingRestoreBackup != null) {
        val dateStr = remember(pendingRestoreBackup.exportedAtMillis) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(pendingRestoreBackup.exportedAtMillis))
        }
        AlertDialog(
            onDismissRequest = onCancelRestoreJson,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DataObject,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = {
                Text(
                    when {
                        isFr -> "Restaurer la sauvegarde JSON"
                        isZh -> "恢复 JSON 备份"
                        else -> "Restore JSON Backup"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when {
                            isFr -> "Sauvegarde du $dateStr :"
                            isZh -> "备份时间：$dateStr："
                            else -> "Backup from $dateStr:"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = buildString {
                            append("• ${pendingRestoreBackup.brews.size} ")
                            append(if (isFr) "extractions" else if (isZh) "条冲煮记录" else "brews")
                            append("\n• ${pendingRestoreBackup.beans.size} ")
                            append(if (isFr) "cafés" else if (isZh) "款咖啡豆" else "beans")
                            if (pendingRestoreBackup.telemetry.isNotEmpty()) {
                                append("\n• ${pendingRestoreBackup.telemetry.size} ")
                                append(if (isFr) "courbes Meticulous / filtre" else if (isZh) "条曲线数据" else "shot graphs")
                            }
                            if (pendingRestoreBackup.shotProfiles.isNotEmpty()) {
                                append("\n• ${pendingRestoreBackup.shotProfiles.size} ")
                                append(if (isFr) "profils d'extraction" else if (isZh) "个萃取曲线" else "shot profiles")
                            }
                            if (pendingRestoreBackup.equipment.isNotEmpty() || pendingRestoreBackup.preferences != null) {
                                append("\n• ")
                                append(
                                    when {
                                        isFr -> "Équipement, planning de versements & préférences"
                                        isZh -> "设备配置、注水计划与偏好设置"
                                        else -> "Equipment, pour schedule & app settings"
                                    }
                                )
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            isFr -> "« Fusionner » ajoute/met à jour sans effacer les entrées locales. « Tout remplacer » restaure à l'identique."
                            isZh -> "「合并」会保留本地独有记录并更新已有项；「完全替换」将完全恢复为备份状态。"
                            else -> "“Merge” adds and updates without deleting local entries. “Replace all” restores an exact 1:1 copy."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onConfirmRestoreJson(true) }) {
                        Text(
                            when {
                                isFr -> "Tout remplacer"
                                isZh -> "完全替换"
                                else -> "Replace all"
                            }
                        )
                    }
                    Button(onClick = { onConfirmRestoreJson(false) }) {
                        Text(
                            when {
                                isFr -> "Fusionner"
                                isZh -> "合并"
                                else -> "Merge"
                            }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestoreJson) {
                    Text(
                        when {
                            isFr -> "Annuler"
                            isZh -> "取消"
                            else -> "Cancel"
                        }
                    )
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TableChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = when {
                                isFr -> "Sauvegarde & Sync"
                                isZh -> "备份与同步"
                                else -> "Backup & Sync"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isFr -> "Google Sheets (restauration 100%) + JSON & CSV locaux"
                                isZh -> "Google Sheets（100% 完整恢复）+ 本地 JSON 与 CSV"
                                else -> "Google Sheets (100% restore) + Local JSON & CSV"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SyncStatusPill(syncConfig = syncConfig, pendingCount = pendingSyncCount)
            }

            // ---- Section 1: Google Sheets Auto-Sync ----
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = when {
                                isFr -> "Synchronisation Google Sheets"
                                isZh -> "Google Sheets 自动同步"
                                else -> "Auto-Sync to Google Sheets"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (syncConfig.isAutoSyncEnabled) {
                                when {
                                    isFr -> "Sauvegarde complète : extractions, cafés, courbes, matériel, profils et réglages. Reconnectez le même compte Google sur un nouveau téléphone pour tout restaurer."
                                    isZh -> "完整同步：冲煮记录、咖啡豆、萃取曲线、设备、配置与偏好。换新手机登录同一 Google 账号即可 100% 自动恢复。"
                                    else -> "Full backup: brews, beans, shot graphs, gear, profiles & settings. Sign into the same Google account on a new phone to restore 100%."
                                }
                            } else {
                                when {
                                    isFr -> "Désactivé par défaut. Activez pour créer ou retrouver automatiquement votre classeur Cadence sur Google Drive."
                                    isZh -> "默认关闭。开启后将自动创建或发现您 Google Drive 中的 Cadence 表格。"
                                    else -> "Off by default. Enable to auto-discover or create your BrewLog Dashboard spreadsheet in Google Drive."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = syncConfig.isAutoSyncEnabled,
                        enabled = !isSyncing,
                        onCheckedChange = onToggleAutoSync
                    )
                }
            }

            // Re-auth or Missing Spreadsheet warning banners
            if (syncConfig.syncStatus == SyncStatus.REAUTH_REQUIRED) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ExtractionOverColor)
                            Text(
                                text = if (isFr) "Autorisation Google requise" else if (isZh) "需要 Google 授权" else "Google authorization needed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = syncConfig.lastErrorMessage
                                ?: "Please reconnect your Google account to resume syncing.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = onReconnect) {
                            Text(if (isFr) "Reconnecter le compte Google" else if (isZh) "重新连接 Google 账号" else "Reconnect Google Account")
                        }
                    }
                }
            } else if (syncConfig.syncStatus == SyncStatus.SPREADSHEET_MISSING) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isFr) "Feuille introuvable sur Google Drive" else if (isZh) "在 Google Drive 中未找到表格" else "Spreadsheet not found in Google Drive",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isFr) {
                                "Le classeur lié a été supprimé ou déplacé. Créez un nouveau classeur et envoyez votre historique local."
                            } else {
                                "The previously linked workbook was deleted or moved. Create a fresh formatted workbook and push your local BrewLog history."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = onRecreateSpreadsheet, enabled = !isSyncing) {
                            Text(if (isFr) "Recréer le Google Sheet" else if (isZh) "重新创建表格" else "Recreate BrewLog Spreadsheet")
                        }
                    }
                }
            } else if (!syncConfig.lastErrorMessage.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = ExtractionUnderColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = syncConfig.lastErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Connected Spreadsheet & Sync Actions
            if (syncConfig.isAutoSyncEnabled || syncConfig.spreadsheetId != null || !syncConfig.accountEmail.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!syncConfig.accountEmail.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = syncConfig.accountEmail,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = syncConfig.spreadsheetTitle ?: "BrewLog — Coffee Dial-In Ledger",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        val lastSyncLabel = syncConfig.lastSyncedAtMillis?.let { ts ->
                            val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                            val prefix = if (isFr) "Dernière sync" else if (isZh) "上次同步" else "Last synced"
                            "$prefix ${fmt.format(Date(ts))}" +
                                (syncConfig.lastSyncSummary?.let { "  •  $it" }.orEmpty())
                        } ?: if (isFr) "Pas encore synchronisé" else if (isZh) "尚未同步" else "Not synced yet"

                        Text(
                            text = lastSyncLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (pendingSyncCount > 0 && syncConfig.isAutoSyncEnabled) {
                            Text(
                                text = when {
                                    isFr -> "$pendingSyncCount modification(s) en attente — sync auto dès que connecté"
                                    isZh -> "$pendingSyncCount 项更改待同步 — 联网后自动同步"
                                    else -> "$pendingSyncCount local change(s) queued — will sync automatically when online"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = ExtractionUnderColor,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing && syncConfig.isAutoSyncEnabled,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isFr) "Sync…" else if (isZh) "同步中…" else "Syncing…")
                                } else {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFr) "Synchroniser" else if (isZh) "立即同步" else "Sync Now")
                                }
                            }

                            val url = syncConfig.spreadsheetUrl
                            if (!url.isNullOrBlank()) {
                                FilledTonalButton(
                                    onClick = { onOpenSpreadsheet(url) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFr) "Ouvrir Sheet" else if (isZh) "打开表格" else "Open Sheet")
                                }
                            }
                        }

                        // Switch Google account & Disconnect buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSwitchAccount,
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwitchAccount,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isFr -> "Changer de compte"
                                        isZh -> "切换账号"
                                        else -> "Switch account"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onDisconnect,
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LinkOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isFr -> "Déconnecter"
                                        isZh -> "断开连接"
                                        else -> "Disconnect"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Optional manual Sheet URL / ID link fallback
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLinkSheetSection = !showLinkSheetSection }
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when {
                                        isFr -> "Lier une feuille existante par URL / ID"
                                        isZh -> "通过链接或 ID 关联已有表格"
                                        else -> "Link existing Sheet by URL or ID"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showLinkSheetSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = showLinkSheetSection) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = sheetLinkInput,
                                    onValueChange = { sheetLinkInput = it },
                                    singleLine = true,
                                    label = {
                                        Text(
                                            when {
                                                isFr -> "URL Google Sheets ou ID"
                                                isZh -> "Google Sheets 链接或表格 ID"
                                                else -> "Google Sheets URL or ID"
                                            }
                                        )
                                    },
                                    placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        onLinkExistingSpreadsheet(sheetLinkInput)
                                        sheetLinkInput = ""
                                        showLinkSheetSection = false
                                    },
                                    enabled = sheetLinkInput.isNotBlank() && !isSyncing,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        when {
                                            isFr -> "Lier et restaurer depuis cette feuille"
                                            isZh -> "关联并从此表格恢复"
                                            else -> "Link & Restore from Sheet"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- Section 2: Local Backup (JSON & CSV) ----
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SaveAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isFr -> "Sauvegarde locale (JSON & CSV)"
                                    isZh -> "本地备份（JSON 与 CSV）"
                                    else -> "Local Backup (JSON & CSV)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    isFr -> "JSON : sauvegarde complète 100% restaurable. CSV : compatible Excel / Numbers / Sheets."
                                    isZh -> "JSON：100% 完整可恢复备份。CSV：兼容 Excel / Numbers / 表格。"
                                    else -> "JSON: 100% full restorable backup. CSV: Excel / Numbers / Sheets compatible."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isBackupBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    // JSON full backup & restore row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportJson,
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isFr) "Exporter JSON" else if (isZh) "导出 JSON" else "Export JSON")
                        }
                        FilledTonalButton(
                            onClick = onImportJson,
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isFr) "Restaurer JSON" else if (isZh) "恢复 JSON" else "Restore JSON")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // CSV export / import row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportBrewsCsv,
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = when {
                                    isFr -> "CSV Journal"
                                    isZh -> "冲煮 CSV"
                                    else -> "Brews CSV"
                                },
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onExportBeansCsv,
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = when {
                                    isFr -> "CSV Cafés"
                                    isZh -> "豆单 CSV"
                                    else -> "Beans CSV"
                                },
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onImportBrewsCsv,
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = when {
                                    isFr -> "Importer CSV"
                                    isZh -> "导入 CSV"
                                    else -> "Import CSV"
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Security & Workbook Info Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = DialedInGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isFr -> "Privé, hors-ligne et restauration 100%"
                                isZh -> "隐私优先、离线可用与 100% 换机恢复"
                                else -> "Private, Offline-First & 100% Restore"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = when {
                            isFr -> "• Accès minimal (drive.file) : Cadence n'accède qu'au classeur qu'elle crée, jamais à vos autres fichiers Drive."
                            isZh -> "• 最小权限（drive.file）：Cadence 仅访问其创建的表格，绝不触碰您 Drive 中的其他文件。"
                            else -> "• Least-privilege access (drive.file): Cadence can only touch the spreadsheet it creates — never your other Google Drive files."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            isFr -> "• Changement de téléphone : connectez simplement le même compte Google — votre classeur existant est retrouvé automatiquement et tout est restauré (extractions, cafés, stock, courbes Meticulous, profils, matériel et préférences)."
                            isZh -> "• 更换手机：只需登录同一 Google 账号，即可自动找到已有表格并 100% 恢复所有记录、豆单库存、曲线、配置和设置。"
                            else -> "• Changing phones: just sign into the same Google account — your existing workbook is discovered automatically and 100% of your data is restored (brews, beans & bag weights, shot graphs, profiles, equipment & settings)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (syncConfig.isAutoSyncEnabled || syncConfig.spreadsheetId != null) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDisconnect, enabled = !isSyncing) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFr) "Déconnecter Google Sheets" else if (isZh) "断开 Google Sheets" else "Disconnect Google Sheets")
                    }
                    OutlinedButton(onClick = onDismiss) {
                        Text(if (isFr) "Fermer" else if (isZh) "完成" else "Done")
                    }
                }
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SyncStatusPill(
    syncConfig: SyncConfigState,
    pendingCount: Int
) {
    val (label, icon, tint) = when {
        !syncConfig.isAutoSyncEnabled -> Triple("Off", Icons.Filled.CloudOff, MaterialTheme.colorScheme.onSurfaceVariant)
        syncConfig.syncStatus == SyncStatus.SYNCING -> Triple("Syncing", Icons.Filled.CloudSync, MaterialTheme.colorScheme.secondary)
        syncConfig.syncStatus == SyncStatus.REAUTH_REQUIRED -> Triple("Reconnect", Icons.Filled.WarningAmber, ExtractionOverColor)
        syncConfig.syncStatus == SyncStatus.SPREADSHEET_MISSING -> Triple("Missing", Icons.Filled.WarningAmber, ExtractionOverColor)
        syncConfig.syncStatus == SyncStatus.ERROR -> Triple("Error", Icons.Filled.ErrorOutline, ExtractionOverColor)
        syncConfig.syncStatus == SyncStatus.OFFLINE_QUEUED || pendingCount > 0 ->
            Triple(if (pendingCount > 0) "$pendingCount queued" else "Queued", Icons.Filled.CloudQueue, ExtractionUnderColor)
        syncConfig.lastSyncedAtMillis != null -> Triple("Synced", Icons.Filled.CloudDone, DialedInGreen)
        else -> Triple("Ready", Icons.Filled.CheckCircle, DialedInGreen)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
