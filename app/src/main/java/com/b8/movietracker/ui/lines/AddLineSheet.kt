package com.b8.movietracker.ui.lines

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.common.findActivity
import com.b8.movietracker.ui.common.openAppSettings
import com.b8.movietracker.ui.components.PosterImage
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.util.LineShotStore

/**
 * 「添加台词」底部弹窗。
 *
 * 三条路径都通向同一个编辑框：
 *   相册选图 → OCR → 编辑；
 *   拍照    → OCR → 编辑；
 *   手动输入 → 直接编辑。
 * 相机权限被拒绝时不会卡死流程：弹窗提示后可以改用相册/手动输入，功能不阻断。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLineSheet(
    state: AddLineUiState,
    onDismiss: () -> Unit,
    onSelectMovie: (Movie) -> Unit,
    onRecognize: (Uri) -> Unit,
    onManualInput: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }

    // 相册：系统照片选择器，不需要任何存储权限（Android 13+ 的官方推荐姿势）
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let(onRecognize) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        if (success) pendingCameraUri?.let(onRecognize)
    }

    fun launchCamera() {
        val file = LineShotStore.newCameraFile(context)
        val uri = LineShotStore.uri(context, file)
        pendingCameraUri = uri
        takePicture.launch(uri)
    }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera() else showCameraDeniedDialog = true
    }

    val openCamera: () -> Unit = {
        if (context.findActivity() == null) {
            showCameraDeniedDialog = true
        } else {
            cameraPermission.launch(android.Manifest.permission.CAMERA)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = B8Spacing.md)
                .padding(bottom = B8Spacing.lg),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "添加台词",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭")
                }
            }

            MovieSection(
                state = state,
                onSelectMovie = onSelectMovie,
            )

            Spacer(Modifier.height(B8Spacing.md))

            when (state.stage) {
                AddLineUiState.Stage.SOURCE -> SourceOptions(
                    movieReady = state.movieId != null,
                    error = state.error,
                    onPickImage = {
                        pickImage.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onCamera = openCamera,
                    onManual = onManualInput,
                )

                AddLineUiState.Stage.RECOGNIZING -> Recognizing()

                AddLineUiState.Stage.EDITING -> Editing(
                    state = state,
                    onDraftChange = onDraftChange,
                    onBackToSource = onManualInput,
                    onSave = onSave,
                )
            }
        }
    }

    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text("相机不可用") },
            text = {
                Text("相机权限被拒绝。你仍然可以从相册选择截图，或直接手动输入台词，功能不受影响。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        context.openAppSettings()
                    },
                ) { Text("去设置开启") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        onManualInput()
                    },
                ) { Text("手动输入") }
            },
        )
    }
}

/** 关联影片：详情页进入时已确定；台词本页进入时从片单里挑 */
@Composable
private fun MovieSection(
    state: AddLineUiState,
    onSelectMovie: (Movie) -> Unit,
) {
    if (state.movieTitle != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(B8Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PosterImage(
                posterUrl = state.posterUrl,
                contentDescription = null,
                modifier = Modifier
                    .width(36.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(6.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(B8Spacing.sm))
            Column {
                Text("关联影片", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "《${state.movieTitle}》",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        return
    }

    Column {
        Text(
            text = "先选一部影片",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(B8Spacing.xs))

        if (state.candidateMovies.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = "片单里还没有影片。先去收藏想看的电影，或在详情页直接点「添加台词」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(B8Spacing.sm),
                )
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(B8Spacing.xs)) {
                items(state.candidateMovies, key = { it.id }) { movie ->
                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectMovie(movie) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PosterImage(
                            posterUrl = movie.posterUrl,
                            contentDescription = movie.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

/** 来源选择：相册 / 拍照 / 手动输入 */
@Composable
private fun SourceOptions(
    movieReady: Boolean,
    error: String?,
    onPickImage: () -> Unit,
    onCamera: () -> Unit,
    onManual: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(B8Spacing.xs)) {
        Text(
            text = "从截图识别台词",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        SourceRow(
            icon = { Text("🖼") },
            title = "从相册选择截图",
            subtitle = "选一张带台词的影视截图，自动识别文字",
            onClick = onPickImage,
        )
        SourceRow(
            icon = { Text("📷") },
            title = "直接拍照",
            subtitle = "对准屏幕拍下台词画面",
            onClick = onCamera,
        )
        SourceRow(
            icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
            title = "手动输入",
            subtitle = "不识别图片，直接手写台词",
            onClick = onManual,
        )

        if (!movieReady) {
            Text(
                text = "选择影片后才能保存",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SourceRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(B8Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.primary,
                ) { icon() }
            }
            Spacer(Modifier.width(B8Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 识别中：明确的进度反馈，避免用户以为没反应 */
@Composable
private fun Recognizing() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = B8Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(B8Spacing.md))
        Text("正在识别图片中的文字…", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "识别在后台线程进行，不会卡住界面",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 编辑：识别结果可改，保存前必须非空 */
@Composable
private fun Editing(
    state: AddLineUiState,
    onDraftChange: (String) -> Unit,
    onBackToSource: () -> Unit,
    onSave: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "校对台词",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${state.draft.length} 字",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(B8Spacing.xs))

        OutlinedTextField(
            value = state.draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("识别结果会显示在这里，可以直接修改") },
            minLines = 4,
            maxLines = 10,
            shape = RoundedCornerShape(12.dp),
        )

        state.error?.let {
            Spacer(Modifier.height(B8Spacing.xs))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(B8Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(B8Spacing.xs)) {
            OutlinedButton(onClick = onBackToSource, modifier = Modifier.weight(1f)) {
                Text("重新选择")
            }
            Button(
                onClick = onSave,
                enabled = state.canSave,
                modifier = Modifier.weight(1f),
            ) { Text("保存到台词本") }
        }
        if (!state.canSave && state.draft.isBlank()) {
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                "台词不能为空",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}