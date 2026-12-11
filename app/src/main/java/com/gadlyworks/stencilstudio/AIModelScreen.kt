package com.gadlyworks.stencilstudio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException

private data class InstalledStencilModel(
    val file: File,
    val sizeBytes: Long
)

@Composable
fun AIModelScreen() {
    val context = LocalContext.current
    val models = remember { mutableStateListOf<InstalledStencilModel>() }
    val modelDirectory = remember(context) {
        File(context.filesDir, "ai_models").apply { mkdirs() }
    }

    fun refreshModels() {
        models.clear()
        modelDirectory.listFiles()
            ?.filter { it.isFile && (it.extension.equals("tflite", true) || it.extension.equals("lite", true)) }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { models.add(InstalledStencilModel(it, it.length())) }
    }

    fun displayName(uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) name = cursor.getString(index)
                }
            }
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "imported_model.tflite"
    }

    fun importModel(uri: Uri) {
        try {
            val originalName = displayName(uri)
            val extension = originalName.substringAfterLast('.', "").lowercase()
            if (extension != "tflite" && extension != "lite") {
                Toast.makeText(context, "Choose a .tflite or .lite model file.", Toast.LENGTH_LONG).show()
                return
            }

            val safeName = originalName
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "stencil_model.$extension" }
            var destination = File(modelDirectory, safeName)
            if (destination.exists()) {
                val base = safeName.substringBeforeLast('.', safeName)
                destination = File(modelDirectory, "${base}_${System.currentTimeMillis()}.$extension")
            }

            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("The selected file could not be opened.")
            input.use { source ->
                destination.outputStream().use { target -> source.copyTo(target) }
            }

            if (destination.length() == 0L) {
                destination.delete()
                throw IOException("The selected model file is empty.")
            }

            Toast.makeText(context, "Model file imported.", Toast.LENGTH_SHORT).show()
            refreshModels()
        } catch (error: Exception) {
            Toast.makeText(
                context,
                "Import failed: ${error.localizedMessage ?: "Unknown error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importModel(uri)
    }

    LaunchedEffect(modelDirectory) {
        refreshModels()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "OFFLINE AI MODELS",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Import a compatible TensorFlow Lite model and keep it stored locally on this device.",
            style = MaterialTheme.typography.bodyMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("MODEL STORAGE", fontWeight = FontWeight.Bold)
                Text("Saved inside this app's private storage: ai_models")
                Text(
                    "Important: importing a model only stores the file. AI inference is not connected yet, and not every .tflite file is compatible with the stencil-processing pipeline.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import .tflite / .lite model")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("INSTALLED MODEL FILES", fontWeight = FontWeight.Bold)
            Text("${models.size} file(s)", style = MaterialTheme.typography.labelMedium)
        }

        if (models.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No model files imported yet.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            models.toList().forEach { model ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(model.file.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${"%.2f".format(model.sizeBytes / 1024.0 / 1024.0)} MB",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(
                            onClick = {
                                if (model.file.delete()) {
                                    refreshModels()
                                    Toast.makeText(context, "Model file removed.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Could not remove this file.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "AI STATUS: MODEL FILE STORAGE ONLY",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "The current stencil effects are traditional offline image processing. This screen does not claim that an imported model is running.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
