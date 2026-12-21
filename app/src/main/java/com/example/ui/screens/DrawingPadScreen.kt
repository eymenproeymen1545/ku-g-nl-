package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.JournalPage
import com.example.ui.theme.PaperLinedCream
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class DrawingTool(
    val labelTr: String,
    val labelEn: String,
    val icon: ImageVector
) {
    PENCIL("Kurşun", "Pencil", Icons.Filled.Edit),
    BALLPOINT("Tükenmez", "Ballpoint", Icons.Filled.Create),
    MARKER("Keçeli", "Marker", Icons.Filled.Draw),
    BRUSH("Fırça", "Brush", Icons.Filled.Brush),
    HIGHLIGHTER("Fosforlu", "Highlight", Icons.Filled.BorderColor),
    ERASER("Silgi", "Eraser", Icons.Filled.AutoFixNormal),
    LINE("Çizgi", "Line", Icons.Filled.HorizontalRule),
    RECT("Kare", "Square", Icons.Filled.CropSquare),
    CIRCLE("Daire", "Circle", Icons.Filled.Circle),
    ARROW("Ok", "Arrow", Icons.AutoMirrored.Filled.TrendingFlat),
    TEXT("Metin", "Text", Icons.Filled.TextFields);

    fun label(lang: AppLanguage) = if (lang == AppLanguage.EN) labelEn else labelTr
}

sealed interface DrawElement {
    data class Freehand(
        val points: List<Offset>,
        val color: Color,
        val strokeWidth: Float,
        val alpha: Float,
        val tool: DrawingTool
    ) : DrawElement

    data class Shape(
        val tool: DrawingTool,
        val start: Offset,
        val end: Offset,
        val color: Color,
        val strokeWidth: Float
    ) : DrawElement

    data class TextAnnotation(
        val position: Offset,
        val text: String,
        val color: Color,
        val fontSizePx: Float
    ) : DrawElement
}

private val DRAWING_COLORS = listOf(
    Color(0xFF1B2A4A), // Deep Navy
    Color(0xFF221E1A), // Charcoal Ink
    Color(0xFF8C5A3C), // Saddle Brown
    Color(0xFF4F7A59), // Forest Sage
    Color(0xFFC9A227), // Antique Gold
    Color(0xFFC0392B), // Crimson
    Color(0xFF2E86DE), // Cobalt Blue
    Color(0xFF8E44AD), // Plum
    Color(0xFFF1C40F), // Highlighter Yellow
    Color(0xFFE67E22)  // Terracotta Orange
)

@Composable
fun DrawingPadScreen(
    pages: List<JournalPage>,
    targetPageForAttach: JournalPage?,
    onDrawingSaved: (title: String, filePath: String, attachedPageId: String, strokeCount: Int) -> Unit,
    onAttachToPage: (page: JournalPage, filePath: String, title: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current

    var selectedTool by remember { mutableStateOf(DrawingTool.PENCIL) }
    var selectedColor by remember { mutableStateOf(DRAWING_COLORS.first()) }
    var strokeWidth by remember { mutableFloatStateOf(8f) }

    val elements = remember { mutableStateListOf<DrawElement>() }
    val redoStack = remember { mutableStateListOf<DrawElement>() }

    var activeFreehandPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeShapeStart by remember { mutableStateOf<Offset?>(null) }
    var activeShapeEnd by remember { mutableStateOf<Offset?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1080)) }

    var pendingTextPosition by remember { mutableStateOf<Offset?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var pendingAttachMode by remember { mutableStateOf(false) }

    fun effectiveAlpha(tool: DrawingTool): Float = when (tool) {
        DrawingTool.PENCIL -> 0.72f
        DrawingTool.BRUSH -> 0.55f
        DrawingTool.HIGHLIGHTER -> 0.32f
        else -> 1f
    }

    fun effectiveWidth(tool: DrawingTool, base: Float): Float = when (tool) {
        DrawingTool.BALLPOINT -> (base * 0.55f).coerceAtLeast(2.5f)
        DrawingTool.PENCIL -> (base * 0.8f).coerceAtLeast(3f)
        DrawingTool.MARKER -> base * 1.4f
        DrawingTool.BRUSH -> base * 2.1f
        DrawingTool.HIGHLIGHTER -> base * 2.8f
        DrawingTool.ERASER -> base * 2.4f
        else -> base
    }

    fun effectiveColor(tool: DrawingTool, base: Color): Color =
        if (tool == DrawingTool.ERASER) PaperLinedCream else base

    fun saveAndDispatch(title: String, attachPage: JournalPage?) {
        val w = canvasSize.width.coerceAtLeast(720)
        val h = canvasSize.height.coerceAtLeast(720)
        val bitmap = renderElementsToBitmap(elements, w, h)
        val dir = File(context.filesDir, "drawings").apply { mkdirs() }
        val file = File(dir, "sketch_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        onDrawingSaved(title, file.absolutePath, attachPage?.id.orEmpty(), elements.size)
        if (attachPage != null) {
            onAttachToPage(attachPage, file.absolutePath, title)
        }
    }

    fun exportPngToShare() {
        val w = canvasSize.width.coerceAtLeast(720)
        val h = canvasSize.height.coerceAtLeast(720)
        val bitmap = renderElementsToBitmap(elements, w, h)
        exportBitmapAsPng(context, bitmap)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Action Bar (Undo, Redo, Clear, Save, Attach, Export PNG)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (elements.isNotEmpty()) {
                            redoStack.add(elements.removeAt(elements.lastIndex))
                        }
                    },
                    enabled = elements.isNotEmpty(),
                    modifier = Modifier.testTag("draw_undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Geri Al")
                }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            elements.add(redoStack.removeAt(redoStack.lastIndex))
                        }
                    },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("draw_redo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Yinele")
                }
                IconButton(
                    onClick = {
                        elements.clear()
                        redoStack.clear()
                    },
                    enabled = elements.isNotEmpty(),
                    modifier = Modifier.testTag("draw_clear_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = strings.clearCanvas)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { exportPngToShare() },
                    enabled = elements.isNotEmpty(),
                    modifier = Modifier.testTag("draw_export_png_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = strings.exportPng)
                }
                IconButton(
                    onClick = {
                        pendingAttachMode = true
                        if (targetPageForAttach != null) {
                            showSaveDialog = true
                        } else if (pages.isNotEmpty()) {
                            showAttachDialog = true
                        } else {
                            pendingAttachMode = false
                            showSaveDialog = true
                        }
                    },
                    enabled = elements.isNotEmpty(),
                    modifier = Modifier.testTag("draw_attach_page_button")
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = strings.attachToPage)
                }
                Button(
                    onClick = {
                        pendingAttachMode = targetPageForAttach != null
                        showSaveDialog = true
                    },
                    enabled = elements.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("draw_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.saveAction)
                }
            }
        }

        // Low-Latency Interactive Drawing Canvas
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PaperLinedCream,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 4.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .onSizeChanged { canvasSize = it }
                .testTag("drawing_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(selectedTool, selectedColor, strokeWidth) {
                        if (selectedTool == DrawingTool.TEXT) {
                            detectTapGestures { offset ->
                                pendingTextPosition = offset
                            }
                        } else {
                            detectDragGestures(
                                onDragStart = { start ->
                                    redoStack.clear()
                                    when (selectedTool) {
                                        DrawingTool.LINE, DrawingTool.RECT, DrawingTool.CIRCLE, DrawingTool.ARROW -> {
                                            activeShapeStart = start
                                            activeShapeEnd = start
                                        }
                                        else -> {
                                            activeFreehandPoints = listOf(start)
                                        }
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val pt = change.position
                                    when (selectedTool) {
                                        DrawingTool.LINE, DrawingTool.RECT, DrawingTool.CIRCLE, DrawingTool.ARROW -> {
                                            activeShapeEnd = pt
                                        }
                                        else -> {
                                            activeFreehandPoints = activeFreehandPoints + pt
                                        }
                                    }
                                },
                                onDragEnd = {
                                    when (selectedTool) {
                                        DrawingTool.LINE, DrawingTool.RECT, DrawingTool.CIRCLE, DrawingTool.ARROW -> {
                                            val s = activeShapeStart
                                            val e = activeShapeEnd
                                            if (s != null && e != null) {
                                                elements.add(
                                                    DrawElement.Shape(
                                                        tool = selectedTool,
                                                        start = s,
                                                        end = e,
                                                        color = selectedColor,
                                                        strokeWidth = strokeWidth
                                                    )
                                                )
                                            }
                                            activeShapeStart = null
                                            activeShapeEnd = null
                                        }
                                        else -> {
                                            if (activeFreehandPoints.isNotEmpty()) {
                                                elements.add(
                                                    DrawElement.Freehand(
                                                        points = activeFreehandPoints,
                                                        color = effectiveColor(selectedTool, selectedColor),
                                                        strokeWidth = effectiveWidth(selectedTool, strokeWidth),
                                                        alpha = effectiveAlpha(selectedTool),
                                                        tool = selectedTool
                                                    )
                                                )
                                            }
                                            activeFreehandPoints = emptyList()
                                        }
                                    }
                                },
                                onDragCancel = {
                                    activeFreehandPoints = emptyList()
                                    activeShapeStart = null
                                    activeShapeEnd = null
                                }
                            )
                        }
                    }
            ) {
                drawRect(color = PaperLinedCream)

                elements.forEach { drawElement(it) }

                // Live preview of active stroke or shape
                if (activeFreehandPoints.isNotEmpty()) {
                    drawElement(
                        DrawElement.Freehand(
                            points = activeFreehandPoints,
                            color = effectiveColor(selectedTool, selectedColor),
                            strokeWidth = effectiveWidth(selectedTool, strokeWidth),
                            alpha = effectiveAlpha(selectedTool),
                            tool = selectedTool
                        )
                    )
                }
                val s = activeShapeStart
                val e = activeShapeEnd
                if (s != null && e != null) {
                    drawElement(
                        DrawElement.Shape(
                            tool = selectedTool,
                            start = s,
                            end = e,
                            color = selectedColor,
                            strokeWidth = strokeWidth
                        )
                    )
                }
            }
        }

        // 11-Tool Selector Strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(DrawingTool.entries) { tool ->
                FilterChip(
                    selected = selectedTool == tool,
                    onClick = { selectedTool = tool },
                    label = { Text(tool.label(language), style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(tool.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("tool_${tool.name.lowercase()}")
                )
            }
        }

        // Color Swatches & Stroke Thickness Control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(DRAWING_COLORS) { color ->
                    val isSelected = selectedColor == color
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                shape = CircleShape
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }

            Column(
                modifier = Modifier.width(120.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${strokeWidth.toInt()} px",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = strokeWidth,
                    onValueChange = { strokeWidth = it },
                    valueRange = 2f..36f
                )
            }
        }
    }

    // Text Placement Dialog
    val textPos = pendingTextPosition
    if (textPos != null) {
        var textInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextPosition = null },
            title = { Text("Tuvale Metin Ekle") },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it.take(80) },
                    placeholder = { Text("Metninizi yazın...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = textInput.trim()
                    if (trimmed.isNotEmpty()) {
                        redoStack.clear()
                        elements.add(
                            DrawElement.TextAnnotation(
                                position = textPos,
                                text = trimmed,
                                color = selectedColor,
                                fontSizePx = (strokeWidth * 3.5f).coerceIn(28f, 78f)
                            )
                        )
                    }
                    pendingTextPosition = null
                }) { Text(strings.saveAction) }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPosition = null }) { Text(strings.cancelAction) }
            }
        )
    }

    // Pick Page to Attach Dialog
    var chosenAttachPage by remember(targetPageForAttach) { mutableStateOf(targetPageForAttach) }
    if (showAttachDialog) {
        AlertDialog(
            onDismissRequest = { showAttachDialog = false },
            title = { Text(strings.attachToPage) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pages.takeLast(6).reversed().forEach { page ->
                        OutlinedButton(
                            onClick = {
                                chosenAttachPage = page
                                showAttachDialog = false
                                showSaveDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("#${page.pageNumber} • ${page.title.ifBlank { strings.pageNumberLabel }}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAttachDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }

    // Save Drawing Title Dialog
    if (showSaveDialog) {
        var drawingTitle by remember { mutableStateOf("Kuş Eskizi") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(strings.saveAction) },
            text = {
                OutlinedTextField(
                    value = drawingTitle,
                    onValueChange = { drawingTitle = it.take(80) },
                    label = { Text("Çizim Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val pageToAttach = if (pendingAttachMode) chosenAttachPage else null
                    saveAndDispatch(drawingTitle.trim().ifBlank { "Çizim" }, pageToAttach)
                    showSaveDialog = false
                }) { Text(strings.saveAction) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }
}

private fun DrawScope.drawElement(element: DrawElement) {
    when (element) {
        is DrawElement.Freehand -> {
            if (element.points.size == 1) {
                drawCircle(
                    color = element.color.copy(alpha = element.alpha),
                    radius = element.strokeWidth / 2f,
                    center = element.points.first()
                )
            } else if (element.points.size > 1) {
                val path = Path().apply {
                    moveTo(element.points.first().x, element.points.first().y)
                    for (i in 1 until element.points.size) {
                        val prev = element.points[i - 1]
                        val curr = element.points[i]
                        quadraticTo(
                            prev.x,
                            prev.y,
                            (prev.x + curr.x) / 2f,
                            (prev.y + curr.y) / 2f
                        )
                    }
                }
                drawPath(
                    path = path,
                    color = element.color.copy(alpha = element.alpha),
                    style = Stroke(
                        width = element.strokeWidth,
                        cap = if (element.tool == DrawingTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        is DrawElement.Shape -> {
            val stroke = Stroke(width = element.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (element.tool) {
                DrawingTool.LINE -> {
                    drawLine(
                        color = element.color,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                DrawingTool.RECT -> {
                    val left = min(element.start.x, element.end.x)
                    val top = min(element.start.y, element.end.y)
                    val width = kotlin.math.abs(element.end.x - element.start.x)
                    val height = kotlin.math.abs(element.end.y - element.start.y)
                    drawRect(
                        color = element.color,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = stroke
                    )
                }

                DrawingTool.CIRCLE -> {
                    val left = min(element.start.x, element.end.x)
                    val top = min(element.start.y, element.end.y)
                    val width = kotlin.math.abs(element.end.x - element.start.x)
                    val height = kotlin.math.abs(element.end.y - element.start.y)
                    drawOval(
                        color = element.color,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = stroke
                    )
                }

                DrawingTool.ARROW -> {
                    drawLine(
                        color = element.color,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round
                    )
                    val angle = atan2(
                        (element.end.y - element.start.y).toDouble(),
                        (element.end.x - element.start.x).toDouble()
                    )
                    val headLen = (element.strokeWidth * 3.2f).coerceAtLeast(22f)
                    val wing1 = Offset(
                        (element.end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                        (element.end.y - headLen * sin(angle - Math.PI / 6)).toFloat()
                    )
                    val wing2 = Offset(
                        (element.end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                        (element.end.y - headLen * sin(angle + Math.PI / 6)).toFloat()
                    )
                    drawLine(element.color, element.end, wing1, element.strokeWidth, StrokeCap.Round)
                    drawLine(element.color, element.end, wing2, element.strokeWidth, StrokeCap.Round)
                }

                else -> Unit
            }
        }

        is DrawElement.TextAnnotation -> {
            drawContext.canvas.nativeCanvas.apply {
                val paint = AndroidPaint().apply {
                    isAntiAlias = true
                    color = element.color.toArgb()
                    textSize = element.fontSizePx
                    style = AndroidPaint.Style.FILL
                }
                drawText(element.text, element.position.x, element.position.y, paint)
            }
        }
    }
}

private fun renderElementsToBitmap(elements: List<DrawElement>, width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(PaperLinedCream.toArgb())

    elements.forEach { element ->
        when (element) {
            is DrawElement.Freehand -> {
                val paint = AndroidPaint().apply {
                    isAntiAlias = true
                    color = element.color.copy(alpha = element.alpha).toArgb()
                    style = AndroidPaint.Style.STROKE
                    strokeWidth = element.strokeWidth
                    strokeCap = if (element.tool == DrawingTool.HIGHLIGHTER) AndroidPaint.Cap.SQUARE else AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                }
                if (element.points.size == 1) {
                    paint.style = AndroidPaint.Style.FILL
                    val pt = element.points.first()
                    canvas.drawCircle(pt.x, pt.y, element.strokeWidth / 2f, paint)
                } else if (element.points.size > 1) {
                    val path = AndroidPath().apply {
                        moveTo(element.points.first().x, element.points.first().y)
                        for (i in 1 until element.points.size) {
                            val prev = element.points[i - 1]
                            val curr = element.points[i]
                            quadTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                        }
                    }
                    canvas.drawPath(path, paint)
                }
            }

            is DrawElement.Shape -> {
                val paint = AndroidPaint().apply {
                    isAntiAlias = true
                    color = element.color.toArgb()
                    style = AndroidPaint.Style.STROKE
                    strokeWidth = element.strokeWidth
                    strokeCap = AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                }
                val left = min(element.start.x, element.end.x)
                val top = min(element.start.y, element.end.y)
                val right = maxOf(element.start.x, element.end.x)
                val bottom = maxOf(element.start.y, element.end.y)
                when (element.tool) {
                    DrawingTool.LINE -> canvas.drawLine(element.start.x, element.start.y, element.end.x, element.end.y, paint)
                    DrawingTool.RECT -> canvas.drawRect(left, top, right, bottom, paint)
                    DrawingTool.CIRCLE -> canvas.drawOval(left, top, right, bottom, paint)
                    DrawingTool.ARROW -> {
                        canvas.drawLine(element.start.x, element.start.y, element.end.x, element.end.y, paint)
                        val angle = atan2(
                            (element.end.y - element.start.y).toDouble(),
                            (element.end.x - element.start.x).toDouble()
                        )
                        val headLen = (element.strokeWidth * 3.2f).coerceAtLeast(22f)
                        canvas.drawLine(
                            element.end.x,
                            element.end.y,
                            (element.end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                            (element.end.y - headLen * sin(angle - Math.PI / 6)).toFloat(),
                            paint
                        )
                        canvas.drawLine(
                            element.end.x,
                            element.end.y,
                            (element.end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                            (element.end.y - headLen * sin(angle + Math.PI / 6)).toFloat(),
                            paint
                        )
                    }
                    else -> Unit
                }
            }

            is DrawElement.TextAnnotation -> {
                val paint = AndroidPaint().apply {
                    isAntiAlias = true
                    color = element.color.toArgb()
                    textSize = element.fontSizePx
                    style = AndroidPaint.Style.FILL
                }
                canvas.drawText(element.text, element.position.x, element.position.y, paint)
            }
        }
    }
    return bmp
}

fun exportBitmapAsPng(context: Context, bitmap: Bitmap) {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, "kus_gunlugu_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    sharePngFile(context, outFile)
}

fun sharePngFile(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "PNG Dışa Aktar"))
}
