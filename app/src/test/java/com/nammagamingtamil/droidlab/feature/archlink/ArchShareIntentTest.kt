package com.nammagamingtamil.droidlab.feature.archlink

import org.junit.Assert.*
import org.junit.Test

class ArchShareIntentTest {
    @Test fun acceptsOnlyRoutableContentUris() {
        assertTrue(validShareStream("content", "com.example.provider"))
        assertFalse(validShareStream("file", "com.example.provider"))
        assertFalse(validShareStream("https", "example.org"))
        assertFalse(validShareStream("content", null))
        assertFalse(validShareStream("content", " "))
    }
}
