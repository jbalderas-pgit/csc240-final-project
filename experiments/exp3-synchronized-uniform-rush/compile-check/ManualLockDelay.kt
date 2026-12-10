// Criterion 1 compile check, file C: the same suspension point with a MANUAL lock()/unlock()
// pair instead of withLock. Student prediction: COMPILES (exit 0), because the compiler
// recognizes withLock/synchronized by name rather than analyzing lock()/unlock() calls.

import java.util.concurrent.locks.ReentrantLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

val lock = ReentrantLock()

suspend fun holdLockAndSuspend() {
    lock.lock()
    try {
        delay(1)   // suspends while holding a ReentrantLock, written by hand
    } finally {
        lock.unlock()
    }
}

fun main() = runBlocking { holdLockAndSuspend() }
