// Criterion 1 compile check, file B: the same suspension point inside ReentrantLock.withLock.
// Expected (student prediction): kotlinc COMPILES this file; no compiler check protects it.

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

val lock = ReentrantLock()

suspend fun holdLockAndSuspend() {
    lock.withLock {
        delay(1)   // suspends while holding a ReentrantLock
    }
}

fun main() = runBlocking { holdLockAndSuspend() }
