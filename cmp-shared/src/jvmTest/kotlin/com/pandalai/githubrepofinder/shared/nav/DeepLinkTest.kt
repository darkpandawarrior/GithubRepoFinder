package com.pandalai.githubrepofinder.shared.nav

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinkTest {
    @Test
    fun `an app link opens the detail over the search tab`() {
        assertEquals(
            listOf(SearchRoute, DetailRoute("JetBrains", "compose-multiplatform")),
            parseDeepLink("githubrepofinder://repo/JetBrains/compose-multiplatform"),
        )
    }

    @Test
    fun `a github repository page opens the same way, extras ignored`() {
        val expected = listOf(SearchRoute, DetailRoute("JetBrains", "compose"))
        assertEquals(expected, parseDeepLink("https://github.com/JetBrains/compose"))
        assertEquals(expected, parseDeepLink("https://github.com/JetBrains/compose/issues/12?x=1#top"))
    }

    @Test
    fun `tab links`() {
        assertEquals(listOf(SavedRoute), parseDeepLink("githubrepofinder://saved"))
        assertEquals(listOf(ModulesRoute), parseDeepLink("githubrepofinder://modules/"))
        assertEquals(listOf(SettingsRoute), parseDeepLink("githubrepofinder://settings"))
    }

    @Test
    fun `anything else is not ours`() {
        assertNull(parseDeepLink("https://example.com/a/b"))
        assertNull(parseDeepLink("githubrepofinder://repo/onlyowner"))
        assertNull(parseDeepLink("https://github.com/only"))
        assertNull(parseDeepLink("https://github.com/a b/c"))
        assertNull(parseDeepLink("not a link"))
        assertNull(parseDeepLink(""))
    }
}
