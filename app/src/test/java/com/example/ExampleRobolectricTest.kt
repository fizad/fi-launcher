package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.PinnedAppsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches FI Launcher and no INTERNET permission is requested`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("FI Launcher", context.getString(R.string.app_name))

        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = packageInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(Manifest.permission.INTERNET))
        assert(permissions.contains(Manifest.permission.REQUEST_DELETE_PACKAGES))
    }

    @Test
    fun `pinned apps store allows unlimited pins without duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PinnedAppsStore(context)

        store.pin("pkg.one/.Main")
        store.pin("pkg.two/.Main")
        store.pin("pkg.three/.Main")
        store.pin("pkg.two/.Main")
        assertEquals(
            listOf("pkg.one/.Main", "pkg.two/.Main", "pkg.three/.Main"),
            store.getPinnedKeys()
        )

        store.unpin("pkg.one/.Main")
        assertEquals(listOf("pkg.two/.Main", "pkg.three/.Main"), store.getPinnedKeys())
    }
}
