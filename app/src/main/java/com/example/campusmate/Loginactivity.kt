package com.example.campusmate

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import androidx.annotation.StringRes
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityLoginBinding
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LoginActivity : BaseActivity() {

    override val requiresSignIn = false

    private lateinit var b: ActivityLoginBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val credentialManager by lazy { CredentialManager.create(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (auth.currentUser != null) {
            openAsRoot(DashboardActivity::class.java)
            return
        }
        b = ActivityLoginBinding.inflate(layoutInflater)
        setScreen(b.root)

        b.btnLogin.setOnClickListener { signIn() }
        b.btnGoogle.setOnClickListener { signInWithGoogle() }
        b.btnRegister.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        b.btnForgot.setOnClickListener { sendPasswordReset() }
    }

    private fun isEmailValid(): Boolean =
        b.tilEmail.check(Patterns.EMAIL_ADDRESS.matcher(email()).matches(), R.string.error_email)

    private fun email() = b.etEmail.text.toString().trim()

    private fun signIn() {
        val pass = b.etPassword.text.toString()
        val emailOk = isEmailValid()
        val passwordOk = b.tilPassword.check(pass.isNotEmpty(), R.string.error_password_empty)
        if (!emailOk || !passwordOk) return

        setBusy(true)
        lifecycleScope.launch {
            try {
                auth.signInWithEmailAndPassword(email(), pass).await()
                openAsRoot(DashboardActivity::class.java)
            } catch (e: FirebaseException) {
                Log.e(TAG, "Email sign-in failed", e)
                showMessage(authErrorMessage(e))
            }
            setBusy(false)
        }
    }

    private fun sendPasswordReset() {
        if (!isEmailValid()) return
        setBusy(true)
        lifecycleScope.launch {
            // Same message whether or not the account exists, so the screen does not reveal who is registered.
            val sent = getString(R.string.reset_sent, email())
            val message = try {
                auth.sendPasswordResetEmail(email()).await()
                sent
            } catch (e: FirebaseAuthInvalidUserException) {
                sent
            } catch (e: FirebaseException) {
                Log.e(TAG, "Password reset failed", e)
                getString(authErrorMessage(e))
            }
            Snackbar.make(b.root, message, Snackbar.LENGTH_LONG).show()
            setBusy(false)
        }
    }

    private fun signInWithGoogle() {
        val option = GetSignInWithGoogleOption.Builder(getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        setBusy(true)
        lifecycleScope.launch {
            try {
                val credential = credentialManager.getCredential(this@LoginActivity, request).credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                    openAsRoot(DashboardActivity::class.java)
                } else {
                    showMessage(R.string.error_google)
                }
            } catch (e: GetCredentialCancellationException) {
                // The user closed the Google window, so there is nothing to report.
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Google sign-in failed", e)
                showMessage(R.string.error_google)
            } catch (e: GoogleIdTokenParsingException) {
                Log.e(TAG, "Bad Google ID token", e)
                showMessage(R.string.error_google)
            } catch (e: FirebaseException) {
                Log.e(TAG, "Firebase sign-in failed", e)
                showMessage(authErrorMessage(e))
            }
            setBusy(false)
        }
    }

    private fun showMessage(@StringRes message: Int) = Snackbar.make(b.root, message, Snackbar.LENGTH_LONG).show()

    private fun setBusy(busy: Boolean) {
        b.progress.showProgress(busy)
        listOf(b.btnLogin, b.btnGoogle, b.btnRegister, b.btnForgot).forEach { it.isEnabled = !busy }
    }

    private companion object {
        const val TAG = "LoginActivity"
    }
}
