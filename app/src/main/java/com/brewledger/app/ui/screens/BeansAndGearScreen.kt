package com.brewledger.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.EquipmentProfileEntity
import com.brewledger.app.data.PourSchedulePreferences
import com.brewledger.app.data.RoastLevel
import com.brewledger.app.data.SavedPourStep
import com.brewledger.app.meticulous.DiscoveredMachine
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousConnectionStatus
import com.brewledger.app.meticulous.MeticulousLiveState
import com.brewledger.app.scanner.BagScanEngine
import com.brewledger.app.scanner.BagScanResult
import com.brewledger.app.scanner.CoffeeBagScanCoordinator
import com.brewledger.app.ui.components.FlavorTagIcon
import com.brewledger.app.ui.components.PortafilterIcon
import com.brewledger.app.ui.components.ProcessTagIcon
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.BeanLocalizer
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.i18n.roastLevelLabel
import com.brewledger.app.ui.i18n.storageStateLabel
import com.brewledger.app.ui.theme.DialedInGreen
import com.brewledger.app.ui.theme.ExtractionUnderColor
import com.brewledger.app.update.AppUpdateUiState
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AppSettingsUi(
    val currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    val onSelectLanguage: (AppLanguage) -> Unit = {},
    val currentVersionName: String = "",
    val updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    val onCheckForUpdates: () -> Unit = {},
    val onOpenUpdateDialog: () -> Unit = {},
    val onOpenBackupSheet: () -> Unit = {}
)

private enum class BeansViewTab {
    SHELF, CATALOG
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeansAndGearScreen(
    beans: List<CoffeeBeanEntity>,
    brews: List<BrewEntryEntity>,
    equipment: EquipmentProfileEntity?,
    customPourSchedule: List<SavedPourStep>?,
    scrollToPourScheduleTrigger: Int,
    bagScanCoordinator: CoffeeBagScanCoordinator? = null,
    onSavePourSchedule: (List<SavedPourStep>) -> Unit,
    onResetPourSchedule: () -> Unit,
    onBrewWithBean: (CoffeeBeanEntity) -> Unit,
    onSaveBean: (CoffeeBeanEntity, Boolean) -> Unit,
    onDeleteBean: (CoffeeBeanEntity) -> Unit,
    onAddBeanToShelf: (CoffeeBeanEntity, Double) -> Unit = { _, _ -> },
    onRemoveBeanFromShelf: (CoffeeBeanEntity) -> Unit = {},
    onUpdateBeanRemainingGrams: (CoffeeBeanEntity, Double) -> Unit = { _, _ -> },
    onSaveEquipment: (EquipmentProfileEntity) -> Unit,
    meticulousConfig: MeticulousConfigState = MeticulousConfigState(),
    meticulousLiveState: MeticulousLiveState = MeticulousLiveState(),
    discoveredMachines: List<DiscoveredMachine> = emptyList(),
    isScanningMachines: Boolean = false,
    isLoadingMeticulous: Boolean = false,
    meticulousTestMessage: String? = null,
    onToggleMeticulousEnabled: (Boolean) -> Unit = {},
    onToggleMeticulousAutoFill: (Boolean) -> Unit = {},
    onSaveMeticulousUrl: (String, String?) -> Unit = { _, _ -> },
    onTestMeticulousConnection: (String) -> Unit = {},
    onStartMeticulousScan: () -> Unit = {},
    onStopMeticulousScan: () -> Unit = {},
    onSyncMeticulousProfiles: () -> Unit = {},
    onCreateCadencePourOverProfile: () -> Unit = {},
    onOpenMeticulousImport: () -> Unit = {},
    onPickMeticulousShotFile: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {},
    appSettings: AppSettingsUi? = null,
    showSection: Int = 0, // 0 = Beans, 1 = Gear & Setup
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var activeTab by rememberSaveable { mutableStateOf(BeansViewTab.SHELF) }
    var editingBean by remember { mutableStateOf<CoffeeBeanEntity?>(null) }
    var isCreatingNewBean by remember { mutableStateOf(false) }
    var showBagScanner by remember { mutableStateOf(false) }
    var pendingScanResult by remember { mutableStateOf<BagScanResult?>(null) }
    var beanToAddToShelf by remember { mutableStateOf<CoffeeBeanEntity?>(null) }

    var editableSchedule by remember(customPourSchedule, strings.language) {
        mutableStateOf(
            (customPourSchedule ?: PourSchedulePreferences.defaultSubstanceSteps())
                .map {
                    Triple(
                        it.startSeconds.toString(),
                        it.targetGrams.toString(),
                        BeanLocalizer.localizePourNote(it.note, strings.language)
                    )
                }
        )
    }

    var machine by remember(equipment?.id, equipment?.machine) {
        mutableStateOf(equipment?.machine?.ifBlank { "Meticulous" } ?: "Meticulous")
    }
    var grinder by remember(equipment?.id, equipment?.grinder) { mutableStateOf(equipment?.grinder.orEmpty()) }
    var basket by remember(equipment?.id, equipment?.basket) { mutableStateOf(equipment?.basket.orEmpty()) }
    var waterProfile by remember(equipment?.id, equipment?.waterProfile) {
        mutableStateOf(equipment?.waterProfile.orEmpty())
    }
    var waterTds by remember(equipment?.id, equipment?.waterTdsPpm) {
        mutableStateOf(equipment?.waterTdsPpm?.toString().orEmpty())
    }
    var filterDripper by remember(equipment?.id, equipment?.filterDripper) {
        mutableStateOf(equipment?.filterDripper?.ifBlank { "Hario V60" } ?: "Hario V60")
    }
    var filterGrinder by remember(equipment?.id, equipment?.filterGrinder) {
        mutableStateOf(equipment?.filterGrinder.orEmpty())
    }
    var filterWaterProfile by remember(equipment?.id, equipment?.filterWaterProfile) {
        mutableStateOf(equipment?.filterWaterProfile.orEmpty())
    }
    var filterWaterTds by remember(equipment?.id, equipment?.filterWaterTdsPpm) {
        mutableStateOf(equipment?.filterWaterTdsPpm?.toString().orEmpty())
    }
    var accessories by remember(equipment?.id, equipment?.otherAccessories) {
        mutableStateOf(equipment?.otherAccessories.orEmpty())
    }

    var beanSearchQuery by remember { mutableStateOf("") }
    var selectedProcessFilter by remember { mutableStateOf<String?>(null) }
    var selectedFlavorFilter by remember { mutableStateOf<String?>(null) }
    var dialedInOnly by remember { mutableStateOf(false) }

    val beanVoiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                beanSearchQuery = spoken
            }
        }
    }

    val dialedInBeanIds = remember(brews) {
        brews.filter { it.isDialedIn }.mapNotNull { it.coffeeBeanId }.toSet()
    }

    val allShelfBeansCount = remember(beans) { beans.count { it.isOnShelf } }
    val allCatalogBeansCount = remember(beans) {
        beans.count { it.isSubstanceCatalog || it.catalogSource.isNotBlank() }
    }

    val tabBeans = remember(beans, activeTab) {
        when (activeTab) {
            BeansViewTab.SHELF -> beans.filter { it.isOnShelf }
            BeansViewTab.CATALOG -> beans.filter { it.isSubstanceCatalog || it.catalogSource.isNotBlank() }
        }
    }

    val availableProcesses = remember(tabBeans, strings.language) {
        val present = tabBeans.map { BeanLocalizer.localize(it, strings.language).processCategory }.toSet()
        listOf("washed", "natural", "hybrid", "honey").filter { it in present }
    }
    val availableFlavors = remember(tabBeans, strings.language) {
        val present = tabBeans.map { BeanLocalizer.localize(it, strings.language).flavorProfile }.toSet()
        listOf("floral", "fruity", "chocolate").filter { it in present }
    }

    val filteredBeans = remember(
        tabBeans,
        beanSearchQuery,
        selectedProcessFilter,
        selectedFlavorFilter,
        dialedInOnly,
        dialedInBeanIds,
        strings.language
    ) {
        val q = beanSearchQuery.trim().lowercase(Locale.ROOT)
        tabBeans.filter { bean ->
            val localized = BeanLocalizer.localize(bean, strings.language)
            val matchesProcess = selectedProcessFilter == null || localized.processCategory == selectedProcessFilter
            val matchesFlavor = selectedFlavorFilter == null || localized.flavorProfile == selectedFlavorFilter
            val matchesDialedIn = !dialedInOnly || bean.id in dialedInBeanIds
            val matchesQuery = q.isEmpty() ||
                BeanLocalizer.allSearchableTextFor(bean.name).lowercase(Locale.ROOT).contains(q) ||
                localized.name.lowercase(Locale.ROOT).contains(q) ||
                localized.roaster.lowercase(Locale.ROOT).contains(q) ||
                localized.origin.lowercase(Locale.ROOT).contains(q) ||
                localized.process.lowercase(Locale.ROOT).contains(q) ||
                localized.variety.lowercase(Locale.ROOT).contains(q) ||
                localized.tastingNotes.lowercase(Locale.ROOT).contains(q) ||
                bean.roaster.lowercase(Locale.ROOT).contains(q) ||
                bean.origin.lowercase(Locale.ROOT).contains(q) ||
                bean.tastingNotes.lowercase(Locale.ROOT).contains(q)
            matchesProcess && matchesFlavor && matchesDialedIn && matchesQuery
        }
    }

    val catalogGroupedBySource = remember(filteredBeans, activeTab) {
        if (activeTab != BeansViewTab.CATALOG) {
            emptyMap()
        } else {
            filteredBeans.groupBy { it.catalogSource.ifBlank { strings.substanceCoffeesTitle } }
        }
    }
    val hasActiveBeanFilter = beanSearchQuery.isNotBlank() ||
        selectedProcessFilter != null ||
        selectedFlavorFilter != null ||
        dialedInOnly

    LaunchedEffect(scrollToPourScheduleTrigger) {
        if (scrollToPourScheduleTrigger > 0 && showSection == 1) {
            kotlinx.coroutines.delay(80)
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems > 0) {
                listState.animateScrollToItem((totalItems - 2).coerceAtLeast(0))
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (showSection == 0) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.coffeeShelfTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = strings.coffeeShelfSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            pendingScanResult = null
                            isCreatingNewBean = true
                            editingBean = CoffeeBeanEntity(
                                name = "",
                                roastDateEpochMillis = System.currentTimeMillis(),
                                isSubstanceCatalog = false,
                                isOnShelf = true,
                                remainingGrams = 250.0,
                                bagWeightGrams = 250.0
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addBeanCta, maxLines = 1)
                    }
                }
            }
        }

        // Shelf vs Catalog Segmented Switcher
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(BeansViewTab.SHELF, "${strings.shelfTabLabel} ($allShelfBeansCount)", Icons.Filled.Inventory2),
                        Triple(BeansViewTab.CATALOG, "${strings.catalogTabLabel} ($allCatalogBeansCount)", Icons.Filled.Storefront)
                    ).forEach { (tab, label, icon) ->
                        val selected = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeTab = tab }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Search & Filter Controls (no "Search"/"Rechercher" word + speech-to-text mic)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = beanSearchQuery,
                    onValueChange = { beanSearchQuery = it },
                    placeholder = { Text(strings.searchBeansPlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (beanSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { beanSearchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.clearFiltersCta)
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, strings.speakSearchContentDesc)
                                    }
                                    try {
                                        beanVoiceSearchLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "Speech recognition not available on this device",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = strings.speakSearchContentDesc,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedProcessFilter == null && selectedFlavorFilter == null && !dialedInOnly,
                        onClick = {
                            selectedProcessFilter = null
                            selectedFlavorFilter = null
                            dialedInOnly = false
                        },
                        label = { Text(strings.filterAllMethods) }
                    )

                    if (dialedInBeanIds.isNotEmpty()) {
                        FilterChip(
                            selected = dialedInOnly,
                            onClick = { dialedInOnly = !dialedInOnly },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(strings.dialedInLabel) }
                        )
                    }

                    availableProcesses.forEach { proc ->
                        val label = BeanLocalizer.processCategoryLabel(proc, strings.language)
                        if (label.isNotBlank()) {
                            FilterChip(
                                selected = selectedProcessFilter == proc,
                                onClick = {
                                    selectedProcessFilter = if (selectedProcessFilter == proc) null else proc
                                },
                                leadingIcon = { ProcessTagIcon(proc, size = 14.dp) },
                                label = { Text(label) }
                            )
                        }
                    }

                    availableFlavors.forEach { flavor ->
                        val label = BeanLocalizer.flavorProfileLabel(flavor, strings.language)
                        if (label.isNotBlank()) {
                            FilterChip(
                                selected = selectedFlavorFilter == flavor,
                                onClick = {
                                    selectedFlavorFilter = if (selectedFlavorFilter == flavor) null else flavor
                                },
                                leadingIcon = { FlavorTagIcon(flavor, size = 14.dp) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == BeansViewTab.SHELF && allShelfBeansCount == 0 && !hasActiveBeanFilter) {
            item {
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
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = strings.emptyShelfTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.emptyShelfBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { activeTab = BeansViewTab.CATALOG },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.browseCatalogCta)
                            }
                            Button(
                                onClick = {
                                    isCreatingNewBean = true
                                    editingBean = CoffeeBeanEntity(
                                        name = "",
                                        roastDateEpochMillis = System.currentTimeMillis(),
                                        isSubstanceCatalog = false,
                                        isOnShelf = true,
                                        remainingGrams = 250.0,
                                        bagWeightGrams = 250.0
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.addBeanCta)
                            }
                        }
                    }
                }
            }
        } else if (hasActiveBeanFilter && filteredBeans.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.noMatchingBeansTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                beanSearchQuery = ""
                                selectedProcessFilter = null
                                selectedFlavorFilter = null
                                dialedInOnly = false
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.clearFiltersCta)
                        }
                    }
                }
            }
        }

        if (activeTab == BeansViewTab.SHELF) {
            items(filteredBeans, key = { "shelf-${it.id}" }) { bean ->
                val beanBrews = brews.filter { it.coffeeBeanId == bean.id }
                val dialedInEspresso = beanBrews.firstOrNull {
                    it.isDialedIn && BrewMode.fromNameOrDefault(it.brewMethod) == BrewMode.ESPRESSO
                }
                val dialedInFilter = beanBrews.firstOrNull {
                    it.isDialedIn && BrewMode.fromNameOrDefault(it.brewMethod) == BrewMode.FILTER
                }
                BeanLedgerCard(
                    bean = bean,
                    isCatalogView = false,
                    shotCount = beanBrews.size,
                    dialedInEspresso = dialedInEspresso,
                    dialedInFilter = dialedInFilter,
                    onBrewClick = { onBrewWithBean(bean) },
                    onEditClick = {
                        isCreatingNewBean = false
                        editingBean = bean
                    },
                    onAddToShelfClick = { beanToAddToShelf = bean },
                    onAdjustRemainingGrams = { delta ->
                        val current = bean.remainingGrams ?: 0.0
                        onUpdateBeanRemainingGrams(bean, (current + delta).coerceAtLeast(0.0))
                    },
                    onMarkEmpty = { onRemoveBeanFromShelf(bean) }
                )
            }
        } else {
            catalogGroupedBySource.forEach { (sourceName, sourceBeans) ->
                item(key = "catalog-header-$sourceName") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sourceName,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${sourceBeans.size} ${strings.lotsSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                items(sourceBeans, key = { "catalog-${it.id}" }) { bean ->
                    val beanBrews = brews.filter { it.coffeeBeanId == bean.id }
                    val dialedInEspresso = beanBrews.firstOrNull {
                        it.isDialedIn && BrewMode.fromNameOrDefault(it.brewMethod) == BrewMode.ESPRESSO
                    }
                    val dialedInFilter = beanBrews.firstOrNull {
                        it.isDialedIn && BrewMode.fromNameOrDefault(it.brewMethod) == BrewMode.FILTER
                    }
                    BeanLedgerCard(
                        bean = bean,
                        isCatalogView = true,
                        shotCount = beanBrews.size,
                        dialedInEspresso = dialedInEspresso,
                        dialedInFilter = dialedInFilter,
                        onBrewClick = { onBrewWithBean(bean) },
                        onEditClick = {
                            isCreatingNewBean = false
                            editingBean = bean
                        },
                        onAddToShelfClick = { beanToAddToShelf = bean }
                    )
                }
            }
        }
        } else {
        // === GEAR & SETUP SUB-TAB ===

        // Appearance (Light / Dark) card (moved out of top bar for calmer header)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.themeLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isDarkTheme,
                            onClick = { if (isDarkTheme) onToggleTheme() },
                            label = { Text(strings.lightThemeLabel) }
                        )
                        FilterChip(
                            selected = isDarkTheme,
                            onClick = { if (!isDarkTheme) onToggleTheme() },
                            label = { Text(strings.darkThemeLabel) }
                        )
                    }
                }
            }
        }

        if (appSettings != null) {
            item {
                AppSettingsCard(appSettings = appSettings)
            }
        }

        // Equipment & Water Chemistry Setup (Separate Espresso & Filter sections)
        item {
            Text(strings.equipmentAndWaterTitle, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = strings.equipmentSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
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
                    // === ESPRESSO SECTION ===
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            PortafilterIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.modeEspresso.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = machine,
                        onValueChange = { machine = it },
                        label = { Text(strings.espressoMachineLabel) },
                        placeholder = { Text("Meticulous") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = grinder,
                        onValueChange = { grinder = it },
                        label = { Text(strings.grinderLabel) },
                        placeholder = { Text("e.g., Niche Zero, EK43, Lagom P100") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = basket,
                        onValueChange = { basket = it },
                        label = { Text(strings.basketLabel) },
                        placeholder = { Text("e.g., 18g VST, 20g IMS Precision") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = waterProfile,
                            onValueChange = { waterProfile = it },
                            label = { Text(strings.waterProfileLabel) },
                            placeholder = { Text("Soft Low-KH / TWW") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = waterTds,
                            onValueChange = { if (it.length <= 4) waterTds = it.filter(Char::isDigit) },
                            label = { Text("TDS ppm") },
                            placeholder = { Text("45") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // === FILTER SECTION ===
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.FilterAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.modeFilter.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = filterDripper,
                        onValueChange = { filterDripper = it },
                        label = { Text(strings.dripperLabel) },
                        placeholder = { Text("Hario V60") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = filterGrinder,
                        onValueChange = { filterGrinder = it },
                        label = { Text("${strings.modeFilter} ${strings.grinderLabel}") },
                        placeholder = { Text("e.g., Comandante C40, ZP6, Ode Gen 2") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = filterWaterProfile,
                            onValueChange = { filterWaterProfile = it },
                            label = { Text("${strings.modeFilter} ${strings.waterProfileLabel}") },
                            placeholder = { Text("2GH/1KH / Volvic") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = filterWaterTds,
                            onValueChange = { if (it.length <= 4) filterWaterTds = it.filter(Char::isDigit) },
                            label = { Text("TDS ppm") },
                            placeholder = { Text("45") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedTextField(
                        value = accessories,
                        onValueChange = { accessories = it },
                        label = { Text(strings.accessoriesLabel) },
                        placeholder = { Text("e.g., WDT, Hog tool, CAFEC Abaca") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveEquipment(
                                (equipment ?: EquipmentProfileEntity()).copy(
                                    machine = machine.trim().ifBlank { "Meticulous" },
                                    grinder = grinder.trim(),
                                    basket = basket.trim(),
                                    waterProfile = waterProfile.trim(),
                                    waterTdsPpm = waterTds.toIntOrNull(),
                                    filterDripper = filterDripper.trim().ifBlank { "Hario V60" },
                                    filterGrinder = filterGrinder.trim(),
                                    filterWaterProfile = filterWaterProfile.trim(),
                                    filterWaterTdsPpm = filterWaterTds.toIntOrNull(),
                                    otherAccessories = accessories.trim(),
                                    isDefault = true
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(strings.saveEquipmentCta)
                    }
                }
            }
        }

        // Opt-In Meticulous Espresso Integration (collapsed to a single switch when disabled)
        item(key = "meticulous-integration") {
            MeticulousSettingsCard(
                config = meticulousConfig,
                liveState = meticulousLiveState,
                discoveredMachines = discoveredMachines,
                isScanning = isScanningMachines,
                isLoading = isLoadingMeticulous,
                testMessage = meticulousTestMessage,
                onToggleEnabled = onToggleMeticulousEnabled,
                onToggleAutoFill = onToggleMeticulousAutoFill,
                onSaveUrl = onSaveMeticulousUrl,
                onTestConnection = onTestMeticulousConnection,
                onStartScan = onStartMeticulousScan,
                onStopScan = onStopMeticulousScan,
                onSyncProfiles = onSyncMeticulousProfiles,
                onCreatePourOverProfile = onCreateCadencePourOverProfile,
                onOpenImport = onOpenMeticulousImport,
                onPickShotFile = onPickMeticulousShotFile
            )
        }

        // Filter Pour Schedule Editor
        item(key = "pour-schedule-editor") {
            Spacer(Modifier.height(6.dp))
            Text(strings.pourScheduleTitle, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = strings.pourScheduleSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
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
                    editableSchedule.forEachIndexed { idx, (secStr, gramsStr, noteStr) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "P${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (editableSchedule.size > 1) {
                                    IconButton(
                                        onClick = {
                                            editableSchedule = editableSchedule.filterIndexed { i, _ -> i != idx }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = strings.deleteLabel,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = secStr,
                                    onValueChange = { v ->
                                        val clean = v.filter(Char::isDigit).take(4)
                                        editableSchedule = editableSchedule.toMutableList().also {
                                            it[idx] = Triple(clean, gramsStr, noteStr)
                                        }
                                    },
                                    label = { Text(strings.stepTimeSecLabel) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.75f)
                                )
                                OutlinedTextField(
                                    value = gramsStr,
                                    onValueChange = { v ->
                                        val clean = v.filter(Char::isDigit).take(4)
                                        editableSchedule = editableSchedule.toMutableList().also {
                                            it[idx] = Triple(secStr, clean, noteStr)
                                        }
                                    },
                                    label = { Text(strings.stepTargetGramsLabel) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.9f)
                                )
                                OutlinedTextField(
                                    value = noteStr,
                                    onValueChange = { v ->
                                        editableSchedule = editableSchedule.toMutableList().also {
                                            it[idx] = Triple(secStr, gramsStr, v)
                                        }
                                    },
                                    label = { Text(strings.stepNoteLabel) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                            if (idx < editableSchedule.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val lastSec = editableSchedule.lastOrNull()?.first?.toIntOrNull() ?: 0
                                val lastGrams = editableSchedule.lastOrNull()?.second?.toIntOrNull() ?: 0
                                editableSchedule = editableSchedule + Triple(
                                    (lastSec + 30).toString(),
                                    (lastGrams + 40).toString(),
                                    "Spiral pour"
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addPourStepCta)
                        }
                        OutlinedButton(
                            onClick = {
                                editableSchedule = PourSchedulePreferences.defaultSubstanceSteps()
                                    .map { Triple(it.startSeconds.toString(), it.targetGrams.toString(), it.note) }
                                onResetPourSchedule()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.resetScheduleCta)
                        }
                    }

                    Button(
                        onClick = {
                            val parsed = editableSchedule.mapNotNull { (secStr, gramsStr, noteStr) ->
                                val sec = secStr.toIntOrNull() ?: 0
                                val grams = gramsStr.toIntOrNull() ?: return@mapNotNull null
                                if (grams <= 0) return@mapNotNull null
                                SavedPourStep(
                                    startSeconds = sec.coerceAtLeast(0),
                                    targetGrams = grams,
                                    note = noteStr.trim().ifBlank { "Spiral pour" }
                                )
                            }
                            if (parsed.isNotEmpty()) {
                                onSavePourSchedule(parsed)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveScheduleCta)
                    }
                }
            }
        }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showBagScanner && bagScanCoordinator != null) {
        BagScannerSheet(
            coordinator = bagScanCoordinator,
            onDismiss = { showBagScanner = false },
            onScanComplete = { result ->
                showBagScanner = false
                pendingScanResult = result
                isCreatingNewBean = true
                editingBean = result.draft.toCoffeeBeanEntity()
            }
        )
    }

    editingBean?.let { beanToEdit ->
        BeanEditorSheet(
            initialBean = beanToEdit,
            isNew = isCreatingNewBean,
            scanResult = if (isCreatingNewBean) pendingScanResult else null,
            onRequestBagScan = if (isCreatingNewBean && bagScanCoordinator != null) {
                {
                    editingBean = null
                    showBagScanner = true
                }
            } else {
                null
            },
            onDismiss = {
                editingBean = null
                pendingScanResult = null
            },
            onSave = { updated ->
                onSaveBean(updated, isCreatingNewBean)
                editingBean = null
                pendingScanResult = null
            },
            onDelete = if (!isCreatingNewBean) {
                {
                    onDeleteBean(beanToEdit)
                    editingBean = null
                }
            } else {
                null
            },
            onRemoveFromShelf = if (!isCreatingNewBean && beanToEdit.isOnShelf && (beanToEdit.isSubstanceCatalog || beanToEdit.catalogSource.isNotBlank())) {
                {
                    onRemoveBeanFromShelf(beanToEdit)
                    editingBean = null
                }
            } else {
                null
            }
        )
    }

    beanToAddToShelf?.let { catalogBean ->
        AddToShelfWeightDialog(
            beanName = BeanLocalizer.localizeCoffeeName(catalogBean.name, strings.language),
            onDismiss = { beanToAddToShelf = null },
            onConfirm = { weightGrams ->
                onAddBeanToShelf(catalogBean, weightGrams)
                beanToAddToShelf = null
            }
        )
    }
}

@Composable
private fun AddToShelfWeightDialog(
    beanName: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    val strings = LocalStrings.current
    var weightText by remember { mutableStateOf("250") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addToShelfCta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = beanName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100, 200, 250, 500).forEach { grams ->
                        FilterChip(
                            selected = weightText == grams.toString(),
                            onClick = { weightText = grams.toString() },
                            label = { Text("${grams}g", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                    label = { Text(strings.bagWeightLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = weightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 250.0
                    onConfirm(parsed)
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.addToShelfCta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}

@Composable
private fun BeanLedgerCard(
    bean: CoffeeBeanEntity,
    isCatalogView: Boolean,
    shotCount: Int,
    dialedInEspresso: BrewEntryEntity?,
    dialedInFilter: BrewEntryEntity?,
    onBrewClick: () -> Unit,
    onEditClick: () -> Unit,
    onAddToShelfClick: () -> Unit = {},
    onAdjustRemainingGrams: (Double) -> Unit = {},
    onMarkEmpty: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val localized = BeanLocalizer.localize(bean, strings.language)
    val roast = RoastLevel.fromNameOrDefault(bean.roastLevel)
    val storage = BeanStorageState.fromNameOrDefault(bean.storageState)
    val effectiveDays = BrewMath.effectiveDaysOffRoast(
        bean.roastDateEpochMillis,
        bean.frozenDateEpochMillis,
        storage
    )

    val daysSinceRoastLabel = BeanLocalizer.roastAgeLabel(effectiveDays, storage, strings.language)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(localized.name, style = MaterialTheme.typography.titleLarge)
                    val subtitle = buildList {
                        if (localized.roaster.isNotBlank()) add(localized.roaster)
                        if (localized.origin.isNotBlank()) add(localized.origin)
                        if (bean.altitude.isNotBlank()) add(bean.altitude)
                    }.joinToString(" • ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Filled.Edit, contentDescription = strings.editLabel)
                }
            }

            // Remaining bag weight bar for Shelf beans
            if (!isCatalogView && bean.isOnShelf) {
                val remaining = bean.remainingGrams
                val bagTotal = bean.bagWeightGrams?.takeIf { it > 0.0 } ?: remaining?.takeIf { it > 0.0 }
                val progress = if (remaining != null && bagTotal != null && bagTotal > 0.0) {
                    (remaining / bagTotal).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                val isLow = remaining != null && remaining <= 40.0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isLow) ExtractionUnderColor.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Inventory2,
                                    contentDescription = null,
                                    tint = if (isLow) ExtractionUnderColor else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (remaining != null) {
                                        buildString {
                                            append(BrewMath.formatGrams(remaining))
                                            if (bagTotal != null && bagTotal != remaining) {
                                                append(" / ${BrewMath.formatGrams(bagTotal)}")
                                            }
                                            append(" ${strings.leftSuffix}")
                                        }
                                    } else {
                                        strings.remainingWeightLabel
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isLow) ExtractionUnderColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLow) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ExtractionUnderColor.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, ExtractionUnderColor.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onMarkEmpty)
                                    ) {
                                        Text(
                                            text = strings.markEmptyCta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ExtractionUnderColor,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onAdjustRemainingGrams(-18.0) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Remove,
                                        contentDescription = "-18g",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onAdjustRemainingGrams(50.0) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "+50g",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        if (remaining != null && bagTotal != null && bagTotal > 0.0) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (isLow) ExtractionUnderColor else MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCatalogView && bean.isOnShelf) {
                    BeanInfoPill(
                        text = buildString {
                            append("✓ ${strings.onShelfBadge}")
                            bean.remainingGrams?.let { append(" · ${BrewMath.formatGrams(it)}") }
                        },
                        highlighted = true
                    )
                }
                // Process pill comes BEFORE flavor profile pill
                if (localized.process.isNotBlank()) {
                    BeanInfoPill(
                        text = localized.process,
                        leadingIcon = if (localized.processCategory.isNotBlank()) {
                            {
                                com.brewledger.app.ui.components.ProcessTagIcon(
                                    processCategory = localized.processCategory
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
                val flavorLabel = BeanLocalizer.flavorProfileLabel(localized.flavorProfile, strings.language)
                if (flavorLabel.isNotBlank()) {
                    BeanInfoPill(
                        text = flavorLabel,
                        leadingIcon = {
                            com.brewledger.app.ui.components.FlavorTagIcon(
                                flavorProfile = localized.flavorProfile
                            )
                        }
                    )
                }
                BeanInfoPill(
                    text = if (storage == BeanStorageState.FROZEN) "❄ ${strings.storageStateLabel(storage)}"
                    else strings.storageStateLabel(storage),
                    highlighted = storage == BeanStorageState.FROZEN
                )
                BeanInfoPill(strings.roastLevelLabel(roast))
                if (localized.variety.isNotBlank()) BeanInfoPill(localized.variety)
                BeanInfoPill("☕ $shotCount")
            }

            if (localized.tastingNotes.isNotBlank()) {
                Text(
                    text = "${strings.notesLabel}: ${localized.tastingNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (dialedInEspresso != null || dialedInFilter != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DialedInGreen.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, DialedInGreen.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dialedInEspresso?.let { esp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    PortafilterIcon,
                                    contentDescription = strings.modeEspresso,
                                    tint = DialedInGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${strings.modeEspresso}: ${strings.grindLabel} ${esp.grindSize} • " +
                                        "${BrewMath.formatGrams(esp.doseGrams)} → " +
                                        "${BrewMath.formatGrams(esp.yieldGrams)} · " +
                                        BrewMath.formatSeconds(esp.timeSeconds),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = DialedInGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (dialedInEspresso != null && dialedInFilter != null) {
                            HorizontalDivider(color = DialedInGreen.copy(alpha = 0.25f))
                        }
                        dialedInFilter?.let { flt ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.FilterAlt,
                                    contentDescription = strings.modeFilter,
                                    tint = DialedInGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${strings.modeFilter}: ${strings.grindLabel} ${flt.grindSize} • " +
                                        "${BrewMath.formatGrams(flt.doseGrams)} → " +
                                        "${BrewMath.formatGrams(flt.yieldGrams)} · " +
                                        BrewMath.formatMinSec(flt.timeSeconds),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = DialedInGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = daysSinceRoastLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                if (isCatalogView && !bean.isOnShelf) {
                    FilledTonalButton(
                        onClick = onAddToShelfClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addToShelfCta)
                    }
                } else {
                    Button(
                        onClick = onBrewClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.LocalCafe, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(BeanLocalizer.brewThisBeanLabel(strings.language))
                    }
                }
            }
        }
    }
}

@Composable
private fun BeanInfoPill(
    text: String,
    highlighted: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            leadingIcon?.invoke()
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BeanEditorSheet(
    initialBean: CoffeeBeanEntity,
    isNew: Boolean,
    scanResult: BagScanResult? = null,
    onRequestBagScan: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (CoffeeBeanEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onRemoveFromShelf: (() -> Unit)? = null
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialBean.name) }
    var roaster by remember { mutableStateOf(initialBean.roaster) }
    var origin by remember { mutableStateOf(initialBean.origin) }
    var altitude by remember { mutableStateOf(initialBean.altitude) }
    var roastLevel by remember { mutableStateOf(RoastLevel.fromNameOrDefault(initialBean.roastLevel)) }
    var storageState by remember { mutableStateOf(BeanStorageState.fromNameOrDefault(initialBean.storageState)) }
    var variety by remember { mutableStateOf(initialBean.variety) }
    var process by remember { mutableStateOf(initialBean.process) }
    var tastingNotes by remember { mutableStateOf(initialBean.tastingNotes) }
    var comments by remember { mutableStateOf(initialBean.comments) }
    var roastDateMillis by remember { mutableStateOf(initialBean.roastDateEpochMillis) }
    var isOnShelf by remember { mutableStateOf(initialBean.isOnShelf) }
    var remainingGramsText by remember {
        mutableStateOf(
            initialBean.remainingGrams?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else String.format(Locale.US, "%.1f", it)
            }.orEmpty()
        )
    }
    var bagWeightGramsText by remember {
        mutableStateOf(
            initialBean.bagWeightGrams?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else String.format(Locale.US, "%.1f", it)
            }.orEmpty()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRawScanText by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNew) strings.addBeanSheetTitle else strings.editBeanSheetTitle,
                    style = MaterialTheme.typography.headlineSmall
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = strings.deleteLabel,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Quick Bag Scan button when adding a new bean manually
            if (isNew && onRequestBagScan != null && scanResult == null) {
                FilledTonalButton(
                    onClick = onRequestBagScan,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.scanBagTitle)
                }
            }

            // Auto-filled scan banner + expandable raw OCR text preview
            if (scanResult != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (scanResult.engine == BagScanEngine.GEMINI_NANO) {
                                        strings.scanFilledWithGeminiNano
                                    } else {
                                        strings.scanFilledWithOcr
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (scanResult.combinedRawText.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showRawScanText = !showRawScanText }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = strings.scanRawTextToggle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = if (showRawScanText) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        AnimatedVisibility(visible = showRawScanText && scanResult.combinedRawText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = scanResult.combinedRawText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Shelf & Bag Weight Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.onShelfBadge,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = isOnShelf,
                            onCheckedChange = { checked ->
                                isOnShelf = checked
                                if (checked && remainingGramsText.isBlank()) {
                                    remainingGramsText = bagWeightGramsText.ifBlank { "250" }
                                    if (bagWeightGramsText.isBlank()) bagWeightGramsText = "250"
                                }
                            }
                        )
                    }
                    AnimatedVisibility(visible = isOnShelf) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = remainingGramsText,
                                onValueChange = { remainingGramsText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                                label = { Text(strings.remainingWeightLabel) },
                                placeholder = { Text("250") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = bagWeightGramsText,
                                onValueChange = { bagWeightGramsText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                                label = { Text(strings.bagWeightLabel) },
                                placeholder = { Text("250") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("${strings.coffeeNameLabel} *") },
                placeholder = { Text("e.g., Ethiopia Bedaye") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = roaster,
                onValueChange = { roaster = it },
                label = { Text(strings.roasterLabel) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text(strings.originLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = altitude,
                    onValueChange = { altitude = it },
                    label = { Text("Altitude") },
                    placeholder = { Text("1,900m") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = process,
                    onValueChange = { process = it },
                    label = { Text(strings.processLabel) },
                    placeholder = { Text("Washed / Natural") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = variety,
                    onValueChange = { variety = it },
                    label = { Text(strings.varietalLabel) },
                    placeholder = { Text("Geisha / Heirloom") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = strings.roastLevelLabel.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoastLevel.entries.forEach { level ->
                    FilterChip(
                        selected = roastLevel == level,
                        onClick = { roastLevel = level },
                        label = { Text(strings.roastLevelLabel(level)) }
                    )
                }
            }

            Text(
                text = strings.storageStateLabel.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BeanStorageState.entries.forEach { state ->
                    FilterChip(
                        selected = storageState == state,
                        onClick = { storageState = state },
                        leadingIcon = if (state == BeanStorageState.FROZEN) {
                            { Icon(Icons.Filled.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                        label = { Text(strings.storageStateLabel(state)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Roast Date Picker Field
            val calculatedDays = BrewMath.daysOffRoast(roastDateMillis)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDatePicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.roastDateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = roastDateMillis?.let { formatRoastDate(it) } ?: "Tap to pick roast date",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (roastDateMillis != null) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (calculatedDays != null) {
                            Text(
                                text = if (calculatedDays == 0L) "Roasted today"
                                else "$calculatedDays ${if (calculatedDays == 1L) "day" else "days"} since roast",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (roastDateMillis != null) {
                        IconButton(onClick = { roastDateMillis = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear roast date")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = tastingNotes,
                onValueChange = { tastingNotes = it },
                label = { Text(strings.tastingNotesBeanLabel) },
                placeholder = { Text("e.g., Jasmine, peach, bergamot") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = comments,
                onValueChange = { comments = it },
                label = { Text("Comments") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (onRemoveFromShelf != null) {
                OutlinedButton(
                    onClick = onRemoveFromShelf,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.removeFromShelfCta)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.cancelLabel)
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isNotEmpty()) {
                            val now = System.currentTimeMillis()
                            val frozenAt = if (storageState == BeanStorageState.FROZEN) {
                                initialBean.frozenDateEpochMillis ?: now
                            } else {
                                null
                            }
                            val parsedRemaining = if (isOnShelf) {
                                remainingGramsText.toDoubleOrNull()?.coerceAtLeast(0.0)
                            } else {
                                null
                            }
                            val parsedBag = if (isOnShelf) {
                                bagWeightGramsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: parsedRemaining
                            } else {
                                initialBean.bagWeightGrams
                            }
                            onSave(
                                initialBean.copy(
                                    name = trimmedName,
                                    roaster = roaster.trim(),
                                    origin = origin.trim(),
                                    altitude = altitude.trim(),
                                    roastLevel = roastLevel.name,
                                    storageState = storageState.name,
                                    frozenDateEpochMillis = frozenAt,
                                    roastDateEpochMillis = roastDateMillis,
                                    variety = variety.trim(),
                                    process = process.trim(),
                                    tastingNotes = tastingNotes.trim(),
                                    comments = comments.trim(),
                                    isOnShelf = isOnShelf,
                                    remainingGrams = parsedRemaining,
                                    bagWeightGrams = parsedBag
                                )
                            )
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.saveBeanCta)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = roastDateMillis?.let { localMillisToUtcPickerMillis(it) }
            ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            roastDateMillis = utcPickerMillisToLocalStartOfDay(utcMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatRoastDate(epochMillis: Long): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
}

private fun localMillisToUtcPickerMillis(localMillis: Long): Long {
    val localDate = Instant.ofEpochMilli(localMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun utcPickerMillisToLocalStartOfDay(utcMillis: Long): Long {
    val utcDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return utcDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

@Composable
private fun MeticulousSettingsCard(
    config: MeticulousConfigState,
    liveState: MeticulousLiveState,
    discoveredMachines: List<DiscoveredMachine>,
    isScanning: Boolean,
    isLoading: Boolean,
    testMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleAutoFill: (Boolean) -> Unit,
    onSaveUrl: (String, String?) -> Unit,
    onTestConnection: (String) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSyncProfiles: () -> Unit,
    onCreatePourOverProfile: () -> Unit,
    onOpenImport: () -> Unit,
    onPickShotFile: () -> Unit
) {
    var addressInput by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    val isConnected = liveState.status == MeticulousConnectionStatus.CONNECTED ||
        liveState.status == MeticulousConnectionStatus.EXTRACTING

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = if (config.isEnabled && isConnected) 1.5.dp else 1.dp,
            color = if (config.isEnabled && isConnected) {
                DialedInGreen.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sensors,
                        contentDescription = null,
                        tint = if (config.isEnabled && isConnected) DialedInGreen else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Meticulous Espresso",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                !config.isEnabled -> "Optional Wi-Fi auto-fill & shot graphs"
                                isConnected -> "Connected • ${liveState.machineName.ifBlank { config.machineName.ifBlank { config.baseUrl } }}"
                                config.baseUrl.isNotBlank() -> config.machineName.ifBlank { config.baseUrl }
                                else -> "Enter machine IP or scan local Wi-Fi"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (config.isEnabled && isConnected) DialedInGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            AnimatedVisibility(visible = config.isEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = addressInput,
                            onValueChange = { addressInput = it },
                            label = { Text("Machine IP / Hostname") },
                            placeholder = { Text("192.168.1.50 or meticulous.local") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (isScanning) onStopScan() else onStartScan() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isScanning) "Stop Scan" else "Scan Wi-Fi", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onSaveUrl(addressInput, null)
                                onTestConnection(addressInput)
                            },
                            enabled = addressInput.isNotBlank() && !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isLoading) "Testing…" else "Test & Save", maxLines = 1)
                        }
                    }

                    if (discoveredMachines.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "DISCOVERED ON LOCAL WI-FI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            discoveredMachines.forEach { machine ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            addressInput = machine.baseUrl
                                            onSaveUrl(machine.baseUrl, machine.name)
                                            onTestConnection(machine.baseUrl)
                                            onStopScan()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = machine.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = machine.baseUrl,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Use",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!testMessage.isNullOrBlank()) {
                        Text(
                            text = testMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testMessage.startsWith("Connected")) DialedInGreen else MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-fill Brew tab after shots",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Captures yield, time, temp, profile & shot graph",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.autoFillOnShotComplete,
                            onCheckedChange = onToggleAutoFill
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSyncProfiles,
                            enabled = config.baseUrl.isNotBlank() && !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Sync Profiles", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onOpenImport,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Import Logs", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = onPickShotFile,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Local .shot.json File")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onCreatePourOverProfile,
                            enabled = config.baseUrl.isNotBlank() && !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create \"Cadence Pour-Over\" Profile on Machine", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = "One-time setup: saves a zero-flow trigger profile on Meticulous. Long-press it on the dial to start Pour-Over on your phone without arming.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSettingsCard(appSettings: AppSettingsUi) {
    val strings = LocalStrings.current
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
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
                        text = "${appSettings.currentLanguage.nativeName} • v${appSettings.currentVersionName}",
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
                                    selected = appSettings.currentLanguage == lang,
                                    onClick = { appSettings.onSelectLanguage(lang) },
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
                                text = "${strings.currentVersionPrefix} v${appSettings.currentVersionName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val updateState = appSettings.updateState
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
                                if (hasPendingUpdate) appSettings.onOpenUpdateDialog() else appSettings.onCheckForUpdates()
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
                            text = when (appSettings.currentLanguage) {
                                AppLanguage.FRENCH -> "Sauvegarde & Export"
                                AppLanguage.CHINESE -> "备份与导出"
                                AppLanguage.ENGLISH -> "Backup & Export"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = appSettings.onOpenBackupSheet,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = when (appSettings.currentLanguage) {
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
}
