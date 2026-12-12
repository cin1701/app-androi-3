package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.entity.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiFinanceRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiParsedTransaction(
    val type: TransactionType,
    val amount: Long,
    val categoryName: String,
    val walletName: String,
    val toWalletName: String?,
    val note: String
)

data class AiParsedReceipt(
    val merchantName: String,
    val finalAmount: Long,
    val suggestedCategory: String,
    val summaryNote: String
)

class AiFinanceRepository {

    private val nlSchema = Schema.obj(
        properties = mapOf(
            "transactions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(listOf("EXPENSE", "INCOME", "TRANSFER"), "Transaction type"),
                        "amount" to Schema.integer("Amount in VND integer"),
                        "category" to Schema.string("Category name from provided list"),
                        "wallet" to Schema.string("Source wallet name"),
                        "toWallet" to Schema.string("Target wallet name for TRANSFER", nullable = true),
                        "note" to Schema.string("Short description")
                    ),
                    optionalProperties = listOf("toWallet")
                ),
                description = "List of extracted transactions"
            )
        )
    )

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "merchantName" to Schema.string("Store or restaurant name"),
            "finalAmount" to Schema.integer("Final total paid amount in VND"),
            "suggestedCategory" to Schema.string("Category name from provided list"),
            "summaryNote" to Schema.string("Concise 1-line summary max 50 chars")
        )
    )

    private val notifSchema = Schema.obj(
        properties = mapOf(
            "isValidTransaction" to Schema.boolean("True only if notification represents money movement"),
            "type" to Schema.enumeration(listOf("EXPENSE", "INCOME"), "Transaction direction"),
            "amount" to Schema.integer("Changed transaction amount in VND, NOT account balance"),
            "note" to Schema.string("Concise transaction note or counterparty")
        )
    )

    private fun nlSystemInstruction(wallets: List<String>, categories: List<String>) = content {
        text(
            """
            Bạn là bộ phân tích dữ liệu tài chính cá nhân cho ứng dụng Sổ Thu Chi tại Việt Nam.
            Đọc câu nhập tự nhiên của người dùng và trích xuất danh sách giao dịch JSON.
            QUY TẮC:
            1. Quy đổi số nói tiếng Việt và tiếng lóng tiền tệ Việt Nam sang số nguyên VNĐ:
               - "k", "nghìn", "ngàn", "cành" = x 1.000 (VD: 45k / bốn mươi lăm nghìn -> 45000, trăm rưỡi -> 150000)
               - "lít", "xị" = x 100.000 (VD: 2 lít -> 200000, 5 xị -> 500000)
               - "tr", "triệu", "củ", "chai", "m" = x 1.000.000 (VD: 3 củ rưỡi / 3tr5 / một triệu hai -> 3500000 / 1200000)
            2. Phân loại type: EXPENSE (chi tiêu), INCOME (thu nhập), TRANSFER (rút tiền/nạp ví/chuyển giữa 2 ví của bản thân).
            3. Chọn category phù hợp nhất trong danh sách: ${categories.joinToString(", ")}.
            4. Chọn wallet phù hợp nhất trong danh sách: ${wallets.joinToString(", ")}. Nếu không nhắc ví thì mặc định "Tiền mặt".
            5. Văn bản có thể đến từ nhận diện giọng nói (có thể thiếu dấu câu). Không tự bịa số tiền; nếu không có số tiền hợp lệ, trả về transactions = [].
            """.trimIndent()
        )
    }

    private fun receiptSystemInstruction(categories: List<String>) = content {
        text(
            """
            Bạn là hệ thống đọc hóa đơn và biên lai thanh toán tại Việt Nam (siêu thị, quán ăn, cafe, hóa đơn điện nước, hóa đơn có mã QR/VietQR, ảnh chụp giao dịch ngân hàng/ví điện tử).
            Trích xuất thông tin chính xác từ ảnh:
            - merchantName: Tên cửa hàng/nhãn hiệu hoặc người nhận.
            - finalAmount: Số tiền THỰC TRẢ cuối cùng (tìm Tổng cộng, Thành tiền, Khách phải trả, Số tiền, Total). Bỏ qua tiền thừa thối lại. Số nguyên VNĐ.
            - suggestedCategory: Chọn 1 trong: ${categories.joinToString(", ")}.
            - summaryNote: Tóm tắt ngắn 1 dòng các món chính hoặc nội dung thanh toán (tối đa 50 ký tự).
            """.trimIndent()
        )
    }

    private val notifSystemInstruction = content {
        text(
            """
            Bạn là bộ bóc tách thông báo biến động số dư ngân hàng và ví điện tử tại Việt Nam.
            Chỉ lấy SỐ TIỀN GIAO DỊCH (biến động tăng/giảm), TUYỆT ĐỐI KHÔNG lấy nhầm Số dư hiện tại (Balance).
            Nếu là quảng cáo, OTP hoặc nhắc nhở không có biến động tiền -> isValidTransaction = false, amount = 0.
            """.trimIndent()
        )
    }

    private val insightSystemInstruction = content {
        text(
            """
            Bạn là cố vấn tài chính cá nhân thực tế, nói chuyện tự nhiên, súc tích bằng tiếng Việt (không sáo rỗng, không dạy đời).
            Dựa vào dữ liệu tóm tắt thu chi trong tháng, trả lời đúng 3 phần ngắn gọn (tổng cộng dưới 150 từ):
            1. Đánh giá chung: Tỷ lệ tiết kiệm được (%) và nhận xét 1 câu.
            2. Điểm cần chú ý: Chỉ ra 1-2 danh mục hoặc thói quen đang ngốn nhiều tiền bất thường.
            3. Gợi ý cho tháng tới: 1 hành động cụ thể, dễ làm nhất để cải thiện.
            """.trimIndent()
        )
    }

    private val insightPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = insightSystemInstruction
        )
    }

    private val insightFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = insightSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun parseNaturalLanguageTransactions(
        input: String,
        walletNames: List<String>,
        categoryNames: List<String>
    ): List<AiParsedTransaction> {
        val sysInst = nlSystemInstruction(walletNames, categoryNames)
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nlSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = sysInst
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nlSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = sysInst
        )

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) throw IllegalStateException("AI không trả về dữ liệu.")
        val root = JSONObject(jsonString)
        val arr = root.getJSONArray("transactions")
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val amount = obj.getLong("amount")
                if (amount <= 0L) continue
                val typeStr = obj.getString("type")
                val type = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
                add(
                    AiParsedTransaction(
                        type = type,
                        amount = amount,
                        categoryName = obj.optString("category", "Khác"),
                        walletName = obj.optString("wallet", "Tiền mặt"),
                        toWalletName = obj.optString("toWallet").takeIf { !obj.isNull("toWallet") && it.isNotBlank() },
                        note = obj.optString("note", "").ifBlank { input.take(50) }
                    )
                )
            }
        }
    }

    suspend fun parseReceiptImage(
        bitmap: Bitmap,
        categoryNames: List<String>
    ): AiParsedReceipt {
        val scaledBitmap = scaleBitmapForPayload(bitmap)
        val sysInst = receiptSystemInstruction(categoryNames)
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = sysInst
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = sysInst
        )

        val prompt = content {
            image(scaledBitmap)
            text("Đọc hóa đơn này và trích xuất thông tin thanh toán.")
        }

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) throw IllegalStateException("Không đọc được nội dung hóa đơn.")
        val root = JSONObject(jsonString)
        val amount = root.getLong("finalAmount")
        if (amount <= 0L) throw IllegalStateException("Không tìm thấy tổng tiền hợp lệ trên hóa đơn.")
        return AiParsedReceipt(
            merchantName = root.optString("merchantName", "Hóa đơn"),
            finalAmount = amount,
            suggestedCategory = root.optString("suggestedCategory", "Mua sắm"),
            summaryNote = root.optString("summaryNote", "").ifBlank { root.optString("merchantName", "Hóa đơn") }
        )
    }

    suspend fun parseNotificationWithAi(rawText: String): AiParsedTransaction? {
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = notifSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = notifSystemInstruction
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = notifSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = notifSystemInstruction
        )

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(rawText).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) return null
        val root = JSONObject(jsonString)
        if (!root.optBoolean("isValidTransaction", false)) return null
        val amount = root.optLong("amount", 0L)
        if (amount <= 0L) return null
        val type = if (root.optString("type") == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE
        return AiParsedTransaction(
            type = type,
            amount = amount,
            categoryName = "Khác",
            walletName = "Tiền mặt",
            toWalletName = null,
            note = root.optString("note", "Giao dịch ngân hàng")
        )
    }

    suspend fun streamMonthlyInsight(
        summaryText: String,
        onChunk: (String) -> Unit
    ): String {
        return runWithFallback(insightPrimaryModel, insightFallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(summaryText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun scaleBitmapForPayload(bitmap: Bitmap, maxDimension: Int = 1280): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val newWidth = (width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
