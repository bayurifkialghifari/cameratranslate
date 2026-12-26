package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitConverterTest {

    @Test
    fun `converts fahrenheit to celsius`() {
        val (out, found) = UnitConverter.convertInline("Bake at 350°F")
        assertEquals("Bake at 177°C", out)
        assertEquals(1, found.size)
        assertTrue(!found[0].isCurrency)
    }

    @Test
    fun `converts imperial weight distance and volume`() {
        val (weight, _) = UnitConverter.convertInline("Net 2 lb")
        assertEquals("Net 0.9 kg", weight)

        val (dist, _) = UnitConverter.convertInline("Exit 5 mi")
        assertEquals("Exit 8.0 km", dist)

        val (vol, _) = UnitConverter.convertInline("Bottle 12 fl oz")
        assertEquals("Bottle 355 ml", vol)
    }
}
