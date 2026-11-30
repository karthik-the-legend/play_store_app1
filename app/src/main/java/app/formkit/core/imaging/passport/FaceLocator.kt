package app.formkit.core.imaging.passport

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import app.formkit.core.di.DefaultDispatcher
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facedetector.FaceDetector
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A face in a photo, in that photo's pixels: its box, and the heights of the eyes and the mouth. */
data class FaceBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val eyesY: Float,
    val mouthY: Float,
    val centerX: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Finds the main face in a photo, so the head can be framed from the face rather than guessed from a silhouette. */
interface FaceLocator {
    /**
     * The largest face in [image], or null when there's none (or detection can't run on this phone).
     * [person], the cut-out's mask at [image]'s size, lets a small face in a full-length photo be
     * looked for again in a crop around the person's head.
     */
    suspend fun locate(image: Bitmap, person: ForegroundMask?): FaceBox?
}

/**
 * MediaPipe's BlazeFace short-range detector: a 230 KB model bundled with the app. It's made for
 * faces that fill a fair part of the picture, so when a full-length photo gives it nothing, it gets a
 * second look at a square around the top of the person.
 */
@Singleton
class MediaPipeFaceLocator @Inject constructor(
    @ApplicationContext private val context: Context,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : FaceLocator {

    private val lock = Mutex()
    private var detector: FaceDetector? = null

    /** Same native library as the segmenter, with the same Android 8 floor. */
    @Volatile
    private var unavailable = Build.VERSION.SDK_INT < Build.VERSION_CODES.O

    override suspend fun locate(image: Bitmap, person: ForegroundMask?): FaceBox? = withContext(dispatcher) {
        if (unavailable) return@withContext null
        val input = if (image.config == Bitmap.Config.ARGB_8888) image else image.copy(Bitmap.Config.ARGB_8888, false)
        try {
            detect(input, 0, 0) ?: person?.let { FaceSearch.headCrop(it) }?.let { box ->
                val crop = Bitmap.createBitmap(input, box.left, box.top, box.size, box.size)
                try {
                    detect(crop, box.left, box.top)
                } finally {
                    if (crop !== input) crop.recycle()
                }
            }
        } catch (e: LinkageError) {
            unavailable = true
            null
        } catch (e: RuntimeException) {
            // A detector that can't run leaves framing to the silhouette, as before.
            null
        } finally {
            if (input !== image) input.recycle()
        }
    }

    private suspend fun detect(bitmap: Bitmap, offsetX: Int, offsetY: Int): FaceBox? = lock.withLock {
        val result = obtainDetector().detect(BitmapImageBuilder(bitmap).build())
        val best = result.detections().maxByOrNull { it.boundingBox().width() * it.boundingBox().height() } ?: return null
        val box = best.boundingBox()
        val points = best.keypoints().orElse(null)
        // BlazeFace's points: right eye, left eye, nose tip, mouth, right ear, left ear (0–1 of the input).
        val eyesY: Float
        val mouthY: Float
        val centerX: Float
        if (points != null && points.size >= 4) {
            eyesY = (points[0].y() + points[1].y()) / 2f * bitmap.height
            mouthY = points[3].y() * bitmap.height
            centerX = (points[0].x() + points[1].x()) / 2f * bitmap.width
        } else {
            eyesY = box.top + box.height() * 0.38f
            mouthY = box.top + box.height() * 0.78f
            centerX = box.centerX()
        }
        FaceBox(
            left = box.left + offsetX,
            top = box.top + offsetY,
            right = box.right + offsetX,
            bottom = box.bottom + offsetY,
            eyesY = eyesY + offsetY,
            mouthY = mouthY + offsetY,
            centerX = centerX + offsetX,
        )
    }

    private fun obtainDetector(): FaceDetector = detector ?: FaceDetector.createFromOptions(
        context,
        FaceDetector.FaceDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET).build())
            .setRunningMode(RunningMode.IMAGE)
            .setMinDetectionConfidence(MIN_CONFIDENCE)
            .build(),
    ).also { detector = it }

    private companion object {
        const val MODEL_ASSET = "blaze_face_short_range.tflite"
        const val MIN_CONFIDENCE = 0.5f
    }
}

/** Where to look again for a face too small to find in the whole photo. */
internal object FaceSearch {
    /**
     * A square around the top of the person: half their width or a third of their height, whichever
     * is more, starting a little above the crown. Null if there's no person.
     */
    fun headCrop(mask: ForegroundMask): CropBox? {
        var left = mask.width
        var right = -1
        var top = mask.height
        var bottom = -1
        for (y in 0 until mask.height) {
            for (x in 0 until mask.width) {
                if (mask.at(x, y) >= PERSON) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    bottom = y
                }
            }
        }
        if (right < 0) return null
        val personWidth = right - left + 1
        val personHeight = bottom - top + 1
        val size = min(min(mask.width, mask.height), max(MIN_CROP, max(personWidth / 2, personHeight / 3)))
        val centreX = (left + right) / 2
        // Centred on the top of the person (a head turned aside sits off the shoulders' centre).
        val topRows = (top until min(mask.height, top + size / 3))
        val headCentre = topRows.mapNotNull { y ->
            val xs = (0 until mask.width).filter { mask.at(it, y) >= PERSON }
            if (xs.isEmpty()) null else (xs.first() + xs.last()) / 2
        }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: centreX
        return CropBox(
            left = (headCentre - size / 2).coerceIn(0, mask.width - size),
            top = (top - size / 10).coerceIn(0, mask.height - size),
            size = size,
        )
    }

    private const val PERSON = 128
    private const val MIN_CROP = 128
}
