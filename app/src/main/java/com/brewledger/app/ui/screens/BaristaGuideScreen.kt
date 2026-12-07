package com.brewledger.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brewledger.app.data.DialInGuideData
import com.brewledger.app.data.SensoryDimension
import com.brewledger.app.data.TasteDiagnosis
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.update.AppUpdateUiState

private val SENSORY_SCORE_COLORS = listOf(
    Color(0xFFC95B49), // 1 - Terracotta
    Color(0xFFD48A3B), // 2 - Warm Amber
    Color(0xFFC9A441), // 3 - Ochre Gold
    Color(0xFF6AA06E), // 4 - Sage Green
    Color(0xFF2E8B57)  // 5 - Emerald
)

private data class GuidePourLine(
    val number: Int,
    val time: String,
    val totalGrams: String,
    val deltaGrams: String,
    val labelEn: String,
    val labelFr: String,
    val labelZh: String
)

private val SUBSTANCE_5_POURS = listOf(
    GuidePourLine(1, "0:00", "30g", "+30g", "Bloom", "Bloom", "闷蒸"),
    GuidePourLine(2, "0:30", "70g", "+40g", "Pour 2 • Spiral", "Versement 2 • Spirale", "第 2 段 • 螺旋注水"),
    GuidePourLine(3, "1:00", "110g", "+40g", "Pour 3 • Spiral", "Versement 3 • Spirale", "第 3 段 • 螺旋注水"),
    GuidePourLine(4, "1:30", "160g", "+50g", "Pour 4 • Spiral", "Versement 4 • Spirale", "第 4 段 • 螺旋注水"),
    GuidePourLine(5, "2:00", "200g", "+40g", "Final pour • 3:00–3:15", "Versement final • 3:00–3:15", "尾段注水 • 3:00–3:15")
)

@Composable
fun BaristaGuideScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    currentVersionName: String,
    updateState: AppUpdateUiState,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenBackupSheet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val diagnoses = remember(strings.language) {
        listOf(
            TasteDiagnosis.SOUR_FAST,
            TasteDiagnosis.BITTER_SLOW,
            TasteDiagnosis.SOUR_BITTER,
            TasteDiagnosis.HOLLOW_MUTE
        ).map { DialInGuideData.prescription(it, mode = null, lang = strings.language) }
    }
    var selectedDiagnosisIndex by remember { mutableStateOf(0) }
    val selected = diagnoses[selectedDiagnosisIndex.coerceIn(0, diagnoses.lastIndex)]
    var selectedSensoryDimension by remember { mutableStateOf(SensoryDimension.SWEETNESS) }
    var settingsExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Interactive Taste-to-Adjustment Compass (shared DialInGuideData)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.adjustByTasteEyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    diagnoses.take(2).forEachIndexed { idx, item ->
                        FilterChip(
                            selected = selectedDiagnosisIndex == idx,
                            onClick = { selectedDiagnosisIndex = idx },
                            label = { Text(item.title) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    diagnoses.drop(2).forEachIndexed { offset, item ->
                        val idx = offset + 2
                        FilterChip(
                            selected = selectedDiagnosisIndex == idx,
                            onClick = { selectedDiagnosisIndex = idx },
                            label = { Text(item.title) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selected.symptom,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        selected.steps.forEach { step ->
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Interactive Color-Coded Sensory Scale (1–5) by Category
        SensoryScaleCompassCard(
            selectedDimension = selectedSensoryDimension,
            onSelectDimension = { selectedSensoryDimension = it }
        )

        // Substance Filter V60 5-Pour Method (Line-by-Line)
        SubstanceFilterMethodCard(language = strings.language)

        // Substance Café Espresso Method + Website Link
        SubstanceEspressoMethodCard(
            language = strings.language,
            onOpenSubstanceWebsite = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.substancecafe.com/"))
                    )
                }
            }
        )

        // Discrete, folded-by-default App Settings (Language + GitHub Releases Auto-Updater)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsExpanded = !settingsExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.appSettingsEyebrow,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${currentLanguage.nativeName} • v$currentVersionName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (settingsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = settingsExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Language Picker
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.languageLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = currentLanguage == lang,
                                        onClick = { onSelectLanguage(lang) },
                                        label = { Text(lang.nativeName) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // App Updates (GitHub Releases)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.appUpdatesLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${strings.currentVersionPrefix} v$currentVersionName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val statusText = when (updateState) {
                                is AppUpdateUiState.Checking -> strings.checkingUpdatesLabel
                                is AppUpdateUiState.UpToDate -> strings.upToDateLabel
                                is AppUpdateUiState.Available -> "${strings.updateAvailableTitle}: ${updateState.info.tagName}"
                                is AppUpdateUiState.Downloading -> strings.downloadingUpdateLabel
                                is AppUpdateUiState.ReadyToInstall -> "${strings.updateAvailableTitle}: ${updateState.info.tagName}"
                                is AppUpdateUiState.Error -> updateState.message
                                AppUpdateUiState.Idle -> null
                            }
                            if (statusText != null) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (updateState is AppUpdateUiState.Error) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                )
                            }

                            val hasPendingUpdate = updateState is AppUpdateUiState.Available ||
                                updateState is AppUpdateUiState.ReadyToInstall
                            OutlinedButton(
                                onClick = {
                                    if (hasPendingUpdate) onOpenUpdateDialog() else onCheckForUpdates()
                                },
                                enabled = updateState !is AppUpdateUiState.Checking &&
                                    updateState !is AppUpdateUiState.Downloading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (hasPendingUpdate) {
                                        strings.downloadAndInstallCta
                                    } else {
                                        strings.checkForUpdatesCta
                                    }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Backup & Export (JSON / CSV / Google Sheets)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = when (currentLanguage) {
                                    AppLanguage.FRENCH -> "Sauvegarde & Export"
                                    AppLanguage.CHINESE -> "备份与导出"
                                    AppLanguage.ENGLISH -> "Backup & Export"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(
                                onClick = onOpenBackupSheet,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when (currentLanguage) {
                                        AppLanguage.FRENCH -> "Google Sheets, JSON & CSV"
                                        AppLanguage.CHINESE -> "Google Sheets、JSON 与 CSV"
                                        AppLanguage.ENGLISH -> "Google Sheets, JSON & CSV"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SensoryScaleCompassCard(
    selectedDimension: SensoryDimension,
    onSelectDimension: (SensoryDimension) -> Unit
) {
    val strings = LocalStrings.current
    val bands = listOf(
        Triple(listOf(1, 2), SENSORY_SCORE_COLORS[0], DialInGuideData.sensoryScoreHint(selectedDimension, 1, strings.language)),
        Triple(listOf(3), SENSORY_SCORE_COLORS[2], DialInGuideData.sensoryScoreHint(selectedDimension, 3, strings.language)),
        Triple(listOf(4, 5), SENSORY_SCORE_COLORS[4], DialInGuideData.sensoryScoreHint(selectedDimension, 5, strings.language))
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.sensoryScaleEyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(strings.sensoryScaleTitle, style = MaterialTheme.typography.titleLarge)
            }

            // 4 Sensory Category Tabs (2x2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SensoryDimension.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { dim ->
                            FilterChip(
                                selected = selectedDimension == dim,
                                onClick = { onSelectDimension(dim) },
                                label = {
                                    Text(
                                        text = DialInGuideData.sensoryDimensionName(dim, strings.language),
                                        fontWeight = if (selectedDimension == dim) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 1 -> 5 Color-Coded Scale with Description per Band for the Selected Category
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bands.forEach { (scores, bandColor, rawHint) ->
                    val cleanDesc = rawHint
                        .substringAfter("：", rawHint.substringAfter(": ", rawHint))
                        .trim()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, bandColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                scores.forEach { score ->
                                    val c = SENSORY_SCORE_COLORS[score - 1]
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = score.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = cleanDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubstanceFilterMethodCard(language: AppLanguage) {
    val strings = LocalStrings.current
    val specs = listOf("12g", "200g", "91°C", "Hario V60", "CAFEC Abaca", "2GH/1KH", "3:00–3:15")
    val prepNote = when (language) {
        AppLanguage.FRENCH -> "Versements rapides de 3–4s en spirale."
        AppLanguage.CHINESE -> "每段快速 3–4 秒螺旋注水。"
        AppLanguage.ENGLISH -> "Fast 3–4s spiral pours."
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.filterMethodEyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(strings.filterMethodTitle, style = MaterialTheme.typography.titleLarge)
            }

            // Compact Spec Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                specs.forEach { spec ->
                    GuideSpecPill(spec)
                }
            }

            // Line-by-line 5-Pour Schedule
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SUBSTANCE_5_POURS.forEachIndexed { idx, pour ->
                        val stepLabel = when (language) {
                            AppLanguage.FRENCH -> pour.labelFr
                            AppLanguage.CHINESE -> pour.labelZh
                            AppLanguage.ENGLISH -> pour.labelEn
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = pour.number.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = pour.time,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.width(38.dp)
                            )
                            Text(
                                text = stepLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${pour.totalGrams} (${pour.deltaGrams})",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < SUBSTANCE_5_POURS.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            Text(
                text = prepNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SubstanceEspressoMethodCard(
    language: AppLanguage,
    onOpenSubstanceWebsite: () -> Unit
) {
    val strings = LocalStrings.current
    val specs = listOf("20g", "91°C", "18–20s bloom", "1:2.2–1:2.7", "~28s")
    val detailRows = when (language) {
        AppLanguage.FRENCH -> listOf(
            "Préparation" to "Panier propre et sec, répartition à la paume, irrigateur Hog une fois, puis tassage droit.",
            "Repos" to "1 semaine après torréfaction en filtre, 10+ jours en espresso ; congeler les doses au pic.",
            "Dégustation" to "Bien mélanger la tasse, goûter chaud → tiède → froid."
        )
        AppLanguage.CHINESE -> listOf(
            "粉饼准备" to "保持粉碗干燥洁净，手掌轻拍布粉，Hog 针一次进出后水平压粉。",
            "养豆建议" to "手冲养豆 1 周、意式 10 天以上；赏味巅峰期冷冻分装单份豆。",
            "品鉴仪式" to "充分搅拌咖啡液，按热 → 温 → 凉顺序品尝。"
        )
        AppLanguage.ENGLISH -> listOf(
            "Puck Prep" to "Clean dry basket, palm tap distribution, Hog puck irrigator once in & out, then level tamp.",
            "Resting" to "Rest 1 week after roast for filter, 10+ days for espresso; freeze peak doses.",
            "Tasting" to "Stir the cup well and taste hot → warm → cool."
        )
    }
    val linkLabel = when (language) {
        AppLanguage.FRENCH -> "Découvrir Substance Café (substancecafe.com)"
        AppLanguage.CHINESE -> "访问 Substance Café 官网 (substancecafe.com)"
        AppLanguage.ENGLISH -> "Visit Substance Café (substancecafe.com)"
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.espressoMethodEyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(strings.espressoMethodTitle, style = MaterialTheme.typography.titleLarge)
            }

            // Compact Spec Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                specs.forEach { spec ->
                    GuideSpecPill(spec)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    detailRows.forEachIndexed { idx, (label, desc) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < detailRows.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenSubstanceWebsite,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = linkLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun GuideSpecPill(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
