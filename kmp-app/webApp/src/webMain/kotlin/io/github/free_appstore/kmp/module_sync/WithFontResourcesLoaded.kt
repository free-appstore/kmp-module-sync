package io.github.free_appstore.kmp.module_sync

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import io.github.free_appstore.kmp.module_sync.shared.resources.MiSansVF
import io.github.free_appstore.kmp.module_sync.shared.resources.SharedRes
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun WithFontResourcesLoaded(
    content: @Composable () -> Unit
) {
    val miSansVF by preloadFont(SharedRes.font.MiSansVF)
    var fontFallbackInitialized by remember { mutableStateOf(false) }
    val fontFamilyResolver = LocalFontFamilyResolver.current

    LaunchedEffect(fontFamilyResolver, miSansVF) {
        if (miSansVF == null || fontFallbackInitialized) return@LaunchedEffect
        fontFamilyResolver.preload(FontFamily(miSansVF!!))
        fontFallbackInitialized = true
    }
    if (fontFallbackInitialized) {
        content()
    }
}
