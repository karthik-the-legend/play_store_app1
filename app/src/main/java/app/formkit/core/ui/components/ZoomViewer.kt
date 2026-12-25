package app.formkit.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.formkit.R
import app.formkit.core.ui.theme.Spacing
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import java.io.File

/** Wraps a result's picture: tap it to open it full screen and pinch in, to check it isn't blurry. */
@Composable
fun ZoomableResult(image: File, contentDescription: String, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier.clickable(onClickLabel = stringResource(R.string.zoom_open)) { open = true }) {
        content()
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.55f),
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.small),
        ) {
            Icon(painterResource(R.drawable.ic_zoom), contentDescription = null, modifier = Modifier.padding(6.dp).size(18.dp))
        }
    }
    if (open) {
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF26262C))) {
                ZoomableAsyncImage(
                    model = image,
                    contentDescription = contentDescription,
                    // Form files are tiny, so allow going far past the usual limit.
                    state = rememberZoomableImageState(rememberZoomableState(ZoomSpec(maxZoomFactor = MAX_ZOOM))),
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(onClick = { open = false }, modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(Spacing.small)) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.zoom_close), tint = Color.White)
                }
            }
        }
    }
}

private const val MAX_ZOOM = 16f
