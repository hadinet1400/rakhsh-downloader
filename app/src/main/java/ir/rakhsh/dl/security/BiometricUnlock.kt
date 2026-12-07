package ir.rakhsh.dl.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ir.rakhsh.dl.R

/** True when the phone has a fingerprint or face sensor the user has enrolled. */
fun canUseBiometric(context: Context): Boolean = runCatching {
    BiometricManager.from(context).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK,
    ) == BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

/** Maps the code into words a person can act on instead of a raw error number. */
fun biometricErrorMessage(context: Context, errorCode: Int): String = when (errorCode) {
    BiometricPrompt.ERROR_LOCKOUT,
    BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
    -> context.getString(R.string.lock_bio_locked)
    BiometricPrompt.ERROR_NO_BIOMETRICS,
    BiometricPrompt.ERROR_HW_NOT_PRESENT,
    BiometricPrompt.ERROR_HW_UNAVAILABLE,
    -> context.getString(R.string.lock_bio_unavailable)
    else -> context.getString(R.string.lock_bio_failed)
}

/**
 * Builds the platform prompt without showing it. Callers get [onSuccess] once and [onError]
 * for anything the user should read; a plain cancel stays silent. Showing is a side effect,
 * so the prompt is authenticated from a LaunchedEffect rather than during composition.
 */
fun createBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
): BiometricRequest {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    return
                }
                onError(biometricErrorMessage(activity, errorCode))
            }
        },
    )

    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(activity.getString(R.string.lock_use_pin))
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        .setConfirmationRequired(false)
        .build()

    return BiometricRequest(prompt, info)
}

/** A prompt plus the text it should carry; kept separate so composing never authenticates. */
class BiometricRequest internal constructor(
    private val prompt: BiometricPrompt,
    private val info: BiometricPrompt.PromptInfo,
) {
    fun authenticate() = prompt.authenticate(info)
}
