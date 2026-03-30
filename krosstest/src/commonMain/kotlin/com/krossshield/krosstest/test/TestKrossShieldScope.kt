package com.krossshield.krosstest.test

import com.krossshield.krosstest.composition.KrossShieldScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * A [KrossShieldScope] factory for testing.
 *
 * Use this in unit tests to create krosstest policies without needing a real application scope.
 * The returned [KrossShieldScope] can be closed to cancel all policies and operations.
 *
 * **Example:**
 * ```kotlin
 * @Test
 * fun `test retry policy`() = runTest {
 *     val testScope = TestKrossShieldScope()
 *     val policy = krosstest(testScope) {
 *         retry { maxAttempts = 3 }
 *     }
 *     // ... test logic
 *     testScope.close() // cleanup
 * }
 * ```
 *
 * @param dispatcher The [CoroutineDispatcher] for the scope. Defaults to [Dispatchers.Default].
 * @return A [KrossShieldScope] instance for testing.
 */
fun TestKrossShieldScope(dispatcher: CoroutineDispatcher = Dispatchers.Default): KrossShieldScope {
    return KrossShieldScope(dispatcher)
}
