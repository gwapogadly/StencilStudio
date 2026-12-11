package com.gadlyworks.stencilstudio

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * Stores offline LiteRT/TFLite model files in the app's private storage.
 *
 * MobileSAM uses two separate model files:
 * - mobilesam_encoder.tflite
 * - mobilesam_decoder.tflite
 *
 * This class validates the TFLite FlatBuffer identifier before installing a file.
 * It does not run inference; AIStencilEngine will use the installed files later.
 */
class AIModelManager(context: Context) {

    enum class ModelPart(val fileName: String, val displayName: String) {
        ENCODER("mobilesam_encoder.tflite", "MobileSAM encoder"),
        DECODER("mobilesam_decoder.tflite", "MobileSAM decoder")
    }

    data class ModelStatus(
        val part: ModelPart,
        val installed: Boolean,
        val sizeBytes: Long
    ) {
        val sizeMegabytes: String
            get() = if (!installed) "Not installed"
            else String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
    }

    private val modelDirectory = File(context.filesDir, "ai_models").apply {
        if (!exists() && !mkdirs()) {
            throw IOException("Could not create AI model directory")
        }
    }

    fun getModelFile(part: ModelPart): File = File(modelDirectory, part.fileName)

    fun getStatus(part: ModelPart): ModelStatus {
        val file = getModelFile(part)
        val valid = file.isFile && file.length() > 8L && hasTfliteIdentifier(file)
        return ModelStatus(
            part = part,
            installed = valid,
            sizeBytes = if (valid) file.length() else 0L
        )
    }

    fun getAllStatuses(): List<ModelStatus> = ModelPart.values().map(::getStatus)

    /**
     * Imports a model selected by the user through Android's document picker.
     * The source is streamed to disk; it is not loaded fully into memory.
     */
    @Throws(IOException::class)
    fun installModel(context: Context, sourceUri: Uri, part: ModelPart): ModelStatus {
        val temporaryFile = File(modelDirectory, "${part.fileName}.pending")
        val destinationFile = getModelFile(part)

        try {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IOException("Could not open the selected model file")

            input.use { source ->
                FileOutputStream(temporaryFile).use { output ->
                    source.copyTo(output, bufferSize = 64 * 1024)
                    output.fd.sync()
                }
            }

            if (temporaryFile.length() <= 8L || !hasTfliteIdentifier(temporaryFile)) {
                throw IOException("This is not a valid .tflite model file")
            }

            if (destinationFile.exists() && !destinationFile.delete()) {
                throw IOException("Could not replace the previous model file")
            }

            if (!temporaryFile.renameTo(destinationFile)) {
                throw IOException("Could not finish installing the model")
            }

            return getStatus(part)
        } catch (error: Exception) {
            temporaryFile.delete()
            if (error is IOException) throw error
            throw IOException("Model installation failed: ${error.message}", error)
        } finally {
            if (temporaryFile.exists()) temporaryFile.delete()
        }
    }

    fun removeModel(part: ModelPart): Boolean {
        val file = getModelFile(part)
        return !file.exists() || file.delete()
    }

    fun isModelPairInstalled(): Boolean {
        return getStatus(ModelPart.ENCODER).installed &&
            getStatus(ModelPart.DECODER).installed
    }

    private fun hasTfliteIdentifier(file: File): Boolean {
        if (!file.isFile || file.length() < 8L) return false
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(8)
                var offset = 0
                while (offset < header.size) {
                    val count = input.read(header, offset, header.size - offset)
                    if (count < 0) return false
                    offset += count
                }
                header[4] == 'T'.code.toByte() &&
                    header[5] == 'F'.code.toByte() &&
                    header[6] == 'L'.code.toByte() &&
                    header[7] == '3'.code.toByte()
            }
        } catch (_: IOException) {
            false
        }
    }
}
