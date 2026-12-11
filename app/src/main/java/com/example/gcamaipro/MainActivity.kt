package com.example.gcamaipro

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var cameraExecutor: ExecutorService

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var usingFrontCamera = false
    private var selectedImageUri: Uri? = null

    private val permissionRequest = 100

    private val galleryPicker =
        registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                selectedImageUri = uri
                Toast.makeText(
                    this,
                    "Foto berhasil dipilih!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor()

        buildInterface()

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                permissionRequest
            )
        }
    }

    private fun buildInterface() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF080808.toInt())
        }

        previewView = PreviewView(this).apply {
            implementationMode =
                PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        root.addView(
            previewView,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        val zoomLabel = TextView(this).apply {
            text = "ZOOM 1.0x"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(12, 8, 12, 0)
        }

        root.addView(zoomLabel)

        val zoom = SeekBar(this).apply {
            max = 300
            progress = 0
        }

        zoom.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    bar: SeekBar?,
                    value: Int,
                    fromUser: Boolean
                ) {
                    val ratio = 1f + value / 100f
                    zoomLabel.text =
                        "ZOOM %.1fx".format(ratio)

                    camera?.cameraControl?.setZoomRatio(ratio)
                }

                override fun onStartTrackingTouch(
                    bar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    bar: SeekBar?
                ) {}
            }
        )

        root.addView(
            zoom,
            LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(28, 0, 28, 8)
            }
        )

        val row1 = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 4)
        }

        val row2 = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(8, 4, 8, 20)
        }

        val switch = Button(this).apply {
            text = "BALIK KAMERA"
            setOnClickListener {
                usingFrontCamera = !usingFrontCamera
                startCamera()
            }
        }

        val capture = Button(this).apply {
            text = "AMBIL FOTO"
            setOnClickListener {
                takePhoto()
            }
        }

        val gallery = Button(this).apply {
            text = "GALERI"
            setOnClickListener {
                galleryPicker.launch("image/*")
            }
        }

        val aiButton = Button(this).apply {
            text = "AI UPSCALE 3X"

            setOnClickListener {
                processAI(this)
            }
        }

        row1.addView(switch)
        row1.addView(capture)

        row2.addView(gallery)
        row2.addView(aiButton)

        root.addView(row1)
        root.addView(row2)

        setContentView(root)
    }

    private fun startCamera() {

        val providerFuture =
            ProcessCameraProvider.getInstance(this)

        providerFuture.addListener({

            val provider = providerFuture.get()

            val selector =
                if (usingFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(
                    ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                )
                .build()

            try {
                provider.unbindAll()

                camera = provider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture
                )

            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Kamera error: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {

        val capture = imageCapture ?: return

        val name = SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.getDefault()
        ).format(Date())

        val values = ContentValues().apply {
            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "GCAM_$name.jpg"
            )
            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg"
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/GCam AI Pro"
                )
            }
        }

        val options =
            ImageCapture.OutputFileOptions.Builder(
                contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()

        capture.takePicture(
            options,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {

                override fun onImageSaved(
                    result: ImageCapture.OutputFileResults
                ) {
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "Foto berhasil disimpan!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                override fun onError(
                    exception: ImageCaptureException
                ) {
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "Gagal: ${exception.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    private fun processAI(button: Button) {

        val uri = selectedImageUri

        if (uri == null) {
            Toast.makeText(
                this,
                "Pilih foto dari galeri dahulu!",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        button.isEnabled = false
        button.text = "MEMPROSES..."

        cameraExecutor.execute {

            try {
                val bitmap = contentResolver
                    .openInputStream(uri)
                    .use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: throw Exception("Foto tidak bisa dibaca")

                val ai = AiUpscaler(this)

                val result = try {
                    ai.upscale(bitmap)
                } finally {
                    ai.close()
                }

                saveAIPhoto(result)

                runOnUiThread {
                    Toast.makeText(
                        this,
                        "AI Upscale berhasil! Hasil disimpan ke galeri.",
                        Toast.LENGTH_LONG
                    ).show()

                    button.isEnabled = true
                    button.text = "AI UPSCALE 3X"
                }

            } catch (e: Exception) {

                runOnUiThread {
                    Toast.makeText(
                        this,
                        "AI gagal: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()

                    button.isEnabled = true
                    button.text = "AI UPSCALE 3X"
                }
            }
        }
    }

    private fun saveAIPhoto(bitmap: Bitmap) {

        val name = SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.getDefault()
        ).format(Date())

        val values = ContentValues().apply {
            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "AI_GCAM_$name.jpg"
            )
            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg"
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/GCam AI Pro"
                )
            }
        }

        val uri = contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: throw Exception("Gagal menyimpan foto")

        val saved = contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
        } ?: false

        if (!saved) {
            contentResolver.delete(uri, null, null)
            throw Exception("Gagal menulis hasil foto")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == permissionRequest &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            Toast.makeText(
                this,
                "Izin kamera diperlukan.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
