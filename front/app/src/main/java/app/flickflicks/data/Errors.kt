package app.flickflicks.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code

/**
 * Turns Firebase errors into short sentences for the user. Callers can override the message of a
 * function error code when the context gives it a more precise meaning (for example a username that
 * is already taken during sign-up).
 */
fun Throwable.userMessage(overrides: Map<Code, String> = emptyMap()): String = when (this) {
    is FirebaseFunctionsException -> overrides[code] ?: when (code) {
        Code.ALREADY_EXISTS -> "That already exists."
        Code.NOT_FOUND -> "Nothing was found with that name."
        Code.PERMISSION_DENIED -> "You are not allowed to do that."
        Code.FAILED_PRECONDITION -> "This movie night has already moved on."
        Code.INVALID_ARGUMENT -> "Some of the information is not valid."
        Code.RESOURCE_EXHAUSTED -> "Too many pending invitations for this night."
        Code.UNAUTHENTICATED -> "Please sign in again."
        Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> "The service is unavailable. Try again in a moment."
        else -> "Something went wrong. Try again."
    }
    is FirebaseAuthWeakPasswordException -> "Choose a password of at least 6 characters."
    is FirebaseAuthUserCollisionException -> "An account already uses this email."
    is FirebaseAuthInvalidUserException -> "No account matches this email."
    is FirebaseAuthInvalidCredentialsException -> "The email or the password is not correct."
    is FirebaseAuthRecentLoginRequiredException -> "For your security, sign in again and retry."
    is FirebaseAuthException -> "Sign-in failed. Try again."
    is FirebaseNetworkException -> "No connection to the server. Check your network."
    else -> "Something went wrong. Try again."
}
