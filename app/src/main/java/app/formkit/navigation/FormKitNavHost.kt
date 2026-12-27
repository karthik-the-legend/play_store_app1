package app.formkit.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.formkit.core.ui.theme.LocalScreen
import app.formkit.core.ui.theme.LocalSharedTransition
import app.formkit.core.ui.theme.growsInto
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
import app.formkit.feature.resize.ResizeRoute
import app.formkit.feature.scan.ScanRoute
import app.formkit.feature.settings.SettingsScreen
import app.formkit.feature.signature.SignatureRoute
import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute
@Serializable data object HomeRoute
@Serializable data object RecentFilesRoute
@Serializable data object SettingsRoute
/** [formFile] is the FormFile id whose rules the tool starts with, or null for its usual settings. */
@Serializable
data class ToolRoute(val tool: Tool, val formFile: String? = null) {
    companion object {
        /** The key view models find [formFile] under in their SavedStateHandle. */
        const val FORM_FILE = "formFile"
    }
}

@Serializable
data class FormRoute(val formId: String) {
    companion object {
        const val FORM_ID = "formId"
    }
}

private const val TRANSITION_MILLIS = 300

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FormKitNavHost(
    startWithOnboarding: Boolean,
    navController: NavHostController = rememberNavController(),
) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransition provides this) {
            NavHost(
                navController = navController,
                startDestination = if (startWithOnboarding) OnboardingRoute else HomeRoute,
                enterTransition = {
                    val fade = fadeIn(tween(TRANSITION_MILLIS))
                    if (growsFromCard(initialState, targetState)) fade else slideIntoContainer(SlideDirection.Start, tween(TRANSITION_MILLIS)) { it / 8 } + fade
                },
                exitTransition = { fadeOut(tween(TRANSITION_MILLIS)) },
                popEnterTransition = { fadeIn(tween(TRANSITION_MILLIS)) },
                popExitTransition = {
                    val fade = fadeOut(tween(TRANSITION_MILLIS))
                    if (growsFromCard(targetState, initialState)) fade else slideOutOfContainer(SlideDirection.End, tween(TRANSITION_MILLIS)) { it / 8 } + fade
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
                        HomeScreen(
                            onToolClick = { tool -> navController.navigate(ToolRoute(tool)) { launchSingleTop = true } },
                            onFormClick = { form -> navController.navigate(FormRoute(form.id)) { launchSingleTop = true } },
                            onRecentFilesClick = dropUnlessResumed { navController.navigate(RecentFilesRoute) },
                            onSettingsClick = dropUnlessResumed { navController.navigate(SettingsRoute) },
                        )
                    }
                }

                composable<FormRoute> { entry ->
                    GrownScreen(formCardKey(entry.toRoute<FormRoute>().formId)) {
                        FormRouteScreen(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onMake = { file, tool -> navController.navigate(ToolRoute(tool, file.id)) { launchSingleTop = true } },
                            onCompressPdf = { navController.navigate(ToolRoute(Tool.CompressPdf)) { launchSingleTop = true } },
                        )
                    }
                }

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
                    RecentFilesScreen(
                        onBack = dropUnlessResumed { navController.popBackStack() },
                        onStartResize = dropUnlessResumed {
                            navController.navigate(ToolRoute(Tool.ResizeKb)) {
                                popUpTo(HomeRoute)
                            }
                        },
                    )
                }

                composable<SettingsRoute> {
                    SettingsScreen(onBack = dropUnlessResumed { navController.popBackStack() })
                }
            }
        }
    }
}

/** Tools and forms open out of the card that was tapped, so they don't slide as well. */
private fun growsFromCard(from: NavBackStackEntry, to: NavBackStackEntry): Boolean =
    from.destination.hasRoute<HomeRoute>() && (to.destination.hasRoute<ToolRoute>() || to.destination.hasRoute<FormRoute>())

@Composable
private fun AnimatedVisibilityScope.GrownScreen(key: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreen provides this) {
        Box(Modifier.growsInto(key, MaterialTheme.shapes.medium, isScreen = true).fillMaxSize()) { content() }
    }
}
