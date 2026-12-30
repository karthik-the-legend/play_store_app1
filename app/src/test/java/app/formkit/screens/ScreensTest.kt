package app.formkit.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.formkit.R
import app.formkit.core.ui.components.ProgressDialog
import app.formkit.core.ui.theme.LocalScreen
import app.formkit.core.ui.theme.LocalSharedTransition
import app.formkit.core.ui.theme.growsInto
import app.formkit.feature.home.Tool
import app.formkit.feature.home.toolCardKey
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.snapshots.Snapshot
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
import app.formkit.core.ui.components.CheckYourself
import app.formkit.core.ui.components.FormChecklistCard
import app.formkit.core.ui.components.FormPresetNote
import app.formkit.core.ui.components.SegmentedChoice
import app.formkit.core.ui.theme.FormKitTheme
import app.formkit.feature.forms.FormScreen
import app.formkit.core.forms.FileFacts
import app.formkit.core.forms.FileType
import app.formkit.core.forms.PickedCheck
import app.formkit.feature.check.CheckScreen
import app.formkit.feature.check.CheckState
import app.formkit.feature.exams.ExamsScreen
import app.formkit.feature.tools.ToolsScreen
import app.formkit.navigation.FormKitTabBar
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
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
import app.formkit.core.forms.ExamNotice
import app.formkit.core.forms.Look
import app.formkit.feature.forms.DocumentState
import app.formkit.feature.forms.FormActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo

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
    private fun Home() = HomeScreen(onToolClick = {})

    @Test fun home() = draw("home") { Home() }

    @Test fun homeDark() = draw("home_dark", dark = true) { Home() }

    @Test
    @Config(qualifiers = "w320dp-h900dp-xhdpi")
    fun homeSmallPhoneLargeText() {
        RuntimeEnvironment.setFontScale(1.6f)
        draw("home_large_text") { Home() }
    }

    @Test fun exams() = draw("exams") { ExamsScreen(setOf("ibps/photo"), {}, {}, {}) }

    @Test fun tools() = draw("tools") { ToolsScreen {} }

    @Test fun tabs() = draw("tabs") { Surface { FormKitTabBar(1) {} } }

    @Test
    fun searchFindsLimitsExamsAndTools() {
        var limit = 0
        var opened: Any? = null
        compose.setContent { FormKitTheme { HomeScreen(onToolClick = { opened = it }, onFormClick = { opened = it }, onLimitClick = { limit = it }) } }
        val app = RuntimeEnvironment.getApplication()
        fun search(text: String, result: String) {
            val box = compose.onNode(androidx.compose.ui.test.hasSetTextAction())
            box.performSemanticsAction(SemanticsActions.SetText) { it(androidx.compose.ui.text.AnnotatedString("")) }
            box.performTextInput(text)
            compose.onNodeWithText(result).performClick()
        }
        search("20 KB", app.getString(R.string.home_search_limit, 20))
        assertEquals(20, limit)
        search("neet", app.getString(ExamForm.Neet.title))
        assertEquals(ExamForm.Neet, opened)
        search("join pdf", app.getString(Tool.MergePdf.title))
        assertEquals(Tool.MergePdf, opened)
    }

    /** The picked file and its exact rule have to reach the tool, so nobody picks the file again. */
    @Test
    fun fixingHandsOverTheFileAndTheRule() {
        val passed = mutableListOf<Any>()
        val state = CheckState(ExamForm.Ibps, "ibps/photo", PickedCheck.Read(FileFacts(90_000, FileType.Jpeg, PixelSize(200, 230)), "content://picked/1"))
        compose.setContent { FormKitTheme { CheckScreen(state, {}, {}, {}, {}, { tool, rule, source -> passed.addAll(listOf(tool, rule, source)) }) } }
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.check_fix)).performClick()
        assertEquals(listOf<Any>(Tool.ResizeKb, "ibps/photo", "content://picked/1"), passed)
    }

    @Test fun onboarding() = draw("onboarding") { OnboardingContent(onFinish = {}) }

    private fun screen(form: ExamForm, vararg known: DocumentState) {
        val documents = (form.files.map { it.id } + form.documents.map { it.id }).map { id -> known.firstOrNull { it.id == id } ?: DocumentState(id) } + known.filter { '#' in it.id }
        shown = { FormScreen(form, ExamNotice.of(form).first(), documents) }
    }
    private var shown: @Composable () -> Unit = {}
    private fun drawForm(name: String, form: ExamForm, vararg known: DocumentState, dark: Boolean = false) {
        screen(form, *known)
        draw(name, dark) { shown() }
    }

    private fun read(bytes: Long, type: FileType, size: PixelSize? = null, a4: Boolean? = null) = PickedCheck.Read(FileFacts(bytes, type, size, a4 = a4), "content://picked/1")

    private val known = arrayOf(
        DocumentState("ibps/photo", "content://picked/1", read(20_300, FileType.Png, PixelSize(640, 480))),
        DocumentState("ibps/signature", "content://picked/2", read(10_240, FileType.Jpeg, PixelSize(140, 60)), saved = true, ticks = setOf(Look.BlackInkWhitePaper, Look.NotCapitals, Look.Clear)),
        DocumentState("ibps/thumb", "content://picked/3", read(30_000, FileType.Jpeg, PixelSize(240, 240)), saved = true),
        DocumentState("ibps/declaration", "content://picked/4", PickedCheck.Reading),
        DocumentState("ibps/documents", "content://picked/5", read(90_000, FileType.Pdf, a4 = false)),
    )

    @Test fun formIbps() = drawForm("form_ibps", ExamForm.Ibps)

    @Test fun formChecked() {
        drawForm("form_checked", ExamForm.Ibps, *known)
        val app = RuntimeEnvironment.getApplication()
        compose.onNodeWithText(app.getString(R.string.form_prepared, 2, 5)).assertExists()
        compose.onNodeWithText(app.getString(R.string.form_reviewed, 1, 2)).assertExists()
        // Each status is on the screen in words. "Pending" isn't: nothing here is untouched.
        for (status in listOf(R.string.status_saved, R.string.status_review, R.string.status_checking, R.string.status_live)) {
            compose.onNodeWithText(app.getString(status)).assertExists()
        }
        compose.onAllNodesWithText(app.getString(R.string.status_fix)).assertCountEquals(2)
    }

    @Test
    fun reviewIsTickedByThePerson() {
        val ticked = mutableListOf<Look>()
        val thumb = known[2]
        compose.setContent { FormKitTheme { FormScreen(ExamForm.Ibps, ExamNotice.all.first(), listOf(thumb), FormActions(onLook = { _, look, on -> if (on) ticked += look })) } }
        val app = RuntimeEnvironment.getApplication()
        compose.onNodeWithText(app.getString(R.string.form_file_thumb)).performScrollTo().performClick()
        compose.onNodeWithText(app.getString(R.string.look_left_thumb)).performScrollTo().performClick()
        assertEquals(listOf(Look.LeftThumb), ticked)
    }

    @Test fun formUpscDark() = drawForm("form_upsc_dark", ExamForm.Upsc, dark = true)

    @Test fun formNeet() = drawForm("form_neet", ExamForm.Neet)

    @Test fun formRailway() = drawForm("form_railway", ExamForm.Railway)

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
                SnackbarHostState(), {}, {}, {}, {}, {}, { _, _, _ -> }, { _, _ -> }, {}, {}, {}, {}, {}, {},
            )
        }
    }

    /** The real application, because result screens ask it whether the user has Pro. */
    @Test
    @Config(application = FormKitApp::class)
    fun resizeResult() {
        val before = save(person(600, 1000, 0xFFBFD0DA.toInt()), "before.jpg")
        val after = save(person(200, 230, 0xFFBFD0DA.toInt()), "after.jpg")
        val result = ResizeResult(after.path, 20_480, 200, 230, 100, OutputFormat.Jpeg, 50_000, cropped = true, enlarged = true)
        draw("resize_result") {
            ResizeResultScreen(
                SourceImage(before.path, "IMG_2031.jpg", 3_400_000, 3000, 5000), result, ExamForm.fileById("ibps/photo"),
                false, SnackbarHostState(), {}, {}, {}, {},
            )
        }
    }

    /** A finished photo must not turn what the notice only recommends into a demand. */
    @Test
    fun adviceIsNotShownAsARule() {
        compose.setContent { FormKitTheme { CheckYourself("ibps/photo") } }
        compose.onNodeWithText("A white background (recommended)").assertExists()
        compose.onNodeWithText("Light background").assertExists()
    }

    /** The tapped card should be partway to filling the screen, then back again: see card_*.png. */
    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    @Config(qualifiers = "w393dp-h851dp-xhdpi")
    fun cardGrowsIntoTool() {
        val open = mutableStateOf<Tool?>(null)
        compose.setContent {
            FormKitTheme {
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedTransition provides this) {
                        AnimatedContent(open.value, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "screens") { tool ->
                            CompositionLocalProvider(LocalScreen provides this) {
                                if (tool == null) {
                                    HomeScreen(onToolClick = { open.value = it })
                                } else {
                                    Box(Modifier.growsInto(toolCardKey(tool), MaterialTheme.shapes.medium, isScreen = true).fillMaxSize()) {
                                        ResizeEditorScreen(ResizeUiState(ResizeSession(), ResizeOptions().validate()), null, SnackbarHostState(), { open.value = null }, {}, {}, {})
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val title = RuntimeEnvironment.getApplication().getString(Tool.ResizeKb.title)
        val screen = RuntimeEnvironment.getApplication().getString(R.string.resize_choose_photo)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(title).performClick()
        repeat(3) { frame ->
            compose.mainClock.advanceTimeBy(80)
            // The first drawing after a jump in time can still use the old clip, so the second is the one to keep.
            compose.onRoot().captureRoboImage("build/screens/card_open_first_$frame.png")
            compose.mainClock.advanceTimeByFrame()
            compose.onRoot().captureRoboImage("build/screens/card_open_$frame.png")
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/screens/card_open_end.png")
        compose.onNodeWithText(screen).assertIsDisplayed()
        open.value = null
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(120)
        compose.onRoot().captureRoboImage("build/screens/card_back.png")
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText(screen).assertDoesNotExist()
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun progress() {
        compose.mainClock.autoAdvance = false
        compose.setContent { FormKitTheme { Home(); ProgressDialog("Resizing", "Finding the best quality", {}) } }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Resizing").assertIsDisplayed()
        compose.onNode(androidx.compose.ui.test.isDialog()).captureRoboImage("build/screens/progress.png")
    }

    /** Halfway through a choice: the thumb should be stretched between the old one and the new one. */
    @Test
    fun choiceMoving() {
        val chosen = mutableStateOf("JPG")
        compose.setContent {
            FormKitTheme {
                Surface { SegmentedChoice(listOf("JPG", "PNG", "PDF"), chosen.value, {}, { it }, Modifier.padding(16.dp)) }
            }
        }
        compose.mainClock.autoAdvance = false
        chosen.value = "PDF"
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(130)
        compose.onRoot().captureRoboImage("build/screens/choice_moving.png")
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/screens/choice_settled.png")
    }

    @Test
    fun checklist() = draw("checklist") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                FormPresetNote(ExamForm.fileById("sbi/signature"))
                FormChecklistCard("sbi/signature", FileFacts(10_240, FileType.Jpeg, PixelSize(280, 120)), File("a.jpg"), enlarged = true)
                FormChecklistCard("upsc/photo", FileFacts(210_000, FileType.Png, PixelSize(1200, 900)), File("b.png"))
            }
        }
    }
}
