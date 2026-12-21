package io.github.free_appstore.kmp.module_sync.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.free_appstore.kmp.module_sync.shared.resources.MiSans_Normal
import io.github.free_appstore.kmp.module_sync.shared.resources.SharedRes
import org.jetbrains.compose.resources.Font

@Composable
fun CustomTheme(
    content: @Composable () -> Unit
) {
    val miSansVF = FontFamily(
        Font(SharedRes.font.MiSans_Normal, FontWeight.Thin),
        Font(SharedRes.font.MiSans_Normal, FontWeight.ExtraLight),
        Font(SharedRes.font.MiSans_Normal, FontWeight.Light),
        Font(SharedRes.font.MiSans_Normal, FontWeight.Normal),
        Font(SharedRes.font.MiSans_Normal, FontWeight.Medium),
        Font(SharedRes.font.MiSans_Normal, FontWeight.SemiBold),
        Font(SharedRes.font.MiSans_Normal, FontWeight.Bold),
        Font(SharedRes.font.MiSans_Normal, FontWeight.ExtraBold),
        Font(SharedRes.font.MiSans_Normal, FontWeight.Black),
    )
    MaterialTheme(
        typography = Typography(fontFamily = miSansVF)
    ) {
        content()
    }
}