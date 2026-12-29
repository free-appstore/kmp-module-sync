package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectPathDisplayTest {

    @Test
    fun `shortens long tilde path keeping first directory and suffix`() {
        val location = "~/xxx/" + "long".repeat(20) + "/nested/" + "longlonglonglongpath"
        val result = ProjectPathDisplay.format(location, "projectName")

        assertTrue(result.startsWith("~/xxx/..."))
        assertTrue(result.endsWith("longlonglonglongpath/projectName"))
        assertEquals(50, effectiveLength(result))
        assertEquals(52, result.length)
    }

    @Test
    fun `shortens long absolute path keeping first two directories and suffix`() {
        val location = "/Users/cooder/" + "xxx/yyy/zzz/".repeat(6) + "longlongpath"
        val result = ProjectPathDisplay.format(location, "projectName")

        assertTrue(result.startsWith("/Users/cooder/..."))
        assertTrue(result.endsWith("longlongpath/projectName"))
        assertEquals(50, effectiveLength(result))
        assertEquals(52, result.length)
    }

    @Test
    fun `keeps first two directories for opt paths`() {
        val location = "/opt/xxx/" + "a/".repeat(30)
        val result = ProjectPathDisplay.format(location, "projectName")

        assertTrue(result.startsWith("/opt/xxx/..."))
        assertTrue(result.endsWith("/projectName"))
        assertEquals(50, effectiveLength(result))
    }

    @Test
    fun `long projectName starts being omitted`() {
        val projectName = (1..100).joinToString("") { ('a' + (it % 26)).toString() }
        val result = ProjectPathDisplay.format("/Users/cooder", projectName)

        assertTrue(result.startsWith("/Users/cooder/..."))
        assertTrue(result.endsWith(projectName.takeLast(35)))
        assertTrue(result.length < projectName.length + "/Users/cooder/".length)
        assertEquals(50, effectiveLength(result))
    }

    @Test
    fun `does not modify path within max length`() {
        assertEquals(
            "~/a/projectName",
            ProjectPathDisplay.format("~/a", "projectName")
        )
        assertEquals(
            "/Users/cooder/projectName",
            ProjectPathDisplay.format("/Users/cooder", "projectName")
        )
        assertEquals(
            "/opt/xxx/projectName",
            ProjectPathDisplay.format("/opt/xxx/", "projectName")
        )
        val dotsPath = "/" + "a".repeat(30) + "/" + "..."
        assertEquals(
            dotsPath + "/p",
            ProjectPathDisplay.format(dotsPath, "p")
        )
    }

    @Test
    fun `manual dots count as three characters`() {
        val locationFor50 = "/Users/cooder/..." + "/" +
            "a".repeat(50 - "/Users/cooder/.../".length - "/p".length)
        val full = "$locationFor50/p"
        assertEquals(50, full.length)
        assertEquals(full, ProjectPathDisplay.format(locationFor50, "p"))

        val longer = locationFor50 + "a"
        val result = ProjectPathDisplay.format(longer, "p")
        assertTrue(result.startsWith("/Users/cooder/..."))
        assertEquals(50, effectiveLength(result))
        assertEquals(52, result.length)
    }

    @Test
    fun `handles trailing separators and empty values`() {
        val location = "~/xxx/" + "a/".repeat(40)
        val result = ProjectPathDisplay.format("$location/", "projectName")
        assertTrue(result.startsWith("~/xxx/..."))
        assertEquals(50, effectiveLength(result))
        assertEquals("", ProjectPathDisplay.format("", ""))
        assertEquals("projectName", ProjectPathDisplay.format("", "projectName"))
        assertEquals("/tmp", ProjectPathDisplay.format("/tmp", ""))
    }

    @Test
    fun `shortens windows drive path`() {
        val location = "C:\\Users\\cooder\\" + "segment\\".repeat(20)
        val result = ProjectPathDisplay.format(location, "projectName")
        assertTrue(result.startsWith("C:\\Users\\cooder\\..."))
        assertTrue(result.endsWith("\\projectName"))
        assertEquals(50, effectiveLength(result))
    }

    private fun effectiveLength(value: String): Int =
        if (value.contains("...")) value.length - 2 else value.length
}
