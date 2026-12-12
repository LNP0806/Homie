package com.homie.app.feature.matching.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.navigation.HomieRoutes

@Composable
fun MatchExplorerScreen(onNavigate: (String) -> Unit) {
    val viewModel: MatchExplorerViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MatchExplorerContent(
        state = state,
        onLike = viewModel::like,
        onPass = viewModel::pass,
        onSuperLike = viewModel::superLike,
        onUndo = viewModel::undo,
        onRetry = viewModel::retry,
        onDismissMatch = viewModel::dismissMatch,
        onOpenChat = { conversationId ->
            viewModel.dismissMatch()
            onNavigate(HomieRoutes.chat(conversationId))
        },
        onMessageShown = viewModel::onMessageShown,
        onNavigate = onNavigate
    )
}

@Composable
fun MatchExplorerContent(
    state: MatchExplorerUiState,
    onLike: () -> Unit,
    onPass: () -> Unit,
    onSuperLike: () -> Unit,
    onUndo: () -> Unit,
    onRetry: () -> Unit,
    onDismissMatch: () -> Unit,
    onOpenChat: (String) -> Unit,
    onMessageShown: () -> Unit,
    onNavigate: (String) -> Unit
) {
    MatchingScaffold(
        title = "Ghép đôi",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            if (state.canUndo) {
                IconButton(onClick = onUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Hoàn tác")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Box(modifier = Modifier.weight(1f)) {
                val current = state.current
                val error = state.errorMessage
                when {
                    state.isLoading -> LoadingState()
                    error != null -> ErrorState(error, onRetry)
                    current == null -> EmptyState(message = "Bạn đã xem hết người phù hợp. Quay lại sau nhé!")
                    else -> CandidateCard(
                        candidate = current,
                        onLike = onLike,
                        onPass = onPass,
                        onSuperLike = onSuperLike,
                        onOpenProfile = { onNavigate(HomieRoutes.userCompatibility(current.user.uid)) }
                    )
                }
            }
            QuickLinks(onNavigate)
        }
    }
    state.matchFound?.let { found ->
        AlertDialog(
            onDismissRequest = onDismissMatch,
            title = { Text("It's a Match!") },
            text = { Text("Bạn và ${found.name} đều thích nhau. Nhắn tin làm quen ngay nhé.") },
            confirmButton = { Button(onClick = { onOpenChat(found.conversationId) }) { Text("Nhắn tin") } },
            dismissButton = { TextButton(onClick = onDismissMatch) { Text("Tiếp tục khám phá") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateCard(
    candidate: Candidate,
    onLike: () -> Unit,
    onPass: () -> Unit,
    onSuperLike: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    UserAvatar(name = candidate.user.displayName, size = 72)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(candidate.user.displayName, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            candidate.user.schoolOrCompany,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ScoreBadge(candidate.compatibilityPercent)
                }
                Text("Điểm chung nổi bật", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidate.sharedCriteria.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                }
                if (candidate.user.hobbies.isNotEmpty()) {
                    Text(
                        "Sở thích: " + candidate.user.hobbies.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                TextButton(onClick = onOpenProfile) { Text("Xem hồ sơ & % Hợp") }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onPass, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Close, contentDescription = null)
                Text("Bỏ qua")
            }
            Button(onClick = onLike, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Favorite, contentDescription = null)
                Text("Thích")
            }
        }
        Button(onClick = onSuperLike, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Star, contentDescription = null)
            Text("Siêu thích")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLinks(onNavigate: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AssistChip(onClick = { onNavigate(HomieRoutes.MATCHES_AND_REQUESTS) }, label = { Text("Ghép đôi & yêu cầu") })
        AssistChip(onClick = { onNavigate(HomieRoutes.SQUAD) }, label = { Text("Nhóm ở ghép") })
        AssistChip(onClick = { onNavigate(HomieRoutes.AI_ASSISTANT) }, label = { Text("Trợ lý AI") })
    }
}

private val previewCandidate = Candidate(
    user = FakeDataset.users[1],
    compatibilityPercent = 92,
    sharedCriteria = listOf("Sạch sẽ", "Giờ giấc", "Hút thuốc")
)

@Preview(name = "Explorer light", showBackground = true)
@Preview(name = "Explorer dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MatchExplorerContentPreview() {
    HomieTheme {
        Surface {
            MatchExplorerContent(
                state = MatchExplorerUiState(isLoading = false, candidates = listOf(previewCandidate), canUndo = true),
                onLike = {}, onPass = {}, onSuperLike = {}, onUndo = {}, onRetry = {},
                onDismissMatch = {}, onOpenChat = {}, onMessageShown = {}, onNavigate = {}
            )
        }
    }
}

@Preview(name = "Explorer empty", showBackground = true)
@Composable
private fun MatchExplorerEmptyPreview() {
    HomieTheme {
        Surface {
            MatchExplorerContent(
                state = MatchExplorerUiState(isLoading = false),
                onLike = {}, onPass = {}, onSuperLike = {}, onUndo = {}, onRetry = {},
                onDismissMatch = {}, onOpenChat = {}, onMessageShown = {}, onNavigate = {}
            )
        }
    }
}
