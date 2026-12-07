package com.brewledger.app.sync

import android.accounts.Account
import android.accounts.AccountManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed class GoogleAuthResult {
    data class Authorized(val accessToken: String) : GoogleAuthResult()
    data class NeedsConsent(val pendingIntent: PendingIntent) : GoogleAuthResult()
    data class Error(val message: String, val isTransient: Boolean = false) : GoogleAuthResult()
}

interface GoogleTokenProvider {
    suspend fun getAccessTokenSilently(): GoogleAuthResult
}

/**
 * Least-privilege Google OAuth2 authorization via Google Play Services AuthorizationClient.
 *
 * Uses ONLY `https://www.googleapis.com/auth/drive.file`, so BrewLog can access only
 * spreadsheets it creates itself and cannot read or modify any other Drive files.
 * No OAuth client secrets are embedded in the APK and tokens are kept strictly in memory.
 */
class GoogleAuthManager(
    private val context: Context,
    private val accountEmailProvider: () -> String? = { null }
) : GoogleTokenProvider {

    private val authClient by lazy { Identity.getAuthorizationClient(context.applicationContext) }
    private val signInClient by lazy { Identity.getSignInClient(context.applicationContext) }

    @Volatile
    private var lastAccessToken: String? = null

    fun isPlayServicesAvailable(): Boolean {
        val status = GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(context.applicationContext)
        return status == ConnectionResult.SUCCESS
    }

    /**
     * Builds the standard Android Google account chooser Intent so the user can pick
     * which Google account to connect (or switch to another Google account).
     */
    fun createAccountPickerIntent(currentEmail: String? = null): Intent {
        val selectedAccount = currentEmail?.takeIf { it.isNotBlank() }?.let {
            Account(it, GOOGLE_ACCOUNT_TYPE)
        }
        return AccountManager.newChooseAccountIntent(
            selectedAccount,
            null,
            arrayOf(GOOGLE_ACCOUNT_TYPE),
            null,
            null,
            null,
            null
        )
    }

    suspend fun requestAuthorization(accountEmail: String? = accountEmailProvider()): GoogleAuthResult {
        if (!isPlayServicesAvailable()) {
            return GoogleAuthResult.Error(
                "Google Play Services is required for Google Sheets sync on this device."
            )
        }
        return try {
            val requestBuilder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            if (!accountEmail.isNullOrBlank()) {
                requestBuilder.setAccount(Account(accountEmail, GOOGLE_ACCOUNT_TYPE))
            }
            val result = authClient.authorize(requestBuilder.build()).await()
            when {
                result.hasResolution() && result.pendingIntent != null -> {
                    GoogleAuthResult.NeedsConsent(result.pendingIntent!!)
                }
                !result.accessToken.isNullOrBlank() -> {
                    lastAccessToken = result.accessToken
                    GoogleAuthResult.Authorized(result.accessToken!!)
                }
                else -> {
                    GoogleAuthResult.Error("Google authorization did not return an access token.")
                }
            }
        } catch (e: ApiException) {
            val transient = e.statusCode == 7 /* NETWORK_ERROR */ || e.statusCode == 8 /* INTERNAL_ERROR */
            val friendly = when (e.statusCode) {
                10 -> "OAuth client not configured for this build's SHA-1 fingerprint (DEVELOPER_ERROR). See README for setup."
                7 -> "Network unavailable while contacting Google."
                12501 -> "Google sign-in was cancelled."
                else -> "Google authorization failed (code ${e.statusCode}): ${e.localizedMessage ?: "unknown error"}"
            }
            GoogleAuthResult.Error(friendly, isTransient = transient)
        } catch (e: Exception) {
            GoogleAuthResult.Error(
                e.localizedMessage ?: "Unable to authorize with Google.",
                isTransient = true
            )
        }
    }

    override suspend fun getAccessTokenSilently(): GoogleAuthResult =
        requestAuthorization(accountEmailProvider())

    fun handleAuthorizationResultIntent(data: Intent?): GoogleAuthResult {
        if (data == null) {
            return GoogleAuthResult.Error("Google authorization was cancelled.")
        }
        return try {
            val result = authClient.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                lastAccessToken = token
                GoogleAuthResult.Authorized(token)
            } else {
                GoogleAuthResult.Error("Google authorization completed without an access token.")
            }
        } catch (e: ApiException) {
            GoogleAuthResult.Error("Authorization failed (code ${e.statusCode}): ${e.localizedMessage ?: "unknown error"}")
        } catch (e: Exception) {
            GoogleAuthResult.Error(e.localizedMessage ?: "Unable to read Google authorization result.")
        }
    }

    /**
     * Signs out of Google Play Services Identity and best-effort revokes the active OAuth token
     * so the user can cleanly disconnect and reconnect with a different Google account.
     */
    suspend fun signOutAndRevoke(accountEmail: String? = accountEmailProvider()) {
        val tokenToRevoke = lastAccessToken
        lastAccessToken = null
        runCatching {
            if (isPlayServicesAvailable()) {
                signInClient.signOut().await()
            }
        }
        if (!tokenToRevoke.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = URLEncoder.encode(tokenToRevoke, "UTF-8")
                    val conn = (URL("https://oauth2.googleapis.com/revoke?token=$encoded").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 5_000
                        readTimeout = 5_000
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    }
                    try {
                        conn.responseCode
                    } finally {
                        conn.disconnect()
                    }
                }
            }
        }
        // Clear any cached Play Services token for the disconnected account if present
        if (!accountEmail.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (!tokenToRevoke.isNullOrBlank()) {
                        com.google.android.gms.auth.GoogleAuthUtil.clearToken(
                            context.applicationContext,
                            tokenToRevoke
                        )
                    }
                }
            }
        }
    }

    companion object {
        /** Least-privilege scope: access only files created or opened by BrewLog. */
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}
