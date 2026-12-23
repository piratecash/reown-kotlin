package com.reown.android.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs against `android.net.Uri` under Robolectric and against the desktop implementation: both give the same bytes. */
abstract class PlatformUtilsCases {
    @Test
    fun appendQueryParameters_relayUrl_encodesValues() = assertEquals(
        "wss://relay.walletconnect.org?projectId=abc123&auth=eyJhbGciOi.J9-_x.sig&ua=wc-2%2Freown-kotlin-1.4.8%2Fmacos-15.1&packageName=cash.p.terminal",
        "wss://relay.walletconnect.org?projectId=abc123".append("auth" to "eyJhbGciOi.J9-_x.sig", "ua" to "wc-2/reown-kotlin-1.4.8/macos-15.1", "packageName" to "cash.p.terminal")
    )

    @Test
    fun appendQueryParameters_asciiPunctuation_encodesLikeAndroid() = assertEquals(
        "wss://host?p=%20!%22%23%24%25%26'()*%2B%2C-.%2F%3A%3B%3C%3D%3E%3F%40%5B%5C%5D%5E_%60%7B%7C%7D~",
        "wss://host".append("p" to " !\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~")
    )

    @Test
    fun appendQueryParameters_nonAscii_encodesUtf8() = assertEquals(
        "wss://host?%D0%BA%20%D0%BB=%D0%9C%D0%B0%D0%BA%F0%9F%9A%80%0A",
        "wss://host".append("к л" to "Мак\uD83D\uDE80\n")
    )

    @Test
    fun appendQueryParameters_pathFragmentAndEncodedQuery_keepsThem() {
        assertEquals("ws://host:8080/a%20b/?x=%2F+1&p=v#f", "ws://host:8080/a%20b/?x=%2F+1#f".append("p" to "v"))
        assertEquals("ws://host/?p=v", "ws://host/?".append("p" to "v"))
        assertEquals("ws://host/?p=", "ws://host/".append("p" to ""))
    }

    @Test
    fun relayUrlParts_urlWithEncodedQuery_areDecoded() {
        val url = "wss://relay.walletconnect.org:443/path?other=1&projectId=a%2Fb+c&flag"

        assertEquals("wss://relay.walletconnect.org:443", url.strippedUrl())
        assertEquals("relay.walletconnect.org", url.toPlatformUri().hostName)
        assertEquals("a/b c", url.projectId())
        assertEquals("", url.toPlatformUri().queryParameter("flag"))
        assertEquals(null, url.toPlatformUri().queryParameter("missing"))
    }

    @Test
    fun isValidRelayServerUrl_schemeAndProjectId_areRequired() {
        assertTrue("wss://host?projectId=1".isValidRelayServerUrl())
        assertFalse("https://host?projectId=1".isValidRelayServerUrl())
        assertFalse("wss://host?projectId=".isValidRelayServerUrl())
        assertFalse("wss://host".isValidRelayServerUrl())
        assertFalse(" ".isValidRelayServerUrl())
    }

    @Test
    fun decodeBase64_withAndWithoutPaddingAndLineBreak_decodes() {
        assertEquals("ab?>", "YWI/Pg==".decodeBase64().decodeToString())
        assertEquals("ab?>", "YWI/Pg".decodeBase64().decodeToString())
        assertEquals("ab?>", "YWI/\nPg==\n".decodeBase64().decodeToString())
        assertEquals("YWI/Pg", "ab?>".toByteArray().encodeBase64WithoutPadding())
    }

    private fun String.append(vararg parameters: Pair<String, String>) = toPlatformUri().appendQueryParameters(*parameters)
}
