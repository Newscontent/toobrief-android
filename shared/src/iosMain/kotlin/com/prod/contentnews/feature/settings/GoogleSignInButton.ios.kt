package com.prod.contentnews.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    if (hostReady) {
        Button(
            onClick = {
                IosAuthBridge.handlers?.presentGoogleSignIn?.invoke(onResult)
                    ?: onResult(
                        AuthResult(
                            isSuccess = false,
                            errorMessage = "Google Sign-In host not registered.",
                        ),
                    )
            },
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Text("Continue with Google")
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Box(
                modifier = Modifier.padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Sign in with Google — enable Firebase Auth in the iOS host (IosAuthBridge).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
