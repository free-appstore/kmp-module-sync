package io.github.free_appstore.kmp_module_sync.idea.wizard

/**
 * 按 Kotlin 包名规则校验项目 ID。
 */
internal object KotlinPackageNameValidator {

    private val kotlinKeywords = setOf(
        "as",
        "break",
        "class",
        "continue",
        "do",
        "else",
        "false",
        "for",
        "fun",
        "if",
        "in",
        "interface",
        "is",
        "null",
        "object",
        "package",
        "return",
        "super",
        "this",
        "throw",
        "true",
        "try",
        "typealias",
        "typeof",
        "val",
        "var",
        "when",
        "while"
    )

    fun validate(value: String): String? {
        if (value.isEmpty()) return "项目 ID 不能为空"
        if (value.startsWith('.')) return "项目 ID 不能以 . 开头"
        if (value.endsWith('.')) return "项目 ID 不能以 . 结尾"
        if (value.contains("..")) return "项目 ID 不能包含连续的 .."
        for (part in value.split('.')) {
            if (part.isEmpty()) return "项目 ID 的包段不能为空"
            if (part == "_") return "包段“$part”不能是单独的保留标识符"
            val first = part.first()
            if (first != '_' && !first.isLetter()) {
                return "包段“$part”必须以字母或 _ 开头"
            }
            for (index in 1 until part.length) {
                val ch = part[index]
                if (ch != '_' && !ch.isLetterOrDigit()) {
                    return "包段“$part”只能包含字母、数字和 _"
                }
            }
            if (part in kotlinKeywords) {
                return "包段“$part”不能是 Kotlin 关键字"
            }
        }
        return null
    }
}
