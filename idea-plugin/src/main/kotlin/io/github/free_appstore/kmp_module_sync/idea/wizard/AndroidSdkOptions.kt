package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.openapi.application.ApplicationInfo

/**
 * 编译 SDK 下拉选项及其对应的版本目录占位符取值。
 */
internal data class AndroidCompileSdkOption(
    val label: String,
    val compileSdk: String,
    val compileSdkMinor: String
) {
    override fun toString(): String = label
}

/**
 * 根据当前 IDEA 基线版本提供 Android AGP、最低 SDK 与编译 SDK 选项。
 */
internal object AndroidSdkOptions {

    private const val ANDROID_37_1_MIN_BASELINE_VERSION = 263
    private const val DEFAULT_BASELINE_VERSION = 262
    private const val MIN_SDK_START = 26
    private const val MIN_SDK_END = 37

    const val DEFAULT_AGP_VERSION = "9.1.1"
    const val DEFAULT_MIN_SDK_LABEL = "API 26"
    val DEFAULT_COMPILE_SDK_OPTION = AndroidCompileSdkOption("37.0", "37", "0")

    fun currentIdeBaselineVersion(): Int = runCatching {
        ApplicationInfo.getInstance().build.baselineVersion
    }.getOrDefault(DEFAULT_BASELINE_VERSION)

    fun currentIdeIsAndroidStudio(): Boolean = runCatching {
        val applicationInfo = ApplicationInfo.getInstance()
        isAndroidStudioIde(
            productCode = applicationInfo.build.productCode,
            applicationName = applicationInfo.fullApplicationName
        )
    }.getOrDefault(false)

    internal fun isAndroidStudioIde(productCode: String, applicationName: String): Boolean =
        productCode.equals("AI", ignoreCase = true) ||
            productCode.equals("AS", ignoreCase = true) ||
            applicationName.contains("Android Studio", ignoreCase = true)

    fun agpVersions(
        baselineVersion: Int,
        isAndroidStudio: Boolean = false
    ): List<String> = when {
        isAndroidStudio -> listOf("9.1.1", "9.2.1", "9.3.3", "9.4.1", "9.5.3")
        baselineVersion >= ANDROID_37_1_MIN_BASELINE_VERSION -> listOf("9.1.1", "9.2.1", "9.3.3", "9.4.1")
        else -> listOf("9.1.1")
    }

    fun agpVersionLabel(version: String): String = "v${version.trim().removePrefix("v")}"

    fun agpVersionValue(label: String): String = label.trim().removePrefix("v")

    fun minSdkOptions(): List<String> =
        (MIN_SDK_START..MIN_SDK_END).map { "API $it" }

    fun minSdkValue(label: String): String =
        label.removePrefix("API ").trim()

    fun compileSdkOptions(
        baselineVersion: Int,
        isAndroidStudio: Boolean = false
    ): List<AndroidCompileSdkOption> {
        val options = mutableListOf(
            AndroidCompileSdkOption("36.0", "36", "0"),
            AndroidCompileSdkOption("36.1", "36", "1"),
            AndroidCompileSdkOption("37.0", "37", "0")
        )
        if (isAndroidStudio || baselineVersion >= ANDROID_37_1_MIN_BASELINE_VERSION) {
            options.add(AndroidCompileSdkOption("37.1", "37", "1"))
        }
        return options
    }
}
