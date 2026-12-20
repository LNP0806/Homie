package com.homie.app.feature.matching.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieGlassOverlaySheet
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.core.ui.theme.LocalBottomNavInset
import com.homie.app.feature.matching.autopilot.ExplorerCommandHandler
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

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
    val bottomNavInset = LocalBottomNavInset.current
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Ghép đôi",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            Row(
                modifier = Modifier.padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.canUndo) {
                    HomieIconGlassButton(
                        onClick = onUndo,
                        contentDescription = "Hoàn tác"
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HomieIconGlassButton(
                    onClick = { onNavigate(HomieRoutes.SQUAD) },
                    contentDescription = "Nhóm ở ghép"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                HomieIconGlassButton(
                    onClick = { onNavigate(HomieRoutes.AI_ASSISTANT) },
                    contentDescription = "Trợ lý AI"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(bottom = bottomNavInset)
        ) {
            val current = state.current
            val nextCandidate = state.candidates.getOrNull(1)
            val error = state.errorMessage

            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                current == null -> EmptyState(
                    message = "Bạn đã xem hết người phù hợp. Quay lại sau nhé!",
                    icon = Icons.Rounded.FavoriteBorder
                )
                else -> StackedSwipeDeck(
                    candidate = current,
                    hasNextCard = nextCandidate != null,
                    canUndo = state.canUndo,
                    onLike = onLike,
                    onPass = onPass,
                    onSuperLike = onSuperLike,
                    onUndo = onUndo,
                    onOpenProfile = { onNavigate(HomieRoutes.userCompatibility(current.user.uid)) }
                )
            }
        }
    }

    state.matchFound?.let { found ->
        AlertDialog(
            onDismissRequest = onDismissMatch,
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            icon = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(tokens.accentGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "It's a Match!",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = "Bạn và ${found.name} đều thích nhau. Nhắn tin làm quen ngay nhé.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Nhắn tin",
                    onClick = { onOpenChat(found.conversationId) }
                )
            },
            dismissButton = {
                TextButton(onClick = onDismissMatch) {
                    Text("Tiếp tục khám phá", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

/**
 * Full-bleed Atmospheric Glass & Deck swipe experience with peeking depth card,
 * horizontal drag swipe + LIKE/PASS stamps, and bottom frosted glass overlay sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StackedSwipeDeck(
    candidate: Candidate,
    hasNextCard: Boolean,
    canUndo: Boolean,
    onLike: () -> Unit,
    onPass: () -> Unit,
    onSuperLike: () -> Unit,
    onUndo: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 110.dp.toPx() }
    val flyOutPx = with(density) { 460.dp.toPx() }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
    ) {
        key(candidate.user.uid) {
            val offsetX = remember { Animatable(0f) }
            val dragProgress = (abs(offsetX.value) / swipeThresholdPx).coerceIn(0f, 1f)

            // Peeking blurred/dimmed background deck card for tactile stacked depth
            if (hasNextCard) {
                val peekScale = 0.94f + (0.04f * dragProgress)
                val peekOffsetY = (-12f + (6f * dragProgress)).dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(peekScale)
                        .offset(y = peekOffsetY)
                        .clip(RoundedCornerShape(tokens.heroCornerRadius))
                        .background(tokens.deckStart.copy(alpha = 0.42f))
                        .border(
                            width = 1.dp,
                            color = tokens.overlayBorder,
                            shape = RoundedCornerShape(tokens.heroCornerRadius)
                        )
                )
            }

            val currentOnLike by rememberUpdatedState(onLike)
            val currentOnPass by rememberUpdatedState(onPass)
            var isDismissing by remember { mutableStateOf(false) }

            fun triggerSwipe(right: Boolean) {
                if (isDismissing) return
                isDismissing = true
                scope.launch {
                    offsetX.animateTo(
                        targetValue = if (right) flyOutPx else -flyOutPx,
                        animationSpec = tween(durationMillis = 220)
                    )
                    if (right) currentOnLike() else currentOnPass()
                }
            }

            val user = candidate.user
            val heroPhoto = user.photoUrls.firstOrNull { it.isNotBlank() }
                ?: user.avatarUrl.takeIf { it.isNotBlank() }
            val initials = user.displayName.trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .takeLast(2)
                .joinToString("") { it.first().uppercase() }
                .ifEmpty { "?" }

            // Active Hero Deck Card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = offsetX.value
                        rotationZ = (offsetX.value / 28f).coerceIn(-12f, 12f)
                    }
                    .shadow(
                        elevation = if (tokens.isDark) 8.dp else 14.dp,
                        shape = RoundedCornerShape(tokens.heroCornerRadius),
                        ambientColor = tokens.deckStart,
                        spotColor = tokens.deckStart
                    )
                    .clip(RoundedCornerShape(tokens.heroCornerRadius))
                    .background(tokens.deckBackdropGradient)
                    .border(
                        width = 1.dp,
                        color = tokens.overlayBorder,
                        shape = RoundedCornerShape(tokens.heroCornerRadius)
                    )
                    .pointerInput(candidate.user.uid) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val currentOffset = offsetX.value
                                when {
                                    currentOffset > swipeThresholdPx -> triggerSwipe(right = true)
                                    currentOffset < -swipeThresholdPx -> triggerSwipe(right = false)
                                    else -> scope.launch {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    offsetX.snapTo(offsetX.value + dragAmount)
                                }
                            }
                        )
                    }
            ) {
                // Full-bleed Photo OR Ocean Abyss Monogram Centerpiece
                if (heroPhoto != null) {
                    HomieImage(
                        model = heroPhoto,
                        contentDescription = user.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x55081319),
                                        Color.Transparent,
                                        Color(0x9907141E),
                                        Color(0xDE061018)
                                    )
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .align(Alignment.Center)
                            .offset(y = (-84).dp)
                            .background(Color.White.copy(alpha = 0.14f), CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Top Overlay: Compatibility Match Badge + KYC Verified Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomieMatchBadge(
                        percent = candidate.compatibilityPercent,
                        suffix = "Tương thích"
                    )
                    if (user.verificationStatus == VerificationStatus.VERIFIED) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Đã xác minh KYC",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "KYC",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Dynamic LIKE / PASS Stamp Overlay during horizontal swipe drag
                if (offsetX.value > 20f) {
                    SwipeStampBadge(
                        label = "THÍCH",
                        icon = Icons.Rounded.Favorite,
                        accentColor = tokens.success,
                        rotation = -12f,
                        alpha = dragProgress,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 20.dp, top = 64.dp)
                    )
                } else if (offsetX.value < -20f) {
                    SwipeStampBadge(
                        label = "BỎ QUA",
                        icon = Icons.Rounded.Close,
                        accentColor = MaterialTheme.colorScheme.error,
                        rotation = 12f,
                        alpha = dragProgress,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 20.dp, top = 64.dp)
                    )
                }

                // Bottom Overlay: HomieGlassOverlaySheet (24dp) with info + pills + tactile action dock
                HomieGlassOverlaySheet(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = RoundedCornerShape(tokens.sheetCornerRadius),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Tappable identity block opens full compatibility profile
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClick = onOpenProfile)
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val age = ageOf(user.birthYear)
                            val titleText = if (age != null) "${user.displayName}, $age" else user.displayName
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Hồ sơ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Xem hồ sơ & % Hợp",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        if (user.schoolOrCompany.isNotBlank()) {
                            Text(
                                text = user.schoolOrCompany,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (user.bio.isNotBlank()) {
                            Text(
                                text = user.bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Up to 4 lifestyle & shared criteria pills
                        val sharedPills = candidate.sharedCriteria.map { it to true }
                        val hobbyPills = user.hobbies
                            .filterNot { h -> candidate.sharedCriteria.any { it.equals(h, ignoreCase = true) } }
                            .map { it to false }
                        val displayPills = (sharedPills + hobbyPills).take(4)

                        if (displayPills.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                displayPills.forEach { (label, isShared) ->
                                    DeckLifestylePill(label = label, isShared = isShared)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Tactile Circular Glass Action Dock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canUndo) {
                            DeckCircleAction(
                                icon = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Hoàn tác",
                                size = 44.dp,
                                iconSize = 20.dp,
                                tint = Color.White.copy(alpha = 0.92f),
                                onClick = onUndo
                            )
                        }
                        DeckCircleAction(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Bỏ qua",
                            size = 50.dp,
                            iconSize = 24.dp,
                            tint = Color.White,
                            onClick = { triggerSwipe(right = false) }
                        )
                        DeckCircleAction(
                            icon = Icons.Rounded.Star,
                            contentDescription = "Siêu thích",
                            size = 50.dp,
                            iconSize = 24.dp,
                            tint = Color(0xFFFDE047),
                            onClick = onSuperLike
                        )
                        // Flagship 56dp Ocean Gradient Like Circle
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = tokens.accentStart,
                                    spotColor = tokens.accentStart
                                )
                                .clip(CircleShape)
                                .background(tokens.accentGradient)
                                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .semantics { contentDescription = "Thích" }
                                .clickable(role = Role.Button, onClick = { triggerSwipe(right = true) }),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(27.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeStampBadge(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    rotation: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .rotate(rotation)
            .alpha(alpha),
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.24f),
        border = BorderStroke(2.dp, accentColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun DeckLifestylePill(label: String, isShared: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (isShared) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isShared) 0.34f else 0.20f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isShared) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF5EEAD4),
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeckCircleAction(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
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
    sharedCriteria = listOf("Sạch sẽ", "Giờ giấc", "Không hút thuốc")
)

@Preview(name = "Explorer light", showBackground = true)
@Preview(name = "Explorer dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MatchExplorerContentPreview() {
    HomieTheme {
        HomieAuroraBackground {
            MatchExplorerContent(
                state = MatchExplorerUiState(
                    isLoading = false,
                    candidates = listOf(previewCandidate, previewCandidate.copy(user = FakeDataset.users[2])),
                    canUndo = true
                ),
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
        HomieAuroraBackground {
            MatchExplorerContent(
                state = MatchExplorerUiState(isLoading = false),
                onLike = {}, onPass = {}, onSuperLike = {}, onUndo = {}, onRetry = {},
                onDismissMatch = {}, onOpenChat = {}, onMessageShown = {}, onNavigate = {}
            )
        }
    }
}
