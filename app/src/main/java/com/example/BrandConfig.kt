package com.example

/**
 * Configurable product branding so the platform name, deep-link scheme,
 * and message limits can be changed in one place without editing screens or schemas.
 */
object BrandConfig {
    const val APP_NAME = "Blaboo"
    const val TAGLINE = "Let it blab."
    const val DESCRIPTION = "A fun place where thoughts turn into conversations."
    /**
     * Set this to your real hosted web domain (e.g. "blaboo.vercel.app" or "blaboo.app")
     * once the companion site in /web is deployed. When empty, share links and QR codes use the
     * working in-app deep link (`blaboo://u/{username}`) so users never hit a 404 page.
     */
    const val LINK_DOMAIN = "web-five-tan-62.vercel.app"
    const val DEEP_LINK_SCHEME = "blaboo"
    const val DEEP_LINK_HOST = "u"
    const val MAX_MESSAGE_LENGTH = 300
    const val MAX_RESPONSE_LENGTH = 500
    const val MAX_BIO_LENGTH = 180
    const val MAX_DISPLAY_NAME_LENGTH = 40
    const val MAX_PROMPT_LENGTH = 120
    const val USERNAME_MIN_LENGTH = 3
    const val USERNAME_MAX_LENGTH = 20
    const val DROP_COOLDOWN_MS = 10_000L

    val hasLiveWebDomain: Boolean get() = LINK_DOMAIN.isNotBlank()

    fun buildDeepLink(username: String): String =
        "$DEEP_LINK_SCHEME://$DEEP_LINK_HOST/${username.lowercase()}"

    fun buildShareUrl(username: String): String =
        if (hasLiveWebDomain) "https://$LINK_DOMAIN/u/${username.lowercase()}"
        else buildDeepLink(username)

    fun buildWatermarkLabel(username: String): String =
        if (hasLiveWebDomain) "$APP_NAME · $LINK_DOMAIN/u/${username.lowercase()}"
        else "$APP_NAME · @${username.lowercase()}"
}
