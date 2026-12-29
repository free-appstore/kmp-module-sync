package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class KotlinPackageNameValidatorTest {

    @Test
    fun `accepts valid kotlin package names`() {
        listOf(
            "com.example.kmp",
            "a",
            "a.b",
            "org.example_1.Test",
            "foo_bar.baz2",
            "_private.package1",
            "com.example.中文"
        ).forEach { value ->
            assertNull(KotlinPackageNameValidator.validate(value), "Expected valid: $value")
        }
    }

    @Test
    fun `rejects invalid kotlin package names`() {
        listOf(
            "",
            ".com.example",
            "com.example.",
            "com..example",
            "com.1example",
            "1com.example",
            "com.example-kmp",
            "com.exa mple",
            "com.example$",
            "com._",
            "com.class",
            "com.object",
            "com.fun",
            "com.when",
            "com.example..demo"
        ).forEach { value ->
            assertNotNull(KotlinPackageNameValidator.validate(value), "Expected invalid: $value")
        }
    }
}
