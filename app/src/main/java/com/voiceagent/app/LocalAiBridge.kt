package com.voiceagent.app

import android.content.Context
import android.os.Environment
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors

/**
 * Private, on-device language model bridge. No cloud endpoint or API key is used.
 * Model files are downloaded separately and remain in app-specific storage.
 */
object LocalAiBridge {
    interface Callback {
        fun onResult(text: String)
        fun onError(message: String)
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
    fun isModelInstalled(context: Context): Boolean = modelFile(context).exists() &&
        modelFile(context).length() > 100_000_000L

    @JvmStatic
    fun ask(context: Context, prompt: String, callback: Callback) {
        executor.execute {
            try {
                val model = modelFile(context)
                if (!model.exists() || model.length() < 100_000_000L) {
                    callback.onError("Chưa cài mô hình AI cục bộ. Hãy nói: tải bộ não AI.")
                    return@execute
                }
                if (conversation == null) {
                    val newEngine = Engine(EngineConfig(
                        modelPath = model.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = context.cacheDir.absolutePath
                    ))
                    newEngine.initialize()
                    val newConversation = newEngine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(
                                "Bạn là VoiceAgent, trợ lý tiếng Việt chạy hoàn toàn trên điện thoại. " +
                                "Trả lời tự nhiên, ngắn gọn, trung thực. Bạn không được tự nhận đã thao tác " +
                                "trên điện thoại nếu chưa có kết quả xác minh. Khi người dùng yêu cầu hành động, " +
                                "hãy hướng dẫn hoặc yêu cầu ứng dụng thực hiện qua các quyền Android."
                            )
                        )
                    )
                    engine = newEngine
                    conversation = newConversation
                }
                val answer = conversation!!.sendMessage(prompt).text
                callback.onResult(answer.ifBlank { "Tôi chưa tạo được câu trả lời, bạn thử diễn đạt lại nhé." })
            } catch (t: Throwable) {
                callback.onError("AI cục bộ chưa khởi động được: " + (t.message ?: "lỗi không xác định"))
            }
        }
    }

    @JvmStatic
    fun close() {
        executor.execute {
            try { conversation?.close() } catch (_: Throwable) {}
            try { engine?.close() } catch (_: Throwable) {}
            conversation = null
            engine = null
        }
    }
}
