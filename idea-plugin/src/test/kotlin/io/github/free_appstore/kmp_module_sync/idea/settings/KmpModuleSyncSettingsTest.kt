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
        assertEquals(false, service.hideEmptyGroups)
        assertEquals(false, service.openRunWindowOnStart)
        service.groupDependencies = false
        assertEquals(false, service.groupDependencies)
        service.groupDependencies = true
        assertEquals(true, service.groupDependencies)
        service.hideEmptyGroups = true
        assertEquals(true, service.hideEmptyGroups)
        service.hideEmptyGroups = false
        assertEquals(false, service.hideEmptyGroups)
        service.openRunWindowOnStart = true
        assertEquals(true, service.openRunWindowOnStart)
        service.openRunWindowOnStart = false
        assertEquals(false, service.openRunWindowOnStart)
        assertEquals(KmpModuleSyncSettings.DEFAULT_TEMPLATE_SOURCE, service.defaultTemplateSource)
        assertEquals(KmpModuleSyncSettings.DEFAULT_DEPENDENCY_SOURCE, service.defaultDependencySource)
        assertEquals(true, service.defaultCreateGitRepository)
        assertEquals(false, service.defaultIncludeTests)
        service.defaultTemplateSource = "GitCode"
        assertEquals("GitCode", service.defaultTemplateSource)
        service.defaultTemplateSource = "Github 测试版"
        assertEquals("Github 测试版", service.defaultTemplateSource)
        service.defaultTemplateSource = "GitCode 测试版"
        assertEquals("GitCode 测试版", service.defaultTemplateSource)
        service.defaultTemplateSource = "Unknown"
        assertEquals(KmpModuleSyncSettings.DEFAULT_TEMPLATE_SOURCE, service.defaultTemplateSource)
        service.defaultDependencySource = "阿里云"
        assertEquals("阿里云", service.defaultDependencySource)
        service.defaultDependencySource = "腾讯云"
        assertEquals("腾讯云", service.defaultDependencySource)
        service.defaultDependencySource = "Unknown"
        assertEquals(KmpModuleSyncSettings.DEFAULT_DEPENDENCY_SOURCE, service.defaultDependencySource)
        service.defaultCreateGitRepository = false
        assertEquals(false, service.defaultCreateGitRepository)
        service.defaultIncludeTests = true
        assertEquals(true, service.defaultIncludeTests)
    }
}
