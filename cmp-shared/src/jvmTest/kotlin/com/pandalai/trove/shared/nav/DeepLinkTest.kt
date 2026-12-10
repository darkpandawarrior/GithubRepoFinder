package com.pandalai.trove.shared.nav

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinkTest {
    @Test
    fun `an app link opens the repository over Discover`() {
        assertEquals(
            listOf(DiscoverRoute, RepoRoute("JetBrains", "compose-multiplatform")),
            parseDeepLink("trove://repo/JetBrains/compose-multiplatform"),
        )
    }

    @Test
    fun `the old scheme is an alias for every link`() {
        assertEquals(
            listOf(DiscoverRoute, RepoRoute("JetBrains", "compose-multiplatform")),
            parseDeepLink("githubrepofinder://repo/JetBrains/compose-multiplatform"),
        )
        assertEquals(listOf(TroveRoute), parseDeepLink("githubrepofinder://saved"))
        assertEquals(parseDeepLink("trove://settings"), parseDeepLink("githubrepofinder://settings"))
    }

    @Test
    fun `scheme matching ignores case`() {
        assertEquals(listOf(TroveRoute), parseDeepLink("Trove://TROVE"))
    }

    @Test
    fun `a github repository page opens the same way, extras ignored`() {
        val expected = listOf(DiscoverRoute, RepoRoute("JetBrains", "compose"))
        assertEquals(expected, parseDeepLink("https://github.com/JetBrains/compose"))
        assertEquals(expected, parseDeepLink("https://github.com/JetBrains/compose/issues/12?x=1#top"))
    }

    @Test
    fun `tab links`() {
        assertEquals(listOf(TroveRoute), parseDeepLink("trove://trove"))
        assertEquals(listOf(TroveRoute), parseDeepLink("trove://saved/"))
        assertEquals(listOf(DiscoverRoute), parseDeepLink("trove://discover"))
        assertEquals(listOf(SettingsRoute), parseDeepLink("trove://settings"))
    }

    @Test
    fun `under the hood opens through Settings and About so Back walks the path`() {
        val expected = listOf(SettingsRoute, AboutRoute, UnderTheHoodRoute)
        assertEquals(expected, parseDeepLink("trove://under-the-hood"))
        assertEquals(expected, parseDeepLink("githubrepofinder://modules/"))
    }

    @Test
    fun `anything else is not ours`() {
        assertNull(parseDeepLink("https://example.com/a/b"))
        assertNull(parseDeepLink("trove://repo/onlyowner"))
        assertNull(parseDeepLink("trove://nowhere"))
        assertNull(parseDeepLink("https://github.com/only"))
        assertNull(parseDeepLink("https://github.com/a b/c"))
        assertNull(parseDeepLink("not a link"))
        assertNull(parseDeepLink(""))
    }
}
