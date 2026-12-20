package com.homie.app.feature.matching.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.feature.matching.autopilot.ExplorerCommandHandler
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
import com.homie.app.navigation.HomieRoutes
import java.util.Calendar

@Composable
fun MatchExplorerScreen(onNavigate: (String) -> Unit) {
    val viewModel: MatchExplorerViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bus = LocalAutopilotCommandBus.current
    val navigate by rememberUpdatedState(onNavigate)
    // While composed, the chat autopilot may act on the shown card through this screen's own view model.
    DisposableEffect(bus, viewModel) {
        val owner = Any()
        bus?.register(
            owner,
            ExplorerCommandHandler(
                state = { viewModel.uiState.value },
                like = viewModel::like,
                pass = viewModel::pass,
                superLike = viewModel::superLike,
                undo = viewModel::undo,
                openProfile = { uid -> navigate(HomieRoutes.userCompatibility(uid)) }
            )
        )
        onDispose { bus?.unregister(owner) }
    }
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
            IconButton(onClick = { onNavigate(HomieRoutes.SQUAD) }) {
                Icon(Icons.Default.Groups, contentDescription = "Nhóm ở ghép")
            }
            IconButton(onClick = { onNavigate(HomieRoutes.AI_ASSISTANT) }) {
                Icon(Icons.Default.AutoAwesome, contentDescription = "Trợ lý AI")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            val current = state.current
            val error = state.errorMessage
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.isLoading -> LoadingState()
                    error != null -> ErrorState(error, onRetry)
                    current == null -> EmptyState(message = "Bạn đã xem hết người phù hợp. Quay lại sau nhé!")
                    else -> key(current.user.uid) {
                        CandidateCard(
                            candidate = current,
                            onOpenProfile = { onNavigate(HomieRoutes.userCompatibility(current.user.uid)) }
                        )
                    }
                }
            }
            if (!state.isLoading && error == null && current != null) {
                SwipeActions(onPass = onPass, onSuperLike = onSuperLike, onLike = onLike)
            }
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

/** One dominant card: who, why you fit (score + shared criteria), then details on scroll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateCard(candidate: Candidate, onOpenProfile: () -> Unit) {
    val user = candidate.user
    Card(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(name = user.displayName, size = 88)
                ScoreBadge(
                    percent = candidate.compatibilityPercent,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp)
                )
            }
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val age = ageOf(user.birthYear)
                        val titleText = if (age != null) "${user.displayName}, $age" else user.displayName
                        Text(
                            titleText,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (user.verificationStatus == VerificationStatus.VERIFIED) {
                            Icon(
                                Icons.Default.Verified,
                                contentDescription = "Đã xác minh",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (user.schoolOrCompany.isNotBlank()) {
                        Text(
                            user.schoolOrCompany,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (user.bio.isNotBlank()) {
                    Text(user.bio, style = MaterialTheme.typography.bodyLarge)
                }
                if (candidate.sharedCriteria.isNotEmpty()) {
                    Text("Điểm chung nổi bật", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        candidate.sharedCriteria.forEach { label ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
                if (user.hobbies.isNotEmpty()) {
                    Text("Sở thích", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        user.hobbies.forEach { hobby ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    hobby,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) { Text("Xem hồ sơ & % Hợp") }
            }
        }
    }
}

/** Pass / super-like / like as round buttons in the thumb zone; like is the heaviest. */
@Composable
private fun SwipeActions(onPass: () -> Unit, onSuperLike: () -> Unit, onLike: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom
    ) {
        SwipeButton(label = "Bỏ qua") {
            FilledTonalIconButton(onClick = onPass, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Bỏ qua", modifier = Modifier.size(32.dp))
            }
        }
        SwipeButton(label = "Siêu thích") {
            FilledIconButton(
                onClick = onSuperLike,
                modifier = Modifier.size(52.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            ) {
                Icon(Icons.Default.Star, contentDescription = "Siêu thích", modifier = Modifier.size(26.dp))
            }
        }
        SwipeButton(label = "Thích") {
            FilledIconButton(onClick = onLike, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Default.Favorite, contentDescription = "Thích", modifier = Modifier.size(32.dp))
            }
        }
    }
}

/** [button] carries the content description; the visible label is skipped by screen readers to avoid reading it twice. */
@Composable
private fun SwipeButton(label: String, button: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        button()
        Text(
            label,
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun ageOf(birthYear: Int): Int? {
    if (birthYear <= 0) return null
    val age = Calendar.getInstance().get(Calendar.YEAR) - birthYear
    return age.takeIf { it in 16..99 }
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
