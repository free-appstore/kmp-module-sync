package io.github.free_appstore.kmp_module_sync.idea.wizard

internal enum class TemplateSource(
    val displayName: String,
    val repoUrl: String,
    val branch: String,
    val devBranch: String
) {
    GITHUB(
        displayName = "Github",
        repoUrl = "https://github.com/free-appstore/kmp-ohos-multilib-starter.git",
        branch = "idea-generator",
        devBranch = "idea-generator-dev"
    ),
    GIT_CODE(
        displayName = "GitCode",
        repoUrl = "https://gitcode.com/free-appstore/kmp-ohos-multilib-starter.git",
        branch = "idea-generator",
        devBranch = "idea-generator-dev"
    );

    fun branchFor(useDevBranch: Boolean): String = if (useDevBranch) devBranch else branch
}
