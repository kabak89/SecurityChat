package com.security.chat.multiplatform.features.call.domain.entity

public value class CallIceServer(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null,
)
