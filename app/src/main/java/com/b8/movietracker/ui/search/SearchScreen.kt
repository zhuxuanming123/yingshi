@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.b8.movietracker.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.b8.movietracker.ui.common.ListScrollPerf
import com.b8.movietracker.ui.common.LocalListScrolling
import com.b8.movietracker.ui.common.UiStateView
import com.b8.movietracker.ui.components.MovieListItem
import com.b8.movietracker.ui.components.SearchSkeleton
import com.b8.movietracker.ui.components.sharedPosterModifier
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing

/**
 * 搜索页：搜索框 + 搜索历史 + 搜索结果。
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onMovieClick: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Text(
            text = "搜索",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(
                start = B8Spacing.md,
                end = B8Spacing.md,
                top = B8Spacing.md,
            ),
        )

        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text("搜索影片标题，如：星际") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            // 输入达到上限时给出明确提示（超出部分在 ViewModel 里已被截断）
            supportingText = if (query.length >= SearchViewModel.MAX_QUERY_LENGTH) {
                {
                    Text(
                        "最多 ${SearchViewModel.MAX_QUERY_LENGTH} 个字符，超出部分已自动截断",
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
            singleLine = true,
            shape = MaterialTheme.shapes.large,
        )

        // 搜索历史：最近 10 条，点击即可复用关键词
        if (searchHistory.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = B8Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "搜索历史",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::clearHistory) {
                    Text("清空")
                }
            }
            FlowRow(
                modifier = Modifier.padding(horizontal = B8Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(B8Spacing.xs),
            ) {
                searchHistory.forEach { keyword ->
                    SuggestionChip(
                        onClick = { viewModel.onQueryChange(keyword) },
                        label = { Text(keyword) },
                    )
                }
            }
        }

        UiStateView(
            state = uiState,
            onRetry = viewModel::retry,
            emptyTitle = if (query.isBlank()) "搜点什么吧" else "没有找到相关影片",
            emptyDescription = if (query.isBlank()) {
                "输入片名即可搜索 TMDB 全库"
            } else {
                "换个关键词试试，或检查有没有拼错"
            },
            loading = { SearchSkeleton() },
        ) { movies ->
            val listState = rememberLazyListState()
            val scrolling = ListScrollPerf(listState)
            CompositionLocalProvider(LocalListScrolling provides scrolling) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = B8Spacing.lg),
            ) {
                items(movies, key = { it.id }, contentType = { "movie" }) { movie ->
                    MovieListItem(
                        movie = movie,
                        onClick = { onMovieClick(movie.id) },
                        posterModifier = sharedPosterModifier(
                            sharedTransitionScope, animatedVisibilityScope, movie.id,
                        ),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(
                            start = B8Size.listPosterWidth + B8Spacing.md * 2,
                        ),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
            }
        }
    }
}
