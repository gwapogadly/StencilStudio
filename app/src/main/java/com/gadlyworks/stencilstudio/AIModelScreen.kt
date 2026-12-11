
package com.gadlyworks.stencilstudio

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AIModelScreen() {
    val context = LocalContext.current

    val manager = remember(context) {
        AIModelManager(context)
    }

    var statuses by remember {
        mutableStateOf(manager.getAllStatuses())
    }

    var inspection by remember {
        mutableStateOf<AIStencilEngine.MobileSamInspection?>(null)
    }

    var inspecting by remember {
        mutableStateOf(false)
    }

    var selectedPart by remember {
        mutableStateOf(AIModelManager.ModelPart.ENCODER)
    }

    fun refresh() {
        statuses = manager.getAllStatuses()
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val result = manager.installModel(
                    context,
                    uri,
                    selectedPart
                )

                inspection = null
                refresh()

                Toast.makeText(
                    context,
                    "${result.part.displayName} installed successfully.",
                    Toast.LENGTH_LONG
                ).show()

            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "Import failed: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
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

        Text(
            "OFFLINE AI MODELS",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Manage and inspect your MobileSAM encoder and decoder models."
        )

        statuses.forEach { status ->

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Text(
                        status.part.displayName,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        status.part.fileName,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        if (status.installed)
                            "Installed • ${status.sizeMegabytes}"
                        else
                            "Not installed or invalid"
                    )

                    Button(
                        onClick = {
                            selectedPart = status.part
                            picker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import / Replace")
                    }

                    OutlinedButton(
                        onClick = {
                            if (manager.removeModel(status.part)) {
                                inspection = null
                                refresh()
                                Toast.makeText(
                                    context,
                                    "Model removed.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = status.installed,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove")
                    }
                }
            }
        }

        Button(
            onClick = {
                refresh()
                inspection = null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh Models")
        }

        Divider()

        Text(
            "MODEL INSPECTION",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Check whether TensorFlow Lite can open both models and read their tensor information."
        )

        Button(
            onClick = {
                if (!manager.isModelPairInstalled()) {
                    Toast.makeText(
                        context,
                        "Please install both encoder and decoder models first.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    inspecting = true
                    inspection = null
                }
            },
            enabled = !inspecting &&
                manager.isModelPairInstalled(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Inspect Both Models")
        }

        LaunchedEffect(inspecting) {
            if (inspecting) {
                val result = withContext(Dispatchers.IO) {
                    AIStencilEngine.inspectMobileSamPair(manager)
                }

                inspection = result
                inspecting = false
            }
        }

        if (inspecting) {
            CircularProgressIndicator()
            Text("Inspecting model files...")
        }

        inspection?.let { result ->

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        "INSPECTION SUMMARY",
                        fontWeight = FontWeight.Bold
                    )

                    Text(result.summary)

                    InspectionResult(
                        title = "ENCODER",
                        model = result.encoder
                    )

                    Divider()

                    InspectionResult(
                        title = "DECODER",
                        model = result.decoder
                    )
                }
            }
        }

        Text(
            "AI STATUS: MODEL INSPECTION",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Successful inspection confirms that the model can be opened and its tensors allocated. Actual MobileSAM inference is a separate implementation step.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun InspectionResult(
    title: String,
    model: AIStencilEngine.ModelInspection
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Text(
            title,
            fontWeight = FontWeight.Bold
        )

        Text(model.fileName)

        Text(
            "File size: ${model.fileSizeMegabytes}"
        )

        Text(
            if (model.success) "SUCCESS: Model opened"
            else "FAILED: Model could not be opened",
            color = if (model.success)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold
        )

        Text(
            model.message,
            style = MaterialTheme.typography.bodySmall
        )

        if (model.success) {

            Text(
                "INPUT TENSORS",
                fontWeight = FontWeight.Bold
            )

            if (model.inputTensors.isEmpty()) {
                Text("No input tensors found.")
            }

            model.inputTensors.forEach {
                Text(it.displayLine())
            }

            Text(
                "OUTPUT TENSORS",
                fontWeight = FontWeight.Bold
            )

            if (model.outputTensors.isEmpty()) {
                Text("No output tensors found.")
            }

            model.outputTensors.forEach {
                Text(it.displayLine())
            }
        }
    }
}
