package mn.husliinsambar.app

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.ViewGroup
import android.graphics.Color
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONArray

class FaceProfileActivity : ComponentActivity() {
    private lateinit var preview: PreviewView
    private lateinit var guide: TextView
    private lateinit var status: TextView
    private lateinit var capture: Button
    private var cameraController: LifecycleCameraController? = null
    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else {
            status.text = "Камер ашиглах зөвшөөрөлгүй тул нүүр бүртгэл эхэлсэнгүй."
            capture.isEnabled = false
        }
    }
    private val executor = Executors.newSingleThreadExecutor()
    private val poses = listOf("УРДААС ХАРНА УУ", "БАРУУН ТИЙШЭЭ АЯАРХАН ЭРГЭНЭ ҮҮ", "ЗҮҮН ТИЙШЭЭ АЯАРХАН ЭРГЭНЭ ҮҮ", "БАГА ЗЭРЭГ ДЭЭШ ХАРНА УУ", "БАГА ЗЭРЭГ ДООШ ХАРНА УУ")
    private var poseIndex = 0
    @Volatile private var poseReady = false
    private var stablePoseFrames = 0
    private val requiredStableFrames = 3
    @Volatile private var analyzing = false
    @Volatile private var lastFaceUpdateAt = 0L
    @Volatile private var latestYaw: Float? = null
    @Volatile private var latestPitch: Float? = null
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
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun startCamera() {
        try {
            val controller = LifecycleCameraController(this).apply {
                cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            }
            controller.setImageAnalysisAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null || analyzing) { proxy.close(); return@setImageAnalysisAnalyzer }
                analyzing = true
                val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                detector.process(input)
                    .addOnSuccessListener { faces ->
                        // Require exactly one face and enough face detail for dependable angle estimation.
                        val face = faces.singleOrNull()
                        val faceIsUsable = face?.let {
                            FacePoseValidator.isLargeEnough(
                                it.boundingBox.width(), it.boundingBox.height(),
                                input.width, input.height
                            )
                        } ?: false
                        runOnUiThread {
                            updatePose(face?.headEulerAngleY, face?.headEulerAngleX, faceIsUsable)
                        }
                    }
                    .addOnFailureListener {
                        runOnUiThread {
                            updatePose(null, null, false)
                            status.text="Нүүр илрүүлэхэд алдаа гарлаа. Гэрлээ сайжруулж дахин оролдоно уу."
                        }
                    }
                    .addOnCompleteListener { analyzing=false; proxy.close() }
            }
            cameraController = controller
            preview.controller = controller
            controller.bindToLifecycle(this)
            status.text="Нүүрээ хүрээний голд байрлуулж, зааврын дагуу аажуухан хөдөлгөнө үү."
        } catch (e: Exception) {
            status.text="Камер нээж чадсангүй: ${e.localizedMessage}"
        }
    }

    private fun updatePose(yaw: Float?, pitch: Float?, hasFace: Boolean) {
        if (poseIndex >= poses.size) return
        lastFaceUpdateAt = android.os.SystemClock.elapsedRealtime()
        latestYaw = yaw
        latestPitch = pitch
        if (!hasFace || yaw == null || pitch == null) {
            stablePoseFrames = 0
            poseReady=false; capture.isEnabled=false
            status.text="Нэг нүүрээ камерын голд ойр байрлуулна уу. Нүүр жижиг эсвэл олон нүүр илэрсэн байж болно."
            return
        }
        val good = when(poseIndex) {
            0 -> kotlin.math.abs(yaw) < 12 && kotlin.math.abs(pitch) < 12
            1 -> yaw > 18
            2 -> yaw < -18
            3 -> pitch > 12
            else -> pitch < -12
        }
        if (good) stablePoseFrames = (stablePoseFrames + 1).coerceAtMost(requiredStableFrames)
        else stablePoseFrames = 0
        poseReady = good && stablePoseFrames >= requiredStableFrames
        capture.isEnabled = poseReady
        status.text = when {
            poseReady -> "✓ Зөв байрлалаа тогтвортой барилаа. Одоо бүртгэх товчийг дарна уу."
            good -> "Зөв байрлал байна. Толгойгоо хөдөлгөөнгүй барина уу… $stablePoseFrames/$requiredStableFrames"
            else -> when(poseIndex) {
            0 -> "Камер руу эгц харж, толгойгоо тэгшлээрэй."
            1 -> "Толгойгоо баруун тийш аажуухан эргүүлээрэй."
            2 -> "Толгойгоо зүүн тийш аажуухан эргүүлээрэй."
            3 -> "Толгойгоо бага зэрэг дээш өргөөрэй."
            else -> "Толгойгоо бага зэрэг доошлуулна уу."
            }
        }
    }

    private fun captureCurrentPose() {
        if (poseIndex >= poses.size) return
        val yaw = latestYaw
        val pitch = latestPitch
        val fresh = android.os.SystemClock.elapsedRealtime() - lastFaceUpdateAt <= 1000L
        val stillCorrect = yaw != null && pitch != null && when (poseIndex) {
            0 -> kotlin.math.abs(yaw) < 12 && kotlin.math.abs(pitch) < 12
            1 -> yaw > 18
            2 -> yaw < -18
            3 -> pitch > 12
            else -> pitch < -12
        }
        if (!poseReady || !fresh || !stillCorrect) {
            stablePoseFrames = 0
            poseReady = false
            capture.isEnabled = false
            status.text = "Байрлал өөрчлөгдсөн байна. Зааврын дагуу дахин 3 тогтвортой кадр барина уу."
            return
        }
        capture.isEnabled=false
        val dir=File(filesDir,"face_profile").apply { mkdirs() }
        val file=File(dir,"face_${poseIndex+1}.jpg")
        val options=ImageCapture.OutputFileOptions.Builder(file).build()
        cameraController?.takePicture(options, ContextCompat.getMainExecutor(this), object: ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                val prefs=getSharedPreferences("wishboard", MODE_PRIVATE)
                val arr=try { JSONArray(prefs.getString("face_profile_photos","[]")) } catch (_:Exception) { JSONArray() }
                if (arr.length() <= poseIndex) arr.put(file.absolutePath) else arr.put(poseIndex,file.absolutePath)
                prefs.edit().putString("face_profile_photos",arr.toString()).apply()
                poseIndex++
                stablePoseFrames = 0
                poseReady = false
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

    override fun onDestroy() {
        cameraController?.clearImageAnalysisAnalyzer()
        cameraController?.unbind()
        executor.shutdown()
        if (detectorCreated) detector.close()
        super.onDestroy()
    }
}
