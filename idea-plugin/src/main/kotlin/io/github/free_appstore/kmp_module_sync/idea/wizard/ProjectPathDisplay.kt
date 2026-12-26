package io.github.free_appstore.kmp_module_sync.idea.wizard

/**
 * 将项目创建路径压缩为适合在向导中展示的短路径。
 *
 * 固定保留路径开头（~/ 保留第一级目录，绝对路径保留前两级目录）和路径结尾，
 * 中间使用 ... 省略。格式化后的总长度不超过 50 个字符，插入的 ... 按 1 个字符计算。
 */
internal object ProjectPathDisplay {

    private const val MAX_LENGTH = 50
    private const val ELLIPSIS = "..."
    private const val ELLIPSIS_LENGTH = 1
    private val WINDOWS_DRIVE_PREFIX = Regex("""^[A-Za-z]:[\\/]""")

    fun format(location: String, projectName: String): String {
        val base = location.trim()
        val name = projectName.trim()
        if (base.isEmpty() && name.isEmpty()) return ""
        if (base.isEmpty()) return name
        if (name.isEmpty()) return base

        val pathInfo = buildPath(base, name)
        val fullPath = pathInfo.fullPath
        // 用户手动输入的 ... 按实际字符数计算，不享受省略号折算
        if (fullPath.length <= MAX_LENGTH) return fullPath

        val prefix = pathInfo.prefix
        val tailBudget = MAX_LENGTH - prefix.length - ELLIPSIS_LENGTH
        if (tailBudget <= 0) {
            return prefix.take(MAX_LENGTH)
        }
        val rest = fullPath.removePrefix(prefix)
        val tail = if (rest.length <= tailBudget) rest else rest.takeLast(tailBudget)
        return prefix + ELLIPSIS + tail
    }

    private fun buildPath(baseLocation: String, projectName: String): PathInfo {
        if (baseLocation.startsWith("~/") || baseLocation == "~") {
            val dirs = pathSegments(baseLocation.removePrefix("~"))
            val fullPath = "~/" + (dirs + projectName).joinToString("/")
            val prefix = if (dirs.isEmpty()) "~/" else "~/${dirs.first()}/"
            return PathInfo(fullPath, prefix)
        }

        if (baseLocation.startsWith("/")) {
            val dirs = pathSegments(baseLocation)
            val fullPath = "/" + (dirs + projectName).joinToString("/")
            val prefix = if (dirs.isEmpty()) {
                "/"
            } else {
                "/${dirs.take(2).joinToString("/")}/"
            }
            return PathInfo(fullPath, prefix)
        }

        val drivePrefix = WINDOWS_DRIVE_PREFIX.find(baseLocation)
        if (drivePrefix != null) {
            val root = drivePrefix.value
            val dirs = pathSegments(baseLocation.removePrefix(root))
            val fullPath = root + (dirs + projectName).joinToString("\\")
            val prefix = if (dirs.isEmpty()) {
                root
            } else {
                root + dirs.take(2).joinToString("\\") + "\\"
            }
            return PathInfo(fullPath, prefix)
        }

        val trimmed = baseLocation.trimEnd('/', '\\')
        return PathInfo("$trimmed/$projectName", "")
    }

    private fun pathSegments(path: String): List<String> =
        path.split('/', '\\').filter { it.isNotEmpty() && it != "." }

    private data class PathInfo(
        val fullPath: String,
        val prefix: String
    )
}
