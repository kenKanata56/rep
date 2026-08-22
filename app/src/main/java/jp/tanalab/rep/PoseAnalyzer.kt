package jp.tanalab.rep

import android.graphics.PointF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.atan2

data class SmoothedLandmark(
    val type: Int,
    val position: PointF,
    val inFrameLikelihood: Float
)

data class PoseData(
    val landmarks: List<SmoothedLandmark>,
    val imageWidth: Int,
    val imageHeight: Int,
    val angle: Double?,
    val isFullBodyVisible: Boolean
)

class PoseAnalyzer(
    private val onPoseDetected: (PoseData) -> Unit,
    private val onSquat: () -> Unit
) : ImageAnalysis.Analyzer {

    private val options = PoseDetectorOptions.Builder()
        .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
        .build()
    private val detector = PoseDetection.getClient(options)

    private var isDown = false
    
    private val alpha = 0.4f
    private val smoothedLandmarksMap = mutableMapOf<Int, PointF>()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val image = InputImage.fromMediaImage(mediaImage, rotationDegrees)
            
            val isRotated = rotationDegrees == 90 || rotationDegrees == 270
            val width = if (isRotated) imageProxy.height else imageProxy.width
            val height = if (isRotated) imageProxy.width else imageProxy.height

            detector.process(image)
                .addOnSuccessListener { pose ->
                    val smoothedList = getSmoothedLandmarks(pose)
                    val angle = getBestSquatAngle(smoothedList)
                    detectSquat(angle)
                    
                    val fullBodyVisible = isFullBodyVisible(smoothedList)
                    onPoseDetected(PoseData(smoothedList, width, height, angle, fullBodyVisible))
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }

    private fun getSmoothedLandmarks(pose: Pose): List<SmoothedLandmark> {
        val allLandmarks = pose.allPoseLandmarks
        return allLandmarks.map { landmark ->
            val prevPos = smoothedLandmarksMap[landmark.landmarkType]
            val newPos = if (prevPos == null) {
                PointF(landmark.position.x, landmark.position.y)
            } else {
                PointF(
                    prevPos.x + alpha * (landmark.position.x - prevPos.x),
                    prevPos.y + alpha * (landmark.position.y - prevPos.y)
                )
            }
            smoothedLandmarksMap[landmark.landmarkType] = newPos
            SmoothedLandmark(landmark.landmarkType, newPos, landmark.inFrameLikelihood)
        }
    }

    private fun isFullBodyVisible(landmarks: List<SmoothedLandmark>): Boolean {
        val essentialTypes = listOf(
            PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
            PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE
        )
        if (landmarks.isEmpty()) return false
        
        return essentialTypes.all { type ->
            (landmarks.find { it.type == type }?.inFrameLikelihood ?: 0f) > 0.5f
        }
    }

    private fun getBestSquatAngle(landmarks: List<SmoothedLandmark>): Double? {
        val leftHip = landmarks.find { it.type == PoseLandmark.LEFT_HIP }
        val leftKnee = landmarks.find { it.type == PoseLandmark.LEFT_KNEE }
        val leftAnkle = landmarks.find { it.type == PoseLandmark.LEFT_ANKLE }
        
        val rightHip = landmarks.find { it.type == PoseLandmark.RIGHT_HIP }
        val rightKnee = landmarks.find { it.type == PoseLandmark.RIGHT_KNEE }
        val rightAnkle = landmarks.find { it.type == PoseLandmark.RIGHT_ANKLE }

        val leftAngle = if (leftHip != null && leftKnee != null && leftAnkle != null && leftKnee.inFrameLikelihood > 0.5f) {
            getAngle(leftHip, leftKnee, leftAnkle)
        } else null

        val rightAngle = if (rightHip != null && rightKnee != null && rightAnkle != null && rightKnee.inFrameLikelihood > 0.5f) {
            getAngle(rightHip, rightKnee, rightAnkle)
        } else null
        
        // Return the one that is more likely to be a squat (smaller angle)
        return when {
            leftAngle != null && rightAngle != null -> Math.min(leftAngle, rightAngle)
            leftAngle != null -> leftAngle
            else -> rightAngle
        }
    }

    private fun detectSquat(angle: Double?) {
        if (angle == null) return
        
        if (angle < 110) { // Slightly stricter angle for better accuracy
            isDown = true
        } else if (isDown && angle > 150) {
            isDown = false
            onSquat()
        }
    }

    private fun getAngle(first: SmoothedLandmark, mid: SmoothedLandmark, last: SmoothedLandmark): Double {
        var result = Math.toDegrees(
            atan2((last.position.y - mid.position.y).toDouble(), (last.position.x - mid.position.x).toDouble())
                    - atan2((first.position.y - mid.position.y).toDouble(), (first.position.x - mid.position.x).toDouble())
        )
        result = abs(result)
        if (result > 180) {
            result = 360.0 - result
        }
        return result
    }
}
