package com.gadlyworks.stencilstudio

import android.net.Uri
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AIModelScreen() {
    val context = LocalContext.current
    val manager = remember(context) { AIModelManager(context) }
    val scope = rememberCoroutineScope()

    var statuses by remember { mutableStateOf(manager.getAllStatuses()) }
    val inspections = remember { mutableStateMapOf<AIModelManager.ModelPart, AIStencilEngine.ModelInspection>() }
    var busyPart by remember { mutableStateOf<AIModelManager.ModelPart?>(null) }
    var isInspecting by remember { mutableStateOf(false) }
    var generalMessage by remember { mutableStateOf("Import the matching MobileSAM encoder and decoder model files.") }

    fun refreshStatuses() {
        statuses = manager.getAllStatuses()
    }

    fun importModel(uri: Uri, part: AIModelManager.ModelPart) {
        scope.launch {
            busyPart = part
            generalMessage = "Importing ${part.displayName}..."
            val result = withContext(Dispatchers.IO) {
                runCatching { manager.installModel(context, uri, part) }
            }
            busyPart = null
            result.onSuccess {
                refreshStatuses()
                inspections.remove(part)
                generalMessage = "${part.displayName} imported and passed the TFLite file-header check."
                Toast.makeText(context, "Model imported successfully.", Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                generalMessage = error.message ?: "Model import failed."
                Toast.makeText(context, generalMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    val encoderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importModel(uri, AIModelManager.ModelPart.ENCODER)
    }

    val decoderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importModel(uri, AIModelManager.ModelPart.DECODER)
    }

    LaunchedEffect(Unit) {
        refreshStatuses()
    }

    fun inspect(part: AIModelManager.ModelPart) {
        scope.launch {
            isInspecting = true
            generalMessage = "Inspecting ${part.displayName}..."
            val result = withContext(Dispatchers.IO) {
                runCatching { AIStencilEngine.inspectModel(manager.getModelFile(part)) }
            }
            isInspecting = false
            result.onSuccess { inspection ->
                inspections[part] = inspection
                generalMessage = inspection.message
            }.onFailure { error ->
                generalMessage = "Inspection failed: ${error.message ?: "Unknown error"}"
            }
        }
    }

    fun remove(part: AIModelManager.ModelPart) {
        scope.launch {
            val removed = withContext(Dispatchers.IO) { manager.removeModel(part) }
            refreshStatuses()
            inspections.remove(part)
            generalMessage = if (removed) "${part.displayName} removed." else "Could not remove ${part.displayName}."
        }
    }

    val pairInstalled = statuses.size == 2 && statuses.all { it.installed }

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
            text = "MobileSAM uses two compatible TensorFlow Lite files: an image encoder and a mask decoder. Install the matching pair from the same model export.",
            style = MaterialTheme.typography.bodyMedium
        )

        ModelPartCard(
            part = AIModelManager.ModelPart.ENCODER,
            status = statuses.firstOrNull { it.part == AIModelManager.ModelPart.ENCODER },
            inspection = inspections[AIModelManager.ModelPart.ENCODER],
            isBusy = busyPart == AIModelManager.ModelPart.ENCODER || (isInspecting && inspections[AIModelManager.ModelPart.ENCODER] == null),
            onImport = { encoderPicker.launch(arrayOf("*/*")) },
            onInspect = { inspect(AIModelManager.ModelPart.ENCODER) },
            onRemove = { remove(AIModelManager.ModelPart.ENCODER) }
        )

        ModelPartCard(
            part = AIModelManager.ModelPart.DECODER,
            status = statuses.firstOrNull { it.part == AIModelManager.ModelPart.DECODER },
            inspection = inspections[AIModelManager.ModelPart.DECODER],
            isBusy = busyPart == AIModelManager.ModelPart.DECODER || (isInspecting && inspections[AIModelManager.ModelPart.DECODER] == null),
            onImport = { decoderPicker.launch(arrayOf("*/*")) },
            onInspect = { inspect(AIModelManager.ModelPart.DECODER) },
            onRemove = { remove(AIModelManager.ModelPart.DECODER) }
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("MODEL PAIR STATUS", fontWeight = FontWeight.Bold)
                Text(if (pairInstalled) "Both model files are installed." else "Waiting for both compatible model files.")
                Text(
                    text = generalMessage,
                    style = MaterialTheme.typography.bodySmall
                )
                if (isInspecting || busyPart != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Please wait...")
                    }
                }
            }
        }

        Text(
            text = "Compatibility note: a valid TFLite file header does not guarantee that a model is MobileSAM-compatible. Tensor shapes, data types, preprocessing, and output decoding must also match.",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "This step inspects model metadata only. It does not yet generate a segmentation mask or remove an image background.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ModelPartCard(
    part: AIModelManager.ModelPart,
    status: AIModelManager.ModelStatus?,
    inspection: AIStencilEngine.ModelInspection?,
    isBusy: Boolean,
    onImport: () -> Unit,
    onInspect: () -> Unit,
    onRemove: () -> Unit
) {
    val installed = status?.installed == true

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(part.displayName.uppercase(), fontWeight = FontWeight.Bold)
            Text(
                text = if (installed) "Installed • ${status?.sizeMegabytes}" else "Not installed",
                color = if (installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Required filename: ${part.fileName}", style = MaterialTheme.typography.bodySmall)

            Button(
                onClick = onImport,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (installed) "Replace model file" else "Import model file")
            }

            if (installed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onInspect,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Inspect")
                    }
                    OutlinedButton(
                        onClick = onRemove,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Remove")
                    }
                }
            }

            if (inspection != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (inspection.success) "INSPECTION SUCCESSFUL" else "INSPECTION FAILED",
                    fontWeight = FontWeight.Bold,
                    color = if (inspection.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(inspection.message, style = MaterialTheme.typography.bodySmall)
                if (inspection.inputTensors.isNotEmpty()) {
                    Text("INPUT TENSORS", fontWeight = FontWeight.SemiBold)
                    inspection.inputTensors.forEach { tensor ->
                        Text(tensor.displayLine(), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (inspection.outputTensors.isNotEmpty()) {
                    Text("OUTPUT TENSORS", fontWeight = FontWeight.SemiBold)
                    inspection.outputTensors.forEach { tensor ->
                        Text(tensor.displayLine(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
