package com.avshishi.core.wake

import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the built-in spellings against the model that goes into the APK. An unknown token
 * would make the native engine stop the app, so CI (which downloads the model) must run this.
 */
class BundledModelTest {
    private val tokensTxt = File("../third_party/sherpa/assets/kws/tokens.txt")

    @Test fun everyBuiltInSpellingIsInTheBundledModel() {
        val required = System.getenv("AVSHISHI_REQUIRE_SHERPA") == "1"
        assertTrue("tokens.txt missing at ${tokensTxt.absolutePath}", tokensTxt.isFile || !required)
        assumeTrue(tokensTxt.isFile)
        val vocab = WakeKeywords.vocabulary(tokensTxt.readText())
        assertEquals(emptyList<String>(), WakeKeywords.unknownTokens(WakeKeywords.DEFAULT_SPELLINGS, vocab))
        assertEquals(WakeKeywords.DEFAULT_SPELLINGS, WakeKeywords.usable(WakeKeywords.DEFAULT_SPELLINGS, vocab))
    }
}
