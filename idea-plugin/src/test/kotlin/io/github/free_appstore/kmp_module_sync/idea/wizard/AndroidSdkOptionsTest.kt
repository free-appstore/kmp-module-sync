package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AndroidSdkOptionsTest {

    @Test
    fun `idea 262 only offers legacy agp and compile sdk versions`() {
        assertEquals(listOf("9.1.1"), AndroidSdkOptions.agpVersions(262))
        val compileLabels = AndroidSdkOptions.compileSdkOptions(262).map { it.label }
        assertEquals(listOf("36.0", "36.1", "37.0"), compileLabels)
        assertFalse(compileLabels.contains("37.1"))
    }

    @Test
    fun `idea 263 offers all agp and compile sdk versions`() {
        assertEquals(
            listOf("9.1.1", "9.2.1", "9.3.3", "9.4.1"),
            AndroidSdkOptions.agpVersions(263)
        )
        val options = AndroidSdkOptions.compileSdkOptions(263)
        assertEquals(
            listOf("36.0", "36.1", "37.0", "37.1"),
            options.map { it.label }
        )
        assertEquals("36" to "0", options[0].compileSdk to options[0].compileSdkMinor)
        assertEquals("36" to "1", options[1].compileSdk to options[1].compileSdkMinor)
        assertEquals("37" to "0", options[2].compileSdk to options[2].compileSdkMinor)
        assertEquals("37" to "1", options[3].compileSdk to options[3].compileSdkMinor)
    }

    @Test
    fun `android studio offers more agp versions and api 37_1`() {
        assertEquals(
            listOf("9.1.1", "9.2.1", "9.3.3", "9.4.1", "9.5.3"),
            AndroidSdkOptions.agpVersions(262, isAndroidStudio = true)
        )
        val compileOptions = AndroidSdkOptions.compileSdkOptions(262, isAndroidStudio = true)
        assertEquals(
            listOf("36.0", "36.1", "37.0", "37.1"),
            compileOptions.map { it.label }
        )
        assertEquals("37" to "1", compileOptions.last().compileSdk to compileOptions.last().compileSdkMinor)
        assertTrue(AndroidSdkOptions.isAndroidStudioIde("AI", "Android Studio"))
        assertTrue(AndroidSdkOptions.isAndroidStudioIde("AI", ""))
        assertTrue(AndroidSdkOptions.isAndroidStudioIde("", "Android Studio Koala"))
        assertFalse(AndroidSdkOptions.isAndroidStudioIde("IC", "IntelliJ IDEA"))
        assertFalse(AndroidSdkOptions.isAndroidStudioIde("IU", "IntelliJ IDEA"))
    }

    @Test
    fun `agp labels have v prefix while values stay plain`() {
        assertEquals("v9.1.1", AndroidSdkOptions.agpVersionLabel("9.1.1"))
        assertEquals("v9.5.3", AndroidSdkOptions.agpVersionLabel("v9.5.3"))
        assertEquals("9.1.1", AndroidSdkOptions.agpVersionValue("v9.1.1"))
        assertEquals("9.4.1", AndroidSdkOptions.agpVersionValue("9.4.1"))
    }

    @Test
    fun `min sdk options cover api 26 to api 37`() {
        val options = AndroidSdkOptions.minSdkOptions()
        assertEquals("API 26", options.first())
        assertEquals("API 37", options.last())
        assertEquals(12, options.size)
        assertEquals("26", AndroidSdkOptions.minSdkValue("API 26"))
        assertEquals("37", AndroidSdkOptions.minSdkValue("API 37"))
        assertTrue(options.containsAll((26..37).map { "API $it" }))
    }
}
