package dev.g4ytt.maxyou.net

import java.security.MessageDigest

internal actual fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
