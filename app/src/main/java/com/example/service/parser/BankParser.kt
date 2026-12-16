package com.example.service.parser

import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.WalletType

enum class BankAppGroup(val labelVi: String) {
    MAJOR_BANK("Ngân hàng lớn"),
    DIGITAL_BANK("Ngân hàng số"),
    E_WALLET("Ví điện tử"),
    CONSUMER_FINANCE("Tài chính & Trả góp")
}

data class SupportedBankApp(
    val displayName: String,
    val packageName: String,
    val walletType: WalletType,
    val defaultColorHex: String,
    val group: BankAppGroup = BankAppGroup.MAJOR_BANK,
    val subtitle: String = ""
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
        // Ngân hàng lớn (Big 4 & Top NHTMCP)
        SupportedBankApp("Vietcombank", "com.VCB", WalletType.BANK, "#006A4E", BankAppGroup.MAJOR_BANK, "VCB Digibank"),
        SupportedBankApp("BIDV", "com.vnpay.bidv", WalletType.BANK, "#006B68", BankAppGroup.MAJOR_BANK, "BIDV SmartBanking"),
        SupportedBankApp("VietinBank", "com.vietinbank.ipay", WalletType.BANK, "#005993", BankAppGroup.MAJOR_BANK, "VietinBank iPay"),
        SupportedBankApp("Agribank Plus", "com.vnpay.Agribank", WalletType.BANK, "#A51D2D", BankAppGroup.MAJOR_BANK, "Ngân hàng Nông nghiệp"),
        SupportedBankApp("Techcombank", "vn.com.techcombank.bb.app", WalletType.BANK, "#C8102E", BankAppGroup.MAJOR_BANK, "Techcombank Mobile"),
        SupportedBankApp("MB Bank", "com.mbmobile", WalletType.BANK, "#141ED2", BankAppGroup.MAJOR_BANK, "App MBBank"),
        SupportedBankApp("ACB ONE", "mobile.acb.com.vn", WalletType.BANK, "#0055A5", BankAppGroup.MAJOR_BANK, "Ngân hàng Á Châu"),
        SupportedBankApp("VPBank NEO", "com.vnpay.vpbankonline", WalletType.BANK, "#047857", BankAppGroup.MAJOR_BANK, "VPBank Online / NEO"),
        SupportedBankApp("VPBank NEO+", "com.vpbank.neo", WalletType.BANK, "#047857", BankAppGroup.MAJOR_BANK, "VPBank NEO thế hệ mới"),
        SupportedBankApp("TPBank", "com.tpb.mb.gprsandroid", WalletType.BANK, "#6D28D9", BankAppGroup.MAJOR_BANK, "TPBank Mobile"),
        SupportedBankApp("Sacombank Pay", "com.sacombank.ewallet", WalletType.BANK, "#004B8D", BankAppGroup.MAJOR_BANK, "Ngân hàng Sài Gòn Thương Tín"),
        SupportedBankApp("MyVIB", "com.vib.myvib2", WalletType.BANK, "#F97316", BankAppGroup.MAJOR_BANK, "Ngân hàng Quốc Tế VIB"),
        SupportedBankApp("HDBank", "com.vnpay.hdbank", WalletType.BANK, "#B91C1C", BankAppGroup.MAJOR_BANK, "HDBank Mobile Banking"),
        SupportedBankApp("SHB Mobile", "vn.shb.mbanking", WalletType.BANK, "#EA580C", BankAppGroup.MAJOR_BANK, "SHB Mobile / SAHA"),
        SupportedBankApp("MSB mBank", "vn.com.msb.smartBanking", WalletType.BANK, "#D97706", BankAppGroup.MAJOR_BANK, "Ngân hàng Hàng Hải"),
        SupportedBankApp("OCB OMNI", "vn.ocb.omni", WalletType.BANK, "#15803D", BankAppGroup.MAJOR_BANK, "Ngân hàng Phương Đông"),
        SupportedBankApp("SeAMobile", "vn.com.seabank.seamobile", WalletType.BANK, "#DC2626", BankAppGroup.MAJOR_BANK, "Ngân hàng Đông Nam Á"),
        SupportedBankApp("LPBank", "vn.com.lpb.lienviet24h", WalletType.BANK, "#B45309", BankAppGroup.MAJOR_BANK, "LPBank / LienViet24h"),
        SupportedBankApp("Eximbank EDigi", "vn.com.eximbank.edigi", WalletType.BANK, "#0284C7", BankAppGroup.MAJOR_BANK, "Ngân hàng Xuất Nhập Khẩu"),
        SupportedBankApp("Nam A Bank", "com.namabank.openbanking", WalletType.BANK, "#0369A1", BankAppGroup.MAJOR_BANK, "Open Banking Nam Á"),
        SupportedBankApp("AB Ditizen", "com.vnpay.abbank", WalletType.BANK, "#0D9488", BankAppGroup.MAJOR_BANK, "Ngân hàng An Bình"),
        SupportedBankApp("Shinhan SOL VN", "com.shinhan.global.vn.bank", WalletType.BANK, "#1D4ED8", BankAppGroup.MAJOR_BANK, "Shinhan Bank Việt Nam"),

        // Ngân hàng số (Digital Banks)
        SupportedBankApp("Cake by VPBank", "vn.vpbank.cake", WalletType.BANK, "#DB2777", BankAppGroup.DIGITAL_BANK, "Ngân hàng số Cake (VPBank)"),
        SupportedBankApp("Timo Digital Bank", "vn.timo.mobile", WalletType.BANK, "#4F46E5", BankAppGroup.DIGITAL_BANK, "Ngân hàng số Timo (BVBank)"),
        SupportedBankApp("TNEX", "vn.tnex.app", WalletType.BANK, "#0EA5E9", BankAppGroup.DIGITAL_BANK, "Ngân hàng số TNEX (MSB)"),

        // Ví điện tử (E-Wallets)
        SupportedBankApp("MoMo", "com.mservice.momotransfer", WalletType.E_WALLET, "#A50064", BankAppGroup.E_WALLET, "Ví MoMo & Ví Trả Sau"),
        SupportedBankApp("ZaloPay", "vn.com.vng.zalopay", WalletType.E_WALLET, "#0068FF", BankAppGroup.E_WALLET, "Ví điện tử ZaloPay"),
        SupportedBankApp("VNPAY", "vnpay.smartacccount", WalletType.E_WALLET, "#0284C7", BankAppGroup.E_WALLET, "Ví VNPAY & QR"),
        SupportedBankApp("Viettel Money", "com.viettel.pay", WalletType.E_WALLET, "#E11D48", BankAppGroup.E_WALLET, "Hệ sinh thái Viettel Money"),
        SupportedBankApp("ShopeePay", "com.shopeepay.vn", WalletType.E_WALLET, "#EA580C", BankAppGroup.E_WALLET, "Ví ShopeePay & SPayLater"),

        // Tài chính tiêu dùng & Vay trả góp
        SupportedBankApp("Home Credit", "vn.homecredit.hcvn", WalletType.CREDIT, "#DC2626", BankAppGroup.CONSUMER_FINANCE, "Trả góp & Thẻ Home Credit"),
        SupportedBankApp("FE Online (FE Credit)", "com.fecredit.feonline", WalletType.CREDIT, "#16A34A", BankAppGroup.CONSUMER_FINANCE, "Tài chính VPBank SMBC"),
        SupportedBankApp("HD SAISON", "vn.hdsaison.app", WalletType.CREDIT, "#B91C1C", BankAppGroup.CONSUMER_FINANCE, "Tài chính tiêu dùng HDBank"),
        SupportedBankApp("Mcredit", "com.mcredit.app", WalletType.CREDIT, "#2563EB", BankAppGroup.CONSUMER_FINANCE, "MB Shinsei Finance"),
        SupportedBankApp("Mirae Asset", "vn.mafc.mobileapp", WalletType.CREDIT, "#0369A1", BankAppGroup.CONSUMER_FINANCE, "Tài chính Mirae Asset VN"),
        SupportedBankApp("iShinhan", "vn.com.shinhanfinance.ishinhan", WalletType.CREDIT, "#1D4ED8", BankAppGroup.CONSUMER_FINANCE, "Shinhan Finance Việt Nam"),
        SupportedBankApp("Muadee by HDBank", "vn.com.hdbank.muadee", WalletType.CREDIT, "#E11D48", BankAppGroup.CONSUMER_FINANCE, "Mua trước trả sau HDBank"),
        SupportedBankApp("Kredivo", "vn.kredivo.android", WalletType.CREDIT, "#F97316", BankAppGroup.CONSUMER_FINANCE, "Mua trước trả sau Kredivo")
    )

    private val parsers: Map<String, BankParser> = buildMap {
        put("com.VCB", VcbParser())
        put("vn.com.techcombank.bb.app", TechcombankParser())
        put("com.mbmobile", MbBankParser())
        put("com.mservice.momotransfer", MomoParser())
        put("vn.com.vng.zalopay", ZaloPayParser())
        supportedBanks.forEach { bank ->
            if (!containsKey(bank.packageName)) {
                put(bank.packageName, GenericVnBankParser(bank.packageName, bank.displayName))
            }
        }
        // Alias packages for bank app generations
        put("vn.shb.saha", GenericVnBankParser("vn.shb.saha", "SHB SAHA"))
        put("com.airpay.vn.app", GenericVnBankParser("com.airpay.vn.app", "ShopeePay"))
    }

    fun isSupportedPackage(packageName: String): Boolean = parsers.containsKey(packageName)

    fun findBankInfo(packageName: String): SupportedBankApp? =
        supportedBanks.firstOrNull { it.packageName == packageName }

    fun parse(packageName: String, title: String, body: String): ParsedBankTransaction? {
        return parsers[packageName]?.parse(title, body)
    }
}
