package com.opensung.sketch

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush as GradientBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            OpensungSketchTheme {
                SketchStudio()
            }
        }
    }
}

private val SWATCHES: List<Int> = listOf(
    0xFF111111, 0xFFFFFFFF, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF7CB342,
    0xFF00897B, 0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA, 0xFFD81B60,
    0xFF6D4C41, 0xFF757575, 0xFF90A4AE, 0xFFFFC1E3,
).map { it.toInt() }

private fun toolIcon(tool: BrushTool): ImageVector = when (tool) {
    BrushTool.INK -> Icons.Rounded.Edit
    BrushTool.FOUNTAIN -> Icons.Rounded.Create
    BrushTool.PENCIL -> Icons.Rounded.BorderColor
    BrushTool.MARKER -> Icons.Rounded.Brush
    BrushTool.HIGHLIGHTER -> Icons.Rounded.Highlight
    BrushTool.CALLIGRAPHY -> Icons.Rounded.AutoFixHigh
    BrushTool.AIRBRUSH -> Icons.Rounded.BlurOn
    BrushTool.NEON -> Icons.Rounded.Flare
    BrushTool.WATERCOLOR -> Icons.Rounded.WaterDrop
    BrushTool.CRAYON -> Icons.Rounded.Gesture
    BrushTool.ERASER -> Icons.Rounded.CleaningServices
}

private fun isDark(color: Int): Boolean {
    val r = AndroidColor.red(color) / 255f
    val g = AndroidColor.green(color) / 255f
    val b = AndroidColor.blue(color) / 255f
    return (0.2126f * r + 0.7152f * g + 0.0722f * b) < 0.35f
}

@Composable
private fun SketchStudio() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var view by remember { mutableStateOf<SketchView?>(null) }
    var tool by remember { mutableStateOf(BrushTool.INK) }
    var color by remember { mutableIntStateOf(SWATCHES[0]) }
    var brushSize by remember { mutableFloatStateOf(8f) }
    var opacity by remember { mutableFloatStateOf(1f) }
    var paper by remember { mutableStateOf(SketchPaper.WHITE) }
    var activeLayer by remember { mutableIntStateOf(SketchView.LAYER_TOP) }
    var layerVisible by remember { mutableStateOf(listOf(true, true, true)) }
    var pressureSensitive by remember { mutableStateOf(true) }
    var fingerDrawing by remember { mutableStateOf(false) }
    var penButtonEraser by remember { mutableStateOf(true) }
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showColors by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun choosePaper(next: SketchPaper) {
        paper = next
        if (next.dark && isDark(color)) color = SWATCHES[1]
        if (!next.dark && !isDark(color) && color == SWATCHES[1]) color = SWATCHES[0]
    }

    fun saveSketch() {
        val v = view ?: return
        if (busy) return
        busy = true
        val bitmap = v.exportBitmap()
        scope.launch {
            val name = withContext(Dispatchers.IO) { SketchExport.save(context, bitmap) }
            busy = false
            toast(if (name != null) "Saved to Pictures/Opensung Sketch/$name" else "Could not save sketch")
        }
    }

    fun shareSketch() {
        val v = view ?: return
        val bitmap = v.exportBitmap()
        scope.launch {
            val ok = withContext(Dispatchers.IO) { SketchExport.share(context, bitmap) }
            if (!ok) toast("No app can share this sketch")
        }
    }

    fun sendToNotes() {
        val v = view ?: return
        val bitmap = v.exportBitmap()
        scope.launch {
            val ok = withContext(Dispatchers.IO) { SketchExport.sendToNotes(context, bitmap) }
            if (!ok) toast("Opensung Notes is not installed")
        }
    }

    fun toggleLayer(index: Int) {
        val next = layerVisible.toMutableList()
        next[index] = !next[index]
        layerVisible = next
        view?.setLayerVisible(index, next[index])
    }

    fun clearLayer(index: Int) {
        view?.clearLayer(index)
        layerVisible = layerVisible.toMutableList().also { it[index] = true }
        view?.setLayerVisible(index, true)
        toast("Layer cleared")
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= 920.dp

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StudioTopBar(
                tool = tool,
                canUndo = canUndo,
                canRedo = canRedo,
                busy = busy,
                onUndo = { view?.undo() },
                onRedo = { view?.redo() },
                onSave = ::saveSketch,
                onMore = { showMore = true },
            )

            if (wide) {
                Row(Modifier.fillMaxSize().weight(1f)) {
                    ToolRail(
                        selected = tool,
                        onSelect = { tool = it },
                    )
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        CanvasFrame(
                            view = view,
                            onView = { view = it },
                            tool = tool,
                            color = color,
                            brushSize = brushSize,
                            opacity = opacity,
                            paper = paper,
                            activeLayer = activeLayer,
                            layerVisible = layerVisible,
                            pressureSensitive = pressureSensitive,
                            fingerDrawing = fingerDrawing,
                            penButtonEraser = penButtonEraser,
                            onHistory = { u, r -> canUndo = u; canRedo = r },
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                        )
                        ColorStrip(selected = color, onPick = { color = it }, onCustom = { showColors = true })
                    }
                    OptionsPanel(
                        modifier = Modifier
                            .width(270.dp)
                            .fillMaxHeight()
                            .padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
                        tool = tool,
                        color = color,
                        brushSize = brushSize,
                        opacity = opacity,
                        paper = paper,
                        activeLayer = activeLayer,
                        layerVisible = layerVisible,
                        pressureSensitive = pressureSensitive,
                        fingerDrawing = fingerDrawing,
                        penButtonEraser = penButtonEraser,
                        onSize = { brushSize = it },
                        onOpacity = { opacity = it },
                        onPressure = { pressureSensitive = it },
                        onPalm = { palmOnly -> fingerDrawing = !palmOnly },
                        onPenButtonEraser = { penButtonEraser = it },
                        onPaper = ::choosePaper,
                        onLayer = { activeLayer = it; if (!layerVisible[it]) toggleLayer(it) },
                        onToggleLayer = ::toggleLayer,
                        onClearLayer = ::clearLayer,
                        onColor = { color = it },
                        onCustomColor = { showColors = true },
                    )
                }
            } else {
                Column(Modifier.fillMaxSize().weight(1f)) {
                    CompactToolRow(selected = tool, onSelect = { tool = it })
                    CanvasFrame(
                        view = view,
                        onView = { view = it },
                        tool = tool,
                        color = color,
                        brushSize = brushSize,
                        opacity = opacity,
                        paper = paper,
                        activeLayer = activeLayer,
                        layerVisible = layerVisible,
                        pressureSensitive = pressureSensitive,
                        fingerDrawing = fingerDrawing,
                        penButtonEraser = penButtonEraser,
                        onHistory = { u, r -> canUndo = u; canRedo = r },
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                    )
                    ColorStrip(selected = color, onPick = { color = it }, onCustom = { showColors = true })
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        FilledTonalButton(onClick = { showOptions = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Brush")
                        }
                        FilledTonalButton(onClick = { showLayers = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Layers")
                        }
                        FilledTonalButton(onClick = { showColors = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Colour")
                        }
                    }
                }
            }
        }

        if (showColors) {
            ColorPickerDialog(
                current = color,
                onPick = { color = it; showColors = false },
                onDismiss = { showColors = false },
            )
        }

        if (showOptions) {
            SketchDialog(title = "Brush & paper", onDismiss = { showOptions = false }) { modifier ->
                OptionsPanel(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    tool = tool,
                    color = color,
                    brushSize = brushSize,
                    opacity = opacity,
                    paper = paper,
                    activeLayer = activeLayer,
                    layerVisible = layerVisible,
                    pressureSensitive = pressureSensitive,
                    fingerDrawing = fingerDrawing,
                    penButtonEraser = penButtonEraser,
                    onSize = { brushSize = it },
                    onOpacity = { opacity = it },
                    onPressure = { pressureSensitive = it },
                    onPalm = { palmOnly -> fingerDrawing = !palmOnly },
                    onPenButtonEraser = { penButtonEraser = it },
                    onPaper = ::choosePaper,
                    onLayer = { activeLayer = it; if (!layerVisible[it]) toggleLayer(it) },
                    onToggleLayer = ::toggleLayer,
                    onClearLayer = ::clearLayer,
                    onColor = { color = it },
                    onCustomColor = { showColors = true; showOptions = false },
                )
            }
        }

        if (showLayers) {
            SketchDialog(title = "Layers", onDismiss = { showLayers = false }) { modifier ->
                Column(modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    LayersList(
                        activeLayer = activeLayer,
                        layerVisible = layerVisible,
                        hasInk = view?.hasInk() == true,
                        onLayer = { activeLayer = it; if (!layerVisible[it]) toggleLayer(it) },
                        onToggleLayer = ::toggleLayer,
                        onClearLayer = ::clearLayer,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { showLayers = false }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                }
            }
        }

        if (showMore) {
            val notesPkg = remember { SketchExport.notesInstalled(context) }
            SketchDialog(title = "Sketch actions", onDismiss = { showMore = false }) { modifier ->
                Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ActionRow(Icons.Rounded.Save, "Save PNG", "Pictures/Opensung Sketch") {
                        showMore = false
                        saveSketch()
                    }
                    ActionRow(Icons.Rounded.Share, "Share sketch", "Android share sheet") {
                        showMore = false
                        shareSketch()
                    }
                    ActionRow(
                        Icons.Rounded.Draw,
                        "Send to Opensung Notes",
                        if (notesPkg != null) "Opens the sketch as a new note page" else "Opensung Notes is not installed",
                        enabled = notesPkg != null,
                    ) {
                        showMore = false
                        sendToNotes()
                    }
                    ActionRow(Icons.Rounded.Delete, "Clear canvas", "Erase all strokes on every layer") {
                        view?.clearAll()
                        showMore = false
                        toast("Canvas cleared")
                    }
                    ActionRow(Icons.Rounded.Settings, "About & S Pen gestures", "Pressure, tilt, side button and palm rejection") {
                        showMore = false
                        showAbout = true
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { showMore = false }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                }
            }
        }

        if (showAbout) {
            SketchDialog(title = "About Opensung Sketch", onDismiss = { showAbout = false }) { modifier ->
                Column(
                    modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        "Opensung Sketch",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "A Samsung-style S Pen studio built for pressure, tilt and gliding nibs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    AboutLine("Pressure", "Push harder for wider strokes on Ink, Fountain, Pencil, Marker, Calligraphy, Airbrush and Watercolour.")
                    AboutLine("Tilt", "The calligraphy nib rotates with the S Pen tilt and the direction of travel.")
                    AboutLine("Side button", "Hold the S Pen side button while drawing to switch to the eraser for that stroke.")
                    AboutLine("Palm rejection", "Fingers are ignored while drawing with the S Pen. Turn on finger drawing in Brush settings to draw with a hand.")
                    AboutLine("Layers", "Three 32-bit ink layers sit over eight paper and template styles. Undo, redo and rotation replay from strokes.")
                    AboutLine("Hand-off", "Save to Pictures/Opensung Sketch, share as PNG, or send straight to Opensung Notes.")
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "MIT licensed. Icons: Material Symbols (Apache 2.0). Built for the Opensung S Pen Manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { showAbout = false }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    tool: BrushTool,
    canUndo: Boolean,
    canRedo: Boolean,
    busy: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    GradientBrush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                    )
                ),
        ) {
            Icon(Icons.Rounded.Brush, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Opensung Sketch",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                "S Pen studio · ${tool.title}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(Icons.Rounded.Undo, contentDescription = "Undo")
        }
        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(Icons.Rounded.Redo, contentDescription = "Redo")
        }
        IconButton(onClick = onSave, enabled = !busy) {
            Icon(Icons.Rounded.Save, contentDescription = "Save sketch")
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.Settings, contentDescription = "More actions")
        }
    }
}

@Composable
private fun CanvasFrame(
    view: SketchView?,
    onView: (SketchView) -> Unit,
    tool: BrushTool,
    color: Int,
    brushSize: Float,
    opacity: Float,
    paper: SketchPaper,
    activeLayer: Int,
    layerVisible: List<Boolean>,
    pressureSensitive: Boolean,
    fingerDrawing: Boolean,
    penButtonEraser: Boolean,
    onHistory: (Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(6.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            AndroidView(
                factory = { context ->
                    SketchView(context).also { sketch ->
                        sketch.onHistoryChanged = { u, r -> onHistory(u, r) }
                        onView(sketch)
                    }
                },
                update = { sketch ->
                    sketch.tool = tool
                    sketch.color = color
                    sketch.brushSizeDp = brushSize
                    sketch.opacity = opacity
                    sketch.paper = paper
                    sketch.activeLayer = activeLayer
                    sketch.pressureSensitive = pressureSensitive
                    sketch.fingerDrawing = fingerDrawing
                    sketch.penButtonEraser = penButtonEraser
                    for (i in 0 until SketchView.LAYER_COUNT) {
                        sketch.setLayerVisible(i, layerVisible[i])
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ToolRail(selected: BrushTool, onSelect: (BrushTool) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        BrushTool.entries.forEach { tool ->
            val active = tool == selected
            Surface(
                onClick = { onSelect(tool) },
                shape = RoundedCornerShape(20.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(width = 68.dp, height = 58.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        toolIcon(tool),
                        contentDescription = tool.title,
                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        tool.title.substringBefore(' '),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolRow(selected: BrushTool, onSelect: (BrushTool) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(BrushTool.entries) { tool ->
            val active = tool == selected
            Surface(
                onClick = { onSelect(tool) },
                shape = RoundedCornerShape(18.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        toolIcon(tool),
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tool.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorStrip(selected: Int, onPick: (Int) -> Unit, onCustom: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        SWATCHES.forEach { swatch ->
            val active = swatch == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(swatch))
                    .border(
                        width = if (active) 3.dp else 1.dp,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    )
                    .clickable { onPick(swatch) },
            ) {
                if (active) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (isDark(swatch)) Color.White else Color.Black,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Surface(
            onClick = onCustom,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Custom", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun OptionsPanel(
    modifier: Modifier = Modifier,
    tool: BrushTool,
    color: Int,
    brushSize: Float,
    opacity: Float,
    paper: SketchPaper,
    activeLayer: Int,
    layerVisible: List<Boolean>,
    pressureSensitive: Boolean,
    fingerDrawing: Boolean,
    penButtonEraser: Boolean,
    onSize: (Float) -> Unit,
    onOpacity: (Float) -> Unit,
    onPressure: (Boolean) -> Unit,
    onPalm: (Boolean) -> Unit,
    onPenButtonEraser: (Boolean) -> Unit,
    onPaper: (SketchPaper) -> Unit,
    onLayer: (Int) -> Unit,
    onToggleLayer: (Int) -> Unit,
    onClearLayer: (Int) -> Unit,
    onColor: (Int) -> Unit,
    onCustomColor: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
    ) {
        // --- brush -----------------------------------------------------------
        PanelTitle("Brush")
        Text(
            "${tool.title} — ${tool.hint}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LabeledSlider(
            label = "Size",
            valueText = "${brushSize.roundToInt()} dp",
            value = brushSize,
            range = 1f..60f,
            onChange = onSize,
        )
        LabeledSlider(
            label = "Opacity",
            valueText = "${(opacity * 100).roundToInt()}%",
            value = opacity,
            range = 0.15f..1f,
            onChange = onOpacity,
        )
        ToggleLine("Pressure sensitivity", "S Pen pressure changes stroke width", pressureSensitive, onPressure)
        ToggleLine("Palm rejection", "Ignore finger touches while using the S Pen", !fingerDrawing, onPalm)
        ToggleLine("Side button erases", "Hold the S Pen button to erase this stroke", penButtonEraser, onPenButtonEraser)

        // --- paper -----------------------------------------------------------
        PanelTitle("Paper & template")
        SketchPaper.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    val active = item == paper
                    Surface(
                        onClick = { onPaper(item) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (item) {
                                            SketchPaper.WHITE -> Color.White
                                            SketchPaper.CREAM -> Color(0xFFF7F1E3)
                                            SketchPaper.DOT_GRID -> Color(0xFFFCFCFA)
                                            SketchPaper.LINED -> Color(0xFFFFFDF7)
                                            SketchPaper.COMIC -> Color(0xFFFFFDF6)
                                            SketchPaper.KRAFT -> Color(0xFFC9A476)
                                            SketchPaper.CHARCOAL -> Color(0xFF17191E)
                                            SketchPaper.GALAXY -> Color(0xFF261A5C)
                                        }
                                    )
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                item.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // --- layers ----------------------------------------------------------
        PanelTitle("Layers")
        LayersList(
            activeLayer = activeLayer,
            layerVisible = layerVisible,
            hasInk = true,
            onLayer = onLayer,
            onToggleLayer = onToggleLayer,
            onClearLayer = onClearLayer,
        )

        // --- colours ---------------------------------------------------------
        PanelTitle("Colours")
        SWATCHES.take(12).chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { swatch ->
                    val active = swatch == color
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(
                                width = if (active) 3.dp else 1.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            )
                            .clickable { onColor(swatch) }
                    )
                }
            }
        }
        TextButton(onClick = onCustomColor, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Custom colour")
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun PanelTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleLine(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!checked) }.padding(vertical = 2.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LayersList(
    activeLayer: Int,
    layerVisible: List<Boolean>,
    hasInk: Boolean,
    onLayer: (Int) -> Unit,
    onToggleLayer: (Int) -> Unit,
    onClearLayer: (Int) -> Unit,
) {
    val names = listOf("Bottom", "Middle", "Top")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in SketchView.LAYER_COUNT - 1 downTo 0) {
            val active = i == activeLayer
            Surface(
                onClick = { onLayer(i) },
                shape = RoundedCornerShape(16.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            names[i],
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (active) "Active layer" else "Tap to draw here",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onToggleLayer(i) }) {
                        Icon(
                            if (layerVisible[i]) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (layerVisible[i]) "Hide layer" else "Show layer",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        OutlinedActionButton(
            icon = Icons.Rounded.Delete,
            label = "Clear ${names[activeLayer].lowercase()} layer",
            enabled = hasInk,
            onClick = { onClearLayer(activeLayer) },
        )
    }
}

@Composable
private fun OutlinedActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val content = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (enabled) 1f else 0.4f)),
            ) {
                Icon(icon, contentDescription = null, tint = colorOr(content, MaterialTheme.colorScheme.onPrimaryContainer), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = content)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun colorOr(color: Color, fallback: Color): Color = if (color.alpha < 0.9f) fallback.copy(alpha = 0.5f) else fallback

@Composable
private fun AboutLine(title: String, detail: String) {
    Row(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(96.dp),
        )
        Text(detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SketchDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .width(420.dp)
                    .heightIn(max = 680.dp),
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                    content(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ColorPickerDialog(
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var red by remember { mutableFloatStateOf(AndroidColor.red(current).toFloat()) }
    var green by remember { mutableFloatStateOf(AndroidColor.green(current).toFloat()) }
    var blue by remember { mutableFloatStateOf(AndroidColor.blue(current).toFloat()) }
    val picked = AndroidColor.rgb(red.roundToInt(), green.roundToInt(), blue.roundToInt())
    SketchDialog(title = "Custom colour", onDismiss = onDismiss) { modifier ->
        Column(modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(picked))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(10.dp))
            LabeledSlider("Red", "${red.roundToInt()}", red, 0f..255f) { red = it }
            LabeledSlider("Green", "${green.roundToInt()}", green, 0f..255f) { green = it }
            LabeledSlider("Blue", "${blue.roundToInt()}", blue, 0f..255f) { blue = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                FilledTonalButton(
                    onClick = { red = 0f; green = 0f; blue = 0f },
                    modifier = Modifier.weight(1f),
                ) { Text("Black") }
                FilledTonalButton(
                    onClick = { red = 255f; green = 255f; blue = 255f },
                    modifier = Modifier.weight(1f),
                ) { Text("White") }
                Button(
                    onClick = { onPick(picked) },
                    modifier = Modifier.weight(1f),
                ) { Text("Use") }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
