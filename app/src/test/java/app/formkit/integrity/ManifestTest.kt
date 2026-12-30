package app.formkit.integrity

import android.app.Application
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ManifestTest {
    /** Google Play hides an app that asks for CAMERA from devices without one, unless each camera feature is named as optional. */
    @Test
    fun `devices without a camera can still install the app`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val features = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_CONFIGURATIONS).reqFeatures.orEmpty()
        val needed = features.filter { it.flags and FeatureInfo.FLAG_REQUIRED != 0 }.mapNotNull { it.name }
        assertEquals(emptyList<String>(), needed.filter { "camera" in it })
        val named = features.mapNotNull { it.name }
        assertTrue("$named", named.containsAll(listOf("android.hardware.camera", "android.hardware.camera.autofocus", "android.hardware.camera.any")))
    }
}
