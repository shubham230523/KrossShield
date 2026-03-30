package com.krossshield.kmp

import com.krossshield.krossshield.PolicyHealthSnapshot

data class KrossShieldUiState(
    val result: String? = null,
    val error: String? = null,
    val events: List<String> = emptyList(),
    val isLoading: Boolean = false,
    /** Health/readiness snapshot (circuit breaker + bulkhead) for the policy. */
    val healthSnapshot: PolicyHealthSnapshot? = null
)