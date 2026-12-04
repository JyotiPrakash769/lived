package app.lived.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test fun newerReleasesWin() {
        assertTrue(Version.isNewer("v0.5.0", "0.4.0"))
        assertTrue(Version.isNewer("0.4.1", "0.4.0"))
        assertTrue(Version.isNewer("0.10.0", "0.9.9"))
        assertTrue(Version.isNewer("1.0", "0.99.99"))
    }

    @Test fun sameOrOlderIsNotAnUpdate() {
        assertFalse(Version.isNewer("v0.4.0", "0.4.0"))
        assertFalse(Version.isNewer("0.4", "0.4.0"))
        assertFalse(Version.isNewer("0.3.9", "0.4.0"))
        assertFalse(Version.isNewer("0.4.0-beta", "0.4.0"))
    }

    @Test fun cleansTags() = assertEquals("0.5.0", Version.clean(" v0.5.0 "))
}
