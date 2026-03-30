# KrossShield

[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-blue.svg)](https://kotlinlang.org/docs/multiplatform.html)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

**KrossShield** is a comprehensive Kotlin Multiplatform resilience library designed to build robust, fault-tolerant applications. It provides a declarative DSL to compose multiple resilience patterns—Timeout, Retry, Circuit Breaker, Rate Limiter, Bulkhead, Hedging, Cache, and Fallback—while offering rich telemetry through structured event streams.

## 🚀 Why KrossShield?

In distributed systems, failures are inevitable. Network timeouts, service degradation, rate limits, and unexpected load spikes can compromise your application's reliability. KrossShield empowers developers to implement enterprise-grade resilience patterns with minimal boilerplate, ensuring your applications stay responsive and stable under adverse conditions.

### Key Benefits

- **🔧 Declarative Composition**: Chain resilience patterns intuitively using a clean DSL
- **📊 Rich Telemetry**: Observe real-time events via Flow for monitoring and debugging
- **🎯 Kotlin Multiplatform**: Share resilience logic across Android, iOS, JVM, and Web platforms
- **⚡ High Performance**: Minimal overhead with coroutine-native implementation
- **🧪 Testable**: Comprehensive testing utilities with fault injection capabilities

## 📦 Installation

```kotlin
// build.gradle.kts
dependencies {
    implementation("io.github.krossshield.krossshield:krossshield:1.4.0-ALPHA01")
    
    // For testing
    testImplementation("io.github.krossshield.krossshield:krosstest:1.4.0-ALPHA01")
}
```

## 🎯 Quick Start

Create a resilient policy in seconds:

```kotlin
import com.krossshield.krossshield.composition.krossshield
import com.krossshield.krossshield.retry.ExponentialBackoff
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.milliseconds

// Define your resilience strategy
val userApiPolicy = krossshield {
    timeout { timeout = 2.seconds }
    retry {
        maxAttempts = 3
        backoffStrategy = ExponentialBackoff(initialDelay = 100.milliseconds)
        shouldRetry = { it is IOException } // Only retry network errors
    }
    circuitBreaker {
        failureThreshold = 5
        successThreshold = 2
        timeout = 30.seconds
    }
    rateLimiter {
        maxCalls = 100
        period = 1.seconds
    }
    fallback { error ->
        logger.warn("API call failed, using fallback", error)
        getDefaultUser()
    }
}

// Execute with resilience
suspend fun fetchUser(id: String): User = userApiPolicy.execute {
    userService.getUser(id) // Your actual API call
}
```

## 📡 Real-time Telemetry

Monitor your resilience patterns in real-time:

```kotlin
// Subscribe to telemetry events
val telemetryJob = scope.launch {
    userApiPolicy.events.collect { event ->
        when (event) {
            is RetryAttempt -> logger.info("Retry attempt ${event.attempt} after ${event.error}")
            is CircuitStateChanged -> logger.warn("Circuit breaker: ${event.from} → ${event.to}")
            is RateLimited -> logger.info("Rate limited, waiting ${event.waitTime}")
            is CacheHit -> metrics.increment("cache.hits")
            is CacheMiss -> metrics.increment("cache.misses")
            is TimeoutTriggered -> logger.error("Operation timed out after ${event.timeout}")
            is FallbackTriggered -> metrics.increment("fallback.usage")
            is OperationSuccess -> metrics.record("operation.duration", event.duration)
            is OperationFailure -> metrics.record("operation.errors", 1)
        }
    }
}
```

## 🏗️ Architecture Overview

KrossShield follows a layered composition model where policies wrap your business logic like protective shields:

```
┌─────────────────────────────────────────────────────────────┐
│                    Fallback (Outermost)                      │
├─────────────────────────────────────────────────────────────┤
│                        Cache                                 │
├─────────────────────────────────────────────────────────────┤
│                      Coalescing                              │
├─────────────────────────────────────────────────────────────┤
│                       Timeout                                │
├─────────────────────────────────────────────────────────────┤
│                         Retry                                │
├─────────────────────────────────────────────────────────────┤
│                   Circuit Breaker                            │
├─────────────────────────────────────────────────────────────┤
│                    Rate Limiter                              │
├─────────────────────────────────────────────────────────────┤
│                      Bulkhead                                │
├─────────────────────────────────────────────────────────────┤
│                       Hedging                                │
├─────────────────────────────────────────────────────────────┤
│                 Your Business Logic                          │
└─────────────────────────────────────────────────────────────┘
```

### Custom Composition Order

Tailor the policy chain to your specific needs:

```kotlin
import com.krossshield.krossshield.composition.OrderablePolicyType

val customPolicy = krossshield {
    compositionOrder(listOf(
        OrderablePolicyType.CACHE,        // Check cache first
        OrderablePolicyType.TIMEOUT,      // Apply timeout early
        OrderablePolicyType.RETRY,        // Retry on failures
        OrderablePolicyType.CIRCUIT_BREAKER,
        OrderablePolicyType.RATE_LIMITER,
        OrderablePolicyType.BULKHEAD
    ))
    // Configure your policies...
}
```

## 🛡️ Resilience Patterns

### ⏱️ Timeout
Prevent operations from running indefinitely:

```kotlin
krossshield {
    timeout {
        timeout = 3.seconds
        onTimeout = { 
            metrics.increment("timeouts")
            logger.warn("Operation timed out")
        }
    }
}
```

### 🔄 Retry
Handle transient failures intelligently:

```kotlin
import com.krossshield.krossshield.retry.*

krossshield {
    retry {
        maxAttempts = 4
        shouldRetry = { error -> 
            error is IOException || error is TimeoutException
        }
        shouldRetryResult = { result ->
            (result as? HttpResponse)?.status?.isSuccess == false
        }
        perAttemptTimeout = 5.seconds
        backoffStrategy = ExponentialBackoff(
            initialDelay = 200.milliseconds,
            maxDelay = 5.seconds,
            factor = 2.0,
            jitter = true
        )
        onRetry = { attempt, error ->
            logger.info("Retry attempt $attempt for ${error::class.simpleName}")
        }
    }
}
```

### ⚡ Circuit Breaker
Protect failing services from cascading failures:

```kotlin
krossshield {
    circuitBreaker {
        failureThreshold = 5
        successThreshold = 2
        halfOpenMaxCalls = 3
        timeout = 60.seconds
        slidingWindow = 30.seconds // Time-based failure window
        
        onStateChange = { from, to ->
            logger.warn("Circuit breaker: $from → $to")
            metrics.gauge("circuit.state", if (to == CircuitState.OPEN) 1 else 0)
        }
    }
}
```

### 🚦 Rate Limiter
Control request rates to prevent overwhelming services:

```kotlin
krossshield {
    rateLimiter {
        maxCalls = 100
        period = 1.seconds
        timeoutWhenLimited = 5.seconds
        onRateLimited = { waitTime ->
            logger.info("Rate limited, wait time: $waitTime")
            metrics.increment("rate.limited")
        }
    }
}
```

### 🛡️ Bulkhead
Limit concurrent executions and resource usage:

```kotlin
krossshield {
    bulkhead {
        maxConcurrentCalls = 10
        maxWaitingCalls = 50
        timeout = 2.seconds
        onRejected = { reason ->
            logger.warn("Bulkhead rejected: $reason")
            metrics.increment("bulkhead.rejections")
        }
    }
}
```

### 🎯 Hedging
Reduce tail latency by running parallel attempts:

```kotlin
krossshield {
    hedging {
        attempts = 3
        stagger = 50.milliseconds
        onSuccess = { attemptIndex, duration ->
            logger.info("Hedging succeeded on attempt $attemptIndex in $duration")
        }
    }
}
```

### 💾 Cache
Reduce latency and load with intelligent caching:

```kotlin
krossshield {
    cache {
        keyProvider = { "user:$userId" }
        ttl = 30.minutes
        maxSize = 1000
        onEvicted = { key, value, reason ->
            logger.debug("Cache evicted: $key ($reason)")
        }
    }
}

// Manual cache management
policy.cacheHandle?.let { cache ->
    cache.invalidate("user:123")
    cache.invalidatePrefix("user:")
    cache.clear()
}
```

### 🔄 Coalescing
Deduplicate concurrent in-flight requests:

```kotlin
krossshield {
    coalesce {
        keyProvider = { "profile:$userId" }
        onCoalesced = { key, waitingCount ->
            logger.info("Coalesced $waitingCount requests for key: $key")
        }
    }
}
```

### 🛡️ Fallback
Graceful degradation when all else fails:

```kotlin
krossshield {
    fallback { error ->
        logger.error("All resilience patterns failed, using fallback", error)
        when (error) {
            is TimeoutException -> getDefaultUser()
            is NetworkException -> getCachedUser()
            else -> createGuestUser()
        }
    }
}
```

## 🏥 Health Monitoring

Build health check endpoints with ease:

```kotlin
suspend fun healthCheck(): HealthStatus {
    val snapshot = userApiPolicy.getHealthSnapshot()
    
    val circuitHealthy = snapshot.circuitBreaker?.state != CircuitState.OPEN
    val bulkheadUtilization = snapshot.bulkhead?.let { 
        it.activeConcurrentCalls.toFloat() / it.maxConcurrentCalls 
    } ?: 0f
    
    return HealthStatus(
        healthy = circuitHealthy && bulkheadUtilization < 0.8,
        details = mapOf(
            "circuit.state" to snapshot.circuitBreaker?.state?.name,
            "circuit.failures" to snapshot.circuitBreaker?.failureCount,
            "bulkhead.active" to snapshot.bulkhead?.activeConcurrentCalls,
            "bulkhead.utilization" to bulkheadUtilization
        )
    )
}
```

## 🧪 Testing with Krosstest

The `krosstest` module provides powerful testing utilities:

### Fault Injection

```kotlin
import com.krossshield.krosstest.FaultInjector
import kotlin.time.Duration.Companion.milliseconds

@Test
fun `test resilience with intermittent failures`() = runTest {
    val injector = FaultInjector.builder()
        .failureRate(0.3)           // 30% failure rate
        .delay(50.milliseconds)     // Add realistic delays
        .delayJitter(true)           // Randomize delays
        .exception { NetworkException("Simulated failure") }
        .build()
    
    val policy = PolicyBuilders.retryPolicy(scope, maxAttempts = 5)
    
    val result = policy.execute {
        injector.execute { "success" }
    }
    
    assertEquals("success", result)
}
```

### Test Scopes and Builders

```kotlin
import com.krossshield.krosstest.TestKrossShieldScope
import com.krossshield.krosstest.PolicyBuilders

@Test
fun `test circuit breaker behavior`() = runTest {
    val scope = TestKrossShieldScope(this)
    val policy = PolicyBuilders.circuitBreakerPolicy(
        scope,
        failureThreshold = 3,
        successThreshold = 2
    )
    
    // Trigger failures
    repeat(3) {
        assertFailsWith<NetworkException> {
            policy.execute { throw NetworkException() }
        }
    }
    
    // Circuit should be open now
    assertFailsWith<CircuitBreakerOpenException> {
        policy.execute { "success" }
    }
}
```

## 📱 Platform Examples

### Android Compose

```kotlin
@Composable
fun UserProfileScreen(userId: String) {
    val userPolicy = remember {
        krossshield {
            cache { keyProvider = { "user:$userId" }; ttl = 30.minutes }
            timeout { timeout = 2.seconds }
            retry { maxAttempts = 3 }
            fallback { User.guest() }
        }
    }
    
    val userState = produceState<User?>(null, userId) {
        value = userPolicy.execute { userService.getUser(userId) }
    }
    
    when (val user = userState.value) {
        null -> CircularProgressIndicator()
        else -> UserProfileContent(user)
    }
}
```

### iOS (Swift)

```swift
import KrossShield

class UserService {
    let policy = KrossShieldPolicy { policy in
        policy.timeout { $0.timeout = 2.0 }
        policy.retry { retry in
            retry.maxAttempts = 3
            retry.backoffStrategy = ExponentialBackoff(
                initialDelay: 0.1,
                maxDelay: 1.0,
                factor: 2.0
            )
        }
    }
    
    func getUser(id: String) async throws -> User {
        try await policy.execute {
            try await apiClient.getUser(id: id)
        }
    }
}
```

## 🎯 Best Practices

### 📋 Strategy Selection

| Scenario | Recommended Patterns |
|----------|---------------------|
| **External API Calls** | Timeout + Retry + Circuit Breaker + Rate Limiter |
| **Database Operations** | Bulkhead + Timeout + Retry |
| **Cache-Heavy Reads** | Cache + Coalescing + Fallback |
| **Critical Paths** | Hedging + Timeout + Circuit Breaker |
| **High-Volume Services** | Rate Limiter + Bulkhead + Cache |

### ⚡ Performance Tips

1. **Timeout First**: Place timeout early in the chain to fail fast
2. **Selective Retry**: Only retry transient errors (5xx, network issues)
3. **Cache Wisely**: Cache idempotent reads with appropriate TTL
4. **Bulkhead Sizing**: Set limits based on your resource capacity
5. **Monitor Everything**: Track all telemetry events for optimization

### 🚨 Common Pitfalls

- **Over-retrying**: Avoid retrying client errors (4xx)
- **Circuit Breaker Tuning**: Set thresholds based on real failure patterns
- **Cache Stampede**: Use coalescing for hot keys
- **Hedging Overuse**: Can increase load significantly
- **Timeout Conflicts**: Understand timeout vs retry ordering

## 🔧 Advanced Configuration

### Custom Backoff Strategies

```kotlin
class AdaptiveBackoff : BackoffStrategy {
    override suspend fun delay(attempt: Int): Duration {
        val baseDelay = 100.milliseconds * (1.2.pow(attempt))
        val jitter = (0..50).random().milliseconds
        return (baseDelay + jitter).coerceAtMost(5.seconds)
    }
}

krossshield {
    retry {
        backoffStrategy = AdaptiveBackoff()
        maxAttempts = 10
    }
}
```

### Shared Bulkheads

```kotlin
val bulkheadRegistry = BulkheadRegistry()

// Database operations share the same bulkhead
val dbPolicy = krossshield {
    bulkheadNamed(bulkheadRegistry, "database") {
        maxConcurrentCalls = 20
        maxWaitingCalls = 100
    }
}

val cachePolicy = krossshield {
    bulkheadNamed(bulkheadRegistry, "database") { // Same pool
        maxConcurrentCalls = 20
        maxWaitingCalls = 100
    }
}
```

### Custom Cache Implementation

```kotlin
class RedisCachePolicy<K, V>(
    private val redis: RedisClient,
    private val ttl: Duration
) : CachePolicy<K, V> {
    
    override suspend fun get(key: K): V? {
        return redis.get<V>(key.toString())
    }
    
    override suspend fun put(key: K, value: V) {
        redis.setex(key.toString(), ttl.inWholeSeconds, value)
    }
    
    override suspend fun invalidate(key: K) {
        redis.del(key.toString())
    }
}
```

## 📊 Metrics Integration

### Micrometer Integration

```kotlin
class MetricsCollector {
    private val registry = Metrics.globalRegistry
    
    fun collectEvents(policy: KrossShieldPolicy<*>) {
        scope.launch {
            policy.events.collect { event ->
                when (event) {
                    is OperationSuccess -> {
                        registry.timer("operation.duration")
                            .record(event.duration.inWholeMilliseconds, TimeUnit.MILLISECONDS)
                    }
                    is OperationFailure -> {
                        registry.counter("operation.errors").increment()
                    }
                    is RetryAttempt -> {
                        registry.counter("retry.attempts").increment()
                    }
                    // ... more events
                }
            }
        }
    }
}
```

### Development Setup

```bash
git clone https://github.com/shubham230523/KrossShield.git
cd KrossShield
./gradlew build
```

### Running Tests

```bash
# All tests
./gradlew test

# Specific platform tests
./gradlew :androidApp:test
./gradlew :shared:jvmTest
./gradlew :shared:iosSimulatorArm64Test
```
