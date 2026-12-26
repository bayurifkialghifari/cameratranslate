package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyConverterTest {

    private val rates = mapOf(
        "USD" to 1.0,
        "IDR" to 16000.0,
        "JPY" to 150.0,
        "EUR" to 0.90,
        "KRW" to 1350.0,
    )

    @Test
    fun `converts yen prefix and suffix inline to rupiah`() {
        val (out1, found1) = CurrencyConverter.convertInline("Ramen ¥1,500", "IDR", rates)
        assertEquals("Ramen Rp160.000", out1)
        assertEquals(1, found1.size)
        assertTrue(found1[0].isCurrency)

        val (out2, found2) = CurrencyConverter.convertInline("合計 3,000円", "IDR", rates)
        assertEquals("合計 Rp320.000", out2)
        assertEquals(1, found2.size)
    }

    @Test
    fun `converts usd decimal and euro comma decimal`() {
        val (usdOut, _) = CurrencyConverter.convertInline("Total $15.99", "IDR", rates)
        assertTrue(usdOut.startsWith("Total Rp255."))

        val (eurOut, _) = CurrencyConverter.convertInline("Pasta €12,50", "IDR", rates)
        assertTrue(eurOut.startsWith("Pasta Rp222."))
    }

    @Test
    fun `parses european and us number formats`() {
        assertEquals(1234.56, CurrencyConverter.parseNumber("1,234.56")!!, 0.001)
        assertEquals(1234.56, CurrencyConverter.parseNumber("1.234,56")!!, 0.001)
        assertEquals(12.50, CurrencyConverter.parseNumber("12,50")!!, 0.001)
        assertEquals(15000.0, CurrencyConverter.parseNumber("15.000")!!, 0.001)
    }

    @Test
    fun `does not double convert target currency`() {
        val (out, found) = CurrencyConverter.convertInline("Price $10.00", "USD", rates)
        assertEquals("Price $10.00", out)
        assertTrue(found.isEmpty())
    }
}
