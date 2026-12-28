package com.example.campusmate

import android.os.Bundle
import android.util.Log
import android.util.Patterns
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityRegisterBinding
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class RegisterActivity : BaseActivity() {

    override val requiresSignIn = false

    private lateinit var b: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRegisterBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)
        b.btnCreate.setOnClickListener { register() }
    }

    private fun register() {
        val name = b.etName.text.toString().trim()
        val email = b.etEmail.text.toString().trim()
        val password = b.etPassword.text.toString()

        val valid = listOf(
            b.tilName.check(name.isNotEmpty(), R.string.error_name),
            b.tilEmail.check(Patterns.EMAIL_ADDRESS.matcher(email).matches(), R.string.error_email),
            b.tilPassword.check(password.length >= 6, R.string.error_password_short),
            b.tilConfirm.check(password == b.etConfirm.text.toString(), R.string.error_password_match),
        ).all { it }
        if (!valid) return

        setBusy(true)
        lifecycleScope.launch {
            try {
                val user = FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password).await().user!!
                try {
                    user.updateProfile(userProfileChangeRequest { displayName = name }).await()
                    user.getIdToken(true).await() // the new token carries the name to the PHP API
                } catch (e: FirebaseException) {
                    // The account exists; the name can still be changed on the Profile page.
                    Log.e("RegisterActivity", "Could not save the name", e)
                }
                openAsRoot(DashboardActivity::class.java)
            } catch (e: FirebaseException) {
                Log.e("RegisterActivity", "Registration failed", e)
                Snackbar.make(b.root, authErrorMessage(e), Snackbar.LENGTH_LONG).show()
                setBusy(false)
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        b.progress.showProgress(busy)
        b.btnCreate.isEnabled = !busy
    }
}
