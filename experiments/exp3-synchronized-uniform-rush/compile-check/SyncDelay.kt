// Criterion 1 compile check, file A: a suspension point (delay) inside synchronized.
// Expected (student prediction): kotlinc REFUSES to compile this file.

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

val lock = Any()

suspend fun holdLockAndSuspend() {
    synchronized(lock) {
        delay(1)   // suspends while holding a JVM monitor
    }
}

fun main() = runBlocking { holdLockAndSuspend() }
