package com.example.zkylight.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.KidDrawing
import com.example.zkylight.model.MemberRole
import com.example.zkylight.ui.theme.ZkylightColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class DrawStroke(
    val normalizedPoints: List<Offset>,
    val color: Color,
    val normalizedWidth: Float // fraction of canvas height so strokes scale cleanly to 1280x720 PNG
)

private val PAINT_PALETTE = listOf(
    Color(0xFF111827), // Black
    Color(0xFFEF4444), // Red
    Color(0xFFF97316), // Orange
    Color(0xFFFACC15), // Yellow
    Color(0xFF22C55E), // Green
    Color(0xFF14B8A6), // Teal
    Color(0xFF38BDF8), // Sky Blue
    Color(0xFF2563EB), // Royal Blue
    Color(0xFF8B5CF6), // Purple
    Color(0xFFEC4899), // Pink
    Color(0xFF92400E), // Brown
    Color(0xFF94A3B8)  // Silver Gray
)

// Brush widths expressed as fraction of canvas height
private val BRUSH_SIZES = listOf(
    0.008f to 10.dp,
    0.018f to 16.dp,
    0.034f to 22.dp,
    0.056f to 28.dp
)

private val DRAWING_DATE_FMT = DateTimeFormatter.ofPattern("MMM d")

@Composable
fun DrawingScreen(
    drawings: List<KidDrawing>,
    members: List<FamilyMember>,
    isSectionLocked: Boolean = false,
    onSaveDrawing: (bitmap: Bitmap, artistName: String, existingDrawingId: String?, onSaved: (KidDrawing) -> Unit) -> Unit,
    onDeleteDrawing: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val kids = remember(members) { members.filter { it.role == MemberRole.KID } }

    var selectedColor by remember { mutableStateOf(PAINT_PALETTE[0]) }
    var isEraser by remember { mutableStateOf(false) }
    var selectedBrushFraction by remember { mutableFloatStateOf(BRUSH_SIZES[1].first) }
    var selectedArtist by remember { mutableStateOf("") }

    // Currently selected saved drawing (null = blank new page)
    var activeDrawingId by remember { mutableStateOf<String?>(null) }
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saveCounter by remember { mutableIntStateOf(0) }

    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasPixelSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Load saved drawing bitmap onto canvas when a thumbnail is tapped
    val activeDrawing = remember(drawings, activeDrawingId) {
        drawings.find { it.id == activeDrawingId }
    }
    LaunchedEffect(activeDrawing?.filePath, saveCounter) {
        val path = activeDrawing?.filePath
        if (path.isNullOrBlank()) {
            baseBitmap = null
        } else {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(path)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }.getOrNull()
            }
            baseBitmap = loaded
        }
    }

    val activeColor by rememberUpdatedState(if (isEraser) Color.White else selectedColor)
    val activeBrush by rememberUpdatedState(selectedBrushFraction)

    fun startNewBlankCanvas() {
        activeDrawingId = null
        baseBitmap = null
        strokes.clear()
        activePoints = emptyList()
    }

    // When Lock Mode activates on Draw, clear any open sibling drawing so only new drawings can be made
    LaunchedEffect(isSectionLocked) {
        if (isSectionLocked && activeDrawingId != null) {
            startNewBlankCanvas()
        }
    }

    fun saveCurrentCanvas() {
        val outW = 1280
        val outH = 720
        val rendered = renderDrawingBitmap(
            width = outW,
            height = outH,
            baseBitmap = if (isSectionLocked) null else baseBitmap,
            strokes = strokes.toList()
        )
        val artistToTag = if (selectedArtist.isNotBlank()) selectedArtist else activeDrawing?.artistName.orEmpty()
        // In Lock Mode, always save as a brand-new drawing and reset to a blank page so existing pictures can never be overwritten
        val targetId = if (isSectionLocked) null else activeDrawingId
        onSaveDrawing(rendered, artistToTag, targetId) { saved ->
            if (isSectionLocked) {
                startNewBlankCanvas()
            } else {
                activeDrawingId = saved.id
                strokes.clear()
                activePoints = emptyList()
                saveCounter++
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isSectionLocked) 12.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header & optional kid artist tagger (hidden in Lock Mode so only drawing + selecting drawings remain)
        if (!isSectionLocked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kids Drawing Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZkylightColors.TextPrimary
                    )
                    Text(
                        text = "Saved drawings join today's slideshow and stay for 3 days before rotating out",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }

                if (kids.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Artist:",
                            style = MaterialTheme.typography.labelLarge,
                            color = ZkylightColors.TextSecondary
                        )
                        kids.forEach { kid ->
                            FilterChip(
                                selected = selectedArtist == kid.name,
                                onClick = {
                                    selectedArtist = if (selectedArtist == kid.name) "" else kid.name
                                },
                                label = { Text("${kid.emoji} ${kid.name}") }
                            )
                        }
                    }
                }
            }
        }

        // Drawing Toolbar (always visible so kids can draw freely even in Lock Mode)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 12 Color Swatches
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PAINT_PALETTE.forEach { swatch ->
                        val isSelected = !isEraser && selectedColor == swatch
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isSelected) 3.dp else 1.5.dp,
                                    color = if (isSelected) ZkylightColors.Primary else Color.White,
                                    shape = CircleShape
                                )
                                .clickable {
                                    isEraser = false
                                    selectedColor = swatch
                                }
                        )
                    }
                }

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(ZkylightColors.Border)
                )

                // Eraser toggle
                FilterChip(
                    selected = isEraser,
                    onClick = { isEraser = !isEraser },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "Eraser",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Eraser") }
                )

                // Brush Sizes
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BRUSH_SIZES.forEach { (fraction, dotDp) ->
                        val picked = selectedBrushFraction == fraction
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (picked) ZkylightColors.Primary.copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (picked) 2.dp else 1.dp,
                                    color = if (picked) ZkylightColors.Primary else ZkylightColors.Border,
                                    shape = CircleShape
                                )
                                .clickable { selectedBrushFraction = fraction },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(dotDp.coerceAtMost(24.dp))
                                    .clip(CircleShape)
                                    .background(if (isEraser) ZkylightColors.TextSecondary else selectedColor)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(ZkylightColors.Border)
                )

                // Undo, Clear, Save
                OutlinedButton(
                    onClick = {
                        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                    },
                    enabled = strokes.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Undo")
                }

                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        activePoints = emptyList()
                        baseBitmap = null
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear")
                }

                Button(
                    onClick = ::saveCurrentCanvas,
                    enabled = strokes.isNotEmpty() || baseBitmap != null,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
            }
        }

        // Main Workspace: Huge Drawing Canvas (left) + Saved Drawings Selector (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Paint Canvas
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(2.dp, ZkylightColors.Border),
                shadowElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .onSizeChanged { size ->
                            if (size.width > 0 && size.height > 0) {
                                canvasPixelSize = size
                            }
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = canvasPixelSize.width.coerceAtLeast(1).toFloat()
                                val h = canvasPixelSize.height.coerceAtLeast(1).toFloat()
                                val startNorm = Offset(
                                    (down.position.x / w).coerceIn(0f, 1f),
                                    (down.position.y / h).coerceIn(0f, 1f)
                                )
                                val currentList = mutableListOf(startNorm)
                                activePoints = currentList.toList()
                                down.consume()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) {
                                        break
                                    }
                                    val nextNorm = Offset(
                                        (change.position.x / w).coerceIn(0f, 1f),
                                        (change.position.y / h).coerceIn(0f, 1f)
                                    )
                                    val last = currentList.last()
                                    if ((nextNorm - last).getDistance() >= 0.002f) {
                                        currentList += nextNorm
                                        activePoints = currentList.toList()
                                    }
                                    change.consume()
                                }

                                if (currentList.isNotEmpty()) {
                                    strokes += DrawStroke(
                                        normalizedPoints = currentList.toList(),
                                        color = activeColor,
                                        normalizedWidth = activeBrush
                                    )
                                }
                                activePoints = emptyList()
                            }
                        }
                ) {
                    val baseImage = remember(baseBitmap) { baseBitmap?.asImageBitmap() }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // White paper background
                        drawRect(color = Color.White)

                        // Previously saved drawing image if editing/viewing one
                        if (baseImage != null) {
                            drawImage(
                                image = baseImage,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt())
                            )
                        }

                        // Completed strokes
                        strokes.forEach { stroke ->
                            drawNormalizedStroke(
                                points = stroke.normalizedPoints,
                                color = stroke.color,
                                widthPx = stroke.normalizedWidth * size.height
                            )
                        }

                        // Live in-progress stroke
                        if (activePoints.isNotEmpty()) {
                            drawNormalizedStroke(
                                points = activePoints,
                                color = activeColor,
                                widthPx = activeBrush * size.height
                            )
                        }
                    }

                    // Gentle empty-canvas prompt before the first stroke
                    if (strokes.isEmpty() && activePoints.isEmpty() && baseBitmap == null) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = null,
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Draw with your finger! Tap Save to show it on the slideshow.",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }

            // Saved Drawings Selector Panel (Last 3 days — always visible so kids can pick other drawings even in Lock Mode)
            Surface(
                modifier = Modifier
                    .width(196.dp)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Drawings (${drawings.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ZkylightColors.TextPrimary
                            )
                            if (isSectionLocked) {
                                Text(
                                    text = "View only • New only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZkylightColors.Primary,
                            modifier = Modifier.clickable { startNewBlankCanvas() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "New drawing",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (drawings.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Saved drawings appear here for 3 days",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                    } else {
                        val today = remember { LocalDate.now() }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = drawings,
                                key = { "${it.id}_${it.createdAtMillis}" }
                            ) { drawing ->
                                val isSelected = !isSectionLocked && drawing.id == activeDrawingId
                                val dateLabel = when (drawing.createdDate) {
                                    today -> "Today"
                                    today.minusDays(1) -> "Yesterday"
                                    else -> drawing.createdDate.format(DRAWING_DATE_FMT)
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (!isSectionLocked) {
                                                Modifier.clickable {
                                                    activeDrawingId = drawing.id
                                                    strokes.clear()
                                                    activePoints = emptyList()
                                                }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) ZkylightColors.Primary else ZkylightColors.Border
                                    )
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .background(Color.White)
                                        ) {
                                            val thumbRequest = remember(drawing.filePath, drawing.createdAtMillis) {
                                                ImageRequest.Builder(context)
                                                    .data(File(drawing.filePath))
                                                    .memoryCacheKey("${drawing.id}_${drawing.createdAtMillis}")
                                                    .crossfade(true)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = thumbRequest,
                                                contentDescription = drawing.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            // Delete button hidden when Lock Mode is active!
                                            if (!isSectionLocked) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Black.copy(alpha = 0.55f),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(22.dp)
                                                        .clickable {
                                                            if (activeDrawingId == drawing.id) {
                                                                startNewBlankCanvas()
                                                            }
                                                            onDeleteDrawing(drawing.id)
                                                        }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Delete drawing",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(ZkylightColors.Surface)
                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = drawing.artistName.ifBlank { dateLabel },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ZkylightColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (drawing.artistName.isNotBlank()) {
                                                Text(
                                                    text = dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ZkylightColors.TextSecondary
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
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNormalizedStroke(
    points: List<Offset>,
    color: Color,
    widthPx: Float
) {
    if (points.isEmpty()) return
    val w = size.width
    val h = size.height
    if (points.size == 1) {
        val p = Offset(points[0].x * w, points[0].y * h)
        drawCircle(color = color, radius = widthPx / 2f, center = p)
        return
    }
    val path = Path().apply {
        val first = points.first()
        moveTo(first.x * w, first.y * h)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = ((prev.x + curr.x) / 2f) * w
            val midY = ((prev.y + curr.y) / 2f) * h
            quadraticTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = points.last()
        lineTo(last.x * w, last.y * h)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = widthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun renderDrawingBitmap(
    width: Int,
    height: Int,
    baseBitmap: Bitmap?,
    strokes: List<DrawStroke>
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)

    if (baseBitmap != null) {
        canvas.drawBitmap(baseBitmap, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    strokes.forEach { stroke ->
        val pts = stroke.normalizedPoints
        if (pts.isEmpty()) return@forEach
        val strokePx = stroke.normalizedWidth * height
        if (pts.size == 1) {
            dotPaint.color = stroke.color.toArgb()
            canvas.drawCircle(pts[0].x * width, pts[0].y * height, strokePx / 2f, dotPaint)
        } else {
            paint.color = stroke.color.toArgb()
            paint.strokeWidth = strokePx
            val path = AndroidPath().apply {
                moveTo(pts[0].x * width, pts[0].y * height)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = ((prev.x + curr.x) / 2f) * width
                    val midY = ((prev.y + curr.y) / 2f) * height
                    quadTo(prev.x * width, prev.y * height, midX, midY)
                }
                val last = pts.last()
                lineTo(last.x * width, last.y * height)
            }
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}
