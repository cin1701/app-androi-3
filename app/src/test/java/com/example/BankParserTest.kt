package com.example

import com.example.data.local.entity.TransactionType
import com.example.service.parser.BankParserRegistry
import com.example.service.parser.CurrencyParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankParserTest {

    @Test
    fun parseVndAmount_handlesDotsCommasAndDecimals() {
        assertEquals(50_000L, CurrencyParser.parseVndAmount("50,000"))
        assertEquals(50_000L, CurrencyParser.parseVndAmount("50.000"))
        assertEquals(1_250_000L, CurrencyParser.parseVndAmount("1,250,000.00"))
        assertEquals(1_250_000L, CurrencyParser.parseVndAmount("1.250.000,00"))
        assertNull(CurrencyParser.parseVndAmount("0"))
        assertNull(CurrencyParser.parseVndAmount("abc"))
    }

    @Test
    fun vcbParser_parsesExpenseAndIncomeCorrectly() {
        val expense = BankParserRegistry.parse(
            "com.VCB",
            "Vietcombank",
            "Số dư TK VCB xxxxx1234 -45,000 VND lúc 08-12-2026 12:30:00. Số dư 10,000,000 VND. Ref: BUN BO HUE"
        )
        assertNotNull(expense)
        assertEquals(TransactionType.EXPENSE, expense?.type)
        assertEquals(45_000L, expense?.amount)
        assertEquals("1234", expense?.accountSuffix)
        assertEquals(10_000_000L, expense?.balanceAfter)

        val income = BankParserRegistry.parse(
            "com.VCB",
            "Vietcombank",
            "Số dư TK VCB 0011009998888 +15,000,000 VND lúc 08-12-2026 09:00:00. Số dư 25,000,000 VND. Ref: THANH TOAN LUONG T12"
        )
        assertNotNull(income)
        assertEquals(TransactionType.INCOME, income?.type)
        assertEquals(15_000_000L, income?.amount)
    }

    @Test
    fun techcombankParser_parsesTitleAmountAndBodyNote() {
        val parsed = BankParserRegistry.parse(
            "vn.com.techcombank.bb.app",
            "- VND 125,000",
            "Tài khoản: 1903xxxx5678\nSố dư: VND 8,400,000\nNội dung: HIGHLANDS COFFEE"
        )
        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed?.type)
        assertEquals(125_000L, parsed?.amount)
        assertEquals("5678", parsed?.accountSuffix)
        assertEquals("HIGHLANDS COFFEE", parsed?.note)
    }

    @Test
    fun mbBankParser_parsesPipeDelimitedFormat() {
        val parsed = BankParserRegistry.parse(
            "com.mbmobile",
            "Biến động số dư",
            "TK 035xxxx4321 | GD: -60,000VND | 08/12/26 18:15 | SD: 4,200,000VND | ND: GRAB RIDE"
        )
        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed?.type)
        assertEquals(60_000L, parsed?.amount)
        assertEquals("4321", parsed?.accountSuffix)
        assertEquals("GRAB RIDE", parsed?.note)
    }

    @Test
    fun momoParser_detectsVietnameseKeywords() {
        val expense = BankParserRegistry.parse(
            "com.mservice.momotransfer",
            "Thanh toán thành công",
            "Bạn vừa thanh toán 39.000đ tại Circle K bằng Ví MoMo"
        )
        assertNotNull(expense)
        assertEquals(TransactionType.EXPENSE, expense?.type)
        assertEquals(39_000L, expense?.amount)

        val income = BankParserRegistry.parse(
            "com.mservice.momotransfer",
            "Nhận tiền",
            "Bạn vừa nhận được 250.000 đ từ NGUYEN VAN A"
        )
        assertNotNull(income)
        assertEquals(TransactionType.INCOME, income?.type)
        assertEquals(250_000L, income?.amount)
    }

    @Test
    fun otpNotification_isIgnored() {
        val isOtp = CurrencyParser.looksLikeOtpOrPromo("Mã OTP của bạn là 492817. Tuyệt đối không chia sẻ mã cho bất kỳ ai.")
        assertEquals(true, isOtp)
    }
}
