package com.hptunnel.vpn.data

/** UI model for a user-imported WireGuard profile. */
data class ServerConfig(
    val id: String,
    val name: String,
    val flag: String,
    val endpoint: String,
    val rawConfig: String = ""
)
