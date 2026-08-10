package com.prod.contentnews.feature.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult
import kotlinx.coroutines.launch

private const val TAG = "GoogleSignIn"

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun googleSignInErrorMessage(error: Exception): String {
    val api = error as? ApiException
    val code = api?.statusCode
    Log.w(TAG, "Google Sign-In failed status=$code", error)
    return when (code) {
        CommonStatusCodes.DEVELOPER_ERROR, 10 ->
            "Google Sign-In setup incomplete. Add this build’s SHA-1 in Firebase " +
                "Console → Project settings → Your apps (debug + Play App Signing), " +
                "enable Authentication → Google, then reinstall."
        CommonStatusCodes.NETWORK_ERROR, 7 ->
            "Network error during Google Sign-In. Check your connection and try again."
        CommonStatusCodes.SIGN_IN_REQUIRED, 4 ->
            "Please choose a Google account to continue."
        12501 -> "Google Sign-In cancelled"
        else -> "Google Sign-In failed: ${error.localizedMessage ?: error.message ?: "unknown error"}"
    }
}

@Composable
private fun GoogleIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val minSize = minOf(size.width, size.height)
        val scale = minSize / 24f

        fun Path.scaledMoveTo(x: Float, y: Float) = moveTo(x * scale, y * scale)
        fun Path.scaledLineTo(x: Float, y: Float) = lineTo(x * scale, y * scale)
        fun Path.scaledCubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) =
            cubicTo(x1 * scale, y1 * scale, x2 * scale, y2 * scale, x3 * scale, y3 * scale)

        val bluePath = Path().apply {
            scaledMoveTo(23.49f, 12.27f)
            scaledCubicTo(23.49f, 11.48f, 23.42f, 10.73f, 23.3f, 10f)
            scaledLineTo(12f, 10f)
            scaledLineTo(12f, 14.51f)
            scaledLineTo(18.47f, 14.51f)
            scaledCubicTo(18.18f, 15.99f, 17.34f, 17.25f, 16.08f, 18.1f)
            scaledLineTo(16.08f, 21.09f)
            scaledLineTo(19.93f, 21.09f)
            scaledCubicTo(22.19f, 19.01f, 23.49f, 15.92f, 23.49f, 12.27f)
        }
        drawPath(bluePath, Color(0xFF4285F4))

        val greenPath = Path().apply {
            scaledMoveTo(12f, 24f)
            scaledCubicTo(15.24f, 24f, 17.96f, 22.93f, 19.93f, 21.09f)
            scaledLineTo(16.08f, 18.1f)
            scaledCubicTo(15f, 18.82f, 13.62f, 19.25f, 12f, 19.25f)
            scaledCubicTo(8.87f, 19.25f, 6.22f, 17.14f, 5.27f, 14.29f)
            scaledLineTo(1.31f, 14.29f)
            scaledLineTo(1.31f, 17.36f)
            scaledCubicTo(3.29f, 21.29f, 7.37f, 24f, 12f, 24f)
        }
        drawPath(greenPath, Color(0xFF34A853))

        val yellowPath = Path().apply {
            scaledMoveTo(5.27f, 14.29f)
            scaledCubicTo(5.03f, 13.57f, 4.89f, 12.8f, 4.89f, 12f)
            scaledCubicTo(4.89f, 11.2f, 5.03f, 10.43f, 5.27f, 9.71f)
            scaledLineTo(5.27f, 6.64f)
            scaledLineTo(1.31f, 6.64f)
            scaledCubicTo(0.48f, 8.29f, 0f, 10.14f, 0f, 12f)
            scaledCubicTo(0f, 13.86f, 0.48f, 15.71f, 1.31f, 17.36f)
            scaledLineTo(5.27f, 14.29f)
        }
        drawPath(yellowPath, Color(0xFFFBBC05))

        val redPath = Path().apply {
            scaledMoveTo(12f, 4.75f)
            scaledCubicTo(13.77f, 4.75f, 15.35f, 5.36f, 16.6f, 6.55f)
            scaledLineTo(20.02f, 3.13f)
            scaledCubicTo(17.95f, 1.19f, 15.24f, 0f, 12f, 0f)
            scaledCubicTo(7.37f, 0f, 3.29f, 2.71f, 1.31f, 6.64f)
            scaledLineTo(5.27f, 9.71f)
            scaledCubicTo(6.22f, 6.86f, 8.87f, 4.75f, 12f, 4.75f)
        }
        drawPath(redPath, Color(0xFFEA4335))
    }
}

private fun resolveWebClientId(context: Context): String? {
    // Prefer BuildConfig so release resource shrinking cannot hide the ID.
    runCatching {
        val clazz = Class.forName("com.prod.contentnews.BuildConfig")
        val value = clazz.getField("GOOGLE_WEB_CLIENT_ID").get(null) as? String
        value?.trim()?.takeIf { it.isNotBlank() }
    }.getOrNull()?.let { return it }

    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName,
    )
    if (resId != 0) {
        return context.getString(resId).trim().takeIf { it.isNotBlank() }
    }
    return null
}

@Composable
actual fun GoogleSignInButton(
    authRepository: AuthRepository,
    onResult: (AuthResult) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val coroutineScope = rememberCoroutineScope()

    val webClientId = resolveWebClientId(context)
    val isDebuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val setupHint = if (isDebuggable) {
        "Set up Google Sign-In: add androidApp/google-services.json from Firebase Console " +
            "(enable Authentication → Google), or add GOOGLE_WEB_CLIENT_ID and FIREBASE_* keys to local.properties."
    } else {
        "Google Sign-In needs Firebase SHA-1 (Play App Signing) registered in the Firebase Console. " +
            "You can keep reading without an account."
    }

    if (webClientId.isNullOrBlank() && !isDebuggable) {
        Text(
            text = "Sign-in isn’t available in this build — you can keep reading without an account.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        return
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        fun reportFailure(error: Exception) {
            onResult(AuthResult(isSuccess = false, errorMessage = googleSignInErrorMessage(error)))
        }

        val data = result.data
        if (data != null) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                    .getResult(ApiException::class.java)
                val idToken = account?.idToken
                if (!idToken.isNullOrBlank()) {
                    coroutineScope.launch {
                        onResult(authRepository.signInWithGoogle(idToken))
                    }
                    return@rememberLauncherForActivityResult
                }
                if (result.resultCode == Activity.RESULT_OK) {
                    onResult(AuthResult(isSuccess = false, errorMessage = "Google Sign-In failed: no ID token"))
                    return@rememberLauncherForActivityResult
                }
            } catch (e: Exception) {
                reportFailure(e)
                return@rememberLauncherForActivityResult
            }
        }

        if (result.resultCode == Activity.RESULT_OK) {
            onResult(AuthResult(isSuccess = false, errorMessage = "Google Sign-In failed: empty response"))
        } else {
            onResult(AuthResult(isSuccess = false, errorMessage = "Google Sign-In cancelled"))
        }
    }

    Button(
        onClick = {
            if (webClientId.isNullOrBlank()) {
                onResult(AuthResult(isSuccess = false, errorMessage = setupHint))
                return@Button
            }
            val host = activity ?: context
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            val googleSignInClient = GoogleSignIn.getClient(host, gso)
            // Always launch even if signOut fails (common after first attempt).
            googleSignInClient.signOut().addOnCompleteListener {
                launcher.launch(googleSignInClient.signInIntent)
            }
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoogleIcon(modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Sign in with Google",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
