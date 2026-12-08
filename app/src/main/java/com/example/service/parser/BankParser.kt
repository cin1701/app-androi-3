package com.example.service.parser

import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.WalletType

data class SupportedBankApp(
    val displayName: String,
    val packageName: String,
    val walletType: WalletType,
    val defaultColorHex: String
)

data class ParsedBankTransaction(
    val type: TransactionType,
    val amount: Long,
    val accountSuffix: String? = null,
    val note: String = "",
    val balanceAfter: Long? = null
)

interface BankParser {
    val supportedPackage: String
    fun parse(title: String, body: String): ParsedBankTransaction?
}

object CurrencyParser {
    private val trailingDecimalsRegex = Regex("""[.,]0{1,2}$""")
    private val nonDigitsRegex = Regex("""[.,\s]""")

    fun parseVndAmount(raw: String): Long? {
        val cleaned = raw.trim()
            .replace(trailingDecimalsRegex, "")
            .replace(nonDigitsRegex, "")
        val value = cleaned.toLongOrNull() ?: return null
        return if (value > 0L) value else null
    }

    fun looksLikeOtpOrPromo(fullText: String): Boolean {
        val lower = fullText.lowercase()
        val otpIndicators = listOf("mã otp", "ma otp", "otp là", "otp:", "mã xác thực", "ma xac thuc", "không chia sẻ mã")
        if (otpIndicators.any { it in lower }) return true
        val hasCurrencyOrChange = listOf("vnd", "đ", "+ ", "- ", "gd:", "số dư", "so du", "biến động", "nhận được", "thanh toán", "chuyển")
            .any { it in lower }
        return !hasCurrencyOrChange
    }
}

class VcbParser : BankParser {
    override val supportedPackage: String = "com.VCB"

    private val primaryRegex = Regex(
        """TK\s*(?:VCB)?\s*\S*\s*([+-])\s*([\d.,]+)\s*(?:VND|đ)?.*?(?:Ref:|ND:|Nội dung:)?\s*(.*)$""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val suffixRegex = Regex("""TK\s*(?:VCB)?\s*\S*(\d{4})\b""", RegexOption.IGNORE_CASE)
    private val fallbackSignRegex = Regex("""([+-])\s*([\d.,]+)\s*(?:VND|đ)""", RegexOption.IGNORE_CASE)
    private val balanceRegex = Regex("""Số dư(?:\s*cuối)?[:\s]*([\d.,]+)\s*(?:VND|đ)?""", RegexOption.IGNORE_CASE)

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val suffix = suffixRegex.find(combined)?.groupValues?.getOrNull(1)
        val match = primaryRegex.find(combined)
        if (match != null) {
            val sign = match.groupValues[1]
            val amount = CurrencyParser.parseVndAmount(match.groupValues[2]) ?: return null
            val rawTail = match.groupValues[3].trim()
            val cleanedNote = rawTail
                .replace(Regex("""lúc\s+\d{2}[-/]\d{2}[-/]\d{2,4}.*?Số dư\s+[\d.,]+\s*(?:VND|đ)?\.?""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""Số dư\s+[\d.,]+\s*(?:VND|đ)?\.?""", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { "Giao dịch Vietcombank" }
            val bal = balanceRegex.find(combined)?.groupValues?.getOrNull(1)?.let { CurrencyParser.parseVndAmount(it) }
            return ParsedBankTransaction(
                type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
                amount = amount,
                accountSuffix = suffix,
                note = cleanedNote,
                balanceAfter = bal
            )
        }

        val signMatch = fallbackSignRegex.find(combined) ?: return null
        val sign = signMatch.groupValues[1]
        val amount = CurrencyParser.parseVndAmount(signMatch.groupValues[2]) ?: return null
        return ParsedBankTransaction(
            type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
            amount = amount,
            accountSuffix = suffix,
            note = body.take(120).ifBlank { "Giao dịch Vietcombank" }
        )
    }
}

class TechcombankParser : BankParser {
    override val supportedPackage: String = "vn.com.techcombank.bb.app"

    private val amountRegex = Regex("""([+-])\s*(?:VND|đ)?\s*([\d.,]+)\s*(?:VND|đ)?""", RegexOption.IGNORE_CASE)
    private val noteRegex = Regex("""\b(?:Nội dung|ND|Content|Chi tiết)\b[:\s]+([^\n]+)""", RegexOption.IGNORE_CASE)
    private val accountRegex = Regex("""\b(?:Tài khoản|TK|Account)\b[:\s]*\S*(\d{4})\b""", RegexOption.IGNORE_CASE)

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val amountMatch = amountRegex.find(combined) ?: return null
        val sign = amountMatch.groupValues[1]
        val amount = CurrencyParser.parseVndAmount(amountMatch.groupValues[2]) ?: return null
        val suffix = accountRegex.find(combined)?.groupValues?.getOrNull(1)
        val note = noteRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()
            ?: body.lineSequence().firstOrNull { !it.contains("Số dư", ignoreCase = true) }?.trim()
            ?: "Giao dịch Techcombank"
        return ParsedBankTransaction(
            type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
            amount = amount,
            accountSuffix = suffix,
            note = note
        )
    }
}

class MbBankParser : BankParser {
    override val supportedPackage: String = "com.mbmobile"

    private val suffixRegex = Regex("""\bTK\s*\S*(\d{4})\b""", RegexOption.IGNORE_CASE)
    private val gdRegex = Regex("""\bGD:\s*([+-])\s*([\d.,]+)\s*(?:VND|đ)?""", RegexOption.IGNORE_CASE)
    private val noteRegex = Regex("""\bND:\s*([^\n|]+)""", RegexOption.IGNORE_CASE)
    private val fallbackRegex = Regex("""([+-])\s*([\d.,]+)\s*(?:VND|đ)""", RegexOption.IGNORE_CASE)

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val suffix = suffixRegex.find(combined)?.groupValues?.getOrNull(1)
        val gdMatch = gdRegex.find(combined)
        if (gdMatch != null) {
            val sign = gdMatch.groupValues[1]
            val amount = CurrencyParser.parseVndAmount(gdMatch.groupValues[2]) ?: return null
            val note = noteRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()
                ?.ifBlank { "Giao dịch MB Bank" }
                ?: "Giao dịch MB Bank"
            return ParsedBankTransaction(
                type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
                amount = amount,
                accountSuffix = suffix,
                note = note
            )
        }
        val fallback = fallbackRegex.find(combined) ?: return null
        val sign = fallback.groupValues[1]
        val amount = CurrencyParser.parseVndAmount(fallback.groupValues[2]) ?: return null
        return ParsedBankTransaction(
            type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
            amount = amount,
            accountSuffix = suffix,
            note = body.take(120).ifBlank { "Giao dịch MB Bank" }
        )
    }
}

class MomoParser : BankParser {
    override val supportedPackage: String = "com.mservice.momotransfer"

    private val amountRegex = Regex("""([\d.,]+)\s*(?:đ|VND|d\b)""", RegexOption.IGNORE_CASE)
    private val incomeKeywords = listOf("nhận được", "nhan duoc", "được hoàn", "duoc hoan", "tiền vào", "cộng", "nhận tiền", "chuyển đến bạn")
    private val expenseKeywords = listOf("thanh toán", "thanh toan", "chuyển tiền", "chuyen tien", "trả", "rút", "mua", "nạp", "gửi tặng")

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val lower = combined.lowercase()
        val amountMatch = amountRegex.find(combined) ?: return null
        val amount = CurrencyParser.parseVndAmount(amountMatch.groupValues[1]) ?: return null

        val type = when {
            incomeKeywords.any { it in lower } -> TransactionType.INCOME
            expenseKeywords.any { it in lower } -> TransactionType.EXPENSE
            combined.contains("+") -> TransactionType.INCOME
            combined.contains("-") -> TransactionType.EXPENSE
            else -> return null
        }

        val note = body.trim().ifBlank { title.trim() }.ifBlank { "Giao dịch MoMo" }
        return ParsedBankTransaction(
            type = type,
            amount = amount,
            note = note.take(160)
        )
    }
}

class ZaloPayParser : BankParser {
    override val supportedPackage: String = "vn.com.vng.zalopay"

    private val amountRegex = Regex("""([+-])?\s*([\d.,]+)\s*(?:đ|VND|d\b)""", RegexOption.IGNORE_CASE)
    private val incomeKeywords = listOf("nhận", "hoàn tiền", "tiền vào", "cộng")
    private val expenseKeywords = listOf("thanh toán", "chuyển", "trừ", "mua", "nạp", "rút")

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val lower = combined.lowercase()
        val match = amountRegex.find(combined) ?: return null
        val sign = match.groupValues[1]
        val amount = CurrencyParser.parseVndAmount(match.groupValues[2]) ?: return null

        val type = when {
            sign == "+" || incomeKeywords.any { it in lower } -> TransactionType.INCOME
            sign == "-" || expenseKeywords.any { it in lower } -> TransactionType.EXPENSE
            else -> return null
        }
        return ParsedBankTransaction(
            type = type,
            amount = amount,
            note = body.trim().ifBlank { title.trim() }.ifBlank { "Giao dịch ZaloPay" }.take(160)
        )
    }
}

class GenericVnBankParser(
    override val supportedPackage: String,
    private val bankName: String
) : BankParser {
    private val signedAmountRegex = Regex("""([+-])\s*(?:VND|đ)?\s*([\d.,]+)\s*(?:VND|đ)?""", RegexOption.IGNORE_CASE)
    private val keywordAmountRegex = Regex("""([\d.,]+)\s*(?:VND|đ)""", RegexOption.IGNORE_CASE)
    private val noteRegex = Regex("""\b(?:Nội dung|ND|Content|Ref|Diễn giải)\b[:\s]+([^\n]+)""", RegexOption.IGNORE_CASE)
    private val suffixRegex = Regex("""\b(?:TK|Tài khoản|STK)\b\s*\S*(\d{4})\b""", RegexOption.IGNORE_CASE)

    override fun parse(title: String, body: String): ParsedBankTransaction? {
        val combined = "$title\n$body".trim()
        val lower = combined.lowercase()
        val suffix = suffixRegex.find(combined)?.groupValues?.getOrNull(1)
        val extractedNote = noteRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()

        val signedMatch = signedAmountRegex.find(combined)
        if (signedMatch != null) {
            val sign = signedMatch.groupValues[1]
            val amount = CurrencyParser.parseVndAmount(signedMatch.groupValues[2]) ?: return null
            return ParsedBankTransaction(
                type = if (sign == "+") TransactionType.INCOME else TransactionType.EXPENSE,
                amount = amount,
                accountSuffix = suffix,
                note = extractedNote ?: body.take(120).ifBlank { "Giao dịch $bankName" }
            )
        }

        val kwMatch = keywordAmountRegex.find(combined) ?: return null
        val amount = CurrencyParser.parseVndAmount(kwMatch.groupValues[1]) ?: return null
        val type = when {
            listOf("tăng", "nhận", "tiền vào", "ghi có", "cộng").any { it in lower } -> TransactionType.INCOME
            listOf("giảm", "trừ", "thanh toán", "chuyển", "ghi nợ", "rút").any { it in lower } -> TransactionType.EXPENSE
            else -> return null
        }
        return ParsedBankTransaction(
            type = type,
            amount = amount,
            accountSuffix = suffix,
            note = extractedNote ?: body.take(120).ifBlank { "Giao dịch $bankName" }
        )
    }
}

object BankParserRegistry {
    val supportedBanks: List<SupportedBankApp> = listOf(
        SupportedBankApp("Vietcombank", "com.VCB", WalletType.BANK, "#006A4E"),
        SupportedBankApp("Techcombank", "vn.com.techcombank.bb.app", WalletType.BANK, "#C8102E"),
        SupportedBankApp("MB Bank", "com.mbmobile", WalletType.BANK, "#141ED2"),
        SupportedBankApp("ACB", "mobile.acb.com.vn", WalletType.BANK, "#0055A5"),
        SupportedBankApp("BIDV", "com.vnpay.bidv", WalletType.BANK, "#006B68"),
        SupportedBankApp("VietinBank", "com.vietinbank.ipay", WalletType.BANK, "#005993"),
        SupportedBankApp("TPBank", "com.tpb.mb.gprsandroid", WalletType.BANK, "#6D28D9"),
        SupportedBankApp("VPBank", "com.vnpay.vpbankonline", WalletType.BANK, "#047857"),
        SupportedBankApp("MoMo", "com.mservice.momotransfer", WalletType.E_WALLET, "#A50064"),
        SupportedBankApp("ZaloPay", "vn.com.vng.zalopay", WalletType.E_WALLET, "#0068FF")
    )

    private val parsers: Map<String, BankParser> = mapOf(
        "com.VCB" to VcbParser(),
        "vn.com.techcombank.bb.app" to TechcombankParser(),
        "com.mbmobile" to MbBankParser(),
        "com.mservice.momotransfer" to MomoParser(),
        "vn.com.vng.zalopay" to ZaloPayParser(),
        "mobile.acb.com.vn" to GenericVnBankParser("mobile.acb.com.vn", "ACB"),
        "com.vnpay.bidv" to GenericVnBankParser("com.vnpay.bidv", "BIDV"),
        "com.vietinbank.ipay" to GenericVnBankParser("com.vietinbank.ipay", "VietinBank"),
        "com.tpb.mb.gprsandroid" to GenericVnBankParser("com.tpb.mb.gprsandroid", "TPBank"),
        "com.vnpay.vpbankonline" to GenericVnBankParser("com.vnpay.vpbankonline", "VPBank")
    )

    fun isSupportedPackage(packageName: String): Boolean = parsers.containsKey(packageName)

    fun findBankInfo(packageName: String): SupportedBankApp? =
        supportedBanks.firstOrNull { it.packageName == packageName }

    fun parse(packageName: String, title: String, body: String): ParsedBankTransaction? {
        return parsers[packageName]?.parse(title, body)
    }
}
