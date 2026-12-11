package com.voiceagent.app

import android.content.Context
import android.os.Environment
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Local model bridge with a bounded observe-plan-act-observe loop. */
object LocalAiBridge {
    interface Callback {
        fun onResult(text: String)
        fun onError(message: String)
    }

    interface AgentToolExecutor {
        fun execute(tool: String, argumentsJson: String): String
    }

    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null

    @JvmStatic
    fun modelFile(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "models")
        return File(dir, "gemma3-1b-it-int4.litertlm")
    }

    @JvmStatic
    fun isModelInstalled(context: Context): Boolean =
        modelFile(context).exists() && modelFile(context).length() > 500_000_000L

    private fun getConversation(context: Context): Conversation {
        conversation?.let { return it }
        val model = modelFile(context)
        check(model.exists() && model.length() > 500_000_000L) {
            "Chưa có mô hình Gemma 3 1B hợp lệ trong bộ nhớ ứng dụng."
        }
        val newEngine = Engine(EngineConfig(
            modelPath = model.absolutePath,
            backend = Backend.CPU(),
            cacheDir = context.cacheDir.absolutePath
        ))
        newEngine.initialize()
        val newConversation = newEngine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(
                    "Bạn là VoiceAgent, trợ lý điều khiển điện thoại Android bằng tiếng Việt. " +
                    "Ưu tiên hiểu mục tiêu, chia việc thành các bước nhỏ, kiểm tra kết quả và không đoán mò. " +
                    "Chỉ đề xuất công cụ nằm trong danh sách được cung cấp. Không tự ý gửi tin nhắn, đăng bài, " +
                    "bình luận, mua hàng, thanh toán, chuyển tiền, xóa dữ liệu hoặc thay đổi bảo mật. " +
                    "Nếu mục tiêu cần các hành động đó, hãy dừng và yêu cầu người dùng xác nhận rõ ràng. " +
                    "Không tuyên bố thành công nếu kết quả công cụ chưa xác nhận."
                )
            )
        )
        engine = newEngine
        conversation = newConversation
        return newConversation
    }

    @JvmStatic
    fun ask(context: Context, prompt: String, callback: Callback) {
        executor.execute {
            try {
                val answer = getConversation(context).sendMessage(prompt).toString()
                callback.onResult(answer.ifBlank { "Tôi chưa tạo được câu trả lời, bạn thử diễn đạt lại nhé." })
            } catch (t: Throwable) {
                callback.onError("AI cục bộ chưa khởi động được: " + (t.message ?: "lỗi không xác định"))
            }
        }
    }

    @JvmStatic
    fun runAgent(
        context: Context,
        goal: String,
        initialScreen: String,
        toolExecutor: AgentToolExecutor,
        callback: Callback
    ) {
        executor.execute {
            try {
                val chat = getConversation(context)
                var observation = initialScreen
                val allowedTools = "open_app(app), read_screen(), click_text(text), scroll(direction, long), " +
                    "swipe(direction), type_text(text), back(), home(), search_web(query)"
                for (step in 0 until 6) {
                    val prompt = """
                        Bạn đang điều khiển điện thoại theo yêu cầu của người dùng.
                        Chọn đúng MỘT bước tiếp theo dựa trên mục tiêu và kết quả quan sát.
                        Công cụ được phép: $allowedTools
                        Chỉ trả JSON hợp lệ, không Markdown, theo một trong hai dạng:
                        {"kind":"action","tool":"tên_công_cụ","args":{...}}
                        {"kind":"final","message":"câu trả lời tiếng Việt"}
                        Nếu không chắc mục tiêu hoặc hành động có thể gây hậu quả, hãy trả kind=final để hỏi lại.
                        Không gọi công cụ ngoài danh sách. Không thực hiện gửi/đăng/xóa/giao dịch.
                        Mục tiêu người dùng: $goal
                        Bước: ${step + 1}/6
                        Kết quả quan sát gần nhất: $observation
                    """.trimIndent()
                    val raw = chat.sendMessage(prompt).toString()
                    val start = raw.indexOf('{')
                    val end = raw.lastIndexOf('}')
                    if (start < 0 || end <= start) {
                        callback.onResult(raw.ifBlank { "Tôi chưa hiểu đủ chắc để thao tác. Bạn hãy nói rõ hơn một chút." })
                        return@execute
                    }
                    val plan = try { JSONObject(raw.substring(start, end + 1)) }
                        catch (_: Exception) {
                            callback.onResult("Tôi chưa tạo được kế hoạch thao tác đáng tin cậy. Bạn hãy diễn đạt lại yêu cầu.")
                            return@execute
                        }
                    if (plan.optString("kind") == "final") {
                        callback.onResult(plan.optString("message", "Tôi đã hoàn tất phần có thể xác minh."))
                        return@execute
                    }
                    if (plan.optString("kind") != "action") {
                        callback.onResult("Tôi chưa xác định được bước tiếp theo một cách an toàn.")
                        return@execute
                    }
                    val tool = plan.optString("tool")
                    val args = plan.optJSONObject("args") ?: JSONObject()
                    if (tool !in setOf("open_app", "read_screen", "click_text", "scroll", "swipe", "type_text", "back", "home", "search_web")) {
                        observation = "Từ chối công cụ không được cấp quyền: $tool"
                    } else {
                        observation = toolExecutor.execute(tool, args.toString())
                    }
                    if (observation.isBlank()) observation = "Không nhận được kết quả xác minh từ Android."
                }
                callback.onResult("Tôi đã dừng sau 6 bước để tránh thao tác lặp ngoài ý muốn. Kết quả cuối: $observation")
            } catch (t: Throwable) {
                callback.onError("Trợ lý cục bộ gặp lỗi: " + (t.message ?: "lỗi không xác định"))
            }
        }
    }

    @JvmStatic
    fun close() {
        executor.execute {
            try { conversation?.close() } catch (_: Throwable) { }
            try { engine?.close() } catch (_: Throwable) { }
            conversation = null
            engine = null
        }
    }
}
