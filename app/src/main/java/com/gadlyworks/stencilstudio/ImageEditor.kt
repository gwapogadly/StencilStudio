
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
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class StencilMode(val title: String) {
    ORIGINAL("Original"),
    CLEAN_LINE("Clean Line"),
    BLACKWORK("Blackwork"),
    DOTWORK("Dotwork"),
    HATCHING("Hatching"),
    MINIMAL("Minimal"),
    REALISTIC("Realistic")
}

private data class EditorSettings(
    val stencilMode: StencilMode = StencilMode.ORIGINAL,
    val effectStrength: Float = 0.55f,
    val effectDensity: Float = 0.55f,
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
    val scope = rememberCoroutineScope()

    val modelManager = remember(context) {
        AIModelManager(context)
    }

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var settings by remember { mutableStateOf(EditorSettings()) }
    var previewZoom by remember { mutableFloatStateOf(1f) }
    var sliderEditing by remember { mutableStateOf(false) }

    var autoStencilBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isProcessingStencil by remember { mutableStateOf(false) }
    var isProcessingAiStencil by remember { mutableStateOf(false) }

    val undoHistory = remember { mutableStateListOf<EditorSettings>() }
    val redoHistory = remember { mutableStateListOf<EditorSettings>() }

    fun pushHistory() {
        undoHistory.add(settings)
        if (undoHistory.size > 40) {
            undoHistory.removeAt(0)
        }
        redoHistory.clear()
    }

    fun updateSettings(newSettings: EditorSettings) {
        if (newSettings == settings) return

        pushHistory()
        settings = newSettings
        autoStencilBitmap = null
    }

    fun updateFromSlider(newSettings: EditorSettings) {
        if (!sliderEditing) {
            pushHistory()
            sliderEditing = true
        }

        settings = newSettings
        autoStencilBitmap = null
    }

    fun undo() {
        if (undoHistory.isNotEmpty()) {
            redoHistory.add(settings)
            settings = undoHistory.removeAt(undoHistory.lastIndex)
            sliderEditing = false
            autoStencilBitmap = null
        }
    }

    fun redo() {
        if (redoHistory.isNotEmpty()) {
            undoHistory.add(settings)
            settings = redoHistory.removeAt(redoHistory.lastIndex)
            sliderEditing = false
            autoStencilBitmap = null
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
                    autoStencilBitmap = null
                } else {
                    Toast.makeText(
                        context,
                        "Unable to open this image.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Image import failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val basePreviewBitmap = remember(originalBitmap, settings) {
        originalBitmap?.let {
            processStencilImage(it, settings)
        }
    }

    val previewBitmap = autoStencilBitmap ?: basePreviewBitmap

    fun exportPng() {
        val bitmap = previewBitmap

        if (bitmap == null) {
            Toast.makeText(
                context,
                "Import an image first.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            val fileName = "StencilStudio_${
                SimpleDateFormat(
                    "yyyyMMdd_HHmmss",
                    Locale.US
                ).format(Date())
            }.png"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/Stencil Studio"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            )

            if (uri == null) {
                Toast.makeText(
                    context,
                    "Could not create the PNG file.",
                    Toast.LENGTH_LONG
                ).show()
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
                if (saved) {
                    "PNG saved to Pictures/Stencil Studio"
                } else {
                    "PNG export failed."
                },
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Export failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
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
                Text(
                    "IMAGE EDITOR",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Crop, adjust and prepare tattoo artwork",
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
                onClick = { undo() },
                enabled = undoHistory.isNotEmpty()
            ) {
                Icon(Icons.Default.Undo, contentDescription = "Undo")
            }

            OutlinedButton(
                onClick = { redo() },
                enabled = redoHistory.isNotEmpty()
            ) {
                Icon(Icons.Default.Redo, contentDescription = "Redo")
            }
        }

        Surface(
            color = ComposeColor(0xFF1B1D22),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            tint = ComposeColor(0xFF777985),
                            modifier = Modifier.size(48.dp)
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            "No image selected",
                            color = ComposeColor(0xFF999BA5)
                        )

                        Text(
                            "Import a tattoo design to begin",
                            color = ComposeColor(0xFF777985),
                            fontSize = 11.sp
                        )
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
                Text(
                    "PREVIEW ZOOM",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ComposeColor(0xFF999BA5)
                )

                Text(
                    "${(previewZoom * 100).roundToInt()}%",
                    color = ComposeColor(0xFFB68CFF),
                    fontSize = 12.sp
                )
            }

            Slider(
                value = previewZoom,
                onValueChange = { previewZoom = it },
                valueRange = 0.5f..2.5f
            )

            Text(
                "CROP IMAGE",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            Text(
                "Trim unwanted edges. Cropping changes the exported image.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 11.sp
            )

            EditorSlider(
                "Crop left",
                settings.cropLeft,
                0f..0.4f,
                "${(settings.cropLeft * 100).roundToInt()}% left",
                {
                    updateFromSlider(
                        settings.copy(
                            cropLeft = it.coerceAtMost(0.9f - settings.cropRight)
                        )
                    )
                },
                { sliderEditing = false }
            )

            EditorSlider(
                "Crop right",
                settings.cropRight,
                0f..0.4f,
                "${(settings.cropRight * 100).roundToInt()}% right",
                {
                    updateFromSlider(
                        settings.copy(
                            cropRight = it.coerceAtMost(0.9f - settings.cropLeft)
                        )
                    )
                },
                { sliderEditing = false }
            )

            EditorSlider(
                "Crop top",
                settings.cropTop,
                0f..0.4f,
                "${(settings.cropTop * 100).roundToInt()}% top",
                {
                    updateFromSlider(
                        settings.copy(
                            cropTop = it.coerceAtMost(0.9f - settings.cropBottom)
                        )
                    )
                },
                { sliderEditing = false }
            )

            EditorSlider(
                "Crop bottom",
                settings.cropBottom,
                0f..0.4f,
                "${(settings.cropBottom * 100).roundToInt()}% bottom",
                {
                    updateFromSlider(
                        settings.copy(
                            cropBottom = it.coerceAtMost(0.9f - settings.cropTop)
                        )
                    )
                },
                { sliderEditing = false }
            )

            OutlinedButton(
                onClick = {
                    updateSettings(
                        settings.copy(
                            cropLeft = 0f,
                            cropTop = 0f,
                            cropRight = 0f,
                            cropBottom = 0f
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Crop, contentDescription = null)
                Spacer(Modifier.width(7.dp))
                Text("Reset Crop")
            }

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
                EditorActionButton(
                    "Rotate",
                    Icons.Default.RotateRight,
                    Modifier.weight(1f)
                ) {
                    updateSettings(
                        settings.copy(
                            rotation = (settings.rotation + 90) % 360
                        )
                    )
                }

                EditorActionButton(
                    "Flip",
                    Icons.Default.Flip,
                    Modifier.weight(1f)
                ) {
                    updateSettings(
                        settings.copy(
                            flipHorizontal = !settings.flipHorizontal
                        )
                    )
                }

                EditorActionButton(
                    "Reset",
                    Icons.Default.RestartAlt,
                    Modifier.weight(1f)
                ) {
                    updateSettings(EditorSettings())
                    previewZoom = 1f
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
                "Brightness",
                settings.brightness,
                -100f..100f,
                settings.brightness.roundToInt().toString(),
                {
                    updateFromSlider(settings.copy(brightness = it))
                },
                { sliderEditing = false }
            )

            EditorSlider(
                "Contrast",
                settings.contrast,
                0.5f..2f,
                "%.2f".format(settings.contrast),
                {
                    updateFromSlider(settings.copy(contrast = it))
                },
                { sliderEditing = false }
            )

            HorizontalDivider(color = ComposeColor(0xFF30323A))

            Text(
                "STENCIL EFFECTS",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            Text(
                "Choose a processing style. The selected effect is applied to the preview and PNG export.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 11.sp
            )

            val modeRows = listOf(
                listOf(
                    StencilMode.ORIGINAL,
                    StencilMode.CLEAN_LINE,
                    StencilMode.BLACKWORK
                ),
                listOf(
                    StencilMode.DOTWORK,
                    StencilMode.HATCHING,
                    StencilMode.MINIMAL
                ),
                listOf(StencilMode.REALISTIC)
            )

            modeRows.forEach { rowModes ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowModes.forEach { mode ->
                        FilterChip(
                            selected = settings.stencilMode == mode,
                            onClick = {
                                updateSettings(
                                    settings.copy(stencilMode = mode)
                                )
                            },
                            label = {
                                Text(mode.title, fontSize = 10.sp)
                            }
                        )
                    }
                }
            }

            EditorSlider(
                "Effect strength",
                settings.effectStrength,
                0.1f..1f,
                "${(settings.effectStrength * 100).roundToInt()}%",
                {
                    updateFromSlider(
                        settings.copy(effectStrength = it)
                    )
                },
                { sliderEditing = false }
            )

            EditorSlider(
                "Effect density",
                settings.effectDensity,
                0.1f..1f,
                "${(settings.effectDensity * 100).roundToInt()}%",
                {
                    updateFromSlider(
                        settings.copy(effectDensity = it)
                    )
                },
                { sliderEditing = false }
            )

            HorizontalDivider(color = ComposeColor(0xFF30323A))

            Text(
                "STENCIL PROCESSING",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ComposeColor(0xFF999BA5)
            )

            // EXISTING FINE-LINE PROCESSOR
            Button(
                onClick = {
                    val input = basePreviewBitmap

                    if (
                        input != null &&
                        !isProcessingStencil &&
                        !isProcessingAiStencil
                    ) {
                        isProcessingStencil = true

                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.Default) {
                                    AutoStencilProcessor.process(input)
                                }

                                autoStencilBitmap = result

                                Toast.makeText(
                                    context,
                                    "Fine-line stencil generated!",
                                    Toast.LENGTH_SHORT
                                ).show()

                            } catch (error: Exception) {
                                Toast.makeText(
                                    context,
                                    "Stencil processing failed: ${error.message}",
                                    Toast.LENGTH_LONG
                                ).show()

                            } finally {
                                isProcessingStencil = false
                            }
                        }
                    }
                },
                enabled = !isProcessingStencil &&
                    !isProcessingAiStencil &&
                    basePreviewBitmap != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ComposeColor(0xFFB68CFF),
                    contentColor = ComposeColor(0xFF17131F)
                )
            ) {
                if (isProcessingStencil) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Processing...")
                } else {
                    Icon(
                        Icons.Default.AutoFixHigh,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("AUTO FINE-LINE STENCIL")
                }
            }

            Text(
                "Extracts image details and thins them into individual stencil lines.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 11.sp
            )

            // NEW MOBILE SAM + FINE-LINE PROCESSOR
            Button(
                onClick = {
                    val input = basePreviewBitmap

                    if (
                        input == null ||
                        isProcessingStencil ||
                        isProcessingAiStencil
                    ) {
                        return@Button
                    }

                    if (!modelManager.isModelPairInstalled()) {
                        Toast.makeText(
                            context,
                            "Install both MobileSAM encoder and decoder models first.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }

                    isProcessingAiStencil = true

                    scope.launch {
                        var segmentedBitmap: Bitmap? = null

                        try {
                            val result = withContext(Dispatchers.Default) {
                                val encoderFile = modelManager.getModelFile(
                                    AIModelManager.ModelPart.ENCODER
                                )

                                val decoderFile = modelManager.getModelFile(
                                    AIModelManager.ModelPart.DECODER
                                )

                                val segmented = AIStencilEngine.segmentAutomatically(
                                    encoderFile,
                                    decoderFile,
                                    input
                                )

                                segmentedBitmap = segmented

                                AutoStencilProcessor.process(segmented)
                            }

                            autoStencilBitmap = result

                            Toast.makeText(
                                context,
                                "AI subject separation and fine-line stencil completed!",
                                Toast.LENGTH_LONG
                            ).show()

                        } catch (error: Exception) {
                            Toast.makeText(
                                context,
                                "AI stencil failed: ${error.message}",
                                Toast.LENGTH_LONG
                            ).show()

                        } finally {
                            segmentedBitmap?.let {
                                if (it !== input && !it.isRecycled) {
                                    it.recycle()
                                }
                            }

                            isProcessingAiStencil = false
                        }
                    }
                },
                enabled = !isProcessingAiStencil &&
                    !isProcessingStencil &&
                    basePreviewBitmap != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ComposeColor(0xFF8060D8),
                    contentColor = ComposeColor.White
                )
            ) {
                if (isProcessingAiStencil) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ComposeColor.White
                    )

                    Spacer(Modifier.width(8.dp))
                    Text("AI PROCESSING...")
                } else {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))
                    Text("AUTO AI SUBJECT + FINE-LINE")
                }
            }

            Text(
                "Uses MobileSAM to separate the tattoo from its background, then extracts and thins the remaining details. Both AI models must be installed.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 11.sp
            )

            Text(
                "Note: Automatic subject selection currently uses image-based prompt estimation. Results may vary depending on the image.",
                color = ComposeColor(0xFF999BA5),
                fontSize = 10.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Grayscale",
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        "Convert image to shades of gray",
                        color = ComposeColor(0xFF999BA5),
                        fontSize = 11.sp
                    )
                }

                Switch(
                    checked = settings.grayscale,
                    onCheckedChange = {
                        updateSettings(settings.copy(grayscale = it))
                    }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Black and white threshold",
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        "Convert pixels into black or white",
                        color = ComposeColor(0xFF999BA5),
                        fontSize = 11.sp
                    )
                }

                Switch(
                    checked = settings.thresholdEnabled,
                    onCheckedChange = {
                        updateSettings(
                            settings.copy(thresholdEnabled = it)
                        )
                    }
                )
            }

            if (settings.thresholdEnabled) {
                EditorSlider(
                    "Threshold level",
                    settings.threshold,
                    0f..255f,
                    settings.threshold.roundToInt().toString(),
                    {
                        updateFromSlider(
                            settings.copy(threshold = it)
                        )
                    },
                    { sliderEditing = false }
                )
            }

            Button(
                onClick = { exportPng() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ComposeColor(0xFFB68CFF),
                    contentColor = ComposeColor(0xFF17131F)
                )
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
private fun EditorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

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
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp)
    }
}

private fun processStencilImage(
    source: Bitmap,
    settings: EditorSettings
): Bitmap {

    val left = (source.width * settings.cropLeft)
        .roundToInt()
        .coerceIn(0, source.width - 1)

    val top = (source.height * settings.cropTop)
        .roundToInt()
        .coerceIn(0, source.height - 1)

    val right = (source.width * (1f - settings.cropRight))
        .roundToInt()
        .coerceIn(left + 1, source.width)

    val bottom = (source.height * (1f - settings.cropBottom))
        .roundToInt()
        .coerceIn(top + 1, source.height)

    val cropped = Bitmap.createBitmap(
        source,
        left,
        top,
        right - left,
        bottom - top
    )

    val matrix = Matrix().apply {
        postRotate(
            settings.rotation.toFloat(),
            cropped.width / 2f,
            cropped.height / 2f
        )

        if (settings.flipHorizontal) {
            postScale(
                -1f,
                1f,
                cropped.width / 2f,
                cropped.height / 2f
            )
        }
    }

    val transformed = Bitmap.createBitmap(
        cropped,
        0,
        0,
        cropped.width,
        cropped.height,
        matrix,
        true
    )

    val width = transformed.width
    val height = transformed.height

    val pixels = IntArray(width * height)

    transformed.getPixels(
        pixels,
        0,
        width,
        0,
        0,
        width,
        height
    )

    val gray = IntArray(pixels.size)

    for (i in pixels.indices) {
        val pixel = pixels[i]

        var r = Color.red(pixel).toFloat()
        var g = Color.green(pixel).toFloat()
        var b = Color.blue(pixel).toFloat()

        r = (
            (r - 128f) * settings.contrast +
                128f + settings.brightness
            ).coerceIn(0f, 255f)

        g = (
            (g - 128f) * settings.contrast +
                128f + settings.brightness
            ).coerceIn(0f, 255f)

        b = (
            (b - 128f) * settings.contrast +
                128f + settings.brightness
            ).coerceIn(0f, 255f)

        gray[i] = (
            0.299f * r +
                0.587f * g +
                0.114f * b
            ).roundToInt().coerceIn(0, 255)
    }

    val output = IntArray(pixels.size)

    val strength = settings.effectStrength
    val density = settings.effectDensity
    val threshold = settings.threshold.roundToInt().coerceIn(0, 255)

    val dotSpacing = (9f - density * 7f)
        .roundToInt()
        .coerceAtLeast(2)

    fun lum(x: Int, y: Int): Int {
        return gray[
            y.coerceIn(0, height - 1) * width +
                x.coerceIn(0, width - 1)
        ]
    }

    fun edge(x: Int, y: Int): Int {
        val gx =
            -lum(x - 1, y - 1) -
                2 * lum(x - 1, y) -
                lum(x - 1, y + 1) +
                lum(x + 1, y - 1) +
                2 * lum(x + 1, y) +
                lum(x + 1, y + 1)

        val gy =
            -lum(x - 1, y - 1) -
                2 * lum(x, y - 1) -
                lum(x + 1, y - 1) +
                lum(x - 1, y + 1) +
                2 * lum(x, y + 1) +
                lum(x + 1, y + 1)

        return (
            kotlin.math.abs(gx) +
                kotlin.math.abs(gy)
            ).coerceIn(0, 1020)
    }

    for (y in 0 until height) {
        for (x in 0 until width) {

            val index = y * width + x
            val value = gray[index]
            val edgeValue = edge(x, y)

            val black = when (settings.stencilMode) {

                StencilMode.ORIGINAL -> {
                    if (settings.thresholdEnabled) {
                        if (value < threshold) 0 else 255
                    } else {
                        value
                    }
                }

                StencilMode.CLEAN_LINE -> {
                    if (edgeValue > (180 + (1f - strength) * 650f)) {
                        0
                    } else {
                        255
                    }
                }

                StencilMode.BLACKWORK -> {
                    if (
                        value < (
                            threshold +
                                (1f - strength) * 70f
                            ).coerceIn(20f, 245f)
                    ) {
                        0
                    } else {
                        255
                    }
                }

                StencilMode.DOTWORK -> {
                    val phase = (
                        (x % dotSpacing) * 13 +
                            (y % dotSpacing) * 7
                        ) % (dotSpacing * dotSpacing)

                    val dotArea =
                        phase < (density * dotSpacing * dotSpacing * 0.72f)

                    if (
                        value < (255f - strength * 190f) &&
                        dotArea
                    ) {
                        0
                    } else {
                        255
                    }
                }

                StencilMode.HATCHING -> {
                    val dark = value < (255f - strength * 170f)

                    val hatchPeriod = (10f - density * 7f)
                        .roundToInt()
                        .coerceAtLeast(2)

                    val diagonal = (x + y) % hatchPeriod == 0

                    val cross =
                        value < 85 &&
                            (x - y + width * 2) % (hatchPeriod * 2) == 0

                    if (dark && (diagonal || cross || edgeValue > 520)) {
                        0
                    } else {
                        255
                    }
                }

                StencilMode.MINIMAL -> {
                    if (edgeValue > (300 + (1f - strength) * 600f)) {
                        0
                    } else {
                        255
                    }
                }

                StencilMode.REALISTIC -> {
                    (
                        value * (1f - strength * 0.35f)
                        ).roundToInt().coerceIn(0, 255)
                }
            }

            output[index] = Color.argb(
                Color.alpha(pixels[index]),
                black,
                black,
                black
            )
        }
    }

    return Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888
    ).apply {
        setPixels(
            output,
            0,
            width,
            0,
            0,
            width,
            height
        )
    }
}
