package app.formkit.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.formkit.core.forms.ExamForm
import app.formkit.FormKitApp
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.passport.Placement
import app.formkit.feature.passport.PassportEditorScreen
import app.formkit.feature.passport.PassportOptions
import app.formkit.feature.passport.PassportSession
import app.formkit.feature.passport.PassportUiState
import app.formkit.feature.passport.PhotoLabel
import app.formkit.feature.resize.ResizeResult
import app.formkit.feature.resize.ResizeResultScreen
import app.formkit.core.ui.components.FormChecklistCard
import app.formkit.core.ui.components.FormPresetNote
import app.formkit.core.ui.theme.FormKitTheme
import app.formkit.feature.forms.FormScreen
import app.formkit.feature.forms.PickedCheck
import app.formkit.feature.home.HomeScreen
import app.formkit.feature.onboarding.OnboardingContent
import app.formkit.feature.resize.ResizeEditorScreen
import app.formkit.feature.resize.ResizeOptions
import app.formkit.feature.resize.ResizeSession
import app.formkit.feature.resize.ResizeUiState
import app.formkit.feature.resize.SourceImage
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the main screens to build/screens/<name>.png. It fails if a screen crashes; whether it looks
 * right is for a person to judge.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h1100dp-xhdpi")
class ScreensTest {

    @get:Rule val compose = createComposeRule()

    @get:Rule val folder = TemporaryFolder()

    private fun draw(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { FormKitTheme(darkTheme = dark, content = content) }
        // Pictures load on other threads, which the test clock doesn't wait for.
        repeat(20) {
            Thread.sleep(25)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Composable
    private fun Home() = HomeScreen(onToolClick = {}, onRecentFilesClick = {}, onSettingsClick = {})

    @Test fun home() = draw("home") { Home() }

    @Test fun homeDark() = draw("home_dark", dark = true) { Home() }

    @Test
    @Config(qualifiers = "w320dp-h900dp-xhdpi")
    fun homeSmallPhoneLargeText() {
        RuntimeEnvironment.setFontScale(1.6f)
        draw("home_large_text") { Home() }
    }

    @Test fun onboarding() = draw("onboarding") { OnboardingContent(onFinish = {}) }

    private val checks = mapOf(
        "ibps/photo" to PickedCheck.Read(20_300, PixelSize(640, 480), isJpeg = false),
        "ibps/signature" to PickedCheck.Read(10_240, PixelSize(140, 60), isJpeg = true),
    )

    @Test fun formIbps() = draw("form_ibps") { FormScreen(ExamForm.Ibps, emptyMap(), emptyMap(), {}, { _, _ -> }, {}) }

    @Test fun formChecked() = draw("form_checked") { FormScreen(ExamForm.Ibps, emptyMap(), checks, {}, { _, _ -> }, {}) }

    @Test fun formUpscDark() = draw("form_upsc_dark", dark = true) { FormScreen(ExamForm.Upsc, emptyMap(), emptyMap(), {}, { _, _ -> }, {}) }

    @Test fun formRailway() = draw("form_railway") { FormScreen(ExamForm.Railway, emptyMap(), emptyMap(), {}, { _, _ -> }, {}) }

    /** A stand-in for a photo of a person, on [background] or cut out. */
    private fun person(width: Int, height: Int, background: Int): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        eraseColor(background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val canvas = Canvas(this)
        val middle = width / 2f
        paint.color = 0xFF2F5D62.toInt()
        canvas.drawOval(middle - width * 0.42f, height * 0.62f, middle + width * 0.42f, height * 1.4f, paint)
        paint.color = 0xFFC68E6A.toInt()
        canvas.drawOval(middle - width * 0.19f, height * 0.2f, middle + width * 0.19f, height * 0.6f, paint)
    }

    private fun save(bitmap: Bitmap, name: String): File = folder.newFile(name).also { file ->
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    @Test
    fun resizeForForm() {
        val file = ExamForm.fileById("neet/photo")!!
        val options = ResizeOptions.forForm(file).copy(cropY = 0.2f)
        val photo = save(person(600, 1000, 0xFFBFD0DA.toInt()), "photo.jpg")
        val session = ResizeSession(source = SourceImage(photo.path, "IMG_2031.jpg", 3_400_000, 3000, 5000), options = options)
        draw("resize_form") {
            ResizeEditorScreen(ResizeUiState(session, options.validate()), file, SnackbarHostState(), {}, {}, {}, {})
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    fun passportEditor() {
        val options = PassportOptions.forForm(ExamForm.fileById("ibps/photo")!!).copy(showLabel = true, labelName = "Asha Rao", labelDate = "25/12/2026")
        val frame = PixelSize(200, 230)
        val session = PassportSession(placement = Placement.cover(PixelSize(600, 690), frame).scaledFromTop(PhotoLabel.shareAbove(2)), options = options)
        draw("passport_editor") {
            PassportEditorScreen(
                PassportUiState(session, options.validate(), frame, person(600, 690, Color.TRANSPARENT)),
                SnackbarHostState(), {}, {}, {}, {}, {}, { _, _, _ -> }, { _, _ -> }, {}, {}, {}, {}, {},
            )
        }
    }

    /** The real application, because result screens ask it whether the user has Pro. */
    @Test
    @Config(application = FormKitApp::class)
    fun resizeResult() {
        val before = save(person(600, 1000, 0xFFBFD0DA.toInt()), "before.jpg")
        val after = save(person(200, 230, 0xFFBFD0DA.toInt()), "after.jpg")
        val result = ResizeResult(after.path, 20_480, 200, 230, 100, OutputFormat.Jpeg, 50_000, cropped = true, padded = true)
        draw("resize_result") {
            ResizeResultScreen(
                SourceImage(before.path, "IMG_2031.jpg", 3_400_000, 3000, 5000), result, ExamForm.fileById("ibps/photo"),
                false, SnackbarHostState(), {}, {}, {}, {},
            )
        }
    }

    @Test
    fun checklist() = draw("checklist") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                FormPresetNote(ExamForm.fileById("sbi/signature"))
                FormChecklistCard(ExamForm.fileById("sbi/signature"), 10_240, PixelSize(140, 60), isJpeg = true, padded = true)
                FormChecklistCard(ExamForm.fileById("upsc/photo"), 210_000, PixelSize(1200, 900), isJpeg = false, padded = false)
            }
        }
    }
}
