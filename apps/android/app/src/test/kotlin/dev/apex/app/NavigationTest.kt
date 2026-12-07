package dev.apex.app

import dev.apex.app.navigation.DeepLinks
import dev.apex.app.navigation.Navigator
import dev.apex.app.navigation.Route
import dev.apex.app.navigation.TopLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    @Test
    fun `back from a non-start tab goes to Fotos, then exits`() {
        val nav = Navigator()
        nav.selectTab(TopLevel.FILES)
        assertEquals(listOf(Route.Photos, Route.Files()), nav.backStack.toList())
        assertTrue(nav.back())
        assertEquals(TopLevel.PHOTOS, nav.currentTopLevel)
        assertFalse("back at Fotos leaves the app", nav.back())
    }

    @Test
    fun `switching tabs keeps one entry per tab`() {
        val nav = Navigator()
        nav.selectTab(TopLevel.FILES)
        nav.navigate(Route.Viewer("a1"))
        nav.selectTab(TopLevel.COLLECTIONS)
        assertEquals(listOf(Route.Photos, Route.Collections), nav.backStack.toList())
    }

    @Test
    fun `reselecting the current tab pops to its root`() {
        val nav = Navigator()
        nav.navigate(Route.Viewer("a1"))
        nav.navigate(Route.Album("b"))
        assertTrue(nav.selectTab(TopLevel.PHOTOS))
        assertEquals(listOf(Route.Photos), nav.backStack.toList())
    }

    @Test
    fun `nested folders are not top level`() {
        val nav = Navigator()
        nav.selectTab(TopLevel.FILES)
        nav.navigate(Route.Files("f1"))
        assertEquals(Route.Files("f1"), nav.current)
        assertEquals(TopLevel.FILES, nav.currentTopLevel)
    }
}

class DeepLinksTest {
    @Test
    fun `custom scheme and verified app links carry the code`() {
        assertEquals(Route.Join("ABCD-EFGH"), DeepLinks.parse("apex://join?v=1&c=abcd-efgh", "apex.example"))
        assertEquals(Route.Join("ABCD-EFGH"), DeepLinks.parse("https://apex.example/join#v=1&c=ABCD-EFGH", "apex.example"))
    }

    @Test
    fun `unknown versions and bad codes open the join screen empty`() {
        assertEquals(Route.Join(null), DeepLinks.parse("apex://join?v=2&c=ABCD", null))
        assertEquals(Route.Join(null), DeepLinks.parse("apex://join?v=1&c=%3Cscript%3E", null))
    }

    @Test
    fun `other hosts and paths are ignored`() {
        assertNull(DeepLinks.parse("https://evil.example/join#v=1&c=ABCD", "apex.example"))
        assertNull(DeepLinks.parse("https://apex.example/other#v=1&c=ABCD", "apex.example"))
        assertNull(DeepLinks.parse("https://apex.example/join#v=1&c=ABCD", null))
        assertNull(DeepLinks.parse("apex://recovery?c=ABCD", null))
        assertNull(DeepLinks.parse(null, null))
    }

    @Test
    fun `the site's trailing-slash join path is a join link too`() {
        assertEquals(Route.Join("ABCD-EFGH"), DeepLinks.parse("https://apex.example/join/#v=1&c=ABCD-EFGH", "apex.example"))
        assertEquals(Route.Join(null), DeepLinks.parse("https://apex.example/join/", "apex.example"))
        assertNull(DeepLinks.parse("https://apex.example/join/other#v=1&c=ABCD", "apex.example"))
    }

    @Test
    fun `SEC-05 malformed escapes and oversize links never throw`() {
        // Malformed escapes: rejected (null), never an exception out of onCreate/onNewIntent.
        assertNull(DeepLinks.parse("apex://join?v=1&c=%zz", null))
        assertNull(DeepLinks.parse("apex://join?v=1&c=%", null))
        assertNull(DeepLinks.parse("apex://join?v=%E0%A4%A&c=ABCD", null))
        assertNull(DeepLinks.parse("https://apex.example/join#v=1&c=%zz%", "apex.example"))
        assertEquals(Route.Join(null), DeepLinks.parse("apex://join?v=1&c=%FF%FE", null)) // valid escape, not UTF-8
        assertNull(DeepLinks.parse("apex://join?v=1&c=ABCD&pad=" + "A".repeat(DeepLinks.MAX_LINK_LENGTH), null))
        assertEquals(Route.Join(null), DeepLinks.parse("apex://join?" + "a=1&".repeat(400) + "v=1&c=ABCD", null))
        assertNull(DeepLinks.parse("apex://join?v=1&c=AB CD", null)) // not a URI
        assertNull(DeepLinks.parse("\u0000apex://join", null))
    }
}
