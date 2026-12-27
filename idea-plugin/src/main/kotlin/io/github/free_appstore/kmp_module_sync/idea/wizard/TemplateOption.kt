package io.github.free_appstore.kmp_module_sync.idea.wizard

/**
 * 向导「模版来源」下拉框中的可选项，包含仓库来源及是否使用测试版分支。
 */
internal enum class TemplateOption(
    val source: TemplateSource,
    val useDevBranch: Boolean
) {
    GITHUB(TemplateSource.GITHUB, false),
    GIT_CODE(TemplateSource.GIT_CODE, false),
    GITHUB_TEST(TemplateSource.GITHUB, true),
    GIT_CODE_TEST(TemplateSource.GIT_CODE, true);

    val displayName: String
        get() = if (useDevBranch) "${source.displayName} 测试版" else source.displayName

    companion object {
        fun fromDisplayName(displayName: String): TemplateOption =
            entries.firstOrNull { it.displayName == displayName } ?: GITHUB
    }
}
