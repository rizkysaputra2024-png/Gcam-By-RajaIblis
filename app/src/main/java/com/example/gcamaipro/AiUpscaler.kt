package com.example.gcamaipro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AiUpscaler(context: Context) {

    private val interpreter: Interpreter

    init {
        val bytes = context.assets
            .open("QuickSRNetSmall.tflite")
            .use { it.readBytes() }

        val model = ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())

        model.put(bytes)
        model.rewind()

        interpreter = Interpreter(model)
    }

    fun upscale(bitmap: Bitmap): Bitmap {
        val inputShape = interpreter.getInputTensor(0).shape()
        val outputShape = interpreter.getOutputTensor(0).shape()

        require(inputShape.size == 4 && outputShape.size == 4)
        require(interpreter.getInputTensor(0).dataType().toString() == "FLOAT32")
        require(interpreter.getOutputTensor(0).dataType().toString() == "FLOAT32")

        val width = inputShape[2]
        val height = inputShape[1]
        val outWidth = outputShape[2]
        val outHeight = outputShape[1]

        val resized = Bitmap.createScaledBitmap(
            bitmap, width, height, true
        )

        val input = ByteBuffer.allocateDirect(
            width * height * 3 * 4
        ).order(ByteOrder.nativeOrder())

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = resized.getPixel(x, y)

                input.putFloat(Color.red(pixel) / 255f)
                input.putFloat(Color.green(pixel) / 255f)
                input.putFloat(Color.blue(pixel) / 255f)
            }
        }

        input.rewind()

        val output = ByteBuffer.allocateDirect(
            outWidth * outHeight * 3 * 4
        ).order(ByteOrder.nativeOrder())

        interpreter.run(input, output)
        output.rewind()

        val result = Bitmap.createBitmap(
            outWidth,
            outHeight,
            Bitmap.Config.ARGB_8888
        )

        for (y in 0 until outHeight) {
            for (x in 0 until outWidth) {
                val r = (output.float * 255).toInt().coerceIn(0, 255)
                val g = (output.float * 255).toInt().coerceIn(0, 255)
                val b = (output.float * 255).toInt().coerceIn(0, 255)

                result.setPixel(x, y, Color.rgb(r, g, b))
            }
        }

        return result
    }

    fun close() {
        interpreter.close()
    }
}
