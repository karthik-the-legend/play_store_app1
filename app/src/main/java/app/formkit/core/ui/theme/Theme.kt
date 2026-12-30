package app.formkit.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

/** The 8dp grid (with a 4dp half-step for text pairs). Every margin, gap and padding comes from here. */
object Spacing {
    val extraSmall = 4.dp
    val small = 8.dp
    val gap = 12.dp
    val medium = 16.dp
    val large = 24.dp
    val xLarge = 32.dp
    val xxLarge = 48.dp
}

internal val FormKitShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), // chips and fields
    small = RoundedCornerShape(16.dp), // buttons
    medium = RoundedCornerShape(20.dp), // cards
    large = RoundedCornerShape(24.dp), // feature panels
    extraLarge = RoundedCornerShape(28.dp), // sheets and dialogs
)

@Composable
fun FormKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalTones provides if (darkTheme) DarkTones else LightTones) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = FormKitTypography,
            shapes = FormKitShapes,
            content = content,
        )
    }
}

/** `MaterialTheme.tones.success.ink` */
val MaterialTheme.tones: FormKitColors
    @Composable @ReadOnlyComposable get() = LocalTones.current
