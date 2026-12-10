package com.israadev.nuxlauncher.core.announcement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementManagerTest {

    @Test
    fun `valid Android announcement is parsed and accepted`() {
        val announcement = AnnouncementManager.parseAnnouncementJson(
            """
            {
              "id": "release-17",
              "title": "Launcher update",
              "content": "A new build is available.",
              "imageUrl": "https://example.com/banner.png",
              "linkUrl": "https://example.com/release",
              "enabled": true,
              "targetPlatform": "android"
            }
            """.trimIndent()
        )

        requireNotNull(announcement)
        assertEquals("release-17", announcement.id)
        assertEquals("Launcher update", announcement.title)
        assertTrue(AnnouncementManager.isValidForAndroid(announcement))
        assertTrue(AnnouncementManager.shouldDisplay(announcement, dismissedId = null))
    }

    @Test
    fun `string boolean and missing platform use compatible defaults`() {
        val announcement = AnnouncementManager.parseAnnouncementJson(
            """{"id":"notice","enabled":"TrUe"}"""
        )

        requireNotNull(announcement)
        assertTrue(announcement.enabled)
        assertEquals("all", announcement.targetPlatform)
        assertTrue(AnnouncementManager.isValidForAndroid(announcement))
    }

    @Test
    fun `disabled announcement is rejected`() {
        val announcement = NuxAnnouncement(
            id = "disabled",
            enabled = false,
            targetPlatform = "android"
        )

        assertFalse(AnnouncementManager.isValidForAndroid(announcement))
        assertFalse(AnnouncementManager.shouldDisplay(announcement, dismissedId = null))
    }

    @Test
    fun `announcement for another platform is rejected`() {
        val announcement = NuxAnnouncement(
            id = "desktop-only",
            enabled = true,
            targetPlatform = "desktop"
        )

        assertFalse(AnnouncementManager.isValidForAndroid(announcement))
    }

    @Test
    fun `dismissed announcement id is not shown again`() {
        val announcement = NuxAnnouncement(
            id = "same-id",
            enabled = true,
            targetPlatform = "all"
        )

        assertFalse(AnnouncementManager.shouldDisplay(announcement, dismissedId = "same-id"))
        assertTrue(AnnouncementManager.shouldDisplay(announcement, dismissedId = "older-id"))
    }

    @Test
    fun `malformed or empty payload returns null`() {
        assertNull(AnnouncementManager.parseAnnouncementJson("{"))
        assertNull(AnnouncementManager.parseAnnouncementJson("null"))
        assertNull(AnnouncementManager.parseAnnouncementJson("[]"))
        assertNull(AnnouncementManager.parseAnnouncementJson(""))
    }
}
