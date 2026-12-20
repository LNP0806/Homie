package com.homie.app.feature.identity.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.onboarding.AuthMode
import com.homie.app.feature.identity.ui.onboarding.OnboardingAuthUiState
import com.homie.app.feature.identity.ui.onboarding.OnboardingAuthViewModel
import com.homie.app.feature.identity.ui.onboarding.findActivity
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.launch

private data class IntroSlide(
    val title: String,
    val description: String,
    val icon: ImageVector
)

private val introSlides = listOf(
    IntroSlide(
        title = "Tìm đúng người, sống đúng chỗ",
        description = "Kết nối sinh viên và người đi làm trẻ tìm bạn ở ghép phù hợp nhất theo lối sống và ngân sách.",
        icon = Icons.Default.HomeWork
    ),
    IntroSlide(
        title = "Xác minh danh tính an toàn",
        description = "Hỗ trợ xác thực email sinh viên và CCCD (KYC) giúp tăng độ tin cậy trước khi hẹn xem phòng.",
        icon = Icons.Default.VerifiedUser
    ),
    IntroSlide(
        title = "Ở chung văn minh, minh bạch",
        description = "Tiếp tục đồng hành cùng thỏa thuận điện tử, chia tiền phòng và lịch việc nhà tự động.",
        icon = Icons.Default.Groups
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

    IdentityScaffold(
        title = if (state.showIntroPager) "Chào mừng đến Homie" else "Tài khoản Homie",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            if (state.showIntroPager) {
                TextButton(onClick = onFinishIntro) { Text("Bỏ qua") }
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
            title = { Text("Quên mật khẩu") },
            text = {
                OutlinedTextField(
                    value = resetEmail,
                    onValueChange = { resetEmail = it },
                    label = { Text("Email đã đăng ký") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSendPasswordReset(resetEmail)
                    showForgotDialog = false
                }) { Text("Gửi liên kết") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Đóng") }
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
            title = { Text("Đăng nhập SĐT (OTP)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Số điện thoại (VD: 0912345678)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = !otpSent && !state.isSendingOtp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!otpSent) {
                        Button(
                            onClick = { onRequestPhoneOtp(phone) },
                            enabled = phone.trim().count { it.isDigit() } >= 9 && !state.isSendingOtp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.isSendingOtp) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Gửi mã OTP")
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = otp,
                            onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                            label = { Text("Nhập mã OTP (6 chữ số)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(
                            onClick = {
                                otp = ""
                                onResetPhoneOtp()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("Đổi số điện thoại") }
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
                    Button(
                        enabled = otp.length == 6 && !state.isSubmitting,
                        onClick = { onVerifyPhoneOtp(otp) }
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Xác nhận OTP")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPhoneDialog = false
                    onResetPhoneOtp()
                }) { Text("Hủy") }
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

    Column(
        modifier = modifier.padding(24.dp),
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = slide.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            repeat(introSlides.size) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (selected) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        Button(
            onClick = {
                if (pagerState.currentPage < introSlides.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    onFinishIntro()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (pagerState.currentPage < introSlides.lastIndex) "Tiếp tục" else "Bắt đầu ngay"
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
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PrimaryTabRow(selectedTabIndex = state.authMode.ordinal) {
            Tab(
                selected = state.authMode == AuthMode.SIGN_IN,
                onClick = { onSwitchMode(AuthMode.SIGN_IN) },
                text = { Text("Đăng nhập") }
            )
            Tab(
                selected = state.authMode == AuthMode.REGISTER,
                onClick = { onSwitchMode(AuthMode.REGISTER) },
                text = { Text("Đăng ký") }
            )
        }

        if (state.authMode == AuthMode.REGISTER) {
            OutlinedTextField(
                value = state.displayName,
                onValueChange = onDisplayNameChange,
                label = { Text("Họ và tên") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = { Text("Mật khẩu") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (state.authMode == AuthMode.SIGN_IN) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onOpenForgotPassword) {
                    Text("Quên mật khẩu?")
                }
            }
        }

        Button(
            onClick = onSubmitAuth,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(if (state.authMode == AuthMode.SIGN_IN) "Đăng nhập" else "Tạo tài khoản")
            }
        }

        OutlinedButton(
            onClick = onGoogleSignIn,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Đăng nhập bằng Google")
        }

        OutlinedButton(
            onClick = onOpenPhoneLogin,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Đăng nhập bằng SĐT (OTP)")
        }

        if (!state.isFirebaseMode) {
            OutlinedButton(
                onClick = onQuickOfflineLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tiếp tục không cần đăng nhập")
            }
        }
    }
}
