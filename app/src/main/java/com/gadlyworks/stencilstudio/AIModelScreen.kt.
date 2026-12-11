package com.gadlyworks.stencilstudio

import org.tensorflow.lite.Interpreter
import java.io.File

/**
 * Opens LiteRT/TensorFlow Lite model files and reports their tensor metadata.
 *
 * This class only inspects models. It does not run MobileSAM inference.
 */
object AIStencilEngine {

    data class TensorDetails(
        val index: Int,
        val name: String,
        val shape: List<Int>,
        val dataType: String
    ) {
        fun displayLine(): String {
            return "#$index  $name  ${shape.joinToString(prefix = "[", postfix = "]")}  $dataType"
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
                "Both model files opened successfully. Check their tensor details before implementing inference."
            } else {
                "One or both model files could not be opened. Review the inspection messages."
            }
    }

    fun inspectModel(file: File): ModelInspection {
        if (!file.exists() || !file.isFile) {
            return failedInspection(file, "Model file does not exist.")
        }

        if (file.length() <= 8L) {
            return failedInspection(file, "Model file is empty or too small to be a valid LiteRT model.")
        }

        var interpreter: Interpreter? = null

        return try {
            interpreter = Interpreter(file)
            interpreter.allocateTensors()

            val inputs = mutableListOf<TensorDetails>()
            for (index in 0 until interpreter.inputTensorCount) {
                val tensor = interpreter.getInputTensor(index)
                inputs.add(
                    TensorDetails(
                        index = index,
                        name = tensor.name(),
                        shape = tensor.shape().toList(),
                        dataType = tensor.dataType().toString()
                    )
                )
            }

            val outputs = mutableListOf<TensorDetails>()
            for (index in 0 until interpreter.outputTensorCount) {
                val tensor = interpreter.getOutputTensor(index)
                outputs.add(
                    TensorDetails(
                        index = index,
                        name = tensor.name(),
                        shape = tensor.shape().toList(),
                        dataType = tensor.dataType().toString()
                    )
                )
            }

            ModelInspection(
                fileName = file.name,
                fileSizeBytes = file.length(),
                inputTensors = inputs,
                outputTensors = outputs,
                success = true,
                message = "Model opened successfully. This confirms it can be inspected, not that it is MobileSAM-compatible."
            )
        } catch (error: Exception) {
            failedInspection(
                file,
                error.message ?: error.javaClass.simpleName
            )
        } finally {
            try {
                interpreter?.close()
            } catch (_: Exception) {
                // Ignore close errors after inspection.
            }
        }
    }

    fun inspectMobileSamPair(modelManager: AIModelManager): MobileSamInspection {
        val encoderFile = modelManager.getModelFile(AIModelManager.ModelPart.ENCODER)
        val decoderFile = modelManager.getModelFile(AIModelManager.ModelPart.DECODER)

        return MobileSamInspection(
            encoder = inspectModel(encoderFile),
            decoder = inspectModel(decoderFile)
        )
    }

    private fun failedInspection(file: File, reason: String): ModelInspection {
        return ModelInspection(
            fileName = file.name,
            fileSizeBytes = if (file.exists()) file.length() else 0L,
            inputTensors = emptyList(),
            outputTensors = emptyList(),
            success = false,
            message = reason
        )
    }
}
