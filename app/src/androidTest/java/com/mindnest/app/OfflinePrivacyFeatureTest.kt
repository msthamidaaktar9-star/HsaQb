package com.mindnest.app

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflinePrivacyFeatureTest {
    @Suppress("DEPRECATION")
    @Test fun installedAppRequestsNoNetworkOrDangerousStoragePermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().toSet()
        assertFalse("INTERNET permission must not be present", permissions.contains("android.permission.INTERNET"))
        assertFalse("Network-state permission must not be present", permissions.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertFalse("Broad external storage access must not be present", permissions.contains("android.permission.MANAGE_EXTERNAL_STORAGE"))
    }

    @Test fun appDisablesAndroidAutoBackupAndStoresDatabasePrivately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.applicationInfo
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        val databaseFile = context.getDatabasePath("mindnest-local.db")
        assertTrue("Database should be under app-private data directory", databaseFile.absolutePath.startsWith(appInfo.dataDir))
    }
}
