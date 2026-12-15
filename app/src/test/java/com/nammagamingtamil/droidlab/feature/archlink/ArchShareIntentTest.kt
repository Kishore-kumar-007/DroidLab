package com.nammagamingtamil.droidlab.feature.archlink

import org.junit.Assert.*
import org.junit.Test

class ArchShareIntentTest {
    @Test fun acceptsOnlyRoutableExternalContentUris() {
        assertTrue(validShareStream("content", "com.example.provider"))
        assertFalse(validShareStream("file", "com.example.provider"))
        assertFalse(validShareStream("https", "example.org"))
        assertFalse(validShareStream("content", null))
        assertFalse(validShareStream("content", " "))
        assertFalse(validShareStream("content", "com.nammagamingtamil.droidlab.filelab.preview"))
        assertFalse(validShareStream("content", "COM.NAMMAGAMINGTAMIL.DROIDLAB.FILELAB.PREVIEW"))
        assertFalse(validShareStream("content", "com.nammagamingtamil.droidlab"))
        assertTrue(hasStreamReadGrant(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION, samePackageCaller = false))
        assertFalse(hasStreamReadGrant(0, samePackageCaller = false))
        assertTrue(hasStreamReadGrant(0, samePackageCaller = true))
    }

    @Test fun recognizesPlainTextMimeWithParameters() {
        assertTrue(isPlainTextMime("text/plain"))
        assertTrue(isPlainTextMime("text/plain; charset=utf-8"))
        assertTrue(isPlainTextMime("TEXT/PLAIN; charset=UTF-8"))
        assertFalse(isPlainTextMime("text/html"))
        assertFalse(isPlainTextMime(null))
    }
}
