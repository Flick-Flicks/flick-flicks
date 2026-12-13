package app.flickflicks.navigation

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code

internal fun Throwable.userMessage(fallback: String): String = when (this) {
    is FirebaseNetworkException -> "Check your connection and try again."
    is FirebaseAuthException -> when (errorCode) {
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" -> "Check your username or email and password."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already uses this email."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
        "ERROR_REQUIRES_RECENT_LOGIN" -> "Sign in again before changing your account."
        else -> fallback
    }
    is FirebaseFunctionsException -> when (code) {
        Code.ALREADY_EXISTS -> "This username is already taken."
        Code.UNAUTHENTICATED -> "Check your username or email and password."
        Code.PERMISSION_DENIED -> "You don’t have permission to do that."
        Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> "The service is temporarily unavailable. Try again."
        Code.RESOURCE_EXHAUSTED -> "Try again in a moment."
        else -> fallback
    }
    else -> fallback
}
