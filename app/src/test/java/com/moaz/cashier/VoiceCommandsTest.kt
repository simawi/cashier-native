package com.moaz.cashier

import com.moaz.cashier.ui.VoiceAction
import com.moaz.cashier.ui.parseExpenseVoiceDraft
import com.moaz.cashier.ui.parseVoiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandsTest {

    @Test
    fun arabicQuickActions() {
        assertEquals(VoiceAction.NEW_SALE, parseVoiceCommand("بيع جديد")?.action)
        assertEquals(VoiceAction.ADD_PRODUCT, parseVoiceCommand("منتج جديد")?.action)
        assertEquals(VoiceAction.ADD_CUSTOMER, parseVoiceCommand("عميل جديد")?.action)
        assertEquals(VoiceAction.CALCULATOR, parseVoiceCommand("افتح الحاسبة")?.action)
        assertEquals(
            VoiceAction.SALES_HISTORY,
            parseVoiceCommand("الفواتير والمرتجعات")?.action
        )
        assertEquals(VoiceAction.STOCKTAKE, parseVoiceCommand("جرد المخزون")?.action)
        assertEquals(VoiceAction.SHIFT, parseVoiceCommand("الوردية والصندوق")?.action)
        assertEquals(VoiceAction.EXPENSES, parseVoiceCommand("المصروفات")?.action)
    }

    @Test
    fun englishQuickActions() {
        assertEquals(VoiceAction.NEW_SALE, parseVoiceCommand("new sale")?.action)
        assertEquals(VoiceAction.CALCULATOR, parseVoiceCommand("open calculator")?.action)
        assertEquals(
            VoiceAction.NEW_EXPENSE,
            parseVoiceCommand("new expense rent 5000")?.action
        )
    }

    @Test
    fun accountingSectionsAndModules() {
        val accounting = parseVoiceCommand("المحاسبة")
        assertEquals(VoiceAction.ACCOUNTING, accounting?.action)
        assertEquals(3, parseVoiceCommand("ميزان المراجعة")?.accountingTab)
        assertEquals(4, parseVoiceCommand("قائمة الدخل")?.accountingTab)
        assertEquals(5, parseVoiceCommand("الميزانية")?.accountingTab)
        val ai = parseVoiceCommand("الذكاء المالي")
        assertEquals(6, ai?.accountingTab)
        assertEquals(5, ai?.accountingModule)
        assertEquals(1, parseVoiceCommand("الرواتب")?.accountingModule)
        assertTrue(parseVoiceCommand("قيد يدوي")?.openManualEntry == true)
    }

    @Test
    fun expensePrefillFromSpeech() {
        val command = parseVoiceCommand("مصروفات جديدة إيجار المحل ٥٠٠٠ تحويل")
        assertEquals(VoiceAction.NEW_EXPENSE, command?.action)
        val draft = command?.expenseDraft
        assertEquals("5000", draft?.amountText)
        assertEquals("transfer", draft?.method)
        assertEquals("إيجار", draft?.category)
        assertTrue(draft?.title?.contains("إيجار") == true)
    }

    @Test
    fun expenseAmountInArabicWords() {
        val draft = parseExpenseVoiceDraft("مصروف جديد كهرباء خمسة آلاف")
        assertEquals("5000", draft.amountText)
        assertEquals("كهرباء", draft.category)
        assertEquals("cash", draft.method)
    }

    @Test
    fun unknownSpeechMatchesNothing() {
        assertNull(parseVoiceCommand("كيف حالك اليوم"))
        assertNull(parseVoiceCommand(""))
    }
}
