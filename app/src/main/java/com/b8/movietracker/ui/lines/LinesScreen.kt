package com.b8.movietracker.ui.lines

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.b8.movietracker.domain.model.LineMemo
import com.b8.movietracker.ui.common.EmptyView
import com.b8.movietracker.ui.components.PosterImage
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.util.GallerySaver
import com.b8.movietracker.util.LineCardGenerator
import com.b8.movietracker.util.ShareCardStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 我的台词本（独立页面）。
 *
 * 入口：
 * - 首页底部导航「台词本」Tab 之外的独立路由：这里从详情页「添加台词」或「我的片单」进入都可；
 * - 通过路由参数定位到某部影片时，会自动打开「添加台词」弹窗并预填影片。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LinesScreen(
    initialAddMovieId: Long = -1L,
    initialAddTitle: String = "",
    initialAddPoster: String? = null,
    viewModel: LinesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lines by viewModel.lines.collectAsStateWithLifecycle()
    val options by viewModel.movieOptions.collectAsStateWithLifecycle()
    val total by viewModel.totalCount.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedMovie by viewModel.selectedMovie.collectAsStateWithLifecycle()
    val addState by viewModel.addState.collectAsStateWithLifecycle()

    // 从详情页带参数进来：直接把影片预填进添加流程
    LaunchedEffect(initialAddMovieId, initialAddTitle) {
        if (initialAddMovieId > 0 && initialAddTitle.isNotBlank()) {
            viewModel.openAddFor(initialAddMovieId, initialAddTitle, initialAddPoster)
        }
    }

    var previewLine by remember { mutableStateOf<LineMemo?>(null) }
    var pendingDelete by remember { mutableStateOf<LineMemo?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("我的台词本", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (total == 0) "记录打动你的那句台词" else "共 $total 条台词",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("添加台词") },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 搜索
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = B8Spacing.md),
                placeholder = { Text("搜索台词或片名") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )

            // 影片筛选
            if (options.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(B8Spacing.xs),
                ) {
                    item {
                        FilterChip(
                            selected = selectedMovie == null,
                            onClick = { viewModel.setMovieFilter(null) },
                            label = { Text("全部") },
                        )
                    }
                    items(options, key = { it.movieId }) { option ->
                        FilterChip(
                            selected = selectedMovie == option.movieId,
                            onClick = { viewModel.setMovieFilter(option.movieId) },
                            label = { Text("${option.title} · ${option.count}") },
                        )
                    }
                }
            }

            when {
                total == 0 -> EmptyView(
                    title = "台词本还是空的",
                    description = "在影视截图里看到打动人心的台词？截个图，让文字识别帮你记下来。",
                    actionLabel = "添加第一条台词",
                    onAction = viewModel::openAdd,
                )

                lines.isEmpty() -> EmptyView(
                    title = "没有匹配的台词",
                    description = "换个关键词，或切到「全部」看看。",
                    actionLabel = "清空筛选",
                    onAction = {
                        viewModel.setQuery("")
                        viewModel.setMovieFilter(null)
                    },
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = B8Spacing.md,
                        end = B8Spacing.md,
                        top = B8Spacing.xs,
                        bottom = 96.dp, // 给 FAB 留出空间
                    ),
                    verticalArrangement = Arrangement.spacedBy(B8Spacing.sm),
                ) {
                    items(lines, key = { it.id }) { line ->
                        LineCard(
                            line = line,
                            onClick = { previewLine = line },
                            onDelete = { pendingDelete = line },
                        )
                    }
                }
            }
        }
    }

    // 删除确认
    pendingDelete?.let { line ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条台词？") },
            text = { Text("「${line.content.take(24)}${if (line.content.length > 24) "…" else ""}」删除后不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(line.id)
                        pendingDelete = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }

    // 台词海报预览
    previewLine?.let { line ->
        LinePosterDialog(line = line, onDismiss = { previewLine = null })
    }

    // 添加台词弹窗
    if (addState.visible) {
        AddLineSheet(
            state = addState,
            onDismiss = viewModel::dismissAdd,
            onSelectMovie = viewModel::selectMovie,
            onRecognize = viewModel::recognizeImage,
            onManualInput = viewModel::startManualInput,
            onDraftChange = viewModel::updateDraft,
            onSave = viewModel::save,
        )
    }
}

/** 单条台词卡片：左侧海报缩略图 + 右侧台词与片名 */
@Composable
private fun LineCard(
    line: LineMemo,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(modifier = Modifier.padding(B8Spacing.sm)) {
            PosterImage(
                posterUrl = line.posterUrl,
                contentDescription = line.movieTitle,
                modifier = Modifier
                    .width(56.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(B8Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "“${line.content}”",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(B8Spacing.xxs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "《${line.movieTitle}》",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(B8Spacing.xs))
                    Text(
                        text = formatDate(line.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 海报预览弹窗：生成位图 → 保存到相册 / 系统分享 */
@Composable
private fun LinePosterDialog(line: LineMemo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(line.id) {
        runCatching {
            withContext(Dispatchers.Default) {
                LineCardGenerator.generate(context, line.content, line.movieTitle, line.posterUrl)
            }
        }.onSuccess { bitmap = it }.onFailure { failed = true }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("台词海报") },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    failed -> Text("海报生成失败，请稍后重试")
                    bitmap == null -> CircularProgressIndicator()
                    else -> androidx.compose.foundation.Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "台词海报预览",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = bitmap != null,
                onClick = {
                    val image = bitmap ?: return@Button
                    scope.launch {
                        val ok = GallerySaver.save(
                            context,
                            image,
                            "b8_line_${System.currentTimeMillis()}.png",
                        )
                        Toast.makeText(
                            context,
                            if (ok) "已保存到相册" else "保存失败，请检查存储权限",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            ) { Text("保存到相册") }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = bitmap != null,
                    onClick = { bitmap?.let { shareBitmap(context, it, scope) } },
                ) { Text("分享") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
    )
}

private fun shareBitmap(
    context: android.content.Context,
    bitmap: android.graphics.Bitmap,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    scope.launch {
        runCatching {
            val file = ShareCardStore.newCacheFile(context, System.currentTimeMillis())
            ShareCardStore.write(bitmap, file)
            val uri = ShareCardStore.uri(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享台词海报"))
        }.onFailure {
            Toast.makeText(context, "分享失败：${it.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(Date(timestamp))