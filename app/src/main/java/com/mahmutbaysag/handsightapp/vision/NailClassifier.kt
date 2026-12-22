package com.mahmutbaysag.handsightapp.vision

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.min
import kotlin.math.roundToInt

data class ClassificationPrediction(
    val labelId: String,
    val confidence: Float
)

data class ClassificationResult(
    val topPrediction: ClassificationPrediction,
    val top3: List<ClassificationPrediction>,
    val inferenceTimeMs: Long
)

class NailClassifier(context: Context) {

    private val inputSize: Int
    private val labels: List<String>
    private val interpreter: Interpreter

    init {
        labels = context.assets.open("nail_disease_labels.txt")
            .bufferedReader()
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val modelBuffer = loadModelFile(context, "nail_disease.tflite")
        val options = Interpreter.Options().apply {
            setNumThreads(4)
        }
        interpreter = Interpreter(modelBuffer, options)
        inputSize = interpreter.getInputTensor(0).shape()[1]
    }

    private fun loadModelFile(context: Context, assetName: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(assetName)
        FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->
            val fileChannel = inputStream.channel
            return fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )
        }
    }

    fun classify(bitmap: Bitmap, centerCropRatio: Float = 1.0f): ClassificationResult {
        val cropped = cropCenterSquare(bitmap, centerCropRatio)
        val scaledBitmap = Bitmap.createScaledBitmap(cropped, inputSize, inputSize, true)
        val inputBuffer = bitmapToFloatBuffer(scaledBitmap)
        val outputArray = Array(1) { FloatArray(labels.size) }

        val startMs = SystemClock.elapsedRealtime()
        interpreter.run(inputBuffer, outputArray)
        val elapsedMs = SystemClock.elapsedRealtime() - startMs

        val probs = outputArray[0]
        val predictions = labels.mapIndexed { idx, label ->
            ClassificationPrediction(label, probs.getOrElse(idx) { 0f })
        }.sortedByDescending { it.confidence }

        return ClassificationResult(
            topPrediction = predictions.first(),
            top3 = predictions.take(3),
            inferenceTimeMs = elapsedMs
        )
    }

    private fun cropCenterSquare(bitmap: Bitmap, ratio: Float): Bitmap {
        val minDim = min(bitmap.width, bitmap.height)
        val cropSize = (minDim * ratio).roundToInt().coerceAtLeast(inputSize.coerceAtMost(minDim))
        val left = ((bitmap.width - cropSize) / 2).coerceAtLeast(0)
        val top = ((bitmap.height - cropSize) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(bitmap, left, top, cropSize, cropSize)
    }

    private fun bitmapToFloatBuffer(bitmap: Bitmap): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3)
        buffer.order(ByteOrder.nativeOrder())

        val pixels = IntArray(inputSize * inputSize)
        bitmap.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)

        for (pixel in pixels) {
            val r = ((pixel shr 16) and 0xFF) / 255.0f
            val g = ((pixel shr 8) and 0xFF) / 255.0f
            val b = (pixel and 0xFF) / 255.0f
            buffer.putFloat(r)
            buffer.putFloat(g)
            buffer.putFloat(b)
        }
        buffer.rewind()
        return buffer
    }

    fun close() {
        interpreter.close()
    }
}
