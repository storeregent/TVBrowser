package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopUserAgentTest {
    @Test
    fun reducesTheActualChromeVersionAcrossWebViewUserAgents() {
        // Real examples from ua-parser/uap-core tests/test_ua.yaml (commit 58625fab, Chromium tokens unchanged).
        val real = listOf(
            sample("Android 11; vivo 1904", "87.0.4280.141", "VivoBrowser/11.1.0.1"),
            sample(
                "Android 12; BRT-W09 Build/HONORBRT-W09",
                "92.0.4515.105",
                "Weibo (HONOR-BRT-W09__weibo__15.4.2__android__android12)",
            ),
            sample("Android 9; Pixel 2 XL Build/PPP5.180610.010", "68.0.3440.85", ""),
            sample("Android 8.0.0; SM-G960F Build/R16NW", "71.0.3578.99", "GSA/8.65.5.21.arm64"),
            sample("Android 7.1.2; Nexus 5X Build/N2G47W", "58.0.3029.83", ""),
            sample("Android 5.1; FTJ152B Build/LMY47D", "51.0.2704.81", "Line/6.4.1"),
            sample("Android 7.0; SM-G930P Build/NRD90M", "58.0.3029.83", "MxBrowser/4.5.10.7000"),
        )
        // Only the Chromium versions are recorded from the devices; the surrounding UA here is synthetic.
        val deviceVersionCases = listOf(
            sample("Android 16; Emulator", "143.0.7499.24", ""),
            sample("Android 14; TV", "158.0.8127.92", ""),
        )
        for ((input, version) in real + deviceVersionCases) {
            assertEquals(
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                    "Chrome/${version.substringBefore('.')}.0.0.0 Safari/537.36",
                desktopUserAgent(input),
            )
        }
    }

    @Test
    fun missingOrMalformedChromeVersionLeavesDefaultUnchanged() {
        for (input in listOf("", "Mozilla/5.0", "Chrome/143", "NotChrome/143.0.1.2")) {
            assertEquals(input, desktopUserAgent(input))
        }
    }

    private fun sample(device: String, version: String, suffix: String): Pair<String, String> =
        "Mozilla/5.0 (Linux; $device; wv) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Version/4.0 Chrome/$version Mobile Safari/537.36" +
            (if (suffix.isEmpty()) "" else " $suffix") to version
}
