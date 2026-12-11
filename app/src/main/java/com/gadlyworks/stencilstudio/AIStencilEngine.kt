
package com.gadlyworks.stencilstudio

import android.graphics.Bitmap
import android.graphics.Color
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

object AIStencilEngine {

    private const val INPUT_SIZE = 1024
    private const val EMBEDDING_SIZE = 64
    private const val EMBEDDING_CHANNELS = 256
    private const val MASK_SIZE = 256

    private const val MEAN_R = 123.675f
    private const val MEAN_G = 116.28f
    private const val MEAN_B = 103.53f

    private const val STD_R = 58.395f
    private const val STD_G = 57.12f
    private const val STD_B = 57.375f

    data class PromptPoint(
        val x: Float,
        val y: Float,
        val label: Float
    )

    data class TensorDetails(
        val index: Int,
        val name: String,
        val shape: List<Int>,
        val dataType: String
    ) {
        fun displayLine(): String {
            return "#$index  $name  ${shape.joinToString(
                prefix = "[",
                postfix = "]"
            )}  $dataType"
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
            get() = String.format(
                "%.2f MB",
                fileSizeBytes / (1024.0 * 1024.0)
            )
    }

    data class MobileSamInspection(
        val encoder: ModelInspection,
        val decoder: ModelInspection
    ) {
        val bothModelsLoaded: Boolean
            get() = encoder.success && decoder.success

        val summary: String
            get() = if (bothModelsLoaded) {
                "Both MobileSAM models opened successfully."
            } else {
                "One or both models could not be opened."
            }
    }

    /**
     * Inspects a TFLite model and reports its tensor information.
     */
    fun inspectModel(file: File): ModelInspection {
        if (!file.exists() || !file.isFile) {
            return failedInspection(
                file,
                "Model file does not exist."
            )
        }

        if (file.length() <= 8L) {
            return failedInspection(
                file,
                "Model file is empty or invalid."
            )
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
                message = "Model opened successfully."
            )

        } catch (error: Exception) {
            failedInspection(
                file,
                error.message ?: error.javaClass.simpleName
            )
        } finally {
            interpreter?.close()
        }
    }

    fun inspectMobileSamPair(
        modelManager: AIModelManager
    ): MobileSamInspection {

        val encoderFile = modelManager.getModelFile(
            AIModelManager.ModelPart.ENCODER
        )

        val decoderFile = modelManager.getModelFile(
            AIModelManager.ModelPart.DECODER
        )

        return MobileSamInspection(
            encoder = inspectModel(encoderFile),
            decoder = inspectModel(decoderFile)
        )
    }

    /**
     * Automatically selects an approximate foreground point
     * and a background point, then runs MobileSAM.
     *
     * This is an automatic prompt heuristic, not a general
     * automatic object detector.
     */
    fun segmentAutomatically(
        encoderFile: File,
        decoderFile: File,
        source: Bitmap
    ): Bitmap {

        require(!source.isRecycled) {
            "The source image is no longer available."
        }

        val points = chooseAutomaticPoints(source)

        return segment(
            encoderFile,
            decoderFile,
            source,
            points
        )
    }

    /**
     * Runs MobileSAM using two prompt points.
     *
     * Label 1 = foreground.
     * Label 0 = background.
     */
    fun segment(
        encoderFile: File,
        decoderFile: File,
        source: Bitmap,
        points: List<PromptPoint>
    ): Bitmap {

        require(encoderFile.isFile) {
            "MobileSAM encoder is missing."
        }

        require(decoderFile.isFile) {
            "MobileSAM decoder is missing."
        }

        require(!source.isRecycled) {
            "Source image is unavailable."
        }

        require(points.size == 2) {
            "This decoder requires exactly two prompt points."
        }

        require(source.width > 0 && source.height > 0) {
            "Invalid source image dimensions."
        }

        var encoder: Interpreter? = null
        var decoder: Interpreter? = null

        var resizedBitmap: Bitmap? = null

        try {
            encoder = Interpreter(
                encoderFile,
                Interpreter.Options().setNumThreads(2)
            )

            decoder = Interpreter(
                decoderFile,
                Interpreter.Options().setNumThreads(2)
            )

            encoder.allocateTensors()
            decoder.allocateTensors()

            validateEncoder(encoder)
            validateDecoder(decoder)

            val scale = min(
                INPUT_SIZE.toFloat() / source.width,
                INPUT_SIZE.toFloat() / source.height
            )

            val resizedWidth = max(
                1,
                (source.width * scale).toInt()
            )

            val resizedHeight = max(
                1,
                (source.height * scale).toInt()
            )

            resizedBitmap = Bitmap.createScaledBitmap(
                source,
                resizedWidth,
                resizedHeight,
                true
            )

            // Prepare normalized RGB encoder input.
            val encoderInput = ByteBuffer.allocateDirect(
                INPUT_SIZE * INPUT_SIZE * 3 * 4
            ).order(ByteOrder.nativeOrder())

            val resizedPixels = IntArray(
                resizedWidth * resizedHeight
            )

            resizedBitmap.getPixels(
                resizedPixels,
                0,
                resizedWidth,
                0,
                0,
                resizedWidth,
                resizedHeight
            )

            // SAM normalization. Padding is normalized zero.
            for (y in 0 until INPUT_SIZE) {
                for (x in 0 until INPUT_SIZE) {

                    if (
                        x < resizedWidth &&
                        y < resizedHeight
                    ) {
                        val pixel = resizedPixels[
                            y * resizedWidth + x
                        ]

                        encoderInput.putFloat(
                            (Color.red(pixel) - MEAN_R) / STD_R
                        )

                        encoderInput.putFloat(
                            (Color.green(pixel) - MEAN_G) / STD_G
                        )

                        encoderInput.putFloat(
                            (Color.blue(pixel) - MEAN_B) / STD_B
                        )

                    } else {
                        encoderInput.putFloat(0f)
                        encoderInput.putFloat(0f)
                        encoderInput.putFloat(0f)
                    }
                }
            }

            encoderInput.rewind()

            // Encoder output: [1, 64, 64, 256].
            val embeddingBuffer = ByteBuffer.allocateDirect(
                EMBEDDING_SIZE *
                    EMBEDDING_SIZE *
                    EMBEDDING_CHANNELS *
                    4
            ).order(ByteOrder.nativeOrder())

            encoder.run(
                encoderInput,
                embeddingBuffer
            )

            embeddingBuffer.rewind()

            // Decoder prompt coordinates.
            val coordinateBuffer = ByteBuffer.allocateDirect(
                1 * 2 * 2 * 4
            ).order(ByteOrder.nativeOrder())

            val labelBuffer = ByteBuffer.allocateDirect(
                1 * 2 * 4
            ).order(ByteOrder.nativeOrder())

            for (point in points) {
                val transformedX = (
                    point.x.coerceIn(0f, source.width.toFloat()) *
                        scale
                    ).coerceIn(0f, INPUT_SIZE.toFloat())

                val transformedY = (
                    point.y.coerceIn(0f, source.height.toFloat()) *
                        scale
                    ).coerceIn(0f, INPUT_SIZE.toFloat())

                coordinateBuffer.putFloat(transformedX)
                coordinateBuffer.putFloat(transformedY)

                labelBuffer.putFloat(point.label)
            }

            coordinateBuffer.rewind()
            labelBuffer.rewind()

            // Decoder output: [1, 256, 256, 1].
            val maskBuffer = ByteBuffer.allocateDirect(
                MASK_SIZE * MASK_SIZE * 4
            ).order(ByteOrder.nativeOrder())

            val scoreBuffer = ByteBuffer.allocateDirect(
                4
            ).order(ByteOrder.nativeOrder())

            val inputs = arrayOf(
                embeddingBuffer,
                coordinateBuffer,
                labelBuffer
            )

            val outputs = hashMapOf<Int, Any>(
                0 to maskBuffer,
                1 to scoreBuffer
            )

            decoder.runForMultipleInputsOutputs(
                inputs,
                outputs
            )

            maskBuffer.rewind()

            val maskValues = FloatArray(
                MASK_SIZE * MASK_SIZE
            )

            maskBuffer
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .get(maskValues)

            // Apply the mask to the original resolution.
            val sourcePixels = IntArray(
                source.width * source.height
            )

            source.getPixels(
                sourcePixels,
                0,
                source.width,
                0,
                0,
                source.width,
                source.height
            )

            val resultPixels = IntArray(
                sourcePixels.size
            )

            for (y in 0 until source.height) {
                for (x in 0 until source.width) {

                    val scaledX = (
                        x * scale / 4f
                        ).toInt().coerceIn(0, MASK_SIZE - 1)

                    val scaledY = (
                        y * scale / 4f
                        ).toInt().coerceIn(0, MASK_SIZE - 1)

                    val maskIndex =
                        scaledY * MASK_SIZE + scaledX

                    val sourceIndex =
                        y * source.width + x

                    resultPixels[sourceIndex] =
                        if (maskValues[maskIndex] > 0f) {
                            sourcePixels[sourceIndex]
                        } else {
                            Color.TRANSPARENT
                        }
                }
            }

            return Bitmap.createBitmap(
                source.width,
                source.height,
                Bitmap.Config.ARGB_8888
            ).apply {
                setPixels(
                    resultPixels,
                    0,
                    source.width,
                    0,
                    0,
                    source.width,
                    source.height
                )
            }

        } finally {
            resizedBitmap?.let {
                if (it !== source && !it.isRecycled) {
                    it.recycle()
                }
            }

            encoder?.close()
            decoder?.close()
        }
    }

    /**
     * Finds a dark point near the middle of the image as
     * a foreground prompt and the brightest corner as
     * a background prompt.
     */
    private fun chooseAutomaticPoints(
        bitmap: Bitmap
    ): List<PromptPoint> {

        val width = bitmap.width
        val height = bitmap.height

        val pixels = IntArray(width * height)

        bitmap.getPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        val startX = (width * 0.15f).toInt()
        val endX = (width * 0.85f).toInt()
        val startY = (height * 0.15f).toInt()
        val endY = (height * 0.85f).toInt()

        var darkestValue = Int.MAX_VALUE
        var foregroundX = width / 2
        var foregroundY = height / 2

        // Find a dark foreground candidate in the central area.
        val sampleStep = max(
            1,
            max(width, height) / 500
        )

        for (y in startY until endY step sampleStep) {
            for (x in startX until endX step sampleStep) {

                val pixel = pixels[y * width + x]

                val luminance =
                    (
                        0.299f * Color.red(pixel) +
                            0.587f * Color.green(pixel) +
                            0.114f * Color.blue(pixel)
                        ).toInt()

                if (luminance < darkestValue) {
                    darkestValue = luminance
                    foregroundX = x
                    foregroundY = y
                }
            }
        }

        // Select the brightest corner as a background candidate.
        val corners = listOf(
            Pair(0, 0),
            Pair(width - 1, 0),
            Pair(0, height - 1),
            Pair(width - 1, height - 1)
        )

        var brightestValue = -1
        var backgroundX = 0
        var backgroundY = 0

        for ((x, y) in corners) {
            val pixel = pixels[y * width + x]

            val luminance =
                (
                    0.299f * Color.red(pixel) +
                        0.587f * Color.green(pixel) +
                        0.114f * Color.blue(pixel)
                    ).toInt()

            if (luminance > brightestValue) {
                brightestValue = luminance
                backgroundX = x
                backgroundY = y
            }
        }

        return listOf(
            PromptPoint(
                foregroundX.toFloat(),
                foregroundY.toFloat(),
                1f
            ),
            PromptPoint(
                backgroundX.toFloat(),
                backgroundY.toFloat(),
                0f
            )
        )
    }

    private fun validateEncoder(
        interpreter: Interpreter
    ) {
        require(interpreter.inputTensorCount == 1) {
            "Unexpected encoder input count."
        }

        require(interpreter.outputTensorCount >= 1) {
            "Encoder output is missing."
        }

        require(
            interpreter.getInputTensor(0).shape().contentEquals(
                intArrayOf(1, 1024, 1024, 3)
            )
        ) {
            "Unexpected encoder input dimensions."
        }

        require(
            interpreter.getOutputTensor(0).shape().contentEquals(
                intArrayOf(1, 64, 64, 256)
            )
        ) {
            "Unexpected encoder output dimensions."
        }

        require(
            interpreter.getInputTensor(0).dataType() == DataType.FLOAT32 &&
                interpreter.getOutputTensor(0).dataType() == DataType.FLOAT32
        ) {
            "Encoder must use FLOAT32 tensors."
        }
    }

    private fun validateDecoder(
        interpreter: Interpreter
    ) {
        require(interpreter.inputTensorCount == 3) {
            "Decoder must have three inputs."
        }

        require(interpreter.outputTensorCount >= 2) {
            "Decoder must have mask and score outputs."
        }

        require(
            interpreter.getInputTensor(0).shape().contentEquals(
                intArrayOf(1, 64, 64, 256)
            )
        ) {
            "Unexpected decoder embedding dimensions."
        }

        require(
            interpreter.getInputTensor(1).shape().contentEquals(
                intArrayOf(1, 2, 2)
            )
        ) {
            "Decoder does not have the expected two-point coordinates."
        }

        require(
            interpreter.getInputTensor(2).shape().contentEquals(
                intArrayOf(1, 2)
            )
        ) {
            "Decoder does not have the expected two-point labels."
        }

        require(
            interpreter.getOutputTensor(0).shape().contentEquals(
                intArrayOf(1, 256, 256, 1)
            )
        ) {
            "Unexpected decoder mask dimensions."
        }

        require(
            interpreter.getOutputTensor(0).dataType() == DataType.FLOAT32
        ) {
            "Decoder mask must use FLOAT32."
        }
    }

    private fun failedInspection(
        file: File,
        reason: String
    ): ModelInspection {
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
