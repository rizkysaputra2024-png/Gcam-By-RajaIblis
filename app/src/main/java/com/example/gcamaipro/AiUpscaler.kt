package com.example.gcamaipro

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AiUpscaler(context: Context) {

    private val interpreter: Interpreter

    init {
        val modelBytes = context.assets
            .open("QuickSRNetSmall.tflite")
            .use { it.readBytes() }

        val modelBuffer = ByteBuffer
            .allocateDirect(modelBytes.size)
            .order(ByteOrder.nativeOrder())

        modelBuffer.put(modelBytes)
        modelBuffer.flip()

        interpreter = Interpreter(modelBuffer)
    }

    fun upscale(bitmap: Bitmap): Bitmap {
        val inputShape = interpreter.getInputTensor(0).shape()
        val outputShape = interpreter.getOutputTensor(0).shape()

        val width = inputShape[2]
        val height = inputShape[1]
        val outputWidth = outputShape[2]
        val outputHeight = outputShape[1]

        val resized = Bitmap.createScaledBitmap(
            bitmap, width, height, true
        )

        val input = ByteBuffer.allocateDirect(
            width * height * 3 * 4
        ).order(ByteOrder.nativeOrder())

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = resized.getPixel(x, y)

                input.putFloat(
                    android.graphics.Color.red(pixel) / 255f
                )
                input.putFloat(
                    android.graphics.Color.green(pixel) / 255f
                )
                input.putFloat(
                    android.graphics.Color.blue(pixel) / 255f
                )
            }
        }

        val output = ByteBuffer.allocateDirect(
            outputWidth * outputHeight * 3 * 4
        ).order(ByteOrder.nativeOrder())

        interpreter.run(input, output)
        output.rewind()

        val result = Bitmap.createBitmap(
            outputWidth,
            outputHeight,
            Bitmap.Config.ARGB_8888
        )

        for (y in 0 until outputHeight) {
            for (x in 0 until outputWidth) {
                val r = (output.float * 255).toInt().coerceIn(0, 255)
                val g = (output.float * 255).toInt().coerceIn(0, 255)
                val b = (output.float * 255).toInt().coerceIn(0, 255)

                result.setPixel(
                    x, y,
                    android.graphics.Color.rgb(r, g, b)
                )
            }
        }

        return result
    }

    fun close() {
        interpreter.close()
    }
}
