package com.example.campusmate

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

abstract class BaseActivity : AppCompatActivity() {

    /** Screens that can be opened without an account override this. */
    protected open val requiresSignIn = true

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
    }

    override fun onStart() {
        super.onStart()
        if (requiresSignIn && FirebaseAuth.getInstance().currentUser == null) openAsRoot(LoginActivity::class.java)
    }

    /** Shows the layout, keeping it clear of the system bars and the keyboard. */
    protected fun setScreen(root: View, toolbar: MaterialToolbar? = null, canGoBack: Boolean = true) {
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val space = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(space.left, space.top, space.right, space.bottom)
            WindowInsetsCompat.CONSUMED
        }
        if (canGoBack) toolbar?.setNavigationOnClickListener { finish() }
    }

    protected fun openAsRoot(screen: Class<*>) {
        startActivity(Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** Runs a request and sends any failure to [onError]. It is cancelled when the screen closes. */
    protected fun callApi(onError: (ApiException) -> Unit, block: suspend () -> Unit): Job = lifecycleScope.launch {
        try {
            block()
        } catch (e: ApiException) {
            onError(e)
        }
    }
}
