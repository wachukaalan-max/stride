package com.example.data

import com.example.model.StrideCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsTransactionParserTest {

    @Test
    fun parsesMpesaExpenseIntoKes() {
        val sms = SmsTransactionParser.sampleSmsAlerts.first { it.id == "mpesa_java" }.body

        val parsed = SmsTransactionParser.parseSingle(sms)

        assertNotNull(parsed)
        assertEquals("expense", parsed?.txType)
        assertEquals(StrideCurrency.KES, parsed?.currency)
        assertEquals(1450.0, parsed?.amountMajor ?: 0.0, 0.001)
        assertEquals("UC48K9M2P1", parsed?.referenceCode)
    }

    @Test
    fun identifiesIncomingClientPayoutAsGeneralIncome() {
        val sms = SmsTransactionParser.sampleSmsAlerts.first { it.id == "mpesa_salary" }.body

        val parsed = SmsTransactionParser.parseSingle(sms)

        assertNotNull(parsed)
        assertEquals("income", parsed?.txType)
        assertEquals("General", parsed?.category)
        assertEquals(35000.0, parsed?.amountMajor ?: 0.0, 0.001)
    }

    @Test
    fun batchParserDropsDuplicateReferences() {
        val sms = SmsTransactionParser.sampleSmsAlerts.first { it.id == "mpesa_java" }.body

        val parsed = SmsTransactionParser.parseBatch(listOf(sms, sms))

        assertEquals(1, parsed.size)
        assertEquals("UC48K9M2P1", parsed.single().referenceCode)
    }

    @Test
    fun ignoresMessagesWithoutRecognizedAmount() {
        assertNull(SmsTransactionParser.parseSingle("Your account balance has been updated."))
        assertTrue(SmsTransactionParser.parseBatch(listOf("No transaction details here")).isEmpty())
    }
}
