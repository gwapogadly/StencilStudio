package com.gadlyworks.stencilstudio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private data class EditorSettings(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val threshold: Float = 128f,
    val grayscale: Boolean = false,
    val thresholdEnabled: Boolean = false,
    val rotation: Int = 0,
    val flipHorizontal: Boolean = false
)

@Composable
fun ImageEditorScreen() {
    val context = LocalContext.current

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var settings by remember { mutableStateOf(EditorSettings()) }
    var statusMessage by remember { mutableStateOf("Import an image to begin.") }

    val undoHistory = remember { mutableStateListOf<EditorSettings>() }
    val redoHistory = remember { mutableStateListOf<EditorSettings>() }

    // These snapshots make each slider drag a single Undo step.
    var brightnessSnapshot by remember { mutableStateOf<EditorSettings?>(null) }
    var contrastSnapshot by remember { mutableStateOf<EditorSettings?>(null) }
    var thresholdSnapshot by remember { mutableStateOf<EditorSettings?>(null) }

    fun addUndoSnapshot(snapshot: EditorSettings) {
        undoHistory.add(snapshot)
        if (undoHistory.size > 40) undoHistory.removeAt(0)
        redoHistory.clear()
    }

    fun updateSettings(newSettings: EditorSettings) {
        if (newSettings == settings) return
        addUndoSnapshot(settings)
        settings = newSettings
        statusMessage = "Adjustment applied."
    }

    fun finishSlider(snapshot: EditorSettings?) {
        if (snapshot != null && snapshot != settings) {
            addUndoSnapshot(snapshot)
        }
    }

    val previewBitmap = remember(originalBitmap, settings) {
        originalBitmap?.let { processStencilImage(it, settings) }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                if (decoded != null) {
                    originalBitmap = decoded.copy(Bitmap.Config.ARGB_8888, true)
                    settings = EditorSettings()
                    undoHistory.clear()
                    redoHistory.clear()
                    brightnessSnapshot = null
                    contrastSnapshot = null
                    thresholdSnapshot = null
                    statusMessage = "Image imported successfully."
                } else {
                    statusMessage = "Could not read that image. Try another file."
                }
            } catch (exception: Exception) {
                statusMessage = "Import failed: ${exception.localizedMessage ?: "unknown error"}"
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            try {
                val bitmap = previewBitmap
                if (bitmap == null) {
                    statusMessage = "There is no image to export."
                } else {
                    val saved = context.contentResolver.openOutputStream(uri)?.use { output ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                    } ?: false
                    statusMessage = if (saved) {
                        "PNG stencil exported successfully."
                    } else {
                        "Export failed. Please try again."
                    }
                }
            } catch (exception: Exception) {
                statusMessage = "Export failed: ${exception.localizedMessage ?: "unknown error"}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("IMAGE EDITOR", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Prepare and export your tattoo stencil",
                    color = ComposeColor(0xFF999BA5),
                    fontSize = 12.sp
                )
            }
            Icon(
                Icons.Default.Edit,
                contentDescription = null,
                tint = ComposeColor(0xFFB68CFF),
                modifier = Modifier.size(28.dp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { imagePicker.launch("image/*") },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ComposeColor(0xFFB68CFF),
                    contentColor = ComposeColor(0xFF17131F)
                )
            ) {
                Icon(Icons.Default.Image, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            OutlinedButton(
                onClick = {
                    if (undoHistory.isNotEmpty()) {
                        redoHistory.add(settings)
                        settings = undoHistory.removeAt(undoHistory.lastIndex)
                        statusMessage = "Undo completed."
                    }
                },
                enabled = undoHistory.isNotEmpty()
            ) {
                Icon(Icons.Default.Undo, contentDescription = "Undo")
            }
            OutlinedButton(
                onClick = {
                    if (redoHistory.isNotEmpty()) {
                        undoHistory.add(settings)
                        settings = redoHistory.removeAt(redoHistory.lastIndex)
                        statusMessage = "Redo completed."
                    }
                },
                enabled = redoHistory.isNotEmpty()
            ) {
                Icon(Icons.Default.Redo, contentDescription = "Redo")
            }
        }

        Surface(
            color = ComposeColor(0xFF1B1D22),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(300.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ComposeColor(0xFF15161A)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Edited tattoo image preview",
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            tint = ComposeColor(0xFF777985),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No image selected", color = ComposeColor(0xFF999BA5))
                        Text(
                            "Import a tattoo design to begin",
                            color = ComposeColor(0xFF777985),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Text(
            statusMessage,
            color = ComposeColor(0xFFB68CFF),
            fontSize = 12.sp
        )

        if (originalBitmap != null) {
            Text(
                "IMAGE TRANSFORM",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                EditorActionButton("Rotate", Icons.Default.RotateRight, Modifier.weight(1f)) {
                    updateSettings(settings.copy(rotation = (settings.rotation + 90) % 360))
                }
                EditorActionButton("Flip", Icons.Default.Flip, Modifier.weight(1f)) {
                    updateSettings(settings.copy(flipHorizontal = !settings.flipHorizontal))
                }
                EditorActionButton("Reset", Icons.Default.RestartAlt, Modifier.weight(1f)) {
                    updateSettings(EditorSettings())
                }
            }

            HorizontalDivider(color = ComposeColor(0xFF30323A))

            Text(
                "IMAGE ADJUSTMENTS",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            EditorSlider(
                label = "Brightness",
                value = settings.brightness,
                valueRange = -100f..100f,
                displayValue = settings.brightness.roundToInt().toString(),
                onValueChange = {
                    if (brightnessSnapshot == null) brightnessSnapshot = settings
                    settings = settings.copy(brightness = it)
                },
                onValueChangeFinished = {
                    finishSlider(brightnessSnapshot)
                    brightnessSnapshot = null
                }
            )

            EditorSlider(
                label = "Contrast",
                value = settings.contrast,
                valueRange = 0.5f..2f,
                displayValue = "%.2f".format(settings.contrast),
                onValueChange = {
                    if (contrastSnapshot == null) contrastSnapshot = settings
                    settings = settings.copy(contrast = it)
                },
                onValueChangeFinished = {
                    finishSlider(contrastSnapshot)
                    contrastSnapshot = null
                }
            )

            HorizontalDivider(color = ComposeColor(0xFF30323A))

            Text(
                "STENCIL PROCESSING",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            EditorSwitch(
                title = "Grayscale",
                description = "Convert image to shades of gray",
                checked = settings.grayscale,
                onCheckedChange = { updateSettings(settings.copy(grayscale = it)) }
            )

            EditorSwitch(
                title = "Black and white threshold",
                description = "Convert pixels into solid black or white",
                checked = settings.thresholdEnabled,
                onCheckedChange = {
                    updateSettings(settings.copy(thresholdEnabled = it))
                }
            )

            if (settings.thresholdEnabled) {
                EditorSlider(
                    label = "Threshold level",
                    value = settings.threshold,
                    valueRange = 0f..255f,
                    displayValue = settings.threshold.roundToInt().toString(),
                    onValueChange = {
                        if (thresholdSnapshot == null) thresholdSnapshot = settings
                        settings = settings.copy(threshold = it)
                    },
                    onValueChangeFinished = {
                        finishSlider(thresholdSnapshot)
                        thresholdSnapshot = null
                    }
                )
            }

            OutlinedButton(
                onClick = { updateSettings(EditorSettings()) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Reset All Adjustments")
            }

            Button(
                onClick = { exportLauncher.launch("stencil-studio.png") },
                modifier = Modifier.fillMaxWidth(),
                enabled = previewBitmap != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ComposeColor(0xFFB68CFF),
                    contentColor = ComposeColor(0xFF17131F)
                )
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Export Stencil as PNG")
            }

            Text(
                "Export saves the currently displayed processed image as a PNG file.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 11.sp
            )
        } else {
            Text(
                "Import an image to unlock the editing controls.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun EditorSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(description, color = ComposeColor(0xFF999BA5), fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                displayValue,
                color = ComposeColor(0xFFB68CFF),
                fontSize = 12.sp
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished
        )
    }
}

@Composable
private fun EditorActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp)
    }
}

private fun processStencilImage(
    source: Bitmap,
    settings: EditorSettings
): Bitmap {
    val matrix = Matrix()
    val centerX = source.width / 2f
    val centerY = source.height / 2f

    matrix.postRotate(settings.rotation.toFloat(), centerX, centerY)
    if (settings.flipHorizontal) {
        matrix.postScale(-1f, 1f, centerX, centerY)
    }

    val transformed = Bitmap.createBitmap(
        source, 0, 0, source.width, source.height, matrix, true
    )

    val width = transformed.width
    val height = transformed.height
    val pixels = IntArray(width * height)
    transformed.getPixels(pixels, 0, width, 0, 0, width, height)

    val contrastFactor = settings.contrast
    val brightnessOffset = settings.brightness
    val threshold = settings.threshold

    for (i in pixels.indices) {
        val pixel = pixels[i]
        val alpha = Color.alpha(pixel)

        var red = Color.red(pixel).toFloat()
        var green = Color.green(pixel).toFloat()
        var blue = Color.blue(pixel).toFloat()

        red = ((red - 128f) * contrastFactor + 128f + brightnessOffset)
            .coerceIn(0f, 255f)
        green = ((green - 128f) * contrastFactor + 128f + brightnessOffset)
            .coerceIn(0f, 255f)
        blue = ((blue - 128f) * contrastFactor + 128f + brightnessOffset)
            .coerceIn(0f, 255f)

        if (settings.grayscale || settings.thresholdEnabled) {
            val gray = 0.299f * red + 0.587f * green + 0.114f * blue
            red = gray
            green = gray
            blue = gray
        }

        if (settings.thresholdEnabled) {
            val value = if (red >= threshold) 255 else 0
            red = value.toFloat()
            green = value.toFloat()
            blue = value.toFloat()
        }

        pixels[i] = Color.argb(
            alpha,
            red.roundToInt(),
            green.roundToInt(),
            blue.roundToInt()
        )
    }

    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}
