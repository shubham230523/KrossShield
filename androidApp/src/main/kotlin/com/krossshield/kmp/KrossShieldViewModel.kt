package com.krossshield.kmp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krossshield.krossshield.composition.KrossShieldScope
import com.krossshield.krossshield.composition.krossshield
import com.krossshield.krossshield.fallback.FallbackConfig
import com.krossshield.krossshield.retry.ExponentialBackoff
import com.krossshield.krossshield.telemetry.KrossShieldEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class KrossShieldViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(KrossShieldUiState())
    val uiState: StateFlow<KrossShieldUiState> = _uiState.asStateFlow()

    /** Current resource id used for cache key (dynamic key via keyProvider). */
    private val _resourceId = MutableStateFlow("default")
    val resourceId: StateFlow<String> = _resourceId.asStateFlow()

    private val krossshieldScope = KrossShieldScope(dispatcher = Dispatchers.Default)

    private val policy = krossshield(krossshieldScope) {
        cache {
            key = "demo:default"
            keyProvider = { "demo:${_resourceId.value}" }
            ttl = 30.seconds
            cleanupInterval = 60.seconds
            cleanupBatch = 50
        }
        timeout { timeout = 2.seconds }
        retry {
            maxAttempts = 3
            perAttemptTimeout = 800.milliseconds
            backoffStrategy = ExponentialBackoff(initialDelay = 100.milliseconds)
            shouldRetry = { it is IllegalStateException }
        }
        circuitBreaker { failureThreshold = 3; successThreshold = 2; timeout = 10.seconds }
        bulkhead {
            maxConcurrentCalls = 4
            maxWaitingCalls = 8
        }
        hedging {
            attempts = 2
            stagger = 50.milliseconds
        }
        fallback(FallbackConfig { e -> "fallback: ${e.message}" })
    }

    init {
        refreshHealthSnapshot()
    }

    fun setResourceId(id: String) {
        _resourceId.value = id
    }

    fun executePolicy() {
        viewModelScope.launch {
            _uiState.update { it.copy(result = null, error = null, events = emptyList(), isLoading = true) }
            coroutineScope {
                val collector = launch {
                    policy.events.collect { event ->
                        val label = when (event) {
                            is KrossShieldEvent.CacheHit -> "Cache hit: ${event.key}"
                            is KrossShieldEvent.CacheMiss -> "Cache miss: ${event.key}"
                            is KrossShieldEvent.RetryAttempt -> "Retry #${event.attempt}: ${event.error.message}"
                            is KrossShieldEvent.CircuitStateChanged -> "Circuit ${event.from} → ${event.to}"
                            is KrossShieldEvent.OperationSuccess -> "Success in ${event.duration}"
                            is KrossShieldEvent.OperationFailure -> "Failed: ${event.error.message}"
                            is KrossShieldEvent.TimeoutTriggered -> "Timeout: ${event.timeout}"
                            is KrossShieldEvent.FallbackTriggered -> "Fallback: ${event.error.message}"
                            is KrossShieldEvent.HedgingUsed -> "Hedging attempt ${event.attemptIndex + 1}"
                            is KrossShieldEvent.RateLimited -> "Rate limited: wait ${event.waitTime}"
                            is KrossShieldEvent.BulkheadRejected -> "Bulkhead: ${event.reason}"
                        }
                        _uiState.update { current ->
                            current.copy(events = (current.events + label).takeLast(12))
                        }
                    }
                }

                try {
                    val value = policy.execute {
                        delay(100)
                        if (System.currentTimeMillis() % 2L == 0L) {
                            throw IllegalStateException("Simulated failure")
                        }
                        "OK"
                    }
                    _uiState.update { it.copy(result = value, error = null, isLoading = false) }
                } catch (t: CancellationException) {
                    throw t
                } catch (t: Throwable) {
                    _uiState.update { it.copy(error = t.message ?: t::class.simpleName ?: "Unknown error", isLoading = false) }
                } finally {
                    collector.cancel()
                    refreshHealthSnapshot()
                }
            }
        }
    }

    /** Invalidates the cache entry for the current resource (demo:resourceId). */
    fun invalidateCache() {
        viewModelScope.launch {
            policy.cacheHandle?.invalidate("demo:${_resourceId.value}")
            _uiState.update { current ->
                current.copy(events = (current.events + "Cache invalidated: demo:${_resourceId.value}").takeLast(12))
            }
        }
    }

    /** Invalidates all cache entries whose key starts with "demo:". */
    fun invalidateCachePrefix() {
        viewModelScope.launch {
            policy.cacheHandle?.invalidatePrefix("demo:")
            _uiState.update { current ->
                current.copy(events = (current.events + "Cache invalidated (prefix: demo:)").takeLast(12))
            }
        }
    }

    /** Refreshes the health/readiness snapshot (circuit breaker state and bulkhead usage). */
    fun refreshHealthSnapshot() {
        _uiState.update { it.copy(healthSnapshot = policy.getHealthSnapshot()) }
    }

    override fun onCleared() {
        super.onCleared()
        policy.close()
        krossshieldScope.close()
    }
}
