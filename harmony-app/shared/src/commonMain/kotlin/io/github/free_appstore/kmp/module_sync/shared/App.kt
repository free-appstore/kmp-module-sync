package io.github.free_appstore.kmp.module_sync.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.ImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import io.github.free_appstore.kmp.module_sync.shared.resources.SharedRes
import io.github.free_appstore.kmp.module_sync.shared.resources.compose_multiplatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

private const val MAX_ITEM_COUNT = 100
private const val FPS_WINDOW_NANOS = 250_000_000L
private const val OPEN_DURATION_MILLIS = 450
private const val CLOSE_DURATION_MILLIS = 350

private val CollapsedCardHeight = 250.dp
private val ExpandedCardMaxHeight = 600.dp
private val CardSpacing = 16.dp
private val CollapsedCornerRadius = 12.dp
private val ExpandedCornerRadius = 24.dp

/**
 * 模拟画廊列表项数据。
 */
private data class DemoItem(
    val id: Int,
    val title: String,
    val description: String,
    val image: String
)

/**
 * 卡片在根坐标中的位置与尺寸。
 */
private data class CardRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

/**
 * 创建指定索引的模拟数据。
 */
private fun createItem(index: Int) = DemoItem(
    id = index + 1,
    title = listOf(
        "探索未知的世界，发现生活中的美好",
        "自然与城市之间的奇妙旅程",
        "那些值得收藏的美丽瞬间",
        "寻找属于自己的生活方式",
        "在光影之间感受世界的温度"
    )[index % 5],
    description = "这是第 ${index + 1} 个模拟数据。" +
        "我们可以在这里展示更加丰富的内容介绍，" +
        "包括故事背景、详细说明以及其他相关信息。" +
        "通过精心设计的视觉效果，让整个卡片更加具有吸引力。",
    image = "https://cdn.devimg.cn/photo/1000/1500?scene=product&seed=${index + 1}"
)

/**
 * 将帧率格式化为保留一位小数的文本。
 */
private fun formatFps(fps: Double): String {
    val tenths = (fps * 10).roundToInt().coerceAtLeast(0)
    return "${tenths / 10}.${tenths % 10}"
}

/**
 * 将展开进度动画到目标值。
 */
private suspend fun animateProgress(
    progress: Animatable<Float, AnimationVector1D>,
    target: Float,
    durationMillis: Int
) {
    progress.animateTo(
        targetValue = target,
        animationSpec = tween(
            durationMillis = durationMillis,
            easing = FastOutSlowInEasing
        )
    )
}

/**
 * 关闭详情卡片，并在收起动画结束后执行回调。
 */
private fun closeDetail(
    scope: CoroutineScope,
    progress: Animatable<Float, AnimationVector1D>,
    onClosed: () -> Unit
) {
    scope.launch {
        animateProgress(progress, 0f, CLOSE_DURATION_MILLIS)
        onClosed()
    }
}

/**
 * 应用根组件。
 */
@Composable
fun App() {
    CustomTheme {
        GalleryScreen()
    }
}

/**
 * 画廊页面，展示列表与卡片展开详情。
 */
@Composable
private fun GalleryScreen() {
    val scope = rememberCoroutineScope()
    var selectedItem by remember { mutableStateOf<DemoItem?>(null) }
    var selectedPainter by remember { mutableStateOf<Painter?>(null) }
    var startRect by remember { mutableStateOf<CardRect?>(null) }
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(0f) }
    val platformContext = LocalPlatformContext.current
    val imageLoader = remember(platformContext) {
        ImageLoader.Builder(platformContext)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .components {
                add(KtorNetworkFetcherFactory(httpClient))
            }
            .build()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                rootPosition = it.positionInRoot()
            }
    ) {
        val screenHeight = maxHeight
        val expandedWidth = maxWidth - CardSpacing * 2
        val expandedHeight = minOf(
            ExpandedCardMaxHeight,
            screenHeight - CardSpacing * 2
        )
        val density = LocalDensity.current

        val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = systemBarsPadding.plus(PaddingValues(CardSpacing)),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            items(
                count = MAX_ITEM_COUNT,
                key = { it }
            ) { index ->
                val item = remember(index) { createItem(index) }
                val painter = rememberAsyncImagePainter(
                    model = item.image,
                    imageLoader = imageLoader,
                    onError = {
                        error("FUCK: ${it.result.throwable}")
                    },
                    error = painterResource(SharedRes.drawable.compose_multiplatform)
                )
                var cardPosition by remember { mutableStateOf<Offset?>(null) }
                var cardSize by remember { mutableStateOf<IntSize?>(null) }
                val isSelected = selectedItem?.id == item.id

                GalleryCard(
                    item = item,
                    image = painter,
                    cornerRadius = CollapsedCornerRadius,
                    contentProgress = 0f,
                    expanded = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CollapsedCardHeight)
                        .graphicsLayer {
                            alpha = if (isSelected) 0f else 1f
                        }
                        .onGloballyPositioned {
                            cardPosition = it.positionInRoot()
                            cardSize = it.size
                        },
                    onClick = {
                        println("FUCK!!!")
                        val position = cardPosition
                        val size = cardSize
                        if (position != null && size != null) {
                            startRect = CardRect(
                                x = position.x - rootPosition.x,
                                y = position.y - rootPosition.y,
                                width = size.width.toFloat(),
                                height = size.height.toFloat()
                            )
                            selectedItem = item
                            selectedPainter = painter
                            scope.launch {
                                progress.snapTo(0f)
                                animateProgress(progress, 1f, OPEN_DURATION_MILLIS)
                            }
                        }
                    }
                )
            }
        }

        val item = selectedItem
        val painter = selectedPainter
        val rect = startRect
        if (item != null && painter != null && rect != null) {
            val p = progress.value
            val startX = with(density) { rect.x.toDp() }
            val startY = with(density) { rect.y.toDp() }
            val startWidth = with(density) { rect.width.toDp() }
            val startHeight = with(density) { rect.height.toDp() }
            val targetX = CardSpacing
            val targetY = (screenHeight - expandedHeight) / 2
            val x = lerp(startX, targetX, p)
            val y = lerp(startY, targetY, p)
            val width = lerp(startWidth, expandedWidth, p)
            val height = lerp(startHeight, expandedHeight, p)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = p * 0.55f
                    }
                    .background(Color.Black)
                    .clickable(
                        interactionSource = null,
                        indication = null
                    ) {
                        closeDetail(scope, progress) {
                            selectedItem = null
                            selectedPainter = null
                            startRect = null
                        }
                    }
            )

            GalleryCard(
                item = item,
                image = painter,
                cornerRadius = lerp(
                    CollapsedCornerRadius,
                    ExpandedCornerRadius,
                    p
                ),
                contentProgress = p,
                expanded = true,
                modifier = Modifier
                    .offset(x = x, y = y)
                    .size(width = width, height = height),
                onClick = {},
                onClose = {
                    closeDetail(scope, progress) {
                        selectedItem = null
                        selectedPainter = null
                        startRect = null
                    }
                }
            )
        }

        FpsCounter(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(systemBarsPadding.plus(PaddingValues(CardSpacing * 2)))
        )
    }
}

/**
 * 实时计算并显示当前刷新率，每 250 毫秒更新一次。
 */
@Composable
private fun FpsCounter(
    modifier: Modifier = Modifier
) {
    var fpsText by remember { mutableStateOf("0.0") }

    LaunchedEffect(Unit) {
        var frameCount = 0
        var windowStartNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (windowStartNanos == 0L) {
                    windowStartNanos = frameTimeNanos
                }
                frameCount++
                val elapsed = frameTimeNanos - windowStartNanos
                if (elapsed >= FPS_WINDOW_NANOS) {
                    val fps = frameCount * 1_000_000_000.0 / elapsed
                    fpsText = formatFps(fps)
                    frameCount = 0
                    windowStartNanos = frameTimeNanos
                }
            }
        }
    }

    Text(
        text = "$fpsText FPS",
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .background(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(
                horizontal = 10.dp,
                vertical = 6.dp
            )
    )
}

/**
 * 卡片内容，展示图片、标题、描述与操作按钮。
 */
@Composable
private fun GalleryCard(
    item: DemoItem,
    image: Painter,
    cornerRadius: Dp,
    contentProgress: Float,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClose: () -> Unit = {}
) {
    val titleStyle = MaterialTheme.typography.titleMedium
    val contentStyle = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    val titleHeight = with(density) { titleStyle.lineHeight.toDp() }
    val contentLineHeight = with(density) { contentStyle.lineHeight.toDp() }
    val contentHeight = contentLineHeight * 4f
    val visibleContentHeight = lerp(
        contentLineHeight * 2f,
        contentHeight,
        contentProgress
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color.DarkGray)
            .clickable(
                enabled = !expanded,
                onClick = onClick
            )
    ) {
        Image(
            painter = image,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (expanded) 0.4f else 0.6f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0f),
                            Color.Black.copy(alpha = 0.5f),
                            Color.Black.copy(alpha = 0.6f)
                        )
                    )
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(CardSpacing),
            color = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = item.id.toString(),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(
                    horizontal = 10.dp,
                    vertical = 6.dp
                )
            )
        }

        if (expanded) {
            CloseButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(CardSpacing)
                    .graphicsLayer {
                        alpha = contentProgress
                    }
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(CardSpacing),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    style = titleStyle,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(titleHeight)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(visibleContentHeight)
                        .clipToBounds()
                ) {
                    Text(
                        text = item.description,
                        color = Color.White.copy(alpha = 0.8f),
                        style = contentStyle,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .requiredHeight(contentHeight)
                    )
                }
            }

            TextButton(
                onClick = onClick,
                contentPadding = PaddingValues.Zero
            ) {
                Text(
                    text = "查看详情 →",
                    color = Color.White
                )
            }
        }
    }
}

/**
 * 绘制可点击的关闭图标按钮。
 */
@Composable
private fun CloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val strokeWidth = 2.dp.toPx()
            drawLine(
                color = Color.White,
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(size.width, 0f),
                end = Offset(0f, size.height),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
