package com.example

import com.example.jarvis.security.SecurityManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisSecurityTest {
    @Test
    fun allowedToolsMatchControlledSet() {
        assertTrue(SecurityManager.isToolAllowed("open_app"))
        assertTrue(SecurityManager.isToolAllowed("set_alarm"))
        assertTrue(SecurityManager.isToolAllowed("web_search"))
        assertFalse(SecurityManager.isToolAllowed("exec_shell"))
        assertFalse(SecurityManager.isToolAllowed("delete_all_files"))
    }

    @Test
    fun sensitiveToolsRequireConfirmation() {
        assertTrue(SecurityManager.requiresConfirmation("open_dialer", false))
        assertTrue(SecurityManager.requiresConfirmation("compose_message", false))
        assertTrue(SecurityManager.requiresConfirmation("clear_history", false))
        assertTrue(SecurityManager.requiresConfirmation("open_app", true))
        assertFalse(SecurityManager.requiresConfirmation("open_app", false))
    }

    @Test
    fun urlSafetyRejectsUnsafeSchemes() {
        assertTrue(SecurityManager.isSafeWebUrl("https://example.com"))
        assertTrue(SecurityManager.isSafeWebUrl("http://example.com/page"))
        assertTrue(SecurityManager.isSafeWebUrl("developer.android.com"))
        assertFalse(SecurityManager.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(SecurityManager.isSafeWebUrl("file:///etc/passwd"))
        assertFalse(SecurityManager.isSafeWebUrl("intent://foo"))
    }
}
