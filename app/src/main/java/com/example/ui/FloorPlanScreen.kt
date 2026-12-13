package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje
import com.example.data.Sklad

private val StatusFreeBg = Color(0xFFE7F7ED)
private val StatusFreeAccent = Color(0xFF15803D)
private val StatusOccupiedBg = Color(0xFFFCE8EE)
private val StatusOccupiedAccent = Color(0xFF9F1239)
private val StatusRepairBg = Color(0xFFFEF3C7)
private val StatusRepairAccent = Color(0xFFD97706)
private val BlueprintPaper = Color(0xFFF9F4F6)
private val BlueprintGridLine = Color(0xFFE3D3D8)
private val BlueprintWall = Color(0xFF560A1F)
private val CorridorFill = Color(0xFFEDE2E6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloorPlanScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (String?) -> Unit,
    onNavigateBack: () -> Unit
) {
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val skladyList by viewModel.vsechnySklady.collectAsStateWithLifecycle()

    var selectedFacilityId by remember { mutableStateOf<String?>(null) }
    var activeStatusFilter by remember { mutableStateOf<String?>(null) }
    var zoomLevel by remember { mutableFloatStateOf(1.0f) }
    var inspectedKojeId by remember { mutableStateOf<String?>(null) }

    // Ensure valid facility selection when facilities arrive from cloud
    val effectiveFacilityId = remember(skladyList, selectedFacilityId) {
        when {
            selectedFacilityId != null && skladyList.any { it.id == selectedFacilityId } -> selectedFacilityId
            skladyList.isNotEmpty() -> skladyList.first().id
            else -> null
        }
    }

    val selectedFacility: Sklad? = remember(skladyList, effectiveFacilityId) {
        skladyList.find { it.id == effectiveFacilityId }
    }

    // Units belonging to selected facility (or unassigned units if none match)
    val facilityUnits = remember(kojeList, effectiveFacilityId, skladyList) {
        if (effectiveFacilityId == null) {
            kojeList
        } else {
            val matched = kojeList.filter { it.skladId == effectiveFacilityId }
            val unassigned = if (skladyList.firstOrNull()?.id == effectiveFacilityId) {
                kojeList.filter { k -> k.skladId.isBlank() || skladyList.none { it.id == k.skladId } }
            } else {
                emptyList()
            }
            (matched + unassigned).sortedBy { it.znaceni }
        }
    }

    val freeCount = remember(facilityUnits) { facilityUnits.count { it.stav.equals("Volná", ignoreCase = true) } }
    val occupiedCount = remember(facilityUnits) { facilityUnits.count { it.stav.equals("Obsazeno", ignoreCase = true) } }
    val repairCount = remember(facilityUnits) { facilityUnits.count { it.stav.equals("Oprava", ignoreCase = true) } }
    val occupancyPct = remember(facilityUnits, occupiedCount) {
        if (facilityUnits.isEmpty()) 0 else (occupiedCount * 100) / facilityUnits.size
    }

    val inspectedKoje = remember(kojeList, inspectedKojeId) {
        inspectedKojeId?.let { id -> kojeList.find { it.id == id } }
    }

    val animatedTileHeight by animateDpAsState(
        targetValue = (96f * zoomLevel).dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tileHeight"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Půdorys areálu",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v${com.example.BuildConfig.VERSION_NAME} • Živý přehled kójí",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("floor_plan_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Zpět na přehled"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { zoomLevel = (zoomLevel - 0.15f).coerceAtLeast(0.8f) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("floor_plan_zoom_out")
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Oddálit půdorys")
                    }
                    IconButton(
                        onClick = { zoomLevel = (zoomLevel + 0.15f).coerceAtMost(1.35f) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("floor_plan_zoom_in")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Přiblížit půdorys")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToDetail(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("floor_plan_add_unit_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Přidat novou kóji")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 1. Facility selector strip
            if (skladyList.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    skladyList.forEach { sklad ->
                        val isSelected = sklad.id == effectiveFacilityId
                        val unitCount = kojeList.count { it.skladId == sklad.id }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedFacilityId = sklad.id
                                activeStatusFilter = null
                            },
                            label = {
                                Text(
                                    text = "${sklad.oznaceni} ($unitCount)",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Warehouse,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("facility_chip_${sklad.id}")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }

            // 2. Facility KPI header & interactive status legend
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedFacility?.oznaceni ?: "Všechny skladovací kóje",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!selectedFacility?.popis.isNullOrBlank()) {
                                Text(
                                    text = selectedFacility?.popis.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Obsazenost $occupancyPct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Interactive Live Status Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusLegendChip(
                            label = "Volná",
                            count = freeCount,
                            accent = StatusFreeAccent,
                            bg = StatusFreeBg,
                            selected = activeStatusFilter == "Volná",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Volná") null else "Volná"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_free")
                        )
                        StatusLegendChip(
                            label = "Obsazeno",
                            count = occupiedCount,
                            accent = StatusOccupiedAccent,
                            bg = StatusOccupiedBg,
                            selected = activeStatusFilter == "Obsazeno",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Obsazeno") null else "Obsazeno"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_occupied")
                        )
                        StatusLegendChip(
                            label = "Oprava",
                            count = repairCount,
                            accent = StatusRepairAccent,
                            bg = StatusRepairBg,
                            selected = activeStatusFilter == "Oprava",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Oprava") null else "Oprava"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_repair")
                        )
                    }
                }
            }

            // 3. Interactive Architectural Floor Plan Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWideScreen = maxWidth >= 600.dp
                val columnsCount = when {
                    isWideScreen && zoomLevel <= 1.0f -> 4
                    isWideScreen -> 3
                    zoomLevel >= 1.2f -> 2
                    else -> 3
                }

                if (facilityUnits.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "V tomto areálu zatím nejsou žádné kóje",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Přidejte první skladovací kóji tlačítkem + a automaticky se vykreslí do půdorysu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                            .widthIn(max = 840.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        // Outer architectural building shell with blueprint grid
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = BlueprintPaper,
                            border = BorderStroke(2.5.dp, BlueprintWall),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("floor_plan_blueprint_container")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        val stepPx = 22.dp.toPx()
                                        var x = stepPx
                                        while (x < size.width) {
                                            drawLine(
                                                color = BlueprintGridLine.copy(alpha = 0.55f),
                                                start = Offset(x, 0f),
                                                end = Offset(x, size.height),
                                                strokeWidth = 1f
                                            )
                                            x += stepPx
                                        }
                                        var y = stepPx
                                        while (y < size.height) {
                                            drawLine(
                                                color = BlueprintGridLine.copy(alpha = 0.55f),
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = 1f
                                            )
                                            y += stepPx
                                        }
                                    }
                                    .padding(14.dp)
                            ) {
                                // Building Header & Orientation Marker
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
                                            imageVector = Icons.Default.Architecture,
                                            contentDescription = null,
                                            tint = BlueprintWall,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "PŮDORYS • ${facilityUnits.size} KÓJÍ",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BlueprintWall,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                    Text(
                                        text = "Klepnutím upravíte stav",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Group units into architectural bays separated by corridors
                                val rows = remember(facilityUnits, columnsCount) {
                                    buildFloorPlanRows(facilityUnits, columnsCount)
                                }

                                rows.forEachIndexed { rowIndex, rowUnits ->
                                    // Insert an architectural corridor after every 2 rows (or between first half and second half)
                                    val showCorridorBefore = rowIndex > 0 && rowIndex % 2 == 1
                                    if (showCorridorBefore) {
                                        CorridorDivider(aisleNumber = (rowIndex / 2) + 1)
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowUnits.forEach { unit ->
                                            val spanWeight = unitBayWeight(unit.typ, columnsCount)
                                            val isDimmed = activeStatusFilter != null &&
                                                !unit.stav.equals(activeStatusFilter, ignoreCase = true)
                                            FloorPlanUnitTile(
                                                koje = unit,
                                                tileHeight = animatedTileHeight,
                                                isDimmed = isDimmed,
                                                isSelected = inspectedKojeId == unit.id,
                                                onClick = { inspectedKojeId = unit.id },
                                                modifier = Modifier.weight(spanWeight)
                                            )
                                        }
                                        // Pad trailing row space so unit widths stay architecturally aligned
                                        val usedSlots = rowUnits.sumOf { unitBaySlots(it.typ, columnsCount) }
                                        if (usedSlots < columnsCount) {
                                            Spacer(modifier = Modifier.weight((columnsCount - usedSlots).toFloat()))
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Entrance gate / loading bay footer
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BlueprintWall,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SensorDoor,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "HLAVNÍ VSTUP / VJEZD DO AREÁLU",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                letterSpacing = 0.8.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(84.dp))
                    }
                }
            }
        }
    }

    // 4. Interactive Unit Quick-Action Bottom Sheet
    if (inspectedKoje != null) {
        FloorPlanUnitSheet(
            koje = inspectedKoje,
            facilityName = skladyList.find { it.id == inspectedKoje.skladId }?.oznaceni ?: "Bez přiřazeného skladu",
            onDismiss = { inspectedKojeId = null },
            onQuickUpdate = { updated ->
                viewModel.updateKoje(updated)
            },
            onOpenFullDetail = {
                val id = inspectedKoje.id
                inspectedKojeId = null
                onNavigateToDetail(id)
            }
        )
    }
}

private fun unitBaySlots(typ: String, maxCols: Int): Int {
    val norm = typ.trim().uppercase()
    return when {
        (norm.startsWith("XL") || norm == "L+") && maxCols >= 3 -> 2
        else -> 1
    }
}

private fun unitBayWeight(typ: String, maxCols: Int): Float = unitBaySlots(typ, maxCols).toFloat()

private fun buildFloorPlanRows(units: List<Koje>, maxCols: Int): List<List<Koje>> {
    val rows = mutableListOf<List<Koje>>()
    var currentRow = mutableListOf<Koje>()
    var used = 0
    for (unit in units) {
        val slots = unitBaySlots(unit.typ, maxCols)
        if (used + slots > maxCols && currentRow.isNotEmpty()) {
            rows.add(currentRow)
            currentRow = mutableListOf()
            used = 0
        }
        currentRow.add(unit)
        used += slots
    }
    if (currentRow.isNotEmpty()) {
        rows.add(currentRow)
    }
    return rows
}

@Composable
private fun CorridorDivider(aisleNumber: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(CorridorFill)
            .drawBehind {
                val midY = size.height / 2f
                drawLine(
                    color = BlueprintWall.copy(alpha = 0.25f),
                    start = Offset(12.dp.toPx(), midY),
                    end = Offset(size.width - 12.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CorridorFill,
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(
                text = "PRŮCHOD / CHODBA $aisleNumber",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = BlueprintWall.copy(alpha = 0.72f),
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun StatusLegendChip(
    label: String,
    count: Int,
    accent: Color,
    bg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent else bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, accent.copy(alpha = if (selected) 1f else 0.45f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else accent)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else accent,
                    maxLines = 1
                )
                Text(
                    text = "$count ks",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = if (selected) Color.White.copy(alpha = 0.9f) else accent.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FloorPlanUnitTile(
    koje: Koje,
    tileHeight: Dp,
    isDimmed: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (targetBg, targetAccent) = when (koje.stav.lowercase()) {
        "volná", "volna" -> StatusFreeBg to StatusFreeAccent
        "obsazeno" -> StatusOccupiedBg to StatusOccupiedAccent
        "oprava" -> StatusRepairBg to StatusRepairAccent
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.outline
    }

    val animatedBg by animateColorAsState(
        targetValue = if (isDimmed) targetBg.copy(alpha = 0.32f) else targetBg,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "unitBg"
    )
    val animatedAccent by animateColorAsState(
        targetValue = if (isDimmed) targetAccent.copy(alpha = 0.35f) else targetAccent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "unitAccent"
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = animatedBg,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.5.dp,
            color = if (isSelected) BlueprintWall else animatedAccent
        ),
        shadowElevation = if (isDimmed) 0.dp else 2.dp,
        modifier = modifier
            .height(tileHeight)
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("floor_unit_${koje.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Subtle architectural roller-door notch at bottom center of each bay
                    val doorW = size.width * 0.44f
                    val startX = (size.width - doorW) / 2f
                    val y = size.height - 3.dp.toPx()
                    drawLine(
                        color = animatedAccent.copy(alpha = 0.7f),
                        start = Offset(startX, y),
                        end = Offset(startX + doorW, y),
                        strokeWidth = 3.dp.toPx()
                    )
                }
        ) {
            // Left live-status color ribbon
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(5.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(animatedAccent, animatedAccent.copy(alpha = 0.72f))
                        )
                    )
                    .align(Alignment.CenterStart)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 7.dp, top = 7.dp, bottom = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top row: Unit ID + Size tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = koje.znaceni.ifBlank { "?" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDimmed) Color.Gray else Color(0xFF1C191D),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = animatedAccent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = koje.typ.ifBlank { "M" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = animatedAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                // Middle info: Tenant or status
                val subText = when {
                    koje.stav.equals("Obsazeno", ignoreCase = true) && !koje.najemceJmeno.isNullOrBlank() ->
                        koje.najemceJmeno
                    else -> koje.stav
                }
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = animatedAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Bottom row: PIN badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (koje.kod.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = animatedAccent.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = koje.kod,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDimmed) Color.Gray else Color(0xFF3F3539),
                                maxLines = 1
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(animatedAccent)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloorPlanUnitSheet(
    koje: Koje,
    facilityName: String,
    onDismiss: () -> Unit,
    onQuickUpdate: (Koje) -> Unit,
    onOpenFullDetail: () -> Unit
) {
    var selectedStatus by remember(koje.id, koje.stav) { mutableStateOf(koje.stav) }
    var tenantName by remember(koje.id, koje.najemceJmeno) { mutableStateOf(koje.najemceJmeno.orEmpty()) }
    var tenantContact by remember(koje.id, koje.najemceKontakt) { mutableStateOf(koje.najemceKontakt.orEmpty()) }

    val statusOptions = listOf(
        Triple("Volná", StatusFreeAccent, StatusFreeBg),
        Triple("Obsazeno", StatusOccupiedAccent, StatusOccupiedBg),
        Triple("Oprava", StatusRepairAccent, StatusRepairBg)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kóje ${koje.znaceni} • Typ ${koje.typ.ifBlank { "M" }}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = facilityName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (koje.kod.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PIN ${koje.kod}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!koje.obrazekUri.isNullOrBlank()) {
                AppAsyncImage(
                    model = koje.obrazekUri,
                    contentDescription = "Fotografie kóje ${koje.znaceni}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            if (koje.popis.isNotBlank()) {
                Text(
                    text = koje.popis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Rychlá změna stavu",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusOptions.forEach { (stavLabel, accent, bg) ->
                    val isCurrent = selectedStatus.equals(stavLabel, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrent) accent else bg,
                        border = BorderStroke(1.5.dp, accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedStatus = stavLabel
                                if (stavLabel != "Obsazeno") {
                                    onQuickUpdate(
                                        koje.copy(
                                            stav = stavLabel,
                                            obsazeno = false,
                                            najemceJmeno = if (stavLabel == "Volná") null else koje.najemceJmeno,
                                            najemceKontakt = if (stavLabel == "Volná") null else koje.najemceKontakt
                                        )
                                    )
                                }
                            }
                            .testTag("sheet_status_$stavLabel")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = stavLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrent) Color.White else accent
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = selectedStatus.equals("Obsazeno", ignoreCase = true)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tenantName,
                        onValueChange = { tenantName = it },
                        label = { Text("Jméno nájemce") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_tenant_name_input")
                    )
                    OutlinedTextField(
                        value = tenantContact,
                        onValueChange = { tenantContact = it },
                        label = { Text("Telefon / kontakt") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_tenant_contact_input")
                    )
                    Button(
                        onClick = {
                            onQuickUpdate(
                                koje.copy(
                                    stav = "Obsazeno",
                                    obsazeno = true,
                                    najemceJmeno = tenantName.trim().ifBlank { null },
                                    najemceKontakt = tenantContact.trim().ifBlank { null }
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sheet_save_occupied_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Uložit obsazení")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Zavřít")
                }
                Button(
                    onClick = onOpenFullDetail,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sheet_open_detail_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Detail kóje")
                }
            }
        }
    }
}
