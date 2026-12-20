package com.homie.app.core.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.navigation.HomieRoutes

data class HomieNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isCenterHero: Boolean = false
)

/**
 * Locked 5-tab navigation order:
 * Khám phá · Nhắn tin · [Ghép đôi (Center Gradient Hero)] · Phòng · Hồ sơ
 */
val HomieBottomDestinations = listOf(
    HomieNavDestination(
        route = HomieRoutes.HOME_FEED,
        label = "Khám phá",
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore
    ),
    HomieNavDestination(
        route = HomieRoutes.MATCHES_AND_REQUESTS,
        label = "Nhắn tin",
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline
    ),
    HomieNavDestination(
        route = HomieRoutes.MATCH_EXPLORER,
        label = "Ghép đôi",
        selectedIcon = Icons.Rounded.Favorite,
        unselectedIcon = Icons.Rounded.Favorite,
        isCenterHero = true
    ),
    HomieNavDestination(
        route = HomieRoutes.HOUSEHOLD_BOARD,
        label = "Phòng",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups
    ),
    HomieNavDestination(
        route = HomieRoutes.MY_PROFILE,
        label = "Hồ sơ",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.PersonOutline
    )
)

/**
 * Atmospheric Glass Floating Capsule Bottom Navigation Bar with the flagship
 * "Ghép đôi" (Match Explorer) feature highlighted as the Ocean-gradient center circle button.
 */
@Composable
fun HomieFloatingCapsuleNav(
    currentRoute: String?,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = CircleShape,
            color = tokens.glassSurfaceElevated,
            border = BorderStroke(1.dp, tokens.glassBorder),
            shadowElevation = if (tokens.isDark) 4.dp else 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HomieBottomDestinations.forEach { dest ->
                    val isSelected = currentRoute == dest.route
                    if (dest.isCenterHero) {
                        CenterMatchHeroButton(
                            label = dest.label,
                            selected = isSelected,
                            onClick = { onSelectTab(dest.route) }
                        )
                    } else {
                        StandardGlassNavItem(
                            dest = dest,
                            selected = isSelected,
                            onClick = { onSelectTab(dest.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterMatchHeroButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "centerMatchScale"
    )

    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .size(52.dp)
            .scale(scale)
            .shadow(
                elevation = if (selected) 10.dp else 6.dp,
                shape = CircleShape,
                ambientColor = tokens.accentStart,
                spotColor = tokens.accentStart
            )
            .clip(CircleShape)
            .background(tokens.accentGradient)
            .then(
                if (selected) {
                    Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                } else {
                    Modifier
                }
            )
            .semantics {
                contentDescription = label
                this.selected = selected
            }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(25.dp)
        )
    }
}

@Composable
private fun StandardGlassNavItem(
    dest: HomieNavDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "navItemTint"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            Color.Transparent
        },
        label = "navPillBg"
    )

    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .semantics {
                contentDescription = dest.label
                this.selected = selected
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 1.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = dest.label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
