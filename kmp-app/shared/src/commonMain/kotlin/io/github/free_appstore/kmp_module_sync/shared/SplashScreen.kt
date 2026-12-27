package io.github.free_appstore.kmp_module_sync.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.free_appstore.kmp_module_sync.core.getComposeMultiplatformImage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Duration.Companion.milliseconds

/** 启动页停留时长（毫秒）。 */
private const val SPLASH_HOLD_MILLIS = 3_000L

/** 启动图标向上滑出屏幕的动画时长（毫秒）。 */
private const val SPLASH_ICON_EXIT_MILLIS = 600

/** 原页面淡入的动画时长（毫秒）。 */
private const val SPLASH_CONTENT_FADE_MILLIS = 600

/** 启动图标尺寸。 */
private val SplashIconSize = 200.dp

/** 启动页背景色。 */
private val SplashBackgroundColor = Color.White

/**
 * 启动页容器：先展示居中的启动图标，3 秒后图标向上移出屏幕，
 * 同时原页面以透明度 0 -> 1 的动画淡入展示。
 */
@Composable
internal fun SplashHost(
    content: @Composable () -> Unit
) {
    var showSplash by remember { mutableStateOf(true) }
    var showIcon by remember { mutableStateOf(true) }
    val contentAlpha = remember { Animatable(0f) }
    val iconOffsetY = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val density = LocalDensity.current
        // 图标位于屏幕中央，向上移动“半屏高度 + 半个图标高度”即可完全移出屏幕。
        val iconExitDistance = with(density) {
            (maxHeight / 2 + SplashIconSize / 2).toPx()
        }

        LaunchedEffect(Unit) {
            delay(SPLASH_HOLD_MILLIS.milliseconds)
            coroutineScope {
                launch {
                    contentAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SPLASH_CONTENT_FADE_MILLIS,
                            easing = LinearOutSlowInEasing
                        )
                    )
                }
                launch {
                    iconOffsetY.animateTo(
                        targetValue = -iconExitDistance,
                        animationSpec = tween(
                            durationMillis = SPLASH_ICON_EXIT_MILLIS,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
            }
            showIcon = false
            showSplash = false
        }

        if (showSplash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SplashBackgroundColor)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha.value
                }
        ) {
            content()
        }

        if (showIcon) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(getComposeMultiplatformImage()),
                    contentDescription = null,
                    modifier = Modifier
                        .size(SplashIconSize)
                        .graphicsLayer {
                            translationY = iconOffsetY.value
                        }
                )
            }
        }

        if (showSplash) {
            // 启动页展示期间拦截所有触摸事件，避免点击穿透到下层页面。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }
    }
}
