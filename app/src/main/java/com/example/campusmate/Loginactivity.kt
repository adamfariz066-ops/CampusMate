package com.example.campusmate

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.campusmate.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnLogin.setOnClickListener { signIn() }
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

        // TODO: tukar kepada FirebaseAuth.signInWithEmailAndPassword(...)
        Toast.makeText(this, "Signed in as $email", Toast.LENGTH_SHORT).show()
    }
}