package com.example.campusmate

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

/** Turns a Firebase error into a message a student can act on. */
fun authErrorMessage(error: Throwable): Int = when (error) {
    is FirebaseAuthWeakPasswordException -> R.string.error_password_short // must come before its parent class below
    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> R.string.error_wrong_login
    is FirebaseAuthUserCollisionException -> R.string.error_email_used
    is FirebaseTooManyRequestsException -> R.string.error_too_many
    is FirebaseNetworkException -> R.string.error_connection
    else -> R.string.error_sign_in
}
