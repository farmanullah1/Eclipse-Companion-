package com.example

import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EqJsonValidationTest {

    @Test
    fun parseAndValidateEqJson_rejectsBlankAndMalformedInputs() {
        assertTrue(MainViewModel.parseAndValidateEqJson("   ").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("[]").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("{not valid json").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("""[{"name": "", "bands": [{"hz": 1000, "gain": 2.0}]}]""").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("""[{"name": "Test"}]""").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("""[{"name": "Test", "bands": []}]""").isFailure)
        assertTrue(MainViewModel.parseAndValidateEqJson("""[{"name": "Test", "bands": [{"hz": 1000}]}]""").isFailure)
    }

    @Test
    fun parseAndValidateEqJson_parsesAndClampsValidPreset() {
        val json = """
            [
              {
                "name": "Late Night Clarity",
                "bands": [
                  {"hz": 32, "gain": -20.0},
                  {"hz": 1000, "gain": 3.5},
                  {"hz": 16000, "gain": 25.0}
                ]
              }
            ]
        """.trimIndent()
        val result = MainViewModel.parseAndValidateEqJson(json)
        assertTrue(result.isSuccess)
        val profiles = result.getOrThrow()
        assertEquals(1, profiles.size)
        assertEquals("Late Night Clarity", profiles[0].name)
        assertEquals(3, profiles[0].bands.size)
        assertEquals(-12.0f, profiles[0].bands[0].gainDb, 0.001f)
        assertEquals(3.5f, profiles[0].bands[1].gainDb, 0.001f)
        assertEquals(12.0f, profiles[0].bands[2].gainDb, 0.001f)
    }
}
