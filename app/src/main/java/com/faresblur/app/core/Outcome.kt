package com.faresblur.app.core

/**
 * Explicit success/failure envelope used by every subsystem so that a broken
 * engine surfaces as a visible degradation instead of an optimistic default.
 */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val reason: String, val cause: Throwable? = null) : Outcome<Nothing>

    val isSuccess: Boolean get() = this is Success

    fun valueOrNull(): T? = (this as? Success)?.value
}

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

inline fun <T> Outcome<T>.onFailure(action: (String) -> Unit): Outcome<T> {
    if (this is Outcome.Failure) action(reason)
    return this
}
