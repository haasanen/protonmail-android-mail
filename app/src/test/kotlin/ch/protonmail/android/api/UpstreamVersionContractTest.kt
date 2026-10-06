/*
 * Copyright (c) 2026 haasanen
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package ch.protonmail.android.api

import ch.protonmail.android.BuildConfig
import ch.protonmail.android.useragent.BuildUserAgent
import ch.protonmail.android.useragent.GetAppVersion
import io.mockk.every
import io.mockk.mockk
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Guards the server-facing version contract: Proton's API validates the
 * app-version header and rejects our fork build suffix (-hN) with error
 * 2064, which kills the mail sync event loop. The version that leaves the
 * device must always be upstream's own version string, optionally with
 * upstream's own install-source suffix - never the fork's stamp.
 */
class UpstreamVersionContractTest {

    private val forkSuffix = Regex("-h[0-9]+$")

    private fun config(installSourceSuffix: String) = MailRustApiConfig(
        buildUserAgent = mockk<BuildUserAgent> { every { this@mockk() } returns "ua" },
        getAppVersion = mockk<GetAppVersion> {
            every { this@mockk.installSourceSuffix } returns installSourceSuffix
        },
        baseApiUrl = "https://api.protonmail.ch".toHttpUrl(),
    )

    @Test
    fun `server-facing version never carries the fork build suffix`() {
        listOf("", "+apk").forEach { suffix ->
            val version = config(suffix).appVersion
            assertFalse(
                forkSuffix.containsMatchIn(version),
                "rust appVersion must not carry the fork -hN suffix " +
                    "(Proton API error 2064 breaks mail sync): got '$version'",
            )
        }
    }

    @Test
    fun `server-facing version is upstream's version plus upstream's install suffix`() {
        assertEquals(BuildConfig.UPSTREAM_VERSION_NAME, config("").appVersion)
        assertEquals(BuildConfig.UPSTREAM_VERSION_NAME + "+apk", config("+apk").appVersion)
    }

    @Test
    fun `upstream version is a plain semver the API can parse`() {
        assertTrue(
            Regex("^[0-9]+\\.[0-9]+\\.[0-9]+(-[A-Za-z0-9.]+)?$").matches(BuildConfig.UPSTREAM_VERSION_NAME),
            "UPSTREAM_VERSION_NAME must be plain upstream semver: got '${BuildConfig.UPSTREAM_VERSION_NAME}'",
        )
    }
}
