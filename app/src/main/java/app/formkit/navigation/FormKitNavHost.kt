package app.formkit.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.formkit.R
import app.formkit.core.ui.components.LocalCheckFile
import app.formkit.core.ui.openFile
import app.formkit.core.ui.theme.LocalScreen
import app.formkit.core.ui.theme.LocalSharedTransition
import app.formkit.core.ui.theme.growsInto
import app.formkit.feature.check.CheckRouteScreen
import app.formkit.feature.exams.ExamsScreen
import app.formkit.feature.forms.FormRouteScreen
import app.formkit.feature.home.HomeScreen
import app.formkit.feature.home.Tool
import app.formkit.feature.home.formCardKey
import app.formkit.feature.home.toolCardKey
import app.formkit.feature.onboarding.OnboardingScreen
import app.formkit.feature.passport.PassportRoute
import app.formkit.feature.pdf.compress.CompressPdfRoute
import app.formkit.feature.pdf.images.PdfToImagesRoute
import app.formkit.feature.pdf.merge.MergePdfRoute
import app.formkit.feature.pdf.photos.ImagesToPdfRoute
import app.formkit.feature.pdf.split.SplitPdfRoute
import app.formkit.feature.recent.RecentFilesScreen
import app.formkit.feature.recent.RecentFilesViewModel
import app.formkit.feature.resize.ResizeRoute
import app.formkit.feature.scan.ScanRoute
import app.formkit.feature.settings.LicencesScreen
import app.formkit.feature.settings.SettingsScreen
import app.formkit.feature.signature.SignatureRoute
import app.formkit.feature.tools.ToolsScreen
import kotlin.reflect.KClass
import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute
@Serializable data object HomeRoute
@Serializable data object ExamsRoute
@Serializable data object ToolsRoute
@Serializable data object RecentFilesRoute
@Serializable data object SettingsRoute
@Serializable data object LicencesRoute

/** Checking a file: for [document] (a form's picture or certificates, by id) and starting with [source] when they're known. */
@Serializable
data class CheckRoute(val document: String? = null, val source: String? = null) {
    companion object {
        const val DOCUMENT = "document"
        const val SOURCE = "source"
    }
}

/**
 * [formFile] is the id of the exam document whose rules the tool starts with, or null for its usual
 * settings. [source] is a file to open straight away, so nobody picks the same one twice. [limitKb] is
 * a size typed into search.
 */
@Serializable
data class ToolRoute(val tool: Tool, val formFile: String? = null, val source: String? = null, val limitKb: Int? = null) {
    companion object {
        /** The key view models find [formFile] under in their SavedStateHandle. */
        const val FORM_FILE = "formFile"
        const val SOURCE = "source"
        const val LIMIT_KB = "limitKb"
    }
}

@Serializable
data class FormRoute(val formId: String, /** The notice searched for, if it was. */ val noticeId: String? = null) {
    companion object {
        const val FORM_ID = "formId"
        const val NOTICE_ID = "noticeId"
    }
}

private const val TRANSITION_MILLIS = 240

/** The five places in the bottom bar. */
private enum class Tab(val route: Any, val type: KClass<*>, val label: Int, val icon: Int) {
    Home(HomeRoute, HomeRoute::class, R.string.nav_home, R.drawable.ic_home),
    Exams(ExamsRoute, ExamsRoute::class, R.string.nav_exams, R.drawable.ic_exams),
    Tools(ToolsRoute, ToolsRoute::class, R.string.nav_tools, R.drawable.ic_tools),
    Files(RecentFilesRoute, RecentFilesRoute::class, R.string.nav_files, R.drawable.ic_files),
    Settings(SettingsRoute, SettingsRoute::class, R.string.settings_title, R.drawable.ic_settings),
}

private fun tabOf(destination: NavDestination?): Tab? = destination?.let { here -> Tab.entries.firstOrNull { here.hasRoute(it.type) } }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FormKitNavHost(
    startWithOnboarding: Boolean,
    navController: NavHostController = rememberNavController(),
) {
    val entry by navController.currentBackStackEntryAsState()
    val tab = tabOf(entry?.destination)
    fun go(to: Tab) = navController.navigate(to.route) {
        popUpTo(HomeRoute) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    fun open(route: Any) = navController.navigate(route) { launchSingleTop = true }

    Column(Modifier.fillMaxSize()) {
        // The bar already keeps clear of the phone's own buttons, so the screens above it shouldn't as well.
        val screens = if (tab != null) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier
        Box(Modifier.weight(1f).then(screens)) {
            SharedTransitionLayout {
                CompositionLocalProvider(
                    LocalSharedTransition provides this,
                    LocalCheckFile provides { file -> open(CheckRoute(source = Uri.fromFile(file).toString())) },
                ) {
                    Screens(navController, if (startWithOnboarding) OnboardingRoute else HomeRoute, ::go, ::open)
                }
            }
        }
        if (tab != null) TabBar(tab, ::go)
    }
}

@Composable
internal fun FormKitTabBar(selected: Int, onSelect: (Int) -> Unit) = TabBar(Tab.entries[selected]) { onSelect(it.ordinal) }

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    // Five names have to fit side by side, so they stop growing where the longest would be cut off.
    val density = LocalDensity.current
    val labels = Density(density.density, density.fontScale.coerceAtMost(1.3f))
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { if (tab != selected) onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = {
                    CompositionLocalProvider(LocalDensity provides labels) {
                        Text(stringResource(tab.label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                },
            )
        }
    }
}

@Composable
private fun Screens(navController: NavHostController, start: Any, go: (Tab) -> Unit, open: (Any) -> Unit) {
    val onFix = { tool: Tool, document: String, source: String -> open(ToolRoute(tool, document, source)) }
    NavHost(
        navController = navController,
        startDestination = start,
        enterTransition = {
            val fade = fadeIn(tween(TRANSITION_MILLIS))
            if (growsFromCard(initialState, targetState) || betweenTabs(initialState, targetState)) fade else slideIntoContainer(SlideDirection.Start, tween(TRANSITION_MILLIS)) { it / 8 } + fade
        },
        exitTransition = { fadeOut(tween(TRANSITION_MILLIS)) },
        popEnterTransition = { fadeIn(tween(TRANSITION_MILLIS)) },
        popExitTransition = {
            val fade = fadeOut(tween(TRANSITION_MILLIS))
            if (growsFromCard(targetState, initialState) || betweenTabs(initialState, targetState)) fade else slideOutOfContainer(SlideDirection.End, tween(TRANSITION_MILLIS)) { it / 8 } + fade
        },
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(HomeRoute) {
                        popUpTo(OnboardingRoute) { inclusive = true }
                    }
                },
            )
        }

        composable<HomeRoute> {
            CompositionLocalProvider(LocalScreen provides this) {
                val files: RecentFilesViewModel = hiltViewModel()
                val records by files.records.collectAsStateWithLifecycle()
                val showPreviews by files.showPreviews.collectAsStateWithLifecycle()
                val context = LocalContext.current
                HomeScreen(
                    onToolClick = { open(ToolRoute(it)) },
                    onFormClick = { open(FormRoute(it.id)) },
                    onLimitClick = { open(ToolRoute(Tool.ResizeKb, limitKb = it)) },
                    onCheckClick = { open(CheckRoute()) },
                    onAllExams = { go(Tab.Exams) },
                    onAllTools = { go(Tab.Tools) },
                    onAllFiles = { go(Tab.Files) },
                    onFileClick = { if (!context.openFile(Uri.parse(it.uri), it.mimeType)) go(Tab.Files) },
                    recent = records.orEmpty(),
                    showPreviews = showPreviews,
                )
            }
        }

        composable<ExamsRoute> {
            CompositionLocalProvider(LocalScreen provides this) {
                val records by hiltViewModel<RecentFilesViewModel>().records.collectAsStateWithLifecycle()
                ExamsScreen(
                    saved = records.orEmpty().mapNotNull { it.formFile }.toSet(),
                    onFormClick = { open(FormRoute(it.id)) },
                    onCheckClick = { open(CheckRoute()) },
                    onOtherClick = { open(ToolRoute(Tool.ResizeKb)) },
                    onNoticeClick = { open(FormRoute(it.form.id, it.id)) },
                )
            }
        }

        composable<ToolsRoute> {
            CompositionLocalProvider(LocalScreen provides this) { ToolsScreen(onToolClick = { open(ToolRoute(it)) }) }
        }

        composable<FormRoute> { entry ->
            GrownScreen(formCardKey(entry.toRoute<FormRoute>().formId)) {
                FormRouteScreen(
                    onBack = dropUnlessResumed { navController.popBackStack() },
                    onMake = { document, tool -> open(ToolRoute(tool, document)) },
                    onFix = onFix,
                )
            }
        }

        composable<CheckRoute> { CheckRouteScreen(onBack = dropUnlessResumed { navController.popBackStack() }, onFix = onFix) }

        composable<ToolRoute> { entry ->
            val onBack = dropUnlessResumed { navController.popBackStack() }
            val tool = entry.toRoute<ToolRoute>().tool
            GrownScreen(toolCardKey(tool)) {
                when (tool) {
                    Tool.ResizeKb -> ResizeRoute(onBack = onBack)
                    Tool.Signature -> SignatureRoute(onBack = onBack)
                    Tool.PassportPhoto -> PassportRoute(onBack = onBack)
                    Tool.ImagesToPdf -> ImagesToPdfRoute(onBack = onBack)
                    Tool.ScanToPdf -> ScanRoute(onBack = onBack)
                    Tool.CompressPdf -> CompressPdfRoute(onBack = onBack)
                    Tool.MergePdf -> MergePdfRoute(onBack = onBack)
                    Tool.SplitPdf -> SplitPdfRoute(onBack = onBack)
                    Tool.PdfToImages -> PdfToImagesRoute(onBack = onBack)
                }
            }
        }

        composable<RecentFilesRoute> {
            RecentFilesScreen(onBrowseTools = { go(Tab.Tools) }, onRecheck = { open(CheckRoute(it.formFile, it.uri)) })
        }

        composable<SettingsRoute> { SettingsScreen(onLicences = { open(LicencesRoute) }) }

        composable<LicencesRoute> { LicencesScreen(onBack = dropUnlessResumed { navController.popBackStack() }) }
    }
}

private fun betweenTabs(from: NavBackStackEntry, to: NavBackStackEntry): Boolean = tabOf(from.destination) != null && tabOf(to.destination) != null

/** Tools and forms open out of the card that was tapped, so they don't slide as well. */
private fun growsFromCard(from: NavBackStackEntry, to: NavBackStackEntry): Boolean =
    tabOf(from.destination) != null && (to.destination.hasRoute<ToolRoute>() || to.destination.hasRoute<FormRoute>())

@Composable
private fun AnimatedVisibilityScope.GrownScreen(key: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreen provides this) {
        Box(Modifier.growsInto(key, MaterialTheme.shapes.medium, isScreen = true).fillMaxSize()) { content() }
    }
}
