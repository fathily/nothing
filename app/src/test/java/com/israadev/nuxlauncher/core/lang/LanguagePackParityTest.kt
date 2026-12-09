package com.israadev.nuxlauncher.core.lang

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePackParityTest {
    @Test
    fun englishAndIndonesianPacksAreCompleteAndHaveMatchingKeys() {
        val englishFile = findPack("en-US.json")
        val indonesianFile = findPack("id-ID.json")
        val english = parsePack(englishFile)
        val indonesian = parsePack(indonesianFile)

        assertMetaCode(english, "en-US")
        assertMetaCode(indonesian, "id-ID")

        val englishKeys = flattenLeafKeys(english)
        val indonesianKeys = flattenLeafKeys(indonesian)

        assertTrue(
            "English language pack is unexpectedly incomplete: ${englishKeys.size} leaf keys",
            englishKeys.size >= MINIMUM_TRANSLATION_KEYS
        )
        assertTrue(
            "English full language asset was truncated: ${englishFile.readLines().size} lines",
            englishFile.readLines().size >= MINIMUM_ASSET_LINES
        )
        assertTrue(
            "Indonesian full language asset was truncated: ${indonesianFile.readLines().size} lines",
            indonesianFile.readLines().size >= MINIMUM_ASSET_LINES
        )
        assertEquals(
            "English and Indonesian language packs must expose identical translation keys",
            englishKeys,
            indonesianKeys
        )
        REQUIRED_KEYS.forEach { key ->
            assertTrue("Required translation key is missing: $key", key in englishKeys)
        }
    }

    private fun findPack(name: String): File {
        val candidates = listOf(
            File("src/main/assets/lang/$name"),
            File("app/src/main/assets/lang/$name")
        )
        val file = candidates.firstOrNull(File::isFile)
        assertTrue(
            "Missing language pack: ${candidates.joinToString { it.path }}",
            file != null
        )
        return requireNotNull(file)
    }

    private fun parsePack(file: File): JsonObject =
        JsonParser.parseString(file.readText()).asJsonObject

    private fun assertMetaCode(pack: JsonObject, expected: String) {
        assertEquals(expected, pack.getAsJsonObject("_meta").get("code").asString)
    }

    private fun flattenLeafKeys(
        element: JsonElement,
        prefix: String = "",
        keys: MutableSet<String> = sortedSetOf()
    ): Set<String> {
        if (!element.isJsonObject) {
            if (prefix.isNotEmpty() && !prefix.startsWith("_meta")) keys += prefix
            return keys
        }

        element.asJsonObject.entrySet().forEach { (name, value) ->
            val path = if (prefix.isEmpty()) name else "$prefix.$name"
            flattenLeafKeys(value, path, keys)
        }
        return keys
    }

    private companion object {
        // The upstream assets are roughly 465 source lines and contain well over 350 leaf values.
        // Both checks catch a compact placeholder without pretending source lines equal key count.
        const val MINIMUM_TRANSLATION_KEYS = 350
        const val MINIMUM_ASSET_LINES = 450

        val REQUIRED_KEYS = setOf(
            "ai.title",
            "announcement.title",
            "accounts.tab_offline",
            "controls.title",
            "dialogs.about_license_notice",
            "ingame.settings_title",
            "recorder.title",
            "settings.vsync_zink_label"
        )
    }
}
