package com.homie.app.feature.identity.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.ui.onboarding.AuthMode
import com.homie.app.feature.identity.ui.onboarding.OnboardingAuthUiState
import com.homie.app.feature.identity.ui.onboarding.OnboardingAuthViewModel
import com.homie.app.feature.identity.ui.onboarding.findActivity
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.launch

private data class IntroSlide(
    val badge: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

private val introSlides = listOf(
    IntroSlide(
        badge = "Ghép đôi lối sống",
        title = "Tìm đúng người, sống đúng chỗ",
        description = "Kết nối sinh viên và người đi làm trẻ tìm bạn ở ghép phù hợp nhất theo lối sống và ngân sách.",
        icon = Icons.Rounded.HomeWork
    ),
    IntroSlide(
        badge = "An toàn & Minh bạch",
        title = "Xác minh danh tính an toàn",
        description = "Hỗ trợ xác thực email sinh viên và CCCD (KYC) giúp tăng độ tin cậy trước khi hẹn xem phòng.",
        icon = Icons.Rounded.VerifiedUser
    ),
    IntroSlide(
        badge = "Quản lý phòng chung",
        title = "Ở chung văn minh, minh bạch",
        description = "Tiếp tục đồng hành cùng thỏa thuận điện tử, chia tiền phòng và lịch việc nhà tự động.",
        icon = Icons.Rounded.Groups
    )
)

@Composable
fun OnboardingAuthScreen(onNavigate: (String) -> Unit) {
    val viewModel: OnboardingAuthViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    OnboardingAuthContent(
        state = state,
        onFinishIntro = viewModel::finishIntro,
        onSwitchMode = viewModel::switchMode,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmitAuth = {
            viewModel.submitAuth {
                val target = if (state.authMode == AuthMode.REGISTER) {
                    HomieRoutes.LIFESTYLE_QUIZ
                } else {
                    HomieRoutes.HOME_FEED
                }
                onNavigate(target)
            }
        },
        onSendPasswordReset = viewModel::sendPasswordReset,
        onGoogleSignIn = {
            viewModel.signInWithGoogle(activity) { onNavigate(HomieRoutes.HOME_FEED) }
        },
        onRequestPhoneOtp = { phone ->
            viewModel.requestPhoneOtp(activity, phone) { onNavigate(HomieRoutes.HOME_FEED) }
        },
        onVerifyPhoneOtp = { code ->
            viewModel.verifyPhoneOtp(code) { onNavigate(HomieRoutes.HOME_FEED) }
        },
        onResetPhoneOtp = viewModel::resetPhoneOtpState,
        onQuickOfflineLogin = {
            viewModel.quickOfflineLogin { onNavigate(HomieRoutes.HOME_FEED) }
        },
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun OnboardingAuthContent(
    state: OnboardingAuthUiState,
    onFinishIntro: () -> Unit,
    onSwitchMode: (AuthMode) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitAuth: () -> Unit,
    onSendPasswordReset: (String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onRequestPhoneOtp: (String) -> Unit,
    onVerifyPhoneOtp: (String) -> Unit,
    onResetPhoneOtp: () -> Unit,
    onQuickOfflineLogin: () -> Unit,
    onMessageShown: () -> Unit
) {
    var showForgotDialog by remember { mutableStateOf(false) }
    var showPhoneDialog by remember { mutableStateOf(false) }
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = if (state.showIntroPager) "Homie" else "Tài khoản Homie",
        subtitle = if (state.showIntroPager) "Chào mừng bạn" else null,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            if (state.showIntroPager) {
                HomieGlassPill(
                    onClick = onFinishIntro,
                    elevated = true,
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Text(
                        text = "Bỏ qua",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    ) { padding ->
        if (state.showIntroPager) {
            IntroPagerSection(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onFinishIntro = onFinishIntro
            )
        } else {
            AuthFormSection(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                state = state,
                onSwitchMode = onSwitchMode,
                onDisplayNameChange = onDisplayNameChange,
                onEmailChange = onEmailChange,
                onPasswordChange = onPasswordChange,
                onSubmitAuth = onSubmitAuth,
                onOpenForgotPassword = { showForgotDialog = true },
                onGoogleSignIn = onGoogleSignIn,
                onOpenPhoneLogin = {
                    onResetPhoneOtp()
                    showPhoneDialog = true
                },
                onQuickOfflineLogin = onQuickOfflineLogin
            )
        }
    }

    if (showForgotDialog) {
        var resetEmail by remember { mutableStateOf(state.email) }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Quên mật khẩu",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nhập email đã đăng ký để nhận liên kết đặt lại mật khẩu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HomieGlassTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = "Email đã đăng ký",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Gửi liên kết",
                    onClick = {
                        onSendPasswordReset(resetEmail)
                        showForgotDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Đóng", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showPhoneDialog) {
        var phone by remember { mutableStateOf("") }
        var otp by remember { mutableStateOf("") }
        val otpSent = !state.otpVerificationId.isNullOrBlank()
        AlertDialog(
            onDismissRequest = {
                showPhoneDialog = false
                onResetPhoneOtp()
            },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Đăng nhập SĐT (OTP)",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (!otpSent) {
                            "Nhập số điện thoại của bạn để nhận mã xác thực 6 chữ số."
                        } else {
                            "Nhập mã OTP đã gửi đến số điện thoại của bạn."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HomieGlassTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = "Số điện thoại (VD: 0912345678)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        enabled = !otpSent && !state.isSendingOtp,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    if (!otpSent) {
                        HomieGradientButton(
                            text = "Gửi mã OTP",
                            onClick = { onRequestPhoneOtp(phone) },
                            enabled = phone.length >= 9 && !state.isSendingOtp,
                            loading = state.isSendingOtp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        HomieGlassTextField(
                            value = otp,
                            onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                            label = "Nhập mã OTP (6 chữ số)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        TextButton(
                            onClick = {
                                otp = ""
                                onResetPhoneOtp()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Đổi số điện thoại", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (!state.otpErrorMessage.isNullOrBlank()) {
                        Text(
                            text = state.otpErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                if (otpSent) {
                    HomieGradientButton(
                        text = "Xác nhận OTP",
                        enabled = otp.length == 6 && !state.isSubmitting,
                        loading = state.isSubmitting,
                        onClick = {
                            onVerifyPhoneOtp(otp)
                            showPhoneDialog = false
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPhoneDialog = false
                        onResetPhoneOtp()
                    }
                ) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun IntroPagerSection(
    modifier: Modifier = Modifier,
    onFinishIntro: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { introSlides.size })
    val scope = rememberCoroutineScope()
    val tokens = HomieTheme.tokens

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val slide = introSlides[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                HomieGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(tokens.heroCornerRadius),
                    elevated = true,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 34.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = CircleShape,
                                    ambientColor = tokens.accentStart,
                                    spotColor = tokens.accentStart
                                )
                                .clip(CircleShape)
                                .background(tokens.accentGradient)
                                .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = slide.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(54.dp)
                            )
                        }

                        HomieStatusPill(
                            text = slide.badge,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = slide.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(introSlides.size) { index ->
                    val selected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (selected) 30.dp else 8.dp,
                        animationSpec = tween(durationMillis = 250),
                        label = "introIndicatorWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier.background(tokens.accentGradient)
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.outlineVariant)
                                }
                            )
                    )
                }
            }

            HomieGradientButton(
                text = if (pagerState.currentPage < introSlides.lastIndex) "Tiếp tục" else "Bắt đầu ngay",
                onClick = {
                    if (pagerState.currentPage < introSlides.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onFinishIntro()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthFormSection(
    modifier: Modifier = Modifier,
    state: OnboardingAuthUiState,
    onSwitchMode: (AuthMode) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitAuth: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onOpenPhoneLogin: () -> Unit,
    onQuickOfflineLogin: () -> Unit
) {
    val tokens = HomieTheme.tokens
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(tokens.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HomeWork,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (state.authMode == AuthMode.SIGN_IN) "Chào mừng trở lại" else "Tạo tài khoản mới",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (state.authMode == AuthMode.SIGN_IN) {
                        "Đăng nhập để tìm bạn ở ghép hợp gu nhất"
                    } else {
                        "Tham gia cộng đồng ở ghép văn minh & xác minh KYC"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HomieSegmentedControl(
            options = listOf("Đăng nhập", "Đăng ký"),
            selectedIndex = state.authMode.ordinal,
            onSelect = { index ->
                onSwitchMode(if (index == 0) AuthMode.SIGN_IN else AuthMode.REGISTER)
            }
        )

        HomieGlassCard(
            modifier = Modifier.fillMaxWidth(),
            elevated = true,
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (state.authMode == AuthMode.REGISTER) {
                    HomieGlassTextField(
                        value = state.displayName,
                        onValueChange = onDisplayNameChange,
                        label = "Họ và tên",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }

                HomieGlassTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    label = "Email",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )

                HomieGlassTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = "Mật khẩu",
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (passwordVisible) "Ẩn mật khẩu" else "Hiện mật khẩu"
                            )
                        }
                    }
                )

                if (state.authMode == AuthMode.SIGN_IN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onOpenForgotPassword) {
                            Text(
                                text = "Quên mật khẩu?",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                HomieGradientButton(
                    text = if (state.authMode == AuthMode.SIGN_IN) "Đăng nhập" else "Tạo tài khoản",
                    onClick = onSubmitAuth,
                    enabled = !state.isSubmitting,
                    loading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Social / Alternative Sign-in Divider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Text(
                text = "hoặc tiếp tục với",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomieGlassButton(
                text = "Đăng nhập bằng Google",
                onClick = onGoogleSignIn,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            HomieGlassButton(
                text = "Đăng nhập bằng SĐT (OTP)",
                onClick = onOpenPhoneLogin,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            if (!state.isFirebaseMode) {
                HomieGlassButton(
                    text = "Tiếp tục không cần đăng nhập",
                    onClick = onQuickOfflineLogin,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
