package com.prod.contentnews.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult

@Composable
expect fun GoogleSignInButton(
    authRepository: AuthRepository,
    onResult: (AuthResult) -> Unit,
    modifier: Modifier = Modifier,
)
