package com.krossshield.krosstest.test

import com.krossshield.krosstest.KrossShieldPolicy
import com.krossshield.krosstest.composition.KrossShieldScope
import com.krossshield.krosstest.composition.krosstest
import com.krossshield.krosstest.retry.ExponentialBackoff
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Convenience builders for creating [KrossShieldPolicy] instances with common test configurations.
 *
 * These builders reduce boilerplate in tests by providing sensible defaults for resilience policies.
 */
object PolicyBuilders {

    /**
     * Creates a [KrossShieldPolicy] with a retry policy configured for fast testing.
     *
     * **Default configuration:**
     * - `maxAttempts = 3`
     * - `backoffStrategy = ExponentialBackoff(initialDelay = 10ms, maxDelay = 100ms, factor = 2.0)`
     * - `shouldRetry = { true }` (retries all exceptions)
     *
     * @param scope The [KrossShieldScope] for the policy (typically a [TestKrossShieldScope]).
     * @param maxAttempts Maximum number of retry attempts. Default is 3.
     * @param initialDelay Initial backoff delay. Default is 10ms.
     * @param maxDelay Maximum backoff delay. Default is 100ms.
     * @param shouldRetry Predicate to determine if an exception should trigger a retry. Default retries all.
     * @return A configured [KrossShieldPolicy] with retry.
     */
    fun retryPolicy(
        scope: KrossShieldScope,
        maxAttempts: Int = 3,
        initialDelay: Duration = 10.milliseconds,
        maxDelay: Duration = 100.milliseconds,
        shouldRetry: (Throwable) -> Boolean = { true }
    ): KrossShieldPolicy = krosstest(scope) {
        retry {
            this.maxAttempts = maxAttempts
            this.shouldRetry = shouldRetry
            this.backoffStrategy = ExponentialBackoff(
                initialDelay = initialDelay,
                maxDelay = maxDelay,
                factor = 2.0
            )
        }
    }

    /**
     * Creates a [KrossShieldPolicy] with a timeout policy configured for fast testing.
     *
     * **Default configuration:**
     * - `timeout = 1.second`
     *
     * @param scope The [KrossShieldScope] for the policy.
     * @param timeout The timeout duration. Default is 1 second.
     * @return A configured [KrossShieldPolicy] with timeout.
     */
    fun timeoutPolicy(
        scope: KrossShieldScope,
        timeout: Duration = 1.seconds
    ): KrossShieldPolicy = krosstest(scope) {
        timeout { this.timeout = timeout }
    }

    /**
     * Creates a [KrossShieldPolicy] with a circuit breaker configured for fast testing.
     *
     * **Default configuration:**
     * - `failureThreshold = 3`
     * - `successThreshold = 2`
     * - `halfOpenMaxCalls = 1`
     * - `timeout = 5.seconds`
     *
     * @param scope The [KrossShieldScope] for the policy.
     * @param failureThreshold Number of failures to open the circuit. Default is 3.
     * @param successThreshold Number of successes to close the circuit from half-open. Default is 2.
     * @param timeout Duration the circuit stays open. Default is 5 seconds.
     * @return A configured [KrossShieldPolicy] with circuit breaker.
     */
    fun circuitBreakerPolicy(
        scope: KrossShieldScope,
        failureThreshold: Int = 3,
        successThreshold: Int = 2,
        timeout: Duration = 5.seconds
    ): KrossShieldPolicy = krosstest(scope) {
        circuitBreaker {
            this.failureThreshold = failureThreshold
            this.successThreshold = successThreshold
            this.halfOpenMaxCalls = 1
            this.timeout = timeout
        }
    }

    /**
     * Creates a [KrossShieldPolicy] with a bulkhead configured for fast testing.
     *
     * **Default configuration:**
     * - `maxConcurrentCalls = 2`
     * - `maxWaitingCalls = 4`
     *
     * @param scope The [KrossShieldScope] for the policy.
     * @param maxConcurrentCalls Maximum number of concurrent executions. Default is 2.
     * @param maxWaitingCalls Maximum number of waiting calls. Default is 4.
     * @return A configured [KrossShieldPolicy] with bulkhead.
     */
    fun bulkheadPolicy(
        scope: KrossShieldScope,
        maxConcurrentCalls: Int = 2,
        maxWaitingCalls: Int = 4
    ): KrossShieldPolicy = krosstest(scope) {
        bulkhead {
            this.maxConcurrentCalls = maxConcurrentCalls
            this.maxWaitingCalls = maxWaitingCalls
        }
    }

    /**
     * Creates a [KrossShieldPolicy] with a rate limiter configured for fast testing.
     *
     * **Default configuration:**
     * - `maxCalls = 5`
     * - `period = 1.second`
     *
     * @param scope The [KrossShieldScope] for the policy.
     * @param maxCalls Maximum number of calls allowed in the period. Default is 5.
     * @param period Time period for rate limiting. Default is 1 second.
     * @return A configured [KrossShieldPolicy] with rate limiter.
     */
    fun rateLimiterPolicy(
        scope: KrossShieldScope,
        maxCalls: Int = 5,
        period: Duration = 1.seconds
    ): KrossShieldPolicy = krosstest(scope) {
        rateLimiter {
            this.maxCalls = maxCalls
            this.period = period
        }
    }
}
