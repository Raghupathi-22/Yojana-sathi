package com.yojanasathi.app

import com.yojanasathi.app.data.rupees
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    @Test
    fun formatsWithIndianDigitGrouping() {
        assertEquals("Rs 999", rupees(999))
        assertEquals("Rs 6,000", rupees(6000))
        assertEquals("Rs 2,50,000", rupees(250000))
        assertEquals("Rs 1,23,45,678", rupees(12345678))
    }
}
