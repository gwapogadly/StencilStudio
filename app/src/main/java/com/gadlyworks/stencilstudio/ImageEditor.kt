package com.gadlyworks.stencilstudio

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class EditorSettings(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val threshold: Float = 128f,
    val grayscale: Boolean = false,
    val thresholdEnabled: Boolean = false,
    val rotation: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 0f,
    val cropBottom: Float = 0f
)

@Composable
fun ImageEditorScreen() {
    val context = LocalContext.current
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var settings by remember { mutableStateOf(EditorSettings()) }
    var previewZoom by remember { mutableFloatStateOf(1f) }
    var sliderEditing by remember { mutableStateOf(false) }

    val undoHistory = remember { mutableStateListOf<EditorSettings>() }
    val redoHistory = remember { mutableStateListOf<EditorSettings>() }

    fun pushHistory() {
        undoHistory.add(settings)
        if (undoHistory.size > 40) undoHistory.removeAt(0)
        redoHistory.clear()
    }

    fun updateSettings(newSettings: EditorSettings) {
        if (newSettings == settings) return
        pushHistory()
        settings = newSettings
    }

    fun updateFromSlider(newSettings: EditorSettings) {
        if (!sliderEditing) {
            pushHistory()
            sliderEditing = true
        }
        settings = newSettings
    }

    fun undo() {
        if (undoHistory.isNotEmpty()) {
            redoHistory.add(settings)
            settings = undoHistory.removeAt(undoHistory.lastIndex)
            sliderEditing = false
        }
    }

    fun redo() {
        if (redoHistory.isNotEmpty()) {
            undoHistory.add(settings)
            settings = redoHistory.removeAt(redoHistory.lastIndex)
            sliderEditing = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                if (bitmap != null) {
                    originalBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                    settings = EditorSettings()
                    undoHistory.clear()
                    redoHistory.clear()
                    previewZoom = 1f
                } else {
                    Toast.makeText(context, "Unable to open this image.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Image import failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val previewBitmap = remember(originalBitmap, settings) {
        originalBitmap?.let { processStencilImage(it, settings) }
    }

    fun exportPng() {
        val bitmap = previewBitmap
        if (bitmap == null) {
            Toast.makeText(context, "Import an image first.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val fileName = "StencilStudio_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Stencil Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            )
            if (uri == null) {
                Toast.makeText(context, "Could not create the PNG file.", Toast.LENGTH_LONG).show()
                return
            }
            val saved = context.contentResolver.openOutputStream(uri)?.use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            } ?: false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val completed = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                context.contentResolver.update(uri, completed, null, null)
            }
            Toast.makeText(
                context,
                if (saved) "PNG saved to Pictures/Stencil Studio" else "PNG export failed.",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("IMAGE EDITOR", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Crop, adjust and prepare tattoo artwork", color = ComposeColor(0xFF999BA5), fontSize = 12.sp)
            }
            Icon(Icons.Default.Edit, contentDescription = null, tint = ComposeColor(0xFFB68CFF), modifier = Modifier.size(28.dp))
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
            OutlinedButton(onClick = { undo() }, enabled = undoHistory.isNotEmpty()) {
                Icon(Icons.Default.Undo, contentDescription = "Undo")
            }
            OutlinedButton(onClick = { redo() }, enabled = redoHistory.isNotEmpty()) {
                Icon(Icons.Default.Redo, contentDescription = "Redo")
            }
        }

        Surface(
            color = ComposeColor(0xFF1B1D22),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(300.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(ComposeColor(0xFF15161A)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Edited tattoo image preview",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer {
                                scaleX = previewZoom
                                scaleY = previewZoom
                            },
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = ComposeColor(0xFF777985), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No image selected", color = ComposeColor(0xFF999BA5))
                        Text("Import a tattoo design to begin", color = ComposeColor(0xFF777985), fontSize = 11.sp)
                    }
                }
            }
        }

        if (originalBitmap != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PREVIEW ZOOM", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComposeColor(0xFF999BA5))
                Text("${(previewZoom * 100).roundToInt()}%", color = ComposeColor(0xFFB68CFF), fontSize = 12.sp)
            }
            Slider(
                value = previewZoom,
                onValueChange = { previewZoom = it },
                valueRange = 0.5f..2.5f
            )

            Text("CROP IMAGE", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComposeColor(0xFF999BA5))
            Text("Trim unwanted edges. Cropping changes the exported image.", color = ComposeColor(0xFF999BA5), fontSize = 11.sp)

            EditorSlider("Crop left", settings.cropLeft, 0f..0.4f, "${(settings.cropLeft * 100).roundToInt()}% left", {
                updateFromSlider(settings.copy(cropLeft = it.coerceAtMost(0.9f - settings.cropRight)))
            }, { sliderEditing = false })

            EditorSlider("Crop right", settings.cropRight, 0f..0.4f, "${(settings.cropRight * 100).roundToInt()}% right", {
                updateFromSlider(settings.copy(cropRight = it.coerceAtMost(0.9f - settings.cropLeft)))
            }, { sliderEditing = false })

            EditorSlider("Crop top", settings.cropTop, 0f..0.4f, "${(settings.cropTop * 100).roundToInt()}% top", {
                updateFromSlider(settings.copy(cropTop = it.coerceAtMost(0.9f - settings.cropBottom)))
            }, { sliderEditing = false })

            EditorSlider("Crop bottom", settings.cropBottom, 0f..0.4f, "${(settings.cropBottom * 100).roundToInt()}% bottom", {
                updateFromSlider(settings.copy(cropBottom = it.coerceAtMost(0.9f - settings.cropTop)))
            }, { sliderEditing = false })

            OutlinedButton(
                onClick = {
                    updateSettings(settings.copy(cropLeft = 0f, cropTop = 0f, cropRight = 0f, cropBottom = 0f))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Crop, contentDescription = null)
                Spacer(Modifier.width(7.dp))
                Text("Reset Crop")
            }

            Text("IMAGE TRANSFORM", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComposeColor(0xFF999BA5))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EditorActionButton("Rotate", Icons.Default.RotateRight, Modifier.weight(1f)) {
                    updateSettings(settings.copy(rotation = (settings.rotation + 90) % 360))
                }
                EditorActionButton("Flip", Icons.Default.Flip, Modifier.weight(1f)) {
                    updateSettings(settings.copy(flipHorizontal = !settings.flipHorizontal))
                }
                EditorActionButton("Reset", Icons.Default.RestartAlt, Modifier.weight(1f)) {
                    updateSettings(EditorSettings())
                    previewZoom = 1f
                }
            }

            HorizontalDivider(color = ComposeColor(0xFF30323A))
            Text("IMAGE ADJUSTMENTS", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComposeColor(0xFF999BA5))

            EditorSlider("Brightness", settings.brightness, -100f..100f, settings.brightness.roundToInt().toString(), {
                updateFromSlider(settings.copy(brightness = it))
            }, { sliderEditing = false })

            EditorSlider("Contrast", settings.contrast, 0.5f..2f, "%.2f".format(settings.contrast), {
                updateFromSlider(settings.copy(contrast = it))
            }, { sliderEditing = false })

            HorizontalDivider(color = ComposeColor(0xFF30323A))
            Text("STENCIL PROCESSING", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComposeColor(0xFF999BA5))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Grayscale", fontWeight = FontWeight.Medium)
                    Text("Convert image to shades of gray", color = ComposeColor(0xFF999BA5), fontSize = 11.sp)
                }
                Switch(checked = settings.grayscale, onCheckedChange = { updateSettings(settings.copy(grayscale = it)) })
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Black and white threshold", fontWeight = FontWeight.Medium)
                    Text("Convert pixels into black or white", color = ComposeColor(0xFF999BA5), fontSize = 11.sp)
                }
                Switch(checked = settings.thresholdEnabled, onCheckedChange = { updateSettings(settings.copy(thresholdEnabled = it)) })
            }

            if (settings.thresholdEnabled) {
                EditorSlider("Threshold level", settings.threshold, 0f..255f, settings.threshold.roundToInt().toString(), {
                    updateFromSlider(settings.copy(threshold = it))
                }, { sliderEditing = false })
            }

            Button(
                onClick = { exportPng() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFFB68CFF), contentColor = ComposeColor(0xFF17131F))
            ) {
                Icon(Icons.Default.SaveAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Export Stencil as PNG")
            }

            OutlinedButton(
                onClick = {
                    updateSettings(EditorSettings())
                    previewZoom = 1f
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Reset All Adjustments")
            }
        } else {
            Text("Import an image to unlock the editing controls.", color = ComposeColor(0xFF999BA5), fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(displayValue, color = ComposeColor(0xFFB68CFF), fontSize = 12.sp)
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

private fun processStencilImage(source: Bitmap, settings: EditorSettings): Bitmap {
    val left = (source.width * settings.cropLeft).roundToInt().coerceIn(0, source.width - 1)
    val top = (source.height * settings.cropTop).roundToInt().coerceIn(0, source.height - 1)
    val right = (source.width * (1f - settings.cropRight)).roundToInt().coerceIn(left + 1, source.width)
    val bottom = (source.height * (1f - settings.cropBottom)).roundToInt().coerceIn(top + 1, source.height)

    val cropped = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
    val matrix = Matrix().apply {
        postRotate(settings.rotation.toFloat(), cropped.width / 2f, cropped.height / 2f)
        if (settings.flipHorizontal) postScale(-1f, 1f, cropped.width / 2f, cropped.height / 2f)
    }
    val transformed = Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
    val width = transformed.width
    val height = transformed.height
    val pixels = IntArray(width * height)
    transformed.getPixels(pixels, 0, width, 0, 0, width, height)

    for (i in pixels.indices) {
        val pixel = pixels[i]
        val alpha = Color.alpha(pixel)
        var red = Color.red(pixel).toFloat()
        var green = Color.green(pixel).toFloat()
        var blue = Color.blue(pixel).toFloat()

        red = ((red - 128f) * settings.contrast + 128f + settings.brightness).coerceIn(0f, 255f)
        green = ((green - 128f) * settings.contrast + 128f + settings.brightness).coerceIn(0f, 255f)
        blue = ((blue - 128f) * settings.contrast + 128f + settings.brightness).coerceIn(0f, 255f)

        if (settings.grayscale || settings.thresholdEnabled) {
            val gray = 0.299f * red + 0.587f * green + 0.114f * blue
            red = gray
            green = gray
            blue = gray
        }
        if (settings.thresholdEnabled) {
            val value = if (red >= settings.threshold) 255f else 0f
            red = value
            green = value
            blue = value
        }
        pixels[i] = Color.argb(alpha, red.roundToInt(), green.roundToInt(), blue.roundToInt())
    }

    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}
