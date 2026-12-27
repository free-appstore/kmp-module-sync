package io.github.free_appstore.kmp_module_sync.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.free_appstore.kmp_module_sync.shared.generated.resources.MiSansVF
import io.github.free_appstore.kmp_module_sync.shared.generated.resources.SharedRes
import org.jetbrains.compose.resources.Font

@Composable
fun CustomTheme(
    content: @Composable () -> Unit
) {
    val miSansVF = FontFamily(
        Font(SharedRes.font.MiSansVF, FontWeight.Thin),
        Font(SharedRes.font.MiSansVF, FontWeight.ExtraLight),
        Font(SharedRes.font.MiSansVF, FontWeight.Light),
        Font(SharedRes.font.MiSansVF, FontWeight.Normal),
        Font(SharedRes.font.MiSansVF, FontWeight.Medium),
        Font(SharedRes.font.MiSansVF, FontWeight.SemiBold),
        Font(SharedRes.font.MiSansVF, FontWeight.Bold),
        Font(SharedRes.font.MiSansVF, FontWeight.ExtraBold),
        Font(SharedRes.font.MiSansVF, FontWeight.Black),
    )
    MaterialTheme(
        typography = Typography(fontFamily = miSansVF)
    ) {
        content()
    }
}