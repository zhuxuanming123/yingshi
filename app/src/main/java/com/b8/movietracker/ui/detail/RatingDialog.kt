package com.b8.movietracker.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import com.b8.movietracker.ui.common.AnimatedStarRating
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * 标记「已看」弹窗（任务2：星级评分 + 填写短评）。
 *
 * @param onConfirm 确认回调，参数为 (评分, 短评)
 * @param onDismiss 取消回调
 */
@Composable
fun RatingDialog(
    onConfirm: (Double?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // 0 = 未评分；5 颗星每颗 2 分，落库仍是 0–10 的 Double
    var rating by remember { mutableStateOf(0) }
    var review by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("标记已看") },
        text = {
            Column {
                Text(
                    text = "我的评分",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(4.dp))
                // 逐颗点亮的星级：点第 N 颗 = 2N 分
                AnimatedStarRating(
                    score = rating,
                    onRate = { rating = it },
                )
                Spacer(Modifier.height(6.dp))

                // 短评
                OutlinedTextField(
                    value = review,
                    onValueChange = { review = it },
                    label = { Text("短评（可选）") },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(rating.takeIf { it > 0 }?.toDouble(), review.takeIf { it.isNotBlank() })
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
