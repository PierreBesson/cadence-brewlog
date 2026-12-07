package com.brewledger.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.DialInGuideData
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.ShotStyle
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.data.TasteDiagnosis
import com.brewledger.app.ui.LedgerFilter
import com.brewledger.app.ui.LedgerMethodFilter
import com.brewledger.app.ui.LedgerUiState
import com.brewledger.app.ui.components.CoffeeShopLogoIcon
import com.brewledger.app.ui.components.HomeLogoIcon
import com.brewledger.app.ui.components.MeticulousLogoIcon
import com.brewledger.app.ui.components.PortafilterIcon
import com.brewledger.app.ui.components.ProcessTagIcon
import com.brewledger.app.ui.components.ShotGraphCard
import com.brewledger.app.ui.i18n.BeanLocalizer
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.i18n.extractionShortLabel
import com.brewledger.app.ui.i18n.ledgerMethodLabel
import com.brewledger.app.ui.i18n.locationTypeLabel
import com.brewledger.app.ui.theme.DialedInGreen
import com.brewledger.app.ui.theme.GoldStarColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerHistoryScreen(
    allBrews: List<BrewEntryEntity>,
    filteredBrews: List<BrewEntryEntity>,
    beans: List<CoffeeBeanEntity>,
    uiState: LedgerUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (LedgerFilter) -> Unit,
    onMethodFilterChange: (LedgerMethodFilter) -> Unit,
    onBeanFilterChange: (Long?) -> Unit,
    onProcessFilterChange: (String?) -> Unit = {},
    onLocationFilterChange: (BrewLocationType?) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onToggleFavorite: (BrewEntryEntity) -> Unit,
    onToggleDialedIn: (BrewEntryEntity) -> Unit,
    onRepeatBrew: (BrewEntryEntity) -> Unit,
    onUpdateBrew: (BrewEntryEntity) -> Unit,
    onDeleteBrew: (BrewEntryEntity) -> Unit,
    meticulousEnabled: Boolean = false,
    onOpenMeticulousImport: () -> Unit = {},
    observeShotTelemetry: (Long) -> Flow<ShotTelemetryEntity?> = { flowOf(null) },
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var inspectedBrew by remember { mutableStateOf<BrewEntryEntity?>(null) }
    var collapsedDays by remember { mutableStateOf(setOf<LocalDate>()) }

    var methodMenuOpen by remember { mutableStateOf(false) }
    var beansMenuOpen by remember { mutableStateOf(false) }
    var locationMenuOpen by remember { mutableStateOf(false) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                onSearchChange(spoken)
            }
        }
    }

    val dialedInCount = allBrews.count { it.isDialedIn }
    val favoriteCount = allBrews.count { it.isFavorite }

    val loggedBeanIds = remember(allBrews) {
        allBrews.mapNotNull { it.coffeeBeanId }.toSet()
    }
    val loggedBeans = remember(beans, loggedBeanIds) {
        beans.filter { it.id in loggedBeanIds }
    }
    val availableProcesses = remember(beans, strings.language) {
        val present = beans.map { BeanLocalizer.localize(it, strings.language).processCategory }.toSet()
        listOf("washed", "natural", "hybrid", "honey").filter { it in present }
    }

    val hasAnyFilter = uiState.methodFilter != LedgerMethodFilter.ALL ||
        uiState.filter != LedgerFilter.ALL ||
        uiState.selectedBeanFilterId != null ||
        uiState.selectedProcessFilter != null ||
        uiState.locationFilter != null

    val previousShotById = remember(allBrews) {
        val map = mutableMapOf<Long, BrewEntryEntity>()
        allBrews
            .groupBy { (it.coffeeBeanId ?: it.coffeeNameSnapshot).toString() + ":" + it.brewMethod }
            .values
            .forEach { beanShots ->
                val sortedOldestFirst = beanShots.sortedBy { it.createdAt }
                for (i in 1 until sortedOldestFirst.size) {
                    map[sortedOldestFirst[i].id] = sortedOldestFirst[i - 1]
                }
            }
        map
    }

    val groupedByDay = remember(filteredBrews) {
        val zone = ZoneId.systemDefault()
        filteredBrews
            .groupBy { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
            .entries
            .sortedByDescending { it.key }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricTile(strings.totalBrewsMetric, allBrews.size.toString(), Modifier.weight(1f))
                SummaryMetricTile(strings.dialedInMetric, dialedInCount.toString(), Modifier.weight(1f))
                SummaryMetricTile(strings.favoritesMetric, favoriteCount.toString(), Modifier.weight(1f))
            }
        }

        // Search bar (no "Search"/"Rechercher" word + speech-to-text mic button)
        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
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
                                    voiceSearchLauncher.launch(intent)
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Compact Single-Row Folded Filter Selectors: Method, Beans (Process / Bean), Dialed In, Location
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Method Dropdown Selector
                Box {
                    val isMethodActive = uiState.methodFilter != LedgerMethodFilter.ALL
                    FilterChip(
                        selected = isMethodActive,
                        onClick = { methodMenuOpen = true },
                        label = {
                            Text(
                                text = if (isMethodActive) {
                                    strings.ledgerMethodLabel(uiState.methodFilter)
                                } else {
                                    strings.filterMethodLabel
                                },
                                maxLines = 1
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = methodMenuOpen,
                        onDismissRequest = { methodMenuOpen = false }
                    ) {
                        LedgerMethodFilter.entries.forEach { method ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.ledgerMethodLabel(method),
                                        fontWeight = if (uiState.methodFilter == method) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onMethodFilterChange(method)
                                    methodMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // 2. Beans / Process Dropdown Selector (Washed, Natural, Hybrid, Honey + Logged Beans)
                Box {
                    val selectedBeanObj = uiState.selectedBeanFilterId?.let { id -> beans.firstOrNull { it.id == id } }
                    val isBeansActive = uiState.selectedProcessFilter != null || selectedBeanObj != null
                    val beansLabel = when {
                        uiState.selectedProcessFilter != null ->
                            BeanLocalizer.processCategoryLabel(uiState.selectedProcessFilter, strings.language)
                        selectedBeanObj != null ->
                            BeanLocalizer.localizeCoffeeName(selectedBeanObj.name, strings.language)
                        else -> strings.filterBeansLabel
                    }
                    FilterChip(
                        selected = isBeansActive,
                        onClick = { beansMenuOpen = true },
                        leadingIcon = uiState.selectedProcessFilter?.let { proc ->
                            { ProcessTagIcon(proc, size = 14.dp) }
                        },
                        label = {
                            Text(
                                text = beansLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = beansMenuOpen,
                        onDismissRequest = { beansMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = strings.filterAllBeans,
                                    fontWeight = if (!isBeansActive) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onProcessFilterChange(null)
                                onBeanFilterChange(null)
                                beansMenuOpen = false
                            }
                        )
                        if (availableProcesses.isNotEmpty()) {
                            HorizontalDivider()
                            availableProcesses.forEach { proc ->
                                val procLabel = BeanLocalizer.processCategoryLabel(proc, strings.language)
                                if (procLabel.isNotBlank()) {
                                    DropdownMenuItem(
                                        leadingIcon = { ProcessTagIcon(proc, size = 16.dp) },
                                        text = {
                                            Text(
                                                text = procLabel,
                                                fontWeight = if (uiState.selectedProcessFilter == proc) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onProcessFilterChange(proc)
                                            beansMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        if (loggedBeans.isNotEmpty()) {
                            HorizontalDivider()
                            loggedBeans.forEach { bean ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = BeanLocalizer.localizeCoffeeName(bean.name, strings.language),
                                            fontWeight = if (uiState.selectedBeanFilterId == bean.id) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        onBeanFilterChange(bean.id)
                                        beansMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 3. Dialed In 1-Tap Toggle Chip
                FilterChip(
                    selected = uiState.filter == LedgerFilter.DIALED_IN,
                    onClick = {
                        onFilterChange(
                            if (uiState.filter == LedgerFilter.DIALED_IN) LedgerFilter.ALL else LedgerFilter.DIALED_IN
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (uiState.filter == LedgerFilter.DIALED_IN) DialedInGreen
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DialedInGreen.copy(alpha = 0.16f)
                    ),
                    label = { Text(strings.dialedInLabel, maxLines = 1) }
                )

                // 4. Location Dropdown Selector (Home / Coffee Shop / Meticulous)
                Box {
                    val activeLoc = uiState.locationFilter
                    FilterChip(
                        selected = activeLoc != null,
                        onClick = { locationMenuOpen = true },
                        leadingIcon = activeLoc?.let { loc ->
                            {
                                Icon(
                                    imageVector = locationIconFor(loc),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = activeLoc?.let { strings.locationTypeLabel(it) } ?: strings.filterLocationLabel,
                                maxLines = 1
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = locationMenuOpen,
                        onDismissRequest = { locationMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = strings.filterAllMethods,
                                    fontWeight = if (activeLoc == null) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onLocationFilterChange(null)
                                locationMenuOpen = false
                            }
                        )
                        BrewLocationType.entries.forEach { loc ->
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = locationIconFor(loc),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = strings.locationTypeLabel(loc),
                                        fontWeight = if (activeLoc == loc) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onLocationFilterChange(loc)
                                    locationMenuOpen = false
                                }
                            )
                        }
                    }
                }

                if (hasAnyFilter) {
                    FilterChip(
                        selected = false,
                        onClick = onClearAllFilters,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.clearFiltersCta,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = { Text(strings.clearFiltersCta, maxLines = 1) }
                    )
                }

                if (meticulousEnabled) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenMeticulousImport,
                        leadingIcon = {
                            Icon(
                                Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Import", maxLines = 1) }
                    )
                }
            }
        }

        if (filteredBrews.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.noMatchingBrewsTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = strings.noMatchingBrewsBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // === UNIFIED TIMELINE VIEW (with foldable days & full brew cards) ===
            groupedByDay.forEach { (date, dayBrews) ->
                val isCollapsed = date in collapsedDays
                item(key = "day-$date") {
                    TimelineDayHeader(
                        date = date,
                        count = dayBrews.size,
                        isCollapsed = isCollapsed,
                        onToggleCollapse = {
                            collapsedDays = if (isCollapsed) collapsedDays - date else collapsedDays + date
                        }
                    )
                }
                if (!isCollapsed) {
                    itemsIndexed(dayBrews, key = { _, b -> "tl-${b.id}" }) { index, brew ->
                        val deltas = previousShotById[brew.id]?.let { prev ->
                            BrewMath.computeShotDeltas(brew, prev)
                        }.orEmpty()
                        TimelineBrewRow(
                            brew = brew,
                            deltas = deltas,
                            isFirst = index == 0,
                            isLast = index == dayBrews.lastIndex,
                            onClick = { inspectedBrew = brew },
                            onToggleFavorite = { onToggleFavorite(brew) },
                            onToggleDialedIn = { onToggleDialedIn(brew) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    inspectedBrew?.let { entry ->
        val latestEntry = allBrews.firstOrNull { it.id == entry.id } ?: entry
        val telemetry by remember(latestEntry.id) {
            observeShotTelemetry(latestEntry.id)
        }.collectAsStateWithLifecycle(initialValue = null)
        BrewDetailSheet(
            brew = latestEntry,
            beans = beans,
            telemetry = telemetry,
            onDismiss = { inspectedBrew = null },
            onRepeat = {
                inspectedBrew = null
                onRepeatBrew(latestEntry)
            },
            onSaveUpdated = { updated ->
                onUpdateBrew(updated)
                inspectedBrew = null
            },
            onDelete = {
                inspectedBrew = null
                onDeleteBrew(latestEntry)
            }
        )
    }
}

@Composable
private fun TimelineDayHeader(
    date: LocalDate,
    count: Int,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit
) {
    val strings = LocalStrings.current
    val today = LocalDate.now()
    val label = when (date) {
        today -> strings.todayLabel
        today.minusDays(1) -> strings.yesterdayLabel
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleCollapse)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$count ${if (count == 1) strings.brewSingular else strings.brewPlural}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (isCollapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TimelineBrewRow(
    brew: BrewEntryEntity,
    deltas: List<String>,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDialedIn: () -> Unit
) {
    val nodeColor = when {
        brew.isDialedIn -> DialedInGreen
        brew.isFavorite -> GoldStarColor
        else -> MaterialTheme.colorScheme.secondary
    }
    val railColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        // Compact Left Time + Vertical Timeline Rail
        Column(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatTimeOnly(brew.createdAt),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(if (isFirst) 0.dp else 6.dp)
                    .background(railColor)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .background(railColor)
                )
            }
        }

        Spacer(Modifier.width(4.dp))

        BrewLedgerCard(
            brew = brew,
            deltas = deltas,
            showTimestamp = false,
            onClick = onClick,
            onToggleFavorite = onToggleFavorite,
            onToggleDialedIn = onToggleDialedIn,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BrewLedgerCard(
    brew: BrewEntryEntity,
    deltas: List<String>,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDialedIn: () -> Unit,
    showTimestamp: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extraction = ExtractionLevel.fromNameOrDefault(brew.extractionLevel)
    val extractionTint = extractionColor(extraction)
    val mode = BrewMode.fromNameOrDefault(brew.brewMethod)
    val isFilter = mode == BrewMode.FILTER
    val style = ShotStyle.fromNameOrDefault(brew.shotStyle)
    val drink = DrinkType.fromNameOrDefault(brew.drinkType)
    val milk = MilkType.fromNameOrDefault(brew.milkType)

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = if (brew.isDialedIn) 1.5.dp else 1.dp,
            color = if (brew.isDialedIn) DialedInGreen.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isFilter) Icons.Filled.FilterAlt else PortafilterIcon,
                            contentDescription = mode.label,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = com.brewledger.app.ui.i18n.BeanLocalizer.localizeCoffeeName(
                                brew.coffeeNameSnapshot,
                                LocalStrings.current.language
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val meta = buildList {
                        if (brew.roasterSnapshot.isNotBlank()) {
                            add(
                                com.brewledger.app.ui.i18n.BeanLocalizer.localizeRoaster(
                                    brew.roasterSnapshot,
                                    LocalStrings.current.language
                                )
                            )
                        }
                        if (isFilter) {
                            add(brew.dripper.ifBlank { "Filter" })
                            if (brew.pourCount > 0) add("${brew.pourCount} pours")
                        } else {
                            add(ShotStyle.displayLabel(brew.shotStyle))
                            if (drink.usesMilk) {
                                add(if (milk != MilkType.NONE) "${drink.label} (${milk.label})" else drink.label)
                            }
                        }
                        if (showTimestamp) {
                            add(formatLedgerTimestamp(brew.createdAt))
                        }
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (brew.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Toggle favorite",
                        tint = if (brew.isFavorite) GoldStarColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleDialedIn,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (brew.isDialedIn) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = "Toggle dialed in",
                        tint = if (brew.isDialedIn) DialedInGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val strings = LocalStrings.current
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LedgerStatColumn(strings.statGrind, brew.grindSize)
                    LedgerStatColumn(
                        if (isFilter) "${strings.statDose} → ${strings.statWater}" else "${strings.statDose} → ${strings.statYield}",
                        "${BrewMath.formatGrams(brew.doseGrams)} → ${BrewMath.formatGrams(brew.yieldGrams)}"
                    )
                    LedgerStatColumn(
                        strings.statTotal,
                        when {
                            isFilter -> BrewMath.formatMinSec(brew.timeSeconds)
                            brew.preInfusionSeconds >= 1.0 ->
                                "${BrewMath.formatSeconds(brew.preInfusionSeconds)}/${BrewMath.formatSeconds(brew.timeSeconds)}"
                            else -> BrewMath.formatSeconds(brew.timeSeconds)
                        }
                    )
                    LedgerStatColumn(strings.statTemp, BrewMath.formatTemp(brew.temperatureCelsius))
                }
            }

            val avgScore = DialInGuideData.averageSensoryScore(
                brew.sweetness,
                brew.clarity,
                brew.acidity,
                brew.body
            )
            val diagnosisLabel = DialInGuideData.diagnosisShortLabel(
                TasteDiagnosis.fromExtraction(extraction),
                strings.language
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val locType = BrewLocationType.fromNameOrDefault(brew.locationType)
                val locLabel = when (locType) {
                    BrewLocationType.COFFEE_SHOP -> brew.locationName.ifBlank { strings.locationCoffeeShop }
                    BrewLocationType.HOME -> strings.locationHome
                }
                SmallIconBadge(
                    icon = locationIconFor(locType),
                    text = locLabel,
                    containerColor = when (locType) {
                        BrewLocationType.COFFEE_SHOP -> MaterialTheme.colorScheme.tertiaryContainer
                        BrewLocationType.HOME -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = when (locType) {
                        BrewLocationType.COFFEE_SHOP -> MaterialTheme.colorScheme.onTertiaryContainer
                        BrewLocationType.HOME -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (brew.meticulousShotId != null || brew.hasShotGraph) {
                    SmallIconBadge(
                        icon = MeticulousLogoIcon,
                        text = strings.locationMeticulous,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                SmallBadge(
                    text = BrewMath.formatRatio(brew.doseGrams, brew.yieldGrams),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                SmallBadge(
                    text = diagnosisLabel,
                    containerColor = extractionTint.copy(alpha = 0.16f),
                    contentColor = extractionTint
                )
                if (avgScore != null) {
                    SmallBadge(
                        text = String.format(Locale.US, "★ %.1f", avgScore),
                        containerColor = GoldStarColor.copy(alpha = 0.18f),
                        contentColor = GoldStarColor
                    )
                }
                brew.extractionYieldPercent?.let { ey ->
                    SmallBadge(
                        text = String.format(Locale.US, "EY %.1f%%", ey),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                if (brew.frozenDose) {
                    SmallBadge(
                        text = strings.frozenDoseLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (isFilter && brew.filterPaper.isNotBlank()) {
                    SmallBadge(
                        text = brew.filterPaper,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (brew.isDialedIn) {
                    SmallBadge(
                        text = "${strings.dialedInLabel} ✓",
                        containerColor = DialedInGreen.copy(alpha = 0.16f),
                        contentColor = DialedInGreen
                    )
                }
                if (brew.hasShotGraph) {
                    SmallBadge(
                        text = "Graph",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (deltas.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "vs prev:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    deltas.forEach { delta ->
                        SmallBadge(
                            text = delta,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (brew.tastingNotes.isNotBlank()) {
                Text(
                    text = "“${brew.tastingNotes}”",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LedgerStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SmallBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SmallIconBadge(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun locationIconFor(type: BrewLocationType): ImageVector = when (type) {
    BrewLocationType.HOME -> HomeLogoIcon
    BrewLocationType.COFFEE_SHOP -> CoffeeShopLogoIcon
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrewDetailSheet(
    brew: BrewEntryEntity,
    beans: List<CoffeeBeanEntity>,
    telemetry: ShotTelemetryEntity?,
    onDismiss: () -> Unit,
    onRepeat: () -> Unit,
    onSaveUpdated: (BrewEntryEntity) -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editedCoffeeName by remember(brew.id, brew.coffeeNameSnapshot) { mutableStateOf(brew.coffeeNameSnapshot) }
    var editedBeanId by remember(brew.id, brew.coffeeBeanId) { mutableStateOf(brew.coffeeBeanId) }
    var editedRoaster by remember(brew.id, brew.roasterSnapshot) { mutableStateOf(brew.roasterSnapshot) }
    var editedLocationType by remember(brew.id, brew.locationType) {
        mutableStateOf(BrewLocationType.fromNameOrDefault(brew.locationType))
    }
    var editedLocationName by remember(brew.id, brew.locationName) { mutableStateOf(brew.locationName) }
    var editedNotes by remember(brew.id, brew.tastingNotes) { mutableStateOf(brew.tastingNotes) }
    var editedCooledNotes by remember(brew.id, brew.cooledNotes) { mutableStateOf(brew.cooledNotes) }
    val extraction = ExtractionLevel.fromNameOrDefault(brew.extractionLevel)
    val mode = BrewMode.fromNameOrDefault(brew.brewMethod)
    val isFilter = mode == BrewMode.FILTER
    val style = ShotStyle.fromNameOrDefault(brew.shotStyle)
    val pressure = PressureProfile.fromNameOrDefault(brew.pressureProfile)
    val drink = DrinkType.fromNameOrDefault(brew.drinkType)
    val milk = MilkType.fromNameOrDefault(brew.milkType)
    val flowRate = BrewMath.flowRateGramsPerSec(brew.yieldGrams, brew.timeSeconds)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isFilter) Icons.Filled.FilterAlt else PortafilterIcon,
                            contentDescription = mode.label,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            com.brewledger.app.ui.i18n.BeanLocalizer.localizeCoffeeName(
                                brew.coffeeNameSnapshot,
                                strings.language
                            ),
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Text(
                        text = buildList {
                            if (brew.roasterSnapshot.isNotBlank()) {
                                add(
                                    com.brewledger.app.ui.i18n.BeanLocalizer.localizeRoaster(
                                        brew.roasterSnapshot,
                                        strings.language
                                    )
                                )
                            }
                            if (isFilter) {
                                add(brew.dripper.ifBlank { strings.modeFilter })
                                if (brew.pourCount > 0) add("${brew.pourCount}")
                            } else {
                                add(ShotStyle.displayLabel(brew.shotStyle))
                                add(pressure.label)
                            }
                            add(formatLedgerTimestamp(brew.createdAt))
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = strings.deleteLabel,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (telemetry != null) {
                ShotGraphCard(telemetry = telemetry, isFilterBrew = isFilter)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LedgerStatColumn(strings.statGrind, brew.grindSize)
                        LedgerStatColumn(strings.statDose, BrewMath.formatGrams(brew.doseGrams))
                        LedgerStatColumn(if (isFilter) strings.statWater else strings.statYield, BrewMath.formatGrams(brew.yieldGrams))
                        LedgerStatColumn(strings.statRatio, BrewMath.formatRatioDetailed(brew.doseGrams, brew.yieldGrams))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (isFilter) {
                            LedgerStatColumn(strings.statPours, "${brew.pourCount}")
                            LedgerStatColumn(strings.statTotal, BrewMath.formatMinSec(brew.timeSeconds))
                            LedgerStatColumn(strings.statTaste, strings.extractionShortLabel(extraction))
                            LedgerStatColumn(strings.statTemp, BrewMath.formatTemp(brew.temperatureCelsius))
                        } else {
                            LedgerStatColumn(strings.statBloom, BrewMath.formatSeconds(brew.preInfusionSeconds))
                            LedgerStatColumn(strings.statTotal, BrewMath.formatSeconds(brew.timeSeconds))
                            LedgerStatColumn(strings.statFlow, if (flowRate > 0.0) String.format(Locale.US, "%.1f g/s", flowRate) else "—")
                            LedgerStatColumn(strings.statTemp, BrewMath.formatTemp(brew.temperatureCelsius))
                        }
                    }
                    if (brew.tdsPercent != null || brew.extractionYieldPercent != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            LedgerStatColumn(strings.statTaste, strings.extractionShortLabel(extraction))
                            brew.tdsPercent?.let {
                                LedgerStatColumn("TDS", String.format(Locale.US, "%.1f%%", it))
                            }
                            brew.extractionYieldPercent?.let {
                                LedgerStatColumn("EY%", String.format(Locale.US, "%.1f%%", it))
                            }
                        }
                    }
                }
            }

            if (brew.sweetness > 0 || brew.clarity > 0 || brew.acidity > 0 || brew.body > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LedgerStatColumn(strings.statSweet, if (brew.sweetness > 0) "${brew.sweetness}/5" else "—")
                        LedgerStatColumn(strings.statClarity, if (brew.clarity > 0) "${brew.clarity}/5" else "—")
                        LedgerStatColumn(strings.statAcidity, if (brew.acidity > 0) "${brew.acidity}/5" else "—")
                        LedgerStatColumn(strings.statBody, if (brew.body > 0) "${brew.body}/5" else "—")
                    }
                }
            }

            val equipLines = buildList {
                if (!isFilter && drink.usesMilk) {
                    add("${strings.drinkStyleLabel}: ${drink.label} (${milk.label})")
                }
                if (isFilter) {
                    if (brew.dripper.isNotBlank()) add("${strings.dripperLabel}: ${brew.dripper}")
                    if (brew.filterPaper.isNotBlank()) add("${strings.filterPaperLabel}: ${brew.filterPaper}")
                } else {
                    if (brew.machineSnapshot.isNotBlank()) add("${strings.espressoMachineLabel}: ${brew.machineSnapshot}")
                    if (brew.basketSnapshot.isNotBlank()) add("${strings.basketLabel}: ${brew.basketSnapshot}")
                }
                if (brew.grinderSnapshot.isNotBlank()) add("${strings.grinderLabel}: ${brew.grinderSnapshot}")
                if (brew.waterSnapshot.isNotBlank()) add("${strings.waterProfileLabel}: ${brew.waterSnapshot}")
                val prep = buildList {
                    if (brew.frozenDose) add(strings.frozenDoseLabel)
                    brew.puckPrepTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
                }
                if (prep.isNotEmpty()) add("${strings.puckPrepLabel}: ${prep.joinToString(", ")}")
                if (brew.dryAromaNotes.isNotBlank()) add("${strings.dryAromaLabel}: ${brew.dryAromaNotes}")
            }
            if (equipLines.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.setupAndRitualHeader,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    equipLines.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            var showBeanSuggestions by remember(brew.id) { mutableStateOf(false) }
            val matchingShelfBeans = remember(beans, editedCoffeeName, strings.language) {
                val q = editedCoffeeName.trim().lowercase(Locale.ROOT)
                if (q.isEmpty()) {
                    beans
                } else {
                    beans.filter { bean ->
                        val localized = com.brewledger.app.ui.i18n.BeanLocalizer.localize(bean, strings.language)
                        val searchable = com.brewledger.app.ui.i18n.BeanLocalizer.allSearchableTextFor(bean.name)
                            .lowercase(Locale.ROOT)
                        searchable.contains(q) ||
                            localized.name.lowercase(Locale.ROOT).contains(q) ||
                            localized.roaster.lowercase(Locale.ROOT).contains(q) ||
                            localized.origin.lowercase(Locale.ROOT).contains(q) ||
                            bean.roaster.lowercase(Locale.ROOT).contains(q) ||
                            bean.origin.lowercase(Locale.ROOT).contains(q)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = editedCoffeeName,
                    onValueChange = {
                        editedCoffeeName = it
                        showBeanSuggestions = true
                        val matchedBean = beans.firstOrNull { b -> b.name.equals(it.trim(), ignoreCase = true) }
                        editedBeanId = matchedBean?.id
                        if (matchedBean != null) {
                            editedRoaster = matchedBean.roaster
                        }
                    },
                    label = { Text(strings.coffeeNameLabel) },
                    trailingIcon = {
                        if (beans.isNotEmpty()) {
                            IconButton(onClick = { showBeanSuggestions = !showBeanSuggestions }) {
                                Icon(
                                    imageVector = if (showBeanSuggestions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (showBeanSuggestions && matchingShelfBeans.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            matchingShelfBeans.take(6).forEachIndexed { idx, bean ->
                                val localized = com.brewledger.app.ui.i18n.BeanLocalizer.localize(bean, strings.language)
                                val sub = listOf(localized.roaster, localized.origin)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editedCoffeeName = bean.name
                                            editedBeanId = bean.id
                                            editedRoaster = bean.roaster
                                            showBeanSuggestions = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = localized.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (idx < matchingShelfBeans.take(6).lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Location Editor (Home / Coffee Shop / Meticulous)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.locationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrewLocationType.entries.forEach { loc ->
                        FilterChip(
                            selected = editedLocationType == loc,
                            onClick = { editedLocationType = loc },
                            leadingIcon = {
                                Icon(
                                    imageVector = locationIconFor(loc),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = strings.locationTypeLabel(loc),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (editedLocationType == BrewLocationType.COFFEE_SHOP) {
                    OutlinedTextField(
                        value = editedLocationName,
                        onValueChange = { editedLocationName = it },
                        label = { Text(strings.coffeeShopNameLabel) },
                        placeholder = { Text(strings.coffeeShopNamePlaceholder) },
                        leadingIcon = {
                            Icon(
                                imageVector = CoffeeShopLogoIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedTextField(
                value = editedNotes,
                onValueChange = { editedNotes = it },
                label = { Text(strings.notesLabel) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = editedCooledNotes,
                onValueChange = { editedCooledNotes = it },
                label = { Text(strings.cooledSipLabel) },
                minLines = 1,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cleanedName = editedCoffeeName.trim().ifBlank { brew.coffeeNameSnapshot }
                        onSaveUpdated(
                            brew.copy(
                                coffeeBeanId = editedBeanId,
                                coffeeNameSnapshot = cleanedName,
                                roasterSnapshot = editedRoaster,
                                locationType = editedLocationType.name,
                                locationName = if (editedLocationType == BrewLocationType.COFFEE_SHOP) {
                                    editedLocationName.trim()
                                } else {
                                    ""
                                },
                                tastingNotes = editedNotes.trim(),
                                cooledNotes = editedCooledNotes.trim()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.saveNotesCta)
                }
                Button(
                    onClick = onRepeat,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.repeatRecipeCta)
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun formatLedgerTimestamp(epochMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}

private fun formatTimeOnly(epochMillis: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}
