package mn.husliinsambar.app

/**
 * Small, deterministic checks for face-profile capture quality.
 * The minimum area is intentionally modest so ordinary phone distances still work.
 */
object FacePoseValidator {
    private const val MIN_FACE_AREA_RATIO = 0.08

    fun isLargeEnough(faceWidth: Int, faceHeight: Int, frameWidth: Int, frameHeight: Int): Boolean {
        if (faceWidth <= 0 || faceHeight <= 0 || frameWidth <= 0 || frameHeight <= 0) return false
        val faceArea = faceWidth.toDouble() * faceHeight.toDouble()
        val frameArea = frameWidth.toDouble() * frameHeight.toDouble()
        return faceArea / frameArea >= MIN_FACE_AREA_RATIO
    }
}
