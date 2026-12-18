package com.b8.movietracker.ui.detail

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.b8.movietracker.ui.common.HeartFavoriteButton
import com.b8.movietracker.ui.common.sectionEntrance
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.b8.movietracker.domain.model.CastMember
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.model.MovieDetail
import com.b8.movietracker.domain.model.runtimeLabel
import com.b8.movietracker.ui.common.PermissionSettingsDialog
import com.b8.movietracker.ui.common.UiState
import com.b8.movietracker.ui.common.UiStateView
import com.b8.movietracker.ui.common.WindowWidth
import com.b8.movietracker.ui.common.findActivity
import com.b8.movietracker.ui.common.openAppSettings
import com.b8.movietracker.ui.common.rememberWindowWidth
import com.b8.movietracker.ui.components.DetailSkeleton
import com.b8.movietracker.ui.components.MoviePosterCard
import com.b8.movietracker.ui.components.PosterImage
import com.b8.movietracker.ui.components.sharedPosterModifier
import com.b8.movietracker.ui.player.StickyTrailerPlayer
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.PosterPalette
import com.b8.movietracker.ui.theme.b8Colors
import com.b8.movietracker.ui.trailer.TrailerPlayerDialog
import com.b8.movietracker.util.GallerySaver
import com.b8.movietracker.util.RatingFormatter
import com.b8.movietracker.util.ShareCardStore
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onMovieClick: (Long) -> Unit = {},
    onAddLine: (Movie) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isWantToWatch by viewModel.isWantToWatch.collectAsStateWithLifecycle()
    val isWatched by viewModel.isWatched.collectAsStateWithLifecycle()
    val trailerKey by viewModel.trailerKey.collectAsStateWithLifecycle()
    val palette by viewModel.palette.collectAsStateWithLifecycle()
    val shareCardState by viewModel.shareCardState.collectAsStateWithLifecycle()
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showRatingDialog by remember { mutableStateOf(false) }
    // App 内预告片播放器：非空时展示全屏播放器，不再跳转 YouTube
    var playingTrailer by remember { mutableStateOf<String?>(null) }
    // 存储权限被永久拒绝（视频/图片保存失败）时的引导弹窗（边界场景任务 2）
    var showStorageDeniedDialog by remember { mutableStateOf(false) }

    // 一次性提示（保存成功/失败/权限被拒）统一走 Toast
    LaunchedEffect(userMessage) {
        userMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    // 保存到相册：Android 10 以下才需要存储权限，被拒绝时只提示，不阻断分享
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        when {
            granted -> viewModel.saveShareCard()
            // 还能再次弹系统对话框：提示一次即可，用户可再点保存重试
            canRequestStoragePermissionAgain(context) -> viewModel.notifyStoragePermissionDenied()
            // 系统已不再弹窗（永久拒绝）：引导去系统设置，同时说明「分享到其他应用」不受影响
            else -> showStorageDeniedDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        UiStateView(
            state = uiState,
            onRetry = viewModel::loadDetail,
            loading = { DetailSkeleton() },
        ) { detail ->
            DetailContent(
                detail = detail,
                isWantToWatch = isWantToWatch,
                isWatched = isWatched,
                trailerKey = trailerKey,
                onBack = onBack,
                onMovieClick = onMovieClick,
                onToggleWantToWatch = viewModel::toggleWantToWatch,
                onMarkWatched = { showRatingDialog = true },
                onPlayTrailer = { key ->
                    android.util.Log.d("B8Player", "open inline trailer " + key)
                    playingTrailer = key
                },
                onShare = viewModel::generateShareCard,
                onAddLine = onAddLine,
                palette = palette,
                playingTrailer = playingTrailer,
                onCloseTrailer = { playingTrailer = null },
                onOpenTrailerExternal = { key -> openTrailer(context, key) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }

        ShareCardOverlay(
            state = shareCardState,
            onDismiss = viewModel::dismissShareCard,
            onRetry = viewModel::generateShareCard,
            onShare = {
                val ready = shareCardState as? ShareCardState.Ready
                val movie = (uiState as? UiState.Success)?.data?.movie
                if (ready != null && movie != null) launchShareSheet(context, movie, ready)
            },
            onSave = {
                val needsPermission = GallerySaver.needsLegacyStoragePermission() &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsPermission) {
                    storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    viewModel.saveShareCard()
                }
            },
        )
    }

    if (showRatingDialog) {
        RatingDialog(
            onDismiss = { showRatingDialog = false },
            onConfirm = { rating, review ->
                showRatingDialog = false
                viewModel.markWatched(rating, review)
            },
        )
    }

    if (showStorageDeniedDialog) {
        PermissionSettingsDialog(
            title = "存储权限已被拒绝",
            message = "保存分享图到相册需要存储权限。你仍可「分享到其他应用」，若需保存请到系统设置中开启该权限。",
            onDismiss = { showStorageDeniedDialog = false },
            onOpenSettings = {
                context.openAppSettings()
                showStorageDeniedDialog = false
            },
        )
    }
}

/** 存储权限是否仍可再次弹系统对话框（false = 永久拒绝） */
private fun canRequestStoragePermissionAgain(context: Context): Boolean {
    val activity = context.findActivity() ?: return false
    return androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
        activity,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    )
}

/**
 * 详情主体。
 *
 * 响应式：
 *   - 竖屏（Compact）：海报在上、信息在下，整页纵向滚动；
 *   - 横屏/平板（Medium 及以上）：左侧固定海报、右侧信息独立滚动，
 *     避免横屏时海报占满整屏高度、简介被挤到屏幕外。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DetailContent(
    detail: MovieDetail,
    isWantToWatch: Boolean,
    isWatched: Boolean,
    trailerKey: String?,
    onBack: () -> Unit,
    onMovieClick: (Long) -> Unit,
    onToggleWantToWatch: () -> Unit,
    onMarkWatched: () -> Unit,
    onPlayTrailer: (String) -> Unit,
    onShare: () -> Unit,
    onAddLine: (Movie) -> Unit = {},
    palette: PosterPalette? = null,
    playingTrailer: String? = null,
    onCloseTrailer: () -> Unit = {},
    onOpenTrailerExternal: (String) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val movie = detail.movie
    val context = LocalContext.current
    val windowWidth = rememberWindowWidth()
    val isWide = windowWidth != WindowWidth.COMPACT
    val posterModifier = sharedPosterModifier(
        sharedTransitionScope, animatedVisibilityScope, movie.id,
    )

    if (isWide) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(B8Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(B8Spacing.lg),
            ) {
                Box(
                    modifier = Modifier
                        .width(B8Size.detailPosterWidthLarge)
                        .height(B8Size.detailPosterHeightLarge),
                ) {
                    PosterImage(
                        posterUrl = movie.posterUrl,
                        contentDescription = "${movie.title} 海报",
                        modifier = Modifier
                            .fillMaxSize()
                            .then(posterModifier),
                        shape = MaterialTheme.shapes.large,
                    )
                    if (trailerKey != null) {
                        PlayCoverButton(
                            onClick = { onPlayTrailer(trailerKey) },
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(max = B8Size.detailPosterHeightLarge + 160.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    DetailBody(
                        detail = detail,
                        isWantToWatch = isWantToWatch,
                        isWatched = isWatched,
                        trailerKey = trailerKey,
                        onMovieClick = onMovieClick,
                        onToggleWantToWatch = onToggleWantToWatch,
                        onMarkWatched = onMarkWatched,
                        onPlayTrailer = onPlayTrailer,
                        onShare = onShare,
                        onAddLine = onAddLine,
                    )
                }
            }
            BackButton(
                onBack = onBack,
                modifier = Modifier
                    .padding(B8Spacing.sm)
                    .align(Alignment.TopStart),
            )
            // 宽屏（平板/横屏）沿用对话框播放器：页面本身已是横向多栏，不做吸顶
            if (playingTrailer != null) {
                TrailerPlayerDialog(
                    videoKey = playingTrailer,
                    title = movie.title,
                    onDismiss = onCloseTrailer,
                    onOpenExternal = { onOpenTrailerExternal(playingTrailer) },
                )
            }
        }
    } else {
        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        val statusBarTop = WindowInsets.statusBars.getTop(density)
        val navBarBottom = WindowInsets.navigationBars.getBottom(density)
        val expandedPx = with(density) { B8Size.detailHeroHeight.toPx() }
        val collapsedPx = with(density) { 72.dp.toPx() }
        // 让折叠在滚动到「头部高度差 60%」时就收完，避免半折叠状态长时间停留
        val collapseRange = ((expandedPx - collapsedPx) * 0.6f).coerceAtLeast(1f)
        val animationsEnabled = !rememberLowPerformanceDevice()
        // 折叠进度直接由滚动位置推导：不额外起动画协程，滚动与动画共用同一条时间线
        val progress = if (animationsEnabled) {
            (scrollState.value / collapseRange).coerceIn(0f, 1f)
        } else {
            0f
        }
        val rating = detail.movie.voteAverage
        // 预告片播放器：同一块 WebView 在「页内 / 吸顶紧凑 / 全屏」间复用。
        // 页内形态占住头图位置，滚动折叠时容器高度收缩，WebView 等比缩成紧凑条；
        // 全屏时容器铺满屏幕，WebView 始终是同一个实例，播放不中断。
        var playerFullscreen by remember { mutableStateOf(false) }
        val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
        val playerInlineHeight = (screenWidthDp - B8Spacing.md * 2) * 9f / 16f
        val playerInlinePx = with(density) { playerInlineHeight.toPx() }
        // 播放中固定为 16:9 全宽：上下滚动不再折叠/缩放播放器，避免画面变小变形
        val headerHeight = if (playingTrailer != null) {
            playerInlineHeight
        } else {
            with(density) {
                (expandedPx + (collapsedPx - expandedPx) * progress).toDp()
            }
        }
        val statusBarDp = with(density) { statusBarTop.toDp() }
        val compact = !playerFullscreen && headerHeight < 120.dp

        // 全屏：横屏 + 隐藏状态栏/导航栏；退出时恢复
        DisposableEffect(playerFullscreen) {
            val activity = context.findActivity()
            val window = activity?.window
            if (playerFullscreen && activity != null && window != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                if (activity != null) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            onDispose {
                if (window != null) {
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
                if (activity != null) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            // 沉浸式底色：只在头部下方挂一层很淡的取色，越往下越透明。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight + 120.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to (palette?.secondary ?: Color.Transparent).copy(alpha = 0.10f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
            Column(modifier = Modifier.fillMaxSize()) {
                // 头图位：只给「未播放」用；播放时播放器直接作为滚动内容的第一项
                if (playingTrailer == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(headerHeight)
                            // 滚动后顶栏要有实底，正文才不会从标题下面透出来
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = progress))
                            .clipToBounds(),
                    ) {
                        DetailHeader(
                            movie = movie,
                            trailerKey = trailerKey,
                            ratingLabel = if (rating > 0f) {
                                String.format(java.util.Locale.US, "★ %.1f", rating)
                            } else {
                                "暂无评分"
                            },
                            progress = progress,
                            posterModifier = posterModifier,
                            onPlayTrailer = onPlayTrailer,
                            modifier = Modifier.fillMaxSize(),
                            palette = palette,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                ) {
                    if (playingTrailer != null) {
                        StickyTrailerPlayer(
                            videoKey = playingTrailer,
                            title = movie.title,
                            fullscreen = false,
                            compact = false,
                            onToggleFullscreen = { playerFullscreen = true },
                            onClose = onCloseTrailer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = statusBarDp)
                                .padding(horizontal = B8Spacing.md)
                                .height(playerInlineHeight),
                        )
                    }
                    Column(
                        modifier = Modifier.padding(
                            start = B8Spacing.md,
                            end = B8Spacing.md,
                            // 给底部悬浮操作栏留空间，最后一段内容不会被压住
                            bottom = B8Spacing.xxl + 88.dp,
                        ),
                    ) {
                        DetailBody(
                            detail = detail,
                            isWantToWatch = isWantToWatch,
                            isWatched = isWatched,
                            trailerKey = trailerKey,
                            onMovieClick = onMovieClick,
                            onToggleWantToWatch = onToggleWantToWatch,
                            onMarkWatched = onMarkWatched,
                            onPlayTrailer = onPlayTrailer,
                            onShare = onShare,
                            onAddLine = onAddLine,
                            headerProgress = if (playingTrailer != null) 0f else progress,
                            palette = palette,
                            showActions = false,
                            showTrailerButton = playingTrailer == null,
                        )
                    }
                }
            }
            // 状态栏区域：展开时直接用海报暗色（沉浸），折叠后过渡到顶栏实底，避免出现白条
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarDp)
                    .background(
                        lerp(
                            palette?.backdropBottom ?: MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface,
                            progress,
                        ),
                    ),
            )
            // 底部悬浮毛玻璃操作栏：半透明取色底 + 细描边 + 阴影，压在内容之上
            DetailActionsBar(
                isWantToWatch = isWantToWatch,
                isWatched = isWatched,
                onToggleWantToWatch = onToggleWantToWatch,
                onMarkWatched = onMarkWatched,
                onShare = onShare,
                onAddLine = { onAddLine(movie) },
                palette = palette,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = B8Spacing.md)
                    .padding(bottom = with(density) { navBarBottom.toDp() } + B8Spacing.sm),
            )
            BackButton(
                onBack = onBack,
                modifier = Modifier
                    .padding(B8Spacing.sm)
                    .align(Alignment.TopStart),
            )

            // 全屏播放器：单独一层铺满屏幕（全屏是独立实例，退出全屏会回到页内重新起播）
            if (playerFullscreen && playingTrailer != null) {
                StickyTrailerPlayer(
                    videoKey = playingTrailer,
                    title = movie.title,
                    fullscreen = true,
                    compact = false,
                    onToggleFullscreen = { playerFullscreen = false },
                    onClose = {
                        playerFullscreen = false
                        onCloseTrailer()
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun DetailBody(
    detail: MovieDetail,
    isWantToWatch: Boolean,
    isWatched: Boolean,
    trailerKey: String?,
    onMovieClick: (Long) -> Unit,
    onToggleWantToWatch: () -> Unit,
    onMarkWatched: () -> Unit,
    onPlayTrailer: (String) -> Unit,
    onShare: () -> Unit,
    onAddLine: (Movie) -> Unit,
    headerProgress: Float = 0f,
    palette: PosterPalette? = null,
    showActions: Boolean = true,
    showTrailerButton: Boolean = true,
) {
    val movie = detail.movie
    val extra = b8Colors()

    Column(
        modifier = Modifier.graphicsLayer {
            // 头部信息随折叠淡出并轻微上移/缩放，收起后由顶部小标题接管
            alpha = (1f - headerProgress * 2f).coerceIn(0f, 1f)
            translationY = -headerProgress * 12.dp.toPx()
            val s = 1f - headerProgress * 0.04f
            scaleX = s
            scaleY = s
            transformOrigin = TransformOrigin(0f, 0f)
        },
    ) {
        Text(
            text = movie.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        // 宣传语：可选的「一句话卖点」，用斜体弱化，避免和标题抢视线
        detail.tagline?.let { tagline ->
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                text = tagline,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(B8Spacing.sm))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(
                        if (RatingFormatter.hasRating(movie.voteAverage)) {
                            palette?.secondary?.copy(alpha = 0.18f) ?: extra.ratingContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    .padding(horizontal = B8Spacing.xs, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (RatingFormatter.hasRating(movie.voteAverage)) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = extra.rating,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = RatingFormatter.score(movie.voteAverage),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (RatingFormatter.hasRating(movie.voteAverage)) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            movie.releaseDate?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "上映 $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            movie.userRating?.let {
                Text(
                    text = "我的评分 ${String.format("%.1f", it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.userRating,
                )
            }
        }

        // 基本信息：片长 · 类型 · 导演，一行扫完，不占太多版面
        val infoLine = buildList {
            detail.runtimeLabel()?.let(::add)
            detail.genres.takeIf { it.isNotEmpty() }?.joinToString(" / ")?.let(::add)
            detail.director?.let { add("导演 $it") }
        }.joinToString("  ·  ")
        if (infoLine.isNotBlank()) {
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                text = infoLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(B8Spacing.md))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(B8Spacing.md))

        // 窄屏把操作放进底部悬浮毛玻璃栏，正文里不再重复画一遍
        if (showActions) Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            // 主次操作分明：未加入时「想看」是实心主按钮；加入后降级为描边（表示可取消）。
            // 强调色跟随海报取色，没有取色结果时回退主题色。
            val accent = palette?.primary ?: MaterialTheme.colorScheme.primary
            val accentContent = palette?.onPrimary ?: MaterialTheme.colorScheme.onPrimary
            WantToWatchControl(
                isWantToWatch = isWantToWatch,
                onToggle = onToggleWantToWatch,
                tint = accent,
                modifier = Modifier.weight(1f),
            )

            if (isWatched) {
                OutlinedButton(
                    onClick = onMarkWatched,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, b8Colors().success.copy(alpha = 0.6f)),
                ) {
                    Text("✓ 已看", color = b8Colors().success)
                }
            } else {
                FilledTonalButton(
                    onClick = onMarkWatched,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("标记已看")
                }
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "生成分享卡片",
                    tint = accent,
                )
            }
            // 台词本入口：从这里可以把画面截图识别成台词，或直接手动记录
            IconButton(onClick = { onAddLine(movie) }) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "添加台词",
                    tint = accent,
                )
            }
        }

    }

    Spacer(Modifier.height(B8Spacing.lg))

    Column(modifier = Modifier.fillMaxWidth().sectionEntrance(0)) {
        movie.overview?.takeIf { it.isNotBlank() }?.let { overview ->
            Text(
                text = "剧情简介",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                text = overview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(B8Spacing.lg))
        }
    }

    Column(modifier = Modifier.fillMaxWidth().sectionEntrance(1)) {
        if (detail.cast.isNotEmpty()) {
            SectionTitle("演员")
            Spacer(Modifier.height(B8Spacing.sm))
            CastRow(cast = detail.cast)
            Spacer(Modifier.height(B8Spacing.lg))
        }
    }

    Column(modifier = Modifier.fillMaxWidth().sectionEntrance(2)) {
        if (!showTrailerButton) {
            // 播放器已经在页内，这个入口不再重复出现
        } else if (trailerKey != null) {
            FilledTonalButton(
                onClick = { onPlayTrailer(trailerKey) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(B8Spacing.xs))
                Text("观看官方预告片")
            }
        } else {
            TextButton(onClick = {}, enabled = false) {
                Text("暂无预告片")
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().sectionEntrance(3)) {
        if (detail.similar.isNotEmpty()) {
            Spacer(Modifier.height(B8Spacing.lg))
            SectionTitle("相似推荐")
            Spacer(Modifier.height(B8Spacing.sm))
            // 横向列表：负 padding 让首尾卡片与正文左对齐、又能在边缘自然滑出
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
                contentPadding = PaddingValues(end = B8Spacing.md),
            ) {
                items(detail.similar, key = { it.id }) { similarMovie ->
                    MoviePosterCard(
                        movie = similarMovie,
                        onClick = { onMovieClick(similarMovie.id) },
                        posterHeight = B8Size.similarCardHeight,
                        modifier = Modifier.width(B8Size.similarCardWidth),
                    )
                }
            }
        }
    }

}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** 演员横滑列表：圆形头像 + 姓名 + 饰演角色 */
@Composable
private fun CastRow(cast: List<CastMember>) {
    val extra = b8Colors()
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.md),
        contentPadding = PaddingValues(end = B8Spacing.md),
    ) {
        items(cast, key = { it.id }) { member ->
            Column(
                modifier = Modifier.width(88.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(extra.posterPlaceholder),
                    contentAlignment = Alignment.Center,
                ) {
                    if (member.profileUrl.isNullOrBlank()) {
                        // 无头像时用姓名首字兜底，比灰色空圈更易辨认
                        Text(
                            text = member.name.take(1),
                            style = MaterialTheme.typography.titleLarge,
                            color = extra.posterPlaceholderContent,
                        )
                    } else {
                        AsyncImage(
                            model = member.profileUrl,
                            contentDescription = member.name,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                Spacer(Modifier.height(B8Spacing.xxs))
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    // 固定两行高度，让「饰演角色」行在横滑列表里对齐
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                member.character?.let { character ->
                    Text(
                        text = character,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onBack,
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shape = CircleShape,
            ),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "返回",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}



private fun openTrailer(context: Context, key: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$key"))
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

/**
 * 系统分享面板：用 FileProvider 暴露缓存里的卡片 URI。
 * 不申请存储权限——接收方只读一次流，Android 10+ 走分区存储完全够用。
 */
private fun launchShareSheet(context: Context, movie: Movie, ready: ShareCardState.Ready) {
    val uri = ShareCardStore.uri(context, ready.file)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "《${movie.title}》⭐ ${RatingFormatter.score(movie.voteAverage)} —— 来自 B8 影视追踪",
        )
        clipData = ClipData.newRawUri("share_card", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(shareIntent, "分享影片卡片")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
/** 海报中心的圆形播放按钮覆盖层（App 内预告片入口）。 */
@Composable
private fun PlayCoverButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "播放预告片",
            tint = Color.White,
            modifier = Modifier.size(32.dp),
        )
    }
}

/**
 * 底部悬浮操作栏（毛玻璃）。
 *
 * 做法：半透明取色底 [PosterPalette.scrim] + 1dp 高光描边 + 12dp 阴影，
 * 压在详情内容之上，滚动时内容从栏底透出来，形成「磨砂玻璃浮层」的观感。
 * （Compose 没有真正的背景模糊 API，真正的 backdrop blur 要 API 31+ 的 RenderEffect，
 *  这里用半透明 + 描边 + 阴影近似，性能开销也远小于逐帧模糊。）
 */
@Composable
private fun DetailActionsBar(
    isWantToWatch: Boolean,
    isWatched: Boolean,
    onToggleWantToWatch: () -> Unit,
    onMarkWatched: () -> Unit,
    onShare: () -> Unit,
    onAddLine: () -> Unit,
    palette: PosterPalette?,
    modifier: Modifier = Modifier,
) {
    val accent = palette?.primary ?: MaterialTheme.colorScheme.primary
    val accentContent = palette?.onPrimary ?: MaterialTheme.colorScheme.onPrimary
    val glass = (palette?.scrim ?: MaterialTheme.colorScheme.surface).copy(alpha = 0.84f)
    // 玻璃底偏暗时，描边/文字改用浅色，保证在深色磨砂底上依然可读
    val onGlass = if (glass.luminance() < 0.5f) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = glass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = B8Spacing.sm, vertical = B8Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.xs),
        ) {
            WantToWatchControl(
                isWantToWatch = isWantToWatch,
                onToggle = onToggleWantToWatch,
                tint = accent,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onMarkWatched,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                border = BorderStroke(
                    1.dp,
                    if (isWatched) b8Colors().success.copy(alpha = 0.6f) else onGlass.copy(alpha = 0.45f),
                ),
                contentPadding = PaddingValues(horizontal = B8Spacing.md),
            ) {
                Text(
                    text = if (isWatched) "✓ 已看" else "标记已看",
                    color = if (isWatched) b8Colors().success else onGlass,
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "生成分享卡片", tint = accent)
            }
            IconButton(onClick = onAddLine) {
                Icon(Icons.Filled.Edit, contentDescription = "添加台词", tint = accent)
            }
        }
    }
}

/**
 * 想看/已想看：心形图标点按时弹跳，收藏成功的一瞬间爆出粒子。
 *
 * 文字跟着状态切换，但点击数、无障碍语义都在图标上，阅读器不会念两遍。
 */
@Composable
private fun WantToWatchControl(
    isWantToWatch: Boolean,
    onToggle: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeartFavoriteButton(
            liked = isWantToWatch,
            onToggle = onToggle,
            tint = tint,
        )
        Text(
            text = if (isWantToWatch) "已想看" else "想看",
            style = MaterialTheme.typography.labelLarge,
            color = if (isWantToWatch) tint else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
