package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje
import com.example.data.MAPA_DEFAULT_HEIGHT
import com.example.data.MAPA_DEFAULT_WIDTH
import com.example.data.MAPA_GRID_STEP
import com.example.data.computeAutoLayoutForUnplaced
import com.example.data.effectiveMapaSirka
import com.example.data.effectiveMapaVyska
import com.example.data.hasMapPosition
import com.example.data.hasPhoto
import com.example.data.photoCount
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

// Colors matching the Mapa areálu coordinate sheet style
private val MapBgWhite = Color(0xFFFFFFFF)
private val MapGridMinor = Color(0xFFE5E7EB)
private val MapGridMajor = Color(0xFFCBD5E1)
private val MapAxisText = Color(0xFF4B5563)
private val MapUnitBorder = Color(0xFF1F2937)
private val MapUnitSelectedBorder = Color(0xFF8C1435)
private val MapStatusOccupiedFill = Color(0xFFA6F4A8)
private val MapStatusFreeFill = Color(0xFFECE7EE)
private val MapStatusRepairFill = Color(0xFFF4BCC6)
private val MapLegendOccupiedAccent = Color(0xFF166534)
private val MapLegendFreeAccent = Color(0xFF475569)
private val MapLegendRepairAccent = Color(0xFF9F1239)
private val MapPhotoDotFill = Color(0xFF16A34A)
private val MapPhotoDotRing = Color(0xFFFFFFFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloorPlanScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (String?) -> Unit,
    onNavigateBack: () -> Unit,
    onSelectAgenda: (MainAgendaTab) -> Unit = {}
) {
    val context = LocalContext.current
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()

    var activeStatusFilter by remember { mutableStateOf<String?>(null) }
    var zoomLevel by remember { mutableFloatStateOf(1.0f) }
    var inspectedKojeId by remember { mutableStateOf<String?>(null) }
    var placingKojeId by remember { mutableStateOf<String?>(null) }

    val placedUnits = remember(kojeList) {
        kojeList.filter { it.hasMapPosition() }
    }
    val unplacedUnits = remember(kojeList) {
        kojeList.filter { !it.hasMapPosition() }.sortedBy { it.znaceni }
    }
    val placingKoje = remember(kojeList, placingKojeId) {
        placingKojeId?.let { id -> kojeList.find { it.id == id } }
    }
    val inspectedKoje = remember(kojeList, inspectedKojeId) {
        inspectedKojeId?.let { id -> kojeList.find { it.id == id } }
    }

    val freeCount = remember(kojeList) { kojeList.count { it.stav.equals("Volná", ignoreCase = true) } }
    val occupiedCount = remember(kojeList) { kojeList.count { it.stav.equals("Obsazeno", ignoreCase = true) } }
    val repairCount = remember(kojeList) { kojeList.count { it.stav.equals("Oprava", ignoreCase = true) } }
    val photoUnitsCount = remember(kojeList) { kojeList.count { it.hasPhoto() } }
    val occupancyPct = remember(kojeList, occupiedCount) {
        if (kojeList.isEmpty()) 0 else (occupiedCount * 100) / kojeList.size
    }

    // Map coordinate extents in multiples of MAPA_GRID_STEP (200)
    val maxXUnits = remember(placedUnits) {
        val farthestX = placedUnits.maxOfOrNull { (it.mapaX ?: 0) + it.effectiveMapaSirka() } ?: 0
        val padded = max(MAPA_DEFAULT_WIDTH, farthestX + MAPA_GRID_STEP * 2)
        ceil(padded / MAPA_GRID_STEP.toDouble()).toInt() * MAPA_GRID_STEP
    }
    val maxYUnits = remember(placedUnits) {
        val farthestY = placedUnits.maxOfOrNull { (it.mapaY ?: 0) + it.effectiveMapaVyska() } ?: 0
        val padded = max(MAPA_DEFAULT_HEIGHT, farthestY + MAPA_GRID_STEP * 2)
        ceil(padded / MAPA_GRID_STEP.toDouble()).toInt() * MAPA_GRID_STEP
    }

    val hScrollState = rememberScrollState()
    val vScrollState = rememberScrollState()

    val selectedMapSubTab = when (activeStatusFilter) {
        "Volná" -> 1
        "Obsazeno" -> 2
        "Oprava" -> 3
        else -> 0
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Mapa areálu",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${placedUnits.size}/${kojeList.size} na mapě",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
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
                                contentDescription = "Zpět"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { zoomLevel = (zoomLevel - 0.2f).coerceAtLeast(0.55f) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("floor_plan_zoom_out")
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Oddálit mapu")
                        }
                        IconButton(
                            onClick = { zoomLevel = 1.0f },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Výchozí měřítko")
                        }
                        IconButton(
                            onClick = { zoomLevel = (zoomLevel + 0.2f).coerceAtMost(2.2f) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("floor_plan_zoom_in")
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Přiblížit mapu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                TwoRowAgendaNavBar(
                    activeAgenda = MainAgendaTab.MAPA,
                    subTabs = listOf("VŠE", "VOLNÉ", "OBSAZENO", "OPRAVA"),
                    selectedSubIndex = selectedMapSubTab,
                    onSelectAgenda = onSelectAgenda,
                    onSelectSubTab = { idx ->
                        activeStatusFilter = when (idx) {
                            1 -> "Volná"
                            2 -> "Obsazeno"
                            3 -> "Oprava"
                            else -> null
                        }
                    }
                )
            }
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
            // 1. Compact Status Legend & Occupancy Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MapLegendChip(
                            label = "Obsazeno",
                            count = occupiedCount,
                            fill = MapStatusOccupiedFill,
                            accent = MapLegendOccupiedAccent,
                            selected = activeStatusFilter == "Obsazeno",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Obsazeno") null else "Obsazeno"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_occupied")
                        )
                        MapLegendChip(
                            label = "Volná",
                            count = freeCount,
                            fill = MapStatusFreeFill,
                            accent = MapLegendFreeAccent,
                            selected = activeStatusFilter == "Volná",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Volná") null else "Volná"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_free")
                        )
                        MapLegendChip(
                            label = "Oprava",
                            count = repairCount,
                            fill = MapStatusRepairFill,
                            accent = MapLegendRepairAccent,
                            selected = activeStatusFilter == "Oprava",
                            onClick = {
                                activeStatusFilter = if (activeStatusFilter == "Oprava") null else "Oprava"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legend_filter_repair")
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$occupancyPct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Interactive XY Coordinate Map Canvas (Scale 200)
            val density = LocalDensity.current
            val cellDp = (32f * zoomLevel).dp
            val leftRulerDp = 50.dp
            val topRulerDp = 30.dp
            val gridWidthDp = cellDp * (maxXUnits / MAPA_GRID_STEP)
            val gridHeightDp = cellDp * (maxYUnits / MAPA_GRID_STEP)
            val totalWidthDp = leftRulerDp + gridWidthDp + 24.dp
            val totalHeightDp = topRulerDp + gridHeightDp + 32.dp

            val cellPx = with(density) { cellDp.toPx() }
            val leftRulerPx = with(density) { leftRulerDp.toPx() }
            val topRulerPx = with(density) { topRulerDp.toPx() }
            val pxPerUnit = cellPx / MAPA_GRID_STEP.toFloat()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MapBgWhite)
                    .horizontalScroll(hScrollState)
                    .verticalScroll(vScrollState)
                    .testTag("floor_plan_blueprint_container")
            ) {
                val axisPaint = remember(density, zoomLevel) {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = MapAxisText.toArgb()
                        textSize = with(density) { 11.sp.toPx() }
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    }
                }
                val yAxisPaint = remember(density, zoomLevel) {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = MapAxisText.toArgb()
                        textSize = with(density) { 11.sp.toPx() }
                        textAlign = Paint.Align.RIGHT
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    }
                }
                val unitLabelPaint = remember(density, zoomLevel) {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFF1F2937).toArgb()
                        textSize = with(density) { (10.5f * zoomLevel.coerceIn(0.75f, 1.4f)).sp.toPx() }
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                }
                val subLabelPaint = remember(density, zoomLevel) {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFF374151).toArgb()
                        textSize = with(density) { (8.5f * zoomLevel.coerceIn(0.75f, 1.3f)).sp.toPx() }
                        textAlign = Paint.Align.CENTER
                    }
                }

                Canvas(
                    modifier = Modifier
                        .width(totalWidthDp)
                        .height(totalHeightDp)
                        .pointerInput(placedUnits, placingKoje, pxPerUnit, leftRulerPx, topRulerPx) {
                            fun findHitUnit(tapOffset: Offset): Koje? {
                                val mapXRaw = (tapOffset.x - leftRulerPx) / pxPerUnit
                                val mapYRaw = (tapOffset.y - topRulerPx) / pxPerUnit
                                if (mapXRaw < 0f || mapYRaw < 0f) return null
                                return placedUnits.lastOrNull { k ->
                                    val ux = (k.mapaX ?: 0).toFloat()
                                    val uy = (k.mapaY ?: 0).toFloat()
                                    val uw = k.effectiveMapaSirka().toFloat()
                                    val uh = k.effectiveMapaVyska().toFloat()
                                    mapXRaw >= ux && mapXRaw <= ux + uw && mapYRaw >= uy && mapYRaw <= uy + uh
                                }
                            }

                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    if (placingKoje != null) return@detectTapGestures
                                    val hit = findHitUnit(tapOffset)
                                    if (hit != null) {
                                        inspectedKojeId = null
                                        onNavigateToDetail(hit.id)
                                    }
                                },
                                onTap = { tapOffset ->
                                    val mapXRaw = (tapOffset.x - leftRulerPx) / pxPerUnit
                                    val mapYRaw = (tapOffset.y - topRulerPx) / pxPerUnit
                                    if (mapXRaw < 0f || mapYRaw < 0f) return@detectTapGestures

                                    if (placingKoje != null) {
                                        val snappedX = (floor(mapXRaw / MAPA_GRID_STEP.toDouble()).toInt() * MAPA_GRID_STEP)
                                            .coerceIn(0, 20000)
                                        val snappedY = (floor(mapYRaw / MAPA_GRID_STEP.toDouble()).toInt() * MAPA_GRID_STEP)
                                            .coerceIn(0, 20000)
                                        viewModel.updateKoje(
                                            placingKoje.copy(
                                                mapaX = snappedX,
                                                mapaY = snappedY,
                                                mapaSirka = placingKoje.effectiveMapaSirka(),
                                                mapaVyska = placingKoje.effectiveMapaVyska()
                                            )
                                        )
                                        inspectedKojeId = placingKoje.id
                                        placingKojeId = null
                                        Toast.makeText(
                                            context,
                                            "Umístěno ${placingKoje.znaceni} na X=$snappedX, Y=$snappedY",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@detectTapGestures
                                    }

                                    val hit = findHitUnit(tapOffset)
                                    if (hit != null) {
                                        inspectedKojeId = hit.id
                                    }
                                }
                            )
                        }
                ) {
                    val gridRight = leftRulerPx + maxXUnits * pxPerUnit
                    val gridBottom = topRulerPx + maxYUnits * pxPerUnit

                    // White canvas background
                    drawRect(color = MapBgWhite, topLeft = Offset.Zero, size = size)

                    // Vertical grid lines (every 200 units) + X axis labels (every 1000)
                    var gx = 0
                    while (gx <= maxXUnits) {
                        val px = leftRulerPx + gx * pxPerUnit
                        val isMajor = gx % 1000 == 0
                        drawLine(
                            color = if (isMajor) MapGridMajor else MapGridMinor,
                            start = Offset(px, topRulerPx),
                            end = Offset(px, gridBottom),
                            strokeWidth = if (isMajor) 1.4f else 1f
                        )
                        if (isMajor && gx > 0) {
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawText(
                                    gx.toString(),
                                    px,
                                    topRulerPx - 8.dp.toPx(),
                                    axisPaint
                                )
                            }
                        }
                        gx += MAPA_GRID_STEP
                    }

                    // Horizontal grid lines (every 200 units) + Y axis labels (every 1000)
                    var gy = 0
                    while (gy <= maxYUnits) {
                        val py = topRulerPx + gy * pxPerUnit
                        val isMajor = gy % 1000 == 0
                        drawLine(
                            color = if (isMajor) MapGridMajor else MapGridMinor,
                            start = Offset(leftRulerPx, py),
                            end = Offset(gridRight, py),
                            strokeWidth = if (isMajor) 1.4f else 1f
                        )
                        if (isMajor && gy > 0) {
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawText(
                                    gy.toString(),
                                    leftRulerPx - 8.dp.toPx(),
                                    py + 4.dp.toPx(),
                                    yAxisPaint
                                )
                            }
                        }
                        gy += MAPA_GRID_STEP
                    }

                    // Draw placed containers at exact (X, Y, Sirka, Vyska)
                    placedUnits.forEach { koje ->
                        val ux = leftRulerPx + (koje.mapaX ?: 0) * pxPerUnit
                        val uy = topRulerPx + (koje.mapaY ?: 0) * pxPerUnit
                        val uw = koje.effectiveMapaSirka() * pxPerUnit
                        val uh = koje.effectiveMapaVyska() * pxPerUnit

                        val isDimmed = activeStatusFilter != null &&
                            !koje.stav.equals(activeStatusFilter, ignoreCase = true)
                        val isSelected = inspectedKojeId == koje.id

                        val baseFill = when (koje.stav.lowercase()) {
                            "obsazeno" -> MapStatusOccupiedFill
                            "oprava" -> MapStatusRepairFill
                            else -> MapStatusFreeFill
                        }
                        val fill = if (isDimmed) baseFill.copy(alpha = 0.28f) else baseFill

                        // Slight 1px inset so adjacent container borders stay crisp
                        val inset = 0.75f
                        val rectW = max(1f, uw - inset * 2)
                        val rectH = max(1f, uh - inset * 2)
                        drawRect(
                            color = fill,
                            topLeft = Offset(ux + inset, uy + inset),
                            size = Size(rectW, rectH)
                        )
                        val hasFlagF = koje.popis.contains("příznak F", ignoreCase = true)
                        if (hasFlagF && !isDimmed) {
                            val stripH = rectH * 0.44f
                            drawRect(
                                color = MapStatusRepairFill,
                                topLeft = Offset(ux + inset, uy + inset + rectH - stripH),
                                size = Size(rectW, stripH)
                            )
                        }
                        drawRect(
                            color = if (isSelected) MapUnitSelectedBorder else MapUnitBorder,
                            topLeft = Offset(ux + inset, uy + inset),
                            size = Size(rectW, rectH),
                            style = Stroke(width = if (isSelected) 3.dp.toPx() else 1.25.dp.toPx())
                        )

                        // Draw centered unit code (wrapped cleanly inside rectangle)
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            nc.save()
                            nc.clipRect(ux + 2f, uy + 2f, ux + uw - 2f, uy + uh - 2f)

                            val textColor = if (isDimmed) Color(0xFF9CA3AF).toArgb() else Color(0xFF1F2937).toArgb()
                            unitLabelPaint.color = textColor
                            subLabelPaint.color = textColor

                            val code = koje.znaceni.ifBlank { "?" }
                            val maxCharsPerLine = max(4, ((uw - 6f) / (unitLabelPaint.textSize * 0.58f)).roundToInt())
                            val lines = if (code.length > maxCharsPerLine && uh > unitLabelPaint.textSize * 2.4f) {
                                code.chunked(maxCharsPerLine).take(3)
                            } else {
                                listOf(code)
                            }
                            val lineHeight = unitLabelPaint.textSize * 1.15f
                            var textY = uy + lineHeight + 2f
                            lines.forEach { ln ->
                                nc.drawText(ln, ux + uw / 2f, textY, unitLabelPaint)
                                textY += lineHeight
                            }

                            // Show F flag badge or tenant/size if space allows
                            if (hasFlagF && uh >= cellPx * 0.85f) {
                                nc.drawText("F", ux + uw / 2f, uy + uh - 5f, subLabelPaint)
                            } else if (uh >= cellPx * 0.9f && uw >= cellPx * 1.6f) {
                                val sub = if (koje.stav.equals("Obsazeno", ignoreCase = true) && !koje.najemceJmeno.isNullOrBlank()) {
                                    koje.najemceJmeno.take(16)
                                } else {
                                    "${koje.effectiveMapaSirka()}×${koje.effectiveMapaVyska()}"
                                }
                                nc.drawText(sub, ux + uw / 2f, minOf(uy + uh - 4f, textY + 1f), subLabelPaint)
                            }
                            nc.restore()
                        }

                        // Small green indicator dot in top-left corner when unit has at least one photo
                        if (koje.hasPhoto()) {
                            val dotRadius = minOf(3.8.dp.toPx(), rectW * 0.16f, rectH * 0.16f)
                                .coerceAtLeast(2.4.dp.toPx())
                            val dotMargin = minOf(3.2.dp.toPx(), rectW * 0.12f, rectH * 0.12f)
                                .coerceAtLeast(1.8.dp.toPx())
                            val dotCenter = Offset(
                                x = ux + inset + dotMargin + dotRadius,
                                y = uy + inset + dotMargin + dotRadius
                            )
                            val dotAlpha = if (isDimmed) 0.35f else 1f
                            drawCircle(
                                color = MapPhotoDotRing.copy(alpha = dotAlpha),
                                radius = dotRadius + 1.2.dp.toPx(),
                                center = dotCenter
                            )
                            drawCircle(
                                color = MapPhotoDotFill.copy(alpha = dotAlpha),
                                radius = dotRadius,
                                center = dotCenter
                            )
                        }
                    }
                }
            }

            // Bottom footer below the map: photo legend text row + placing/unplaced units bar
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 80.dp, top = 8.dp, bottom = 8.dp)
                            .testTag("floor_plan_photo_legend"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MapPhotoDotFill)
                        )
                        Text(
                            text = "Zelená tečka v levém rohu = foto doplněno ($photoUnitsCount/${kojeList.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (placingKoje != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 80.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Klepněte do mřížky pro umístění kóje ${placingKoje.znaceni} (${placingKoje.effectiveMapaSirka()}×${placingKoje.effectiveMapaVyska()})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { placingKojeId = null }) {
                                    Text("Zrušit")
                                }
                            }
                        }
                    } else if (unplacedUnits.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 80.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Neumístěné kóje (${unplacedUnits.size}) — klepněte pro umístění",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = {
                                            val layout = computeAutoLayoutForUnplaced(kojeList)
                                            unplacedUnits.forEach { u ->
                                                val pos = layout[u.id]
                                                if (pos != null) {
                                                    viewModel.updateKoje(
                                                        u.copy(
                                                            mapaX = pos.first,
                                                            mapaY = pos.second,
                                                            mapaSirka = u.effectiveMapaSirka(),
                                                            mapaVyska = u.effectiveMapaVyska()
                                                        )
                                                    )
                                                }
                                            }
                                            Toast.makeText(
                                                context,
                                                "Rozmístěno ${unplacedUnits.size} kójí do mřížky (krok $MAPA_GRID_STEP)",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("map_auto_place_button")
                                    ) {
                                        Icon(Icons.Default.AutoAwesomeMosaic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Rozmístit vše", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 12.dp, end = 84.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    unplacedUnits.forEach { u ->
                                        AssistChip(
                                            onClick = { placingKojeId = u.id },
                                            label = {
                                                Text("${u.znaceni} (${u.effectiveMapaSirka()}×${u.effectiveMapaVyska()})")
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Interactive Unit Inspector & Position Editor Bottom Sheet
    if (inspectedKoje != null) {
        MapaKojeBottomSheet(
            koje = inspectedKoje,
            onDismiss = { inspectedKojeId = null },
            onSaveKoje = { updated ->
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

@Composable
private fun MapLegendChip(
    label: String,
    count: Int,
    fill: Color,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent else fill,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else MapUnitBorder.copy(alpha = 0.6f)),
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else accent)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "$label ($count)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color(0xFF1F2937),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapaKojeBottomSheet(
    koje: Koje,
    onDismiss: () -> Unit,
    onSaveKoje: (Koje) -> Unit,
    onOpenFullDetail: () -> Unit
) {
    var posX by remember(koje.id, koje.mapaX) { mutableIntStateOf(koje.mapaX ?: 0) }
    var posY by remember(koje.id, koje.mapaY) { mutableIntStateOf(koje.mapaY ?: 0) }
    var sizeX by remember(koje.id, koje.mapaSirka) { mutableIntStateOf(koje.effectiveMapaSirka()) }
    var sizeY by remember(koje.id, koje.mapaVyska) { mutableIntStateOf(koje.effectiveMapaVyska()) }
    var selectedStatus by remember(koje.id, koje.stav) { mutableStateOf(koje.stav) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val sysPrefix = if (koje.kod.isNotBlank()) "#${koje.kod} / " else ""
                    Text(
                        text = "${sysPrefix}${koje.znaceni} • Typ ${koje.typ.ifBlank { "M" }}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val photoCnt = koje.photoCount()
                    val photoSuffix = if (photoCnt > 0) " • Foto: $photoCnt×" else ""
                    val subtitle = if (!koje.najemceJmeno.isNullOrBlank()) {
                        "Nájemce: ${koje.najemceJmeno}$photoSuffix"
                    } else {
                        "Stav: ${koje.stav}$photoSuffix"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (koje.popis.isNotBlank()) {
                        Text(
                            text = koje.popis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenFullDetail,
                    modifier = Modifier.testTag("sheet_open_detail_button")
                ) {
                    Text("Detail")
                }
            }

            // Position & Dimensions on Map (Step 200)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Souřadnice a rozměr (krok $MAPA_GRID_STEP)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                val tmp = sizeX
                                sizeX = sizeY
                                sizeY = tmp
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("sheet_rotate_size_button")
                        ) {
                            Icon(Icons.Default.ScreenRotationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Otočit X↔Y")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoordinateStepper(
                            label = "X",
                            value = posX,
                            minVal = 0,
                            maxVal = 20000,
                            step = MAPA_GRID_STEP,
                            onChange = { posX = it },
                            modifier = Modifier.weight(1f)
                        )
                        CoordinateStepper(
                            label = "Y",
                            value = posY,
                            minVal = 0,
                            maxVal = 20000,
                            step = MAPA_GRID_STEP,
                            onChange = { posY = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoordinateStepper(
                            label = "Vel. X",
                            value = sizeX,
                            minVal = 200,
                            maxVal = 5000,
                            step = MAPA_GRID_STEP,
                            onChange = { sizeX = it },
                            modifier = Modifier.weight(1f)
                        )
                        CoordinateStepper(
                            label = "Vel. Y",
                            value = sizeY,
                            minVal = 200,
                            maxVal = 5000,
                            step = MAPA_GRID_STEP,
                            onChange = { sizeY = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Quick container size presets matching attachment
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "S 200×200" to (200 to 200),
                            "M 400×200" to (400 to 200),
                            "L 600×200" to (600 to 200),
                            "XL 200×600" to (200 to 600)
                        ).forEach { (lbl, dims) ->
                            FilterChip(
                                selected = sizeX == dims.first && sizeY == dims.second,
                                onClick = {
                                    sizeX = dims.first
                                    sizeY = dims.second
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // Quick status selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Volná", "Obsazeno", "Oprava").forEach { st ->
                    FilterChip(
                        selected = selectedStatus.equals(st, ignoreCase = true),
                        onClick = { selectedStatus = st },
                        label = { Text(st) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_status_$st")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveKoje(
                            koje.copy(
                                stav = selectedStatus,
                                obsazeno = selectedStatus.equals("Obsazeno", ignoreCase = true),
                                mapaX = posX,
                                mapaY = posY,
                                mapaSirka = sizeX,
                                mapaVyska = sizeY
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sheet_save_map_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uložit pozici a stav")
                }
            }
        }
    }
}

@Composable
private fun CoordinateStepper(
    label: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    step: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onChange((value - step).coerceIn(minVal, maxVal)) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Snížit $label", modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = { onChange((value + step).coerceIn(minVal, maxVal)) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zvýšit $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}
