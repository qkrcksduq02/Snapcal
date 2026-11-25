package com.example.cal_cap.data

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

data class Candidate(val food: Food, val score: Float)

/** 모델 출력 점수를 음식 후보로 바꾼다. 같은 음식에 연결된 라벨의 점수는 합친다. */
fun rankFoods(labels: List<String>, scores: FloatArray, foodList: FoodList, count: Int = 3): List<Candidate> {
    val sum = LinkedHashMap<Food, Float>()
    for (i in scores.indices) {
        if (scores[i] <= 0f) continue
        for (food in foodList.findByLabel(labels[i])) {
            sum[food] = (sum[food] ?: 0f) + scores[i]
        }
    }
    return sum.map { Candidate(it.key, it.value) }.sortedByDescending { it.score }.take(count)
}

/** Google AIY Vision Classifier Food V1 모델을 휴대폰 안에서 실행한다. */
class FoodClassifier(context: Context, private val foodList: FoodList) {

    private val labels = context.assets.open("labels.txt").bufferedReader().readLines()

    private val interpreter: Interpreter = context.assets.openFd("food_v1.tflite").use { fd ->
        FileInputStream(fd.fileDescriptor).channel.use { channel ->
            Interpreter(
                channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength),
                Interpreter.Options().setNumThreads(4),
            )
        }
    }

    fun classify(bitmap: Bitmap): List<Candidate> = rankFoods(labels, scores(bitmap), foodList)

    /** 라벨별 점수(0~1). 어떤 라벨인지 확인할 때는 [topLabels] 를 쓴다. */
    @Synchronized
    private fun scores(bitmap: Bitmap): FloatArray {
        val inputTensor = interpreter.getInputTensor(0)
        val size = inputTensor.shape()[1]
        val isByte = inputTensor.dataType() == DataType.UINT8

        // 가운데를 정사각형으로 잘라 모델 입력 크기로 줄인다.
        val side = minOf(bitmap.width, bitmap.height)
        val cropped = Bitmap.createBitmap(
            bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side
        ).scale(size, size)
        val pixels = IntArray(size * size)
        cropped.getPixels(pixels, 0, size, 0, 0, size, size)

        val input = ByteBuffer.allocateDirect(inputTensor.numBytes()).order(ByteOrder.nativeOrder())
        for (p in pixels) {
            for (shift in intArrayOf(16, 8, 0)) { // R, G, B 순서
                val v = (p shr shift) and 0xFF
                if (isByte) input.put(v.toByte()) else input.putFloat(v / 255f)
            }
        }
        input.rewind()

        val outputTensor = interpreter.getOutputTensor(0)
        val output = ByteBuffer.allocateDirect(outputTensor.numBytes()).order(ByteOrder.nativeOrder())
        interpreter.run(input, output)
        output.rewind()

        val q = outputTensor.quantizationParams()
        return FloatArray(labels.size) {
            if (outputTensor.dataType() == DataType.UINT8) {
                ((output.get().toInt() and 0xFF) - q.zeroPoint) * q.scale
            } else {
                output.float
            }
        }
    }

    fun topLabels(bitmap: Bitmap, count: Int = 5): List<Pair<String, Float>> {
        val s = scores(bitmap)
        return s.indices.sortedByDescending { s[it] }.take(count).map { labels[it] to s[it] }
    }
}
