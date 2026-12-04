package com.agarthavision.data.repository

import com.agarthavision.domain.model.LocalIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResolveCachedDisplayNameTest {

    @Test
    fun `console-invited medtech with profile full_name and no auth metadata resolves profile name`() {
        assertEquals(
            "Maria Santos",
            resolveCachedDisplayName(profileFullName = "  Maria Santos  ", metadataFullName = null),
        )
    }

    @Test
    fun `profile full_name takes precedence over auth metadata`() {
        assertEquals(
            "Maria Clara",
            resolveCachedDisplayName(profileFullName = "Maria Clara", metadataFullName = "Maria Santos"),
        )
    }

    @Test
    fun `pending placeholder in profile falls back to real metadata or null`() {
        assertEquals(
            "Maria Santos",
            resolveCachedDisplayName(
                profileFullName = LocalIdentity.PENDING_PROFILE_PLACEHOLDER,
                metadataFullName = "Maria Santos",
            ),
        )
        assertNull(
            resolveCachedDisplayName(
                profileFullName = LocalIdentity.PENDING_PROFILE_PLACEHOLDER,
                metadataFullName = null,
            ),
        )
    }

    @Test
    fun `blank or placeholder in both sources returns null`() {
        assertNull(resolveCachedDisplayName(profileFullName = "   ", metadataFullName = ""))
        assertNull(
            resolveCachedDisplayName(
                profileFullName = LocalIdentity.PENDING_PROFILE_PLACEHOLDER,
                metadataFullName = " pending profile setup ",
            ),
        )
    }
}
