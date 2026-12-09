package com.example.data

import com.example.model.StrideCurrency
import java.util.Locale

data class MockSmsTemplate(
    val id: String,
    val label: String,
    val sender: String,
    val body: String
)

data class ParsedSmsTransaction(
    val referenceCode: String,
    val provider: String,
    val txType: String, // "expense", "income", "savings"
    val currency: StrideCurrency,
    val amountMajor: Double,
    val merchantTitle: String,
    val category: String,
    val rawSms: String
)

object SmsTransactionParser {

    val sampleSmsAlerts: List<MockSmsTemplate> = listOf(
        MockSmsTemplate(
            id = "mpesa_java",
            label = "M-PESA Till · Java House",
            sender = "MPESA",
            body = "UC48K9M2P1 Confirmed. Ksh1,450.00 paid to JAVA HOUSE NAIROBI on 9/12/26 at 1:15 PM. New M-PESA balance is Ksh24,350.00."
        ),
        MockSmsTemplate(
            id = "mpesa_salary",
            label = "M-PESA Inflow · Client Payout",
            sender = "MPESA",
            body = "UC55P8R3K2 Confirmed. You have received Ksh35,000.00 from ACME TECHNOLOGIES LTD on 9/12/26 at 9:00 AM. New M-PESA balance is Ksh59,350.00."
        ),
        MockSmsTemplate(
            id = "mpesa_kplc",
            label = "M-PESA Paybill · KPLC Tokens",
            sender = "MPESA",
            body = "UB77N5T1M8 Confirmed. Ksh4,200.00 paid to KPLC PREPAID for account 37201948 on 9/12/26 at 10:12 AM. New M-PESA balance is Ksh20,150.00."
        ),
        MockSmsTemplate(
            id = "mpesa_uber",
            label = "M-PESA Send · Uber Trip",
            sender = "MPESA",
            body = "UC91L2X7Q4 Confirmed. Ksh850.00 sent to UBER TRIP KE on 9/12/26 at 8:40 AM. New M-PESA balance is Ksh19,300.00."
        ),
        MockSmsTemplate(
            id = "mpesa_mshwari",
            label = "M-PESA Savings · M-Shwari Lock",
            sender = "MPESA",
            body = "UC62W4Y9Z1 Confirmed. Ksh5,000.00 transferred to M-Shwari Lock Savings on 9/12/26 at 2:05 PM. New M-PESA balance is Ksh14,300.00."
        ),
        MockSmsTemplate(
            id = "equity_debit",
            label = "Equity Bank · Carrefour Debit",
            sender = "EquityBank",
            body = "Equity Bank Alert: Your account ****4821 has been debited KES 3,600.00 at CARREFOUR HUB KAREN on 09/12/2026. Ref EQ99281. Avail Bal: KES 82,400.00."
        ),
        MockSmsTemplate(
            id = "kcb_credit",
            label = "KCB Bank · Salary Credit",
            sender = "KCB",
            body = "KCB Alert: Credit of KES 120,000.00 from SALARY PAYROLL DEC 2026 into A/C ****1190 on 09/12/2026. Ref FT26343."
        ),
        MockSmsTemplate(
            id = "ncba_usd",
            label = "NCBA Card · USD Streaming",
            sender = "NCBA",
            body = "NCBA Card Alert: Purchase of USD 18.50 at NETFLIX.COM on 09/12/2026. Card **9012. Ref NC44109."
        )
    )

    private val amountRegex = Regex(
        pattern = """(?i)((?:\b(?:Ksh|KES|USD|GBP|JPY|ZAR)|[\$£¥]))\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val mpesaRefRegex = Regex("""\b([A-Z0-9]{10})\s+Confirmed\b""")
    private val bankRefRegex = Regex("""(?i)\bRef[:\s]+([A-Z0-9\-]{5,16})\b""")

    fun parseSingle(rawSms: String): ParsedSmsTransaction? {
        val clean = rawSms.trim()
        if (clean.isBlank()) return null

        val match = amountRegex.find(clean) ?: return null
        val curToken = match.groupValues[1].uppercase(Locale.US)
        val amountMajor = match.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
        if (amountMajor <= 0.0) return null

        val currency = when (curToken) {
            "USD", "$" -> StrideCurrency.USD
            "GBP", "£" -> StrideCurrency.GBP
            "JPY", "¥" -> StrideCurrency.JPY
            "ZAR" -> StrideCurrency.ZAR
            else -> StrideCurrency.KES
        }

        val provider = detectProvider(clean)
        val referenceCode = mpesaRefRegex.find(clean)?.groupValues?.getOrNull(1)
            ?: bankRefRegex.find(clean)?.groupValues?.getOrNull(1)
            ?: "SMS${kotlin.math.abs(clean.hashCode()).toString().take(6)}"

        val lower = clean.lowercase(Locale.US)

        val txType = when {
            "m-shwari" in lower || "lock savings" in lower || "sacco" in lower || "transferred to savings" in lower -> "savings"
            "have received" in lower || "credit of" in lower || "credited" in lower || "deposited" in lower -> "income"
            else -> "expense"
        }

        val merchant = extractMerchant(clean, txType)
        val category = classifyCategory(merchant = merchant, fullText = clean, txType = txType)

        return ParsedSmsTransaction(
            referenceCode = referenceCode,
            provider = provider,
            txType = txType,
            currency = currency,
            amountMajor = amountMajor,
            merchantTitle = merchant,
            category = category,
            rawSms = clean
        )
    }

    fun parseBatch(rawLinesOrParagraphs: List<String>): List<ParsedSmsTransaction> {
        val seenRefs = mutableSetOf<String>()
        return rawLinesOrParagraphs.mapNotNull { sms ->
            val parsed = parseSingle(sms) ?: return@mapNotNull null
            if (seenRefs.add(parsed.referenceCode)) parsed else null
        }
    }

    private fun detectProvider(text: String): String {
        val lower = text.lowercase(Locale.US)
        return when {
            "m-pesa" in lower || "ksh" in lower && "confirmed" in lower -> "M-PESA"
            "equity" in lower -> "Equity Bank"
            "kcb" in lower -> "KCB Bank"
            "ncba" in lower -> "NCBA Bank"
            "co-op" in lower || "coop" in lower -> "Co-op Bank"
            "absa" in lower -> "Absa Bank"
            "stanbic" in lower -> "Stanbic Bank"
            else -> "Bank Alert"
        }
    }

    private fun extractMerchant(clean: String, txType: String): String {
        val patterns = listOf(
            Regex("""(?i)(?:paid to|sent to|transferred to|at|from)\s+([A-Za-z0-9\s.\-&']+?)(?=\s+(?:for account|into A/C|on\s+\d|at\s+\d|Ref\b)|\s*\.|\n|$)"""),
            Regex("""(?i)bought\s+(airtime)\b""")
        )
        for (p in patterns) {
            val found = p.find(clean)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank() && found.length >= 2) {
                return found.replace(Regex("""\s+"""), " ")
                    .split(" ")
                    .joinToString(" ") { word ->
                        if (word.length <= 4 && word.all { it.isUpperCase() }) word
                        else word.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                    }
                    .take(60)
            }
        }
        return when (txType) {
            "income" -> "Incoming Credit"
            "savings" -> "Savings Transfer"
            else -> "Mobile / Card Payment"
        }
    }

    fun classifyCategory(merchant: String, fullText: String, txType: String): String {
        if (txType == "savings") return "Savings"
        val combined = "${merchant.lowercase(Locale.US)} ${fullText.lowercase(Locale.US)}"
        return when {
            txType == "income" && listOf("salary", "payroll", "stipend", "bonus", "wages").any { it in combined } -> "Salary"
            txType == "income" -> "General"
            listOf("java", "carrefour", "naivas", "quickmart", "kfc", "artcaffe", "restaurant", "cafe", "coffee", "burger", "pizza", "uber eats", "glovo", "food", "supermarket").any { it in combined } -> "Food"
            listOf("uber", "bolt", "little", "total", "shell", "rubis", "fuel", "petrol", "parking", "kenya airways", "sgr", "matatu").any { it in combined } -> "Transport"
            listOf("kplc", "prepaid", "safaricom", "airtime", "zuku", "faiba", "water", "electric", "internet", "utility").any { it in combined } -> "Utilities"
            listOf("netflix", "spotify", "showmax", "cinema", "imax", "apple", "youtube", "playstation", "steam").any { it in combined } -> "Entertainment"
            listOf("rent", "landlord", "apartment", "service charge").any { it in combined } -> "Rent"
            listOf("jumia", "amazon", "kilimall", "mall", "pharmacy", "goodlife", "store", "shop").any { it in combined } -> "Shopping"
            else -> "General"
        }
    }
}
