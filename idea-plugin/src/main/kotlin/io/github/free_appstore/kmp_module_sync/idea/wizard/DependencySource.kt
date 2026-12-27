package io.github.free_appstore.kmp_module_sync.idea.wizard

/**
 * 向导「依赖来源」下拉框中的可选项，控制模板 settings.gradle.kts 中保留的 Maven 镜像仓库。
 */
internal enum class DependencySource(val displayName: String) {
    DEFAULT("默认"),
    ALIYUN("阿里云"),
    TENCENT("腾讯云");

    companion object {
        fun fromDisplayName(displayName: String): DependencySource =
            entries.firstOrNull { it.displayName == displayName } ?: DEFAULT
    }
}
