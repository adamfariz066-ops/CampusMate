package com.example.campusmate

import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityLoginBinding
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val credentialManager by lazy { CredentialManager.create(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnLogin.setOnClickListener { signIn() }
        b.btnGoogle.setOnClickListener { signInWithGoogle() }
    }

    private fun signIn() {
        val email = b.etEmail.text.toString().trim()
        val pass = b.etPassword.text.toString()

        b.tilEmail.error = null
        b.tilPassword.error = null

        var ok = true
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.error = "Enter a valid email"
            ok = false
        }
        if (pass.length < 6) {
            b.tilPassword.error = "Password must be at least 6 characters"
            ok = false
        }
        if (!ok) return

        Toast.makeText(this, "Signed in as $email", Toast.LENGTH_SHORT).show()
    }

    private fun signInWithGoogle() {
        val option = GetSignInWithGoogleOption.Builder(
            getString(R.string.default_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        lifecycleScope.launch {
            try {
                val credential =
                    credentialManager.getCredential(this@LoginActivity, request).credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    firebaseAuthWithGoogle(idToken)
                } else {
                    Toast.makeText(this@LoginActivity, "Unexpected credential type", Toast.LENGTH_SHORT).show()
                }
            } catch (e: GetCredentialException) {
                Log.e("LoginActivity", "Google sign-in failed", e)
                Toast.makeText(this@LoginActivity, "Google sign-in failed: ${e.message}", Toast.LENGTH_LONG).show()
            } catch (e: GoogleIdTokenParsingException) {
                Log.e("LoginActivity", "Bad Google ID token", e)
            }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(firebaseCredential).addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                Toast.makeText(this, "Welcome ${auth.currentUser?.displayName}", Toast.LENGTH_SHORT).show()
                // TODO: open your home screen here, then finish()
            } else {
                Log.e("LoginActivity", "Firebase sign-in failed", task.exception)
                Toast.makeText(this, "Firebase sign-in failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
}