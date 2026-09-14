package com.prod.contentnews.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult
import com.prod.contentnews.core.auth.IosAuthBridge

@Composable
actual fun GoogleSignInButton(
    authRepository: AuthRepository,
    onResult: (AuthResult) -> Unit,
    modifier: Modifier,
) {
    val hostReady = IosAuthBridge.handlers != null
    Button(
        onClick = {
            if (!hostReady) {
                onResult(
                    AuthResult(
                        isSuccess = false,
                        errorMessage = "Google Sign-In — enable Firebase Auth in the iOS host (IosAuthBridge).",
                    ),
                )
                return@Button
            }
            IosAuthBridge.handlers?.presentGoogleSignIn?.invoke(onResult)
                ?: onResult(
                    AuthResult(
                        isSuccess = false,
                        errorMessage = "Google Sign-In host not registered.",
                    ),
                )
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Text("Sign in or register with Google")
    }
}
