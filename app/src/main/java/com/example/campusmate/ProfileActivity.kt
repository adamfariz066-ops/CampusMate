package com.example.campusmate

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityProfileBinding
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class ProfileActivity : BaseActivity() {

    private lateinit var b: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityProfileBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)
        b.tvEmail.text = FirebaseAuth.getInstance().currentUser?.email
        b.btnSaveName.setOnClickListener { saveName() }
        b.btnMine.setOnClickListener { startActivity(RecordListActivity.intent(this, mine = true)) }
        b.btnAbout.setOnClickListener { startActivity(Intent(this, AboutActivity::class.java)) }
        b.btnSignOut.setOnClickListener { signOut() }
        load(fillName = savedInstanceState == null)
    }

    private fun load(fillName: Boolean) {
        setBusy(true)
        callApi(onError = {
            setBusy(false)
            b.btnSaveName.isEnabled = false
            b.error.show(R.string.load_failed, it.message) { load(fillName) }
        }) {
            show(ApiClient.profile(), fillName)
            setBusy(false)
        }
    }

    private fun show(profile: UserProfile, fillName: Boolean) {
        if (fillName) b.etName.setText(profile.displayName)
        b.tvRole.text = getString(R.string.role, getString(if (profile.isAdmin) R.string.role_admin else R.string.role_student))
    }

    private fun saveName() {
        val name = b.etName.text.toString().trim()
        if (!b.tilName.check(name.isNotEmpty(), R.string.error_name)) return
        b.error.hide()
        setBusy(true)
        callApi(onError = {
            setBusy(false)
            b.error.show(R.string.save_failed, it.message, onCancel = {}, onRetry = ::saveName)
        }) {
            show(ApiClient.updateName(name), fillName = true)
            setBusy(false)
            Snackbar.make(b.root, R.string.name_saved, Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun setBusy(busy: Boolean) {
        b.progress.showProgress(busy)
        b.btnSaveName.isEnabled = !busy
    }

    private fun signOut() {
        b.btnSignOut.isEnabled = false
        FirebaseAuth.getInstance().signOut()
        lifecycleScope.launch {
            try {
                // Lets the next person choose a different Google account.
                CredentialManager.create(this@ProfileActivity).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: ClearCredentialException) {
                Log.w("ProfileActivity", "Could not clear the Google account choice", e)
            }
            openAsRoot(LoginActivity::class.java)
        }
    }
}
