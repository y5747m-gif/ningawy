package com.faresblur.app.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Threading contract for the whole app.
 *
 * Inference, database and I/O work never run on [main]; the UI only ever sees
 * state snapshots. Keeping this behind an interface makes the pipeline
 * testable on the JVM without Android.
 */
interface FaresDispatchers {
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

object DefaultFaresDispatchers : FaresDispatchers {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val io: CoroutineDispatcher = Dispatchers.IO
}

/** Infrastructure that owns the wall clock, injectable for deterministic tests. */
fun interface Clock {
    fun nowMillis(): Long

    companion object {
        val SYSTEM: Clock = Clock { System.currentTimeMillis() }
    }
}
