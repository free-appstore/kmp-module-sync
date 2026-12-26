package io.github.free_appstore.kmp_module_sync.idea.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class KmpModuleSyncSettingsTest : BasePlatformTestCase() {

    fun testApplicationServiceIsRegistered() {
        val service = ApplicationManager.getApplication().getService(KmpModuleSyncSettings::class.java)
        assertNotNull(service)
        assertSame(service, KmpModuleSyncSettings.getInstance())
        assertEquals(KmpModuleSyncSettings.DEFAULT_PROJECT_LOCATION, service.projectLocation)
        assertEquals(true, service.groupDependencies)
        service.groupDependencies = false
        assertEquals(false, service.groupDependencies)
        service.groupDependencies = true
        assertEquals(true, service.groupDependencies)
    }
}
