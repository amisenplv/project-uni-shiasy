package org.unishiasy.vehiclelog.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import org.unishiasy.vehiclelog.ui.components.formatTomanLiveDisplay
import org.unishiasy.vehiclelog.ui.settings.AppLanguage

class AppFormattersTest {
    @Test
    fun formatsNumbersAndPercentagesPerLanguage() {
        assertEquals("۱۲٬۳۴۵", AppFormatters.formatGrouped(12345L, AppLanguage.PERSIAN))
        assertEquals("12,345", AppFormatters.formatGrouped(12345L, AppLanguage.ENGLISH))

        assertEquals("۷٫۵", AppFormatters.formatDecimal(7.5, 1, AppLanguage.PERSIAN))
        assertEquals("7.5", AppFormatters.formatDecimal(7.5, 1, AppLanguage.ENGLISH))

        assertEquals("۱۲٫۳٪", AppFormatters.formatPercent(12.3, 1, AppLanguage.PERSIAN))
        assertEquals("12.3%", AppFormatters.formatPercent(12.3, 1, AppLanguage.ENGLISH))

        assertEquals("۱۴۰۵", AppFormatters.formatDigits("1405", AppLanguage.PERSIAN))
        assertEquals("1405", AppFormatters.formatDigits("۱۴۰۵", AppLanguage.ENGLISH))
    }

    @Test
    fun tomanLiveDisplayFormatsAndMapsOffsetsInBothLanguages() {
        val fa = formatTomanLiveDisplay("123456.5", AppLanguage.PERSIAN)
        assertEquals("۱۲۳٬۴۵۶٫۵", fa.display)
        assertEquals(0, fa.origToTrans[0])
        assertEquals(4, fa.origToTrans[3])
        assertEquals(fa.display.length, fa.origToTrans[8])

        val en = formatTomanLiveDisplay("۱۲۳۴۵۶٫۵", AppLanguage.ENGLISH)
        assertEquals("123,456.5", en.display)
        assertEquals(0, en.origToTrans[0])
        assertEquals(4, en.origToTrans[3])
        assertEquals(en.display.length, en.origToTrans[8])
        assertEquals(3, en.transToOrig[4])
    }
}
