package com.b8.movietracker.ui.detail

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.b8Colors
import com.b8.movietracker.util.GallerySaver
import com.b8.movietracker.util.RatingFormatter
import com.b8.movietracker.util.ShareCardStore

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
    val shareCardState by viewModel.shareCardState.collectAsStateWithLifecycle()
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showRatingDialog by remember { mutableStateOf(false) }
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
                onPlayTrailer = { key -> openTrailer(context, key) },
                onShare = viewModel::generateShareCard,
                onAddLine = onAddLine,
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
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val movie = detail.movie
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
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // 顶部头图：竖版海报不裁切拉伸，而是居中作为「卡片」浮在渐变底色上。
                // 竖版海报（2:3）强行铺满整宽会被裁掉上下大半，露出难看的裁切边；
                // 这里保留完整海报，两侧用主题色渐变过渡，深色模式下也不会突兀。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(B8Size.detailHeroHeight)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PosterImage(
                        posterUrl = movie.posterUrl,
                        contentDescription = "${movie.title} 海报",
                        modifier = Modifier
                            .width(B8Size.detailHeroPosterWidth)
                            .height(B8Size.detailHeroHeight - 40.dp)
                            .then(posterModifier),
                        shape = MaterialTheme.shapes.large,
                    )
                }
                Column(
                    modifier = Modifier.padding(
                        start = B8Spacing.md,
                        end = B8Spacing.md,
                        bottom = B8Spacing.xxl,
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
                    )
                }
            }
            BackButton(
                onBack = onBack,
                modifier = Modifier
                    .padding(B8Spacing.sm)
                    .align(Alignment.TopStart),
            )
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
) {
    val movie = detail.movie
    val extra = b8Colors()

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
                        extra.ratingContainer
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
    ) {
        // 主次操作分明：未加入时「想看」是实心主按钮；加入后降级为描边（表示可取消）。
        // 深色模式下两个实心按钮并排（棕红 + 砖红）会糊成一片，状态也分不清。
        if (isWantToWatch) {
            OutlinedButton(
                onClick = onToggleWantToWatch,
                modifier = Modifier.weight(1f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                ),
            ) {
                Text("✓ 已想看", color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Button(
                onClick = onToggleWantToWatch,
                modifier = Modifier.weight(1f),
            ) {
                Text("+ 想看")
            }
        }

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
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        // 台词本入口：从这里可以把画面截图识别成台词，或直接手动记录
        IconButton(onClick = { onAddLine(movie) }) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "添加台词",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }

    Spacer(Modifier.height(B8Spacing.lg))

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

    if (detail.cast.isNotEmpty()) {
        SectionTitle("演员")
        Spacer(Modifier.height(B8Spacing.sm))
        CastRow(cast = detail.cast)
        Spacer(Modifier.height(B8Spacing.lg))
    }

    if (trailerKey != null) {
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
                    posterWidth = B8Size.similarCardWidth,
                    posterHeight = B8Size.similarCardHeight,
                    modifier = Modifier.width(B8Size.similarCardWidth),
                )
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