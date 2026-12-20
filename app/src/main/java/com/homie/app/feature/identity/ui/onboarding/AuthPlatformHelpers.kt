package com.homie.app.feature.identity.ui.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun normalizeVietnamPhone(raw: String): String {
    val cleaned = raw.trim()
        .replace(" ", "")
        .replace("-", "")
        .replace(".", "")
        .replace("(", "")
        .replace(")", "")
    val normalized = when {
        cleaned.startsWith("+") -> cleaned
        cleaned.startsWith("0") && cleaned.length >= 9 -> "+84${cleaned.drop(1)}"
        cleaned.startsWith("84") && cleaned.length >= 10 -> "+$cleaned"
        else -> cleaned
    }
    val digits = normalized.removePrefix("+")
    return if (normalized.startsWith("+") && digits.all { it.isDigit() } && digits.length in 10..14) {
        normalized
    } else {
        ""
    }
}

internal suspend fun requestGoogleIdToken(activity: Activity): Result<String> {
    val webClientIdRes = activity.resources.getIdentifier(
        "default_web_client_id",
        "string",
        activity.packageName
    )
    if (webClientIdRes == 0) {
        return Result.failure(
            IllegalStateException(
                "Chưa cấu hình Google Sign-In (thiếu default_web_client_id trong google-services.json hoặc chưa bật Google provider + SHA-1 trên Firebase Console)."
            )
        )
    }
    val webClientId = activity.getString(webClientIdRes)
    if (webClientId.isBlank()) {
        return Result.failure(IllegalStateException("Web Client ID trống. Kiểm tra lại cấu hình Firebase."))
    }

    return try {
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()
        val result = CredentialManager.create(activity).getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            Result.success(googleCred.idToken)
        } else {
            Result.failure(IllegalStateException("Không nhận được Google ID Token hợp lệ."))
        }
    } catch (_: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Đã huỷ chọn tài khoản Google."))
    } catch (e: NoCredentialException) {
        Result.failure(
            IllegalStateException(
                "Google Sign-In chưa khả dụng (kiểm tra đã thêm SHA-1 debug của máy vào Firebase Console và đã bật Google Sign-In). Chi tiết: ${e.message ?: "NoCredential"}"
            )
        )
    } catch (e: Exception) {
        Result.failure(IllegalStateException(e.message ?: "Đăng nhập Google thất bại."))
    }
}

internal fun startFirebasePhoneVerification(
    activity: Activity,
    auth: FirebaseAuth,
    rawPhone: String,
    onCodeSent: (verificationId: String) -> Unit,
    onAutoVerified: (PhoneAuthCredential) -> Unit,
    onError: (String) -> Unit
) {
    val phone = normalizeVietnamPhone(rawPhone)
    if (!phone.startsWith("+") || phone.length < 10) {
        onError("Số điện thoại không hợp lệ (ví dụ: 0912345678 hoặc +84912345678)")
        return
    }
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            onAutoVerified(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            onError(e.message ?: "Không gửi được mã OTP. Kiểm tra đã bật Phone Auth trên Firebase Console.")
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId)
        }
    }
    val options = PhoneAuthOptions.newBuilder(auth)
        .setPhoneNumber(phone)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
        .build()
    PhoneAuthProvider.verifyPhoneNumber(options)
}
