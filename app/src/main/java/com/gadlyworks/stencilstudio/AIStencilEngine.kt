package com.gadlyworks.stencilstudio

import org.tensorflow.lite.Interpreter
import java.io.File

/**
 * Step 8A: LiteRT model inspection for the MobileSAM encoder/decoder pair.
 *
 * This class reads model tensor metadata only. It does not run segmentation
 * or modify an image. Actual MobileSAM inference requires matching encoder
 * and decoder exports plus their exact preprocessing/postprocessing rules.
 */
object AIStencilEngine {

    data class TensorDetails(
        val index: Int,
        val name: String,
        val shape: List<Int>,
        val dataType: String
    ) {
        fun displayLine(): String {
            val shapeText = shape.joinToString(" × ").ifBlank { "scalar" }
            return "${index + 1}. $name — [$shapeText] — $dataType"
        }
    }

    data class ModelInspection(
        val fileName: String,
        val fileSizeBytes: Long,
        val inputTensors: List<TensorDetails>,
        val outputTensors: List<TensorDetails>,
        val success: Boolean,
        val message: String
    ) {
        val fileSizeMegabytes: String
            get() = String.format("%.2f MB", fileSizeBytes / (1024.0 * 1024.0))
    }

    data class MobileSamInspection(
        val encoder: ModelInspection,
        val decoder: ModelInspection
    ) {
        val bothModelsLoaded: Boolean
            get() = encoder.success && decoder.success

        val summary: String
            get() = if (bothModelsLoaded) {
                "Both model files opened successfully. Review tensor shapes and data types before connecting inference."
            } else {
                "One or both model files could not be opened. Check the installed files and model compatibility."
            }
    }

    /**
     * Opens a TFLite/LiteRT model and reads its input/output tensor metadata.
     * Call this from a background thread because model loading can take time.
     */
    fun inspectModel(file: File): ModelInspection {
        if (!file.exists() || !file.isFile) {
            return failedInspection(file.name, 0L, "Model file was not found.")
        }

        val fileSize = file.length()
        if (fileSize <= 8L) {
            return failedInspection(file.name, fileSize, "Model file is empty or too small.")
        }

        var interpreter: Interpreter? = null

        return try {
            interpreter = Interpreter(file)
            interpreter.allocateTensors()

            val inputs = buildList {
                for (index in 0 until interpreter.inputTensorCount) {
                    val tensor = interpreter.getInputTensor(index)
                    add(
                        TensorDetails(
                            index = index,
                            name = tensor.name(),
                            shape = tensor.shape().toList(),
                            dataType = tensor.dataType().toString()
                        )
                    )
                }
            }

            val outputs = buildList {
                for (index in 0 until interpreter.outputTensorCount) {
                    val tensor = interpreter.getOutputTensor(index)
                    add(
                        TensorDetails(
                            index = index,
                            name = tensor.name(),
                            shape = tensor.shape().toList(),
                            dataType = tensor.dataType().toString()
                        )
                    )
                }
            }

            if (inputs.isEmpty() || outputs.isEmpty()) {
                failedInspection(
                    file.name,
                    fileSize,
                    "The model opened, but it has no readable input or output tensors."
                )
            } else {
                ModelInspection(
                    fileName = file.name,
                    fileSizeBytes = fileSize,
                    inputTensors = inputs,
                    outputTensors = outputs,
                    success = true,
                    message = "Model opened. Tensor metadata read successfully."
                )
            }
        } catch (error: Exception) {
            failedInspection(
                file.name,
                fileSize,
                "Could not inspect model: ${error.message ?: error.javaClass.simpleName}"
            )
        } finally {
            try {
                interpreter?.close()
            } catch (_: Exception) {
                // Ignore cleanup errors after inspection.
            }
        }
    }

    /**
     * Inspects the two filenames used by AIModelManager.
     */
    fun inspectMobileSamPair(modelManager: AIModelManager): MobileSamInspection {
        val encoderFile = modelManager.getModelFile(AIModelManager.ModelPart.ENCODER)
        val decoderFile = modelManager.getModelFile(AIModelManager.ModelPart.DECODER)

        return MobileSamInspection(
            encoder = inspectModel(encoderFile),
            decoder = inspectModel(decoderFile)
        )
    }

    private fun failedInspection(
        fileName: String,
        fileSizeBytes: Long,
        message: String
    ) = ModelInspection(
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        inputTensors = emptyList(),
        outputTensors = emptyList(),
        success = false,
        message = message
    )
}
