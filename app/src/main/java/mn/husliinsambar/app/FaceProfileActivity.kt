package mn.husliinsambar.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.ViewGroup
import android.graphics.Color
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONArray

class FaceProfileActivity : Activity() {
    private lateinit var preview: PreviewView
    private lateinit var guide: TextView
    private lateinit var status: TextView
    private lateinit var capture: Button
    private var imageCapture: ImageCapture? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val poses = listOf("УРДААС ХАРНА УУ", "БАРУУН ТИЙШЭЭ АЯАРХАН ЭРГЭНЭ ҮҮ", "ЗҮҮН ТИЙШЭЭ АЯАРХАН ЭРГЭНЭ ҮҮ", "БАГА ЗЭРЭГ ДЭЭШ ХАРНА УУ", "БАГА ЗЭРЭГ ДООШ ХАРНА УУ")
    private var poseIndex = 0
    @Volatile private var poseReady = false
    @Volatile private var analyzing = false
    @Volatile private var detectorCreated = false
    private val detector by lazy {
        detectorCreated = true
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8,10,27)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18,18,18,18); setBackgroundColor(Color.rgb(8,10,27)) }
        root.addView(TextView(this).apply { text="НҮҮРНИЙ AI БҮРТГЭЛ"; textSize=21f; setTextColor(0xFFFFD36A.toInt()); setPadding(0,0,0,12) })
        guide = TextView(this).apply { text=poses[0]; textSize=19f; setTextColor(Color.WHITE); setPadding(0,8,0,8) }
        root.addView(guide)
        status = TextView(this).apply { text="Камер эхлүүлж байна…"; textSize=14f; setTextColor(0xFFE9E4FF.toInt()); setPadding(0,0,0,10) }
        root.addView(status)
        preview = PreviewView(this).apply { implementationMode=PreviewView.ImplementationMode.COMPATIBLE }
        root.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1f))
        capture = Button(this).apply { text="ЭНЭ ӨНЦГИЙГ БҮРТГЭХ"; isEnabled=false; setOnClickListener { captureCurrentPose() } }
        root.addView(capture, LinearLayout.LayoutParams(-1,-2))
        root.addView(Button(this).apply { text="БОЛИХ"; setOnClickListener { finish() } })
        setContentView(root)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 8301)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val previewUseCase = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
            val captureUseCase = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
            imageCapture = captureUseCase
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null || analyzing) { proxy.close(); return@setAnalyzer }
                analyzing = true
                val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                detector.process(input)
                    .addOnSuccessListener { faces ->
                        val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                        runOnUiThread { updatePose(face?.headEulerAngleY, face?.headEulerAngleX, face != null) }
                    }
                    .addOnFailureListener { runOnUiThread { status.text="Нүүр илрүүлэхэд алдаа гарлаа. Гэрлээ сайжруулж дахин оролдоно уу." } }
                    .addOnCompleteListener { analyzing=false; proxy.close() }
            }
            try {
                provider.unbindAll()
                val useCaseGroup = UseCaseGroup.Builder()
                    .addUseCase(previewUseCase)
                    .addUseCase(captureUseCase)
                    .addUseCase(analysis)
                    .build()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, useCaseGroup)
                status.text="Нүүрээ хүрээний голд байрлуулж, зааврын дагуу аажуухан хөдөлгөнө үү."
            } catch (e: Exception) { status.text="Камер нээж чадсангүй: ${e.localizedMessage}" }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun updatePose(yaw: Float?, pitch: Float?, hasFace: Boolean) {
        if (poseIndex >= poses.size) return
        if (!hasFace || yaw == null || pitch == null) {
            poseReady=false; capture.isEnabled=false
            status.text="Нүүр илрээгүй байна. Нүүрээ гэрэлтэй орчинд, камерын голд байрлуулна уу."
            return
        }
        val good = when(poseIndex) {
            0 -> kotlin.math.abs(yaw) < 12 && kotlin.math.abs(pitch) < 12
            1 -> yaw > 18
            2 -> yaw < -18
            3 -> pitch > 12
            else -> pitch < -12
        }
        poseReady=good
        capture.isEnabled=good
        status.text=if(good) "✓ Зөв байрлал. Одоо бүртгэх товчийг дарна уу." else when(poseIndex) {
            0 -> "Камер руу эгц харж, толгойгоо тэгшлээрэй."
            1 -> "Толгойгоо баруун тийш аажуухан эргүүлээрэй."
            2 -> "Толгойгоо зүүн тийш аажуухан эргүүлээрэй."
            3 -> "Толгойгоо бага зэрэг дээш өргөөрэй."
            else -> "Толгойгоо бага зэрэг доошлуулна уу."
        }
    }

    private fun captureCurrentPose() {
        if (!poseReady || poseIndex >= poses.size) return
        capture.isEnabled=false
        val dir=File(filesDir,"face_profile").apply { mkdirs() }
        val file=File(dir,"face_${poseIndex+1}.jpg")
        val options=ImageCapture.OutputFileOptions.Builder(file).build()
        imageCapture?.takePicture(options, ContextCompat.getMainExecutor(this), object: ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                val prefs=getSharedPreferences("wishboard", MODE_PRIVATE)
                val arr=try { JSONArray(prefs.getString("face_profile_photos","[]")) } catch (_:Exception) { JSONArray() }
                if (arr.length() <= poseIndex) arr.put(file.absolutePath) else arr.put(poseIndex,file.absolutePath)
                prefs.edit().putString("face_profile_photos",arr.toString()).apply()
                poseIndex++
                if(poseIndex >= poses.size) {
                    guide.text="✓ НҮҮРНИЙ ЛАВЛАХ БЭЛЭН"
                    status.text="5 өнцгийг бүртгэлээ. Зургууд зөвхөн аппын хувийн санах ойд хадгалагдсан."
                    capture.text="ДУУСГАХ"; capture.isEnabled=true
                    capture.setOnClickListener { setResult(RESULT_OK); finish() }
                } else {
                    guide.text=poses[poseIndex]
                    status.text="Өмнөх өнцөг амжилттай хадгалагдлаа. Дараагийн зааврыг дагана уу."
                }
            }
            override fun onError(exception: ImageCaptureException) {
                status.text="Зураг хадгалахад алдаа гарлаа. Дахин оролдоно уу."
                capture.isEnabled=poseReady
            }
        })
    }

    override fun onRequestPermissionsResult(requestCode:Int, permissions:Array<out String>, grantResults:IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==8301 && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED) startCamera()
        else { status.text="Камер ашиглах зөвшөөрөлгүй тул нүүр бүртгэл эхэлсэнгүй."; capture.isEnabled=false }
    }

    override fun onDestroy() { super.onDestroy(); executor.shutdown(); if (detectorCreated) detector.close() }
}
