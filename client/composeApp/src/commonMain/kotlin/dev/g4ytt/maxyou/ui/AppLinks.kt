package dev.g4ytt.maxyou.ui

/** External pages the app links to. */
internal object AppLinks {
    /** Fallback when the server's session-init carried no `recovery-url`. */
    const val MAX_RECOVERY_DEFAULT = "https://go.max.ru/recovery"

    /**
     * The restricted-login "no other device" page: the server's recovery URL with
     * `action=reset-session`, exactly as the official client appends it (go.max.ru
     * redirects it to the reset-session page with the number to call).
     */
    fun resetSessionUrl(recoveryUrl: String): String = withQueryParameter(recoveryUrl, "action", "reset-session")
}

/**
 * [base] with the `name=value` pair added as a query parameter: after `?` when the URL has
 * none, after `&` when it already carries some. [value] must be a fixed token (never
 * user input), so no percent-encoding is needed.
 */
internal fun withQueryParameter(
    base: String,
    name: String,
    value: String,
): String = base + (if ('?' in base) '&' else '?') + "$name=$value"
