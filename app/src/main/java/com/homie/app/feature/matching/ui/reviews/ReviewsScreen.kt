package com.homie.app.feature.matching.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.Alignment
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Review
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.ReviewItem
import com.homie.app.feature.matching.data.overallRating
import java.util.Locale

@Composable
fun ReviewsScreen(onBack: () -> Unit) {
    val viewModel: ReviewsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReviewsContent(
        state = state,
        onBack = onBack,
        onOpenForm = viewModel::openForm,
        onDismissForm = viewModel::dismissForm,
        onSelectTarget = viewModel::selectTarget,
        onRate = viewModel::rate,
        onCommentChange = viewModel::onCommentChange,
        onSubmit = viewModel::submit,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
fun ReviewsContent(
    state: ReviewsUiState,
    onBack: () -> Unit,
    onOpenForm: () -> Unit,
    onDismissForm: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onRate: (ReviewCriterion, Int) -> Unit,
    onCommentChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    val showFab = !state.isLoading && state.errorMessage == null
    MatchingScaffold(
        title = "Đánh giá & Nhận xét",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = onOpenForm,
                    icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    text = { Text("Viết đánh giá") }
                )
            }
        }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                state.reviews.isEmpty() -> EmptyState(message = "Bạn chưa nhận được đánh giá nào")
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "summary") { RatingSummary(state.reviews, state.average) }
                    item(key = "list_header") {
                        Text(
                            "Nhận xét (${state.reviews.size})",
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(state.reviews, key = { it.review.id }) { ReviewCard(it) }
                }
            }
        }
    }
    state.form?.let { form ->
        WriteReviewDialog(state, form, onSelectTarget, onRate, onCommentChange, onSubmit, onDismissForm)
    }
}

internal fun formatRating(value: Double): String = String.format(Locale.US, "%.1f", value)

private fun Review.ratingFor(criterion: ReviewCriterion): Int = when (criterion) {
    ReviewCriterion.CLEANLINESS -> cleanlinessRating
    ReviewCriterion.PUNCTUALITY -> punctualityRating
    ReviewCriterion.RESPECT -> respectRating
    ReviewCriterion.COMMUNICATION -> communicationRating
    ReviewCriterion.RELIABILITY -> reliabilityRating
}

/** Overall score first, then one bar per criterion, so strengths and weak spots read at a glance. */
@Composable
private fun RatingSummary(reviews: List<ReviewItem>, average: Double?) {
    if (reviews.isEmpty()) return
    val overall = average ?: reviews.map { it.review.overallRating() }.average()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(formatRating(overall), style = MaterialTheme.typography.displaySmall)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StarRow(overall, starSize = 20)
                    Text(
                        "${reviews.size} đánh giá",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ReviewCriterion.entries.forEach { criterion ->
                val value = reviews.map { it.review.ratingFor(criterion) }.average()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(criterion.label, modifier = Modifier.width(104.dp), style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(
                        progress = { (value / 5.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(formatRating(value), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(item: ReviewItem) {
    val name = item.author?.displayName ?: "Ẩn danh"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UserAvatar(name, size = 40)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    StarRow(item.review.overallRating())
                }
                Text(formatRating(item.review.overallRating()), style = MaterialTheme.typography.titleMedium)
            }
            if (item.review.comment.isNotBlank()) Text(item.review.comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WriteReviewDialog(
    state: ReviewsUiState,
    form: WriteReviewForm,
    onSelectTarget: (String) -> Unit,
    onRate: (ReviewCriterion, Int) -> Unit,
    onCommentChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Viết đánh giá") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.partners.isEmpty()) {
                    Text("Bạn chưa ghép đôi với ai để đánh giá.")
                } else {
                    Text("Đánh giá ai?", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.partners.forEach { user ->
                            FilterChip(
                                selected = form.targetUserId == user.uid,
                                onClick = { onSelectTarget(user.uid) },
                                label = { Text(user.displayName) }
                            )
                        }
                    }
                    ReviewCriterion.entries.forEach { criterion ->
                        Column {
                            Text(criterion.label, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                val selected = form.ratings[criterion] ?: 0
                                (1..5).forEach { star ->
                                    IconButton(
                                        onClick = { onRate(criterion, star) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (star <= selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "${criterion.label} $star sao"
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(form.comment, onCommentChange, label = { Text("Nhận xét (tuỳ chọn)") })
                }
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { Button(onClick = onSubmit, enabled = state.partners.isNotEmpty() && form.canSubmit) { Text("Gửi") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

private fun previewItems() = listOf(
    ReviewItem(
        Review(id = "1", fromUserId = "demo_trang", targetUserId = DEMO_USER_ID, comment = "Ở chung rất thoải mái.",
            cleanlinessRating = 5, punctualityRating = 4, respectRating = 5, communicationRating = 5, reliabilityRating = 4),
        FakeDataset.users[3]
    ),
    ReviewItem(
        Review(id = "2", fromUserId = "demo_huy", targetUserId = DEMO_USER_ID, comment = "Hay báo trước khi có khách.",
            cleanlinessRating = 4, punctualityRating = 4, respectRating = 5, communicationRating = 4, reliabilityRating = 4),
        FakeDataset.users[4]
    )
)

@Preview(name = "Reviews light", showBackground = true)
@Preview(name = "Reviews dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReviewsContentPreview() {
    HomieTheme {
        Surface {
            ReviewsContent(
                state = ReviewsUiState(isLoading = false, reviews = previewItems(), average = 4.5),
                onBack = {}, onOpenForm = {}, onDismissForm = {}, onSelectTarget = {}, onRate = { _, _ -> },
                onCommentChange = {}, onSubmit = {}, onRetry = {}, onMessageShown = {}
            )
        }
    }
}
