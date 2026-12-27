package io.github.free_appstore.kmp_module_sync.core

import io.github.free_appstore.kmp_module_sync.core.generated.resources.CoreRes
import io.github.free_appstore.kmp_module_sync.core.generated.resources.compose_multiplatform
import org.jetbrains.compose.resources.DrawableResource

fun getComposeMultiplatformImage(): DrawableResource {
    return CoreRes.drawable.compose_multiplatform
}