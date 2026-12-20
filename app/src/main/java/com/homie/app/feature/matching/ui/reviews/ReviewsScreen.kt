package com.homie.app.feature.matching.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Review
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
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
    HomieScaffold(
        title = "Đánh giá & Nhận xét",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        floatingActionButton = {
            if (showFab) {
                HomieGradientButton(
                    text = "Viết đánh giá",
                    onClick = onOpenForm,
                    shape = CircleShape,
                    modifier = Modifier.navigationBarsPadding(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                state.reviews.isEmpty() -> EmptyState(
                    message = "Bạn chưa nhận được đánh giá nào",
                    icon = Icons.Rounded.StarOutline
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "summary") { RatingSummary(state.reviews, state.average) }
                    item(key = "list_header") {
                        Text(
                            text = "Nhận xét (${state.reviews.size})",
                            modifier = Modifier.padding(top = 6.dp),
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
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = formatRating(overall),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StarRow(overall, starSize = 20)
                    Text(
                        text = "${reviews.size} đánh giá",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ReviewCriterion.entries.forEach { criterion ->
                val value = reviews.map { it.review.ratingFor(criterion) }.average()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = criterion.label,
                        modifier = Modifier.width(104.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { (value / 5.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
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
    val rating = item.review.overallRating()
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomieAvatar(
                    name = name,
                    photoUrl = item.author?.avatarUrl?.ifBlank { null },
                    size = 42.dp,
                    isVerified = item.author?.verificationStatus == VerificationStatus.VERIFIED
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    StarRow(rating)
                }
                HomieStatusPill(
                    text = formatRating(rating),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                )
            }
            if (item.review.comment.isNotBlank()) {
                Text(
                    text = item.review.comment,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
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
    val tokens = HomieTheme.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = { Text("Viết đánh giá", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.partners.isEmpty()) {
                    Text(
                        text = "Bạn chưa ghép đôi với ai để đánh giá.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("Đánh giá ai?", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.partners.forEach { user ->
                            HomieFilterChip(
                                label = user.displayName,
                                selected = form.targetUserId == user.uid,
                                onClick = { onSelectTarget(user.uid) }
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
                                            imageVector = if (star <= selected) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "${criterion.label} $star sao",
                                            tint = if (star <= selected) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HomieGlassTextField(
                        value = form.comment,
                        onValueChange = onCommentChange,
                        label = "Nhận xét (tuỳ chọn)",
                        singleLine = false,
                        minLines = 2
                    )
                }
                form.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            HomieGradientButton(
                text = "Gửi",
                onClick = onSubmit,
                enabled = state.partners.isNotEmpty() && form.canSubmit
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

private fun previewItems() = listOf(
    ReviewItem(
        Review(
            id = "1", fromUserId = "demo_trang", targetUserId = DEMO_USER_ID, comment = "Ở chung rất thoải mái.",
            cleanlinessRating = 5, punctualityRating = 4, respectRating = 5, communicationRating = 5, reliabilityRating = 4
        ),
        FakeDataset.users[3]
    ),
    ReviewItem(
        Review(
            id = "2", fromUserId = "demo_huy", targetUserId = DEMO_USER_ID, comment = "Hay báo trước khi có khách.",
            cleanlinessRating = 4, punctualityRating = 4, respectRating = 5, communicationRating = 4, reliabilityRating = 4
        ),
        FakeDataset.users[4]
    )
)

@Preview(name = "Reviews light", showBackground = true)
@Preview(name = "Reviews dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReviewsContentPreview() {
    HomieTheme {
        HomieAuroraBackground {
            ReviewsContent(
                state = ReviewsUiState(isLoading = false, reviews = previewItems(), average = 4.5),
                onBack = {}, onOpenForm = {}, onDismissForm = {}, onSelectTarget = {}, onRate = { _, _ -> },
                onCommentChange = {}, onSubmit = {}, onRetry = {}, onMessageShown = {}
            )
        }
    }
}
