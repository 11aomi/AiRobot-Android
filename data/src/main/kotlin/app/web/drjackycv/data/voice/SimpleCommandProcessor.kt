package app.web.drjackycv.data.voice

import app.web.drjackycv.domain.voice.CommandProcessor
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceResponse
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SimpleCommandProcessor @Inject constructor() : CommandProcessor {

    companion object {
        private const val TAG = "CommandProcessor"
    }

    override fun parseCommand(text: String): VoiceCommand {
        val normalizedText = text.lowercase().trim()
        
        return when {
            isTimeQuery(normalizedText) -> VoiceCommand.TimeQuery(text)
            isWeatherQuery(normalizedText) -> VoiceCommand.WeatherQuery(text)
            isSimpleQuery(normalizedText) -> VoiceCommand.SimpleQuery(text)
            else -> VoiceCommand.Unknown(text)
        }
    }

    override suspend fun processCommand(command: VoiceCommand): VoiceResponse {
        Timber.d("处理命令: ${command::class.simpleName}")
        
        return when (command) {
            is VoiceCommand.TimeQuery -> processTimeQuery(command)
            is VoiceCommand.WeatherQuery -> processWeatherQuery(command)
            is VoiceCommand.SimpleQuery -> processSimpleQuery(command)
            is VoiceCommand.Unknown -> processUnknownCommand(command)
        }
    }

    private fun isTimeQuery(text: String): Boolean {
        val timeKeywords = setOf("时间", "几点", "现在", "时刻", "钟", "点钟")
        return timeKeywords.any { text.contains(it) }
    }

    private fun isWeatherQuery(text: String): Boolean {
        val weatherKeywords = setOf("天气", "温度", "气温", "下雨", "晴天", "阴天", "多云")
        return weatherKeywords.any { text.contains(it) }
    }

    private fun isSimpleQuery(text: String): Boolean {
        val simpleKeywords = setOf(
            "你好", "您好", "谢谢", "再见", "拜拜", 
            "你是谁", "介绍", "帮助", "功能", "能做什么"
        )
        return simpleKeywords.any { text.contains(it) }
    }

    private suspend fun processTimeQuery(command: VoiceCommand.TimeQuery): VoiceResponse {
        return try {
            val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val response = "现在时间是 $currentTime"
            Timber.d("时间查询结果: $response")
            VoiceResponse(text = response, shouldSpeak = true)
        } catch (e: Exception) {
            Timber.e(e, "处理时间查询失败")
            VoiceResponse(text = "抱歉，获取时间失败", shouldSpeak = true)
        }
    }

    private suspend fun processWeatherQuery(command: VoiceCommand.WeatherQuery): VoiceResponse {
        // 这里可以集成真实的天气API
        val responses = listOf(
            "今天天气晴朗，温度25度",
            "今天多云，温度22度，适合出行",
            "今天有小雨，记得带伞",
            "今天天气不错，温度适宜"
        )
        val response = responses.random()
        Timber.d("天气查询结果: $response")
        return VoiceResponse(text = response, shouldSpeak = true)
    }

    private suspend fun processSimpleQuery(command: VoiceCommand.SimpleQuery): VoiceResponse {
        val text = command.text.lowercase()
        
        val response = when {
            text.contains("你好") || text.contains("您好") -> {
                "你好！我是小宝，您的语音助手，有什么可以帮助您的吗？"
            }
            text.contains("谢谢") -> {
                "不客气，很高兴能帮助您！"
            }
            text.contains("再见") || text.contains("拜拜") -> {
                "再见！有需要随时叫我哦！"
            }
            text.contains("你是谁") -> {
                "我是小宝，您的专属语音助手"
            }
            text.contains("介绍") || text.contains("功能") || text.contains("能做什么") -> {
                "我可以为您查询时间、天气，还可以进行简单的对话交流"
            }
            text.contains("向右转") -> {
                "小车向右转"
            }
            text.contains("向前") -> {
                "小车向前走"
            }
            text.contains("向左转") -> {
                "小车向左转"
            }
            text.contains("后退") -> {
                "小车向后走"
            }


            else -> {
                getRandomResponse()
            }
        }
        
        Timber.d("简单查询结果: $response")
        return VoiceResponse(text = response, shouldSpeak = true)
    }

    private suspend fun processUnknownCommand(command: VoiceCommand.Unknown): VoiceResponse {
        val responses = listOf(
            "抱歉，我不太明白您的意思",
            "能再说一遍吗？",
            "我还在学习中，这个我暂时不懂",
            "您可以问我时间或天气"
        )
        val response = responses.random()
        Timber.d("未知命令响应: $response")
        return VoiceResponse(text = response, shouldSpeak = true)
    }

    private fun getRandomResponse(): String {
        val responses = listOf(
            "我明白了",
            "好的",
            "了解",
            "是的",
            "我在听",
            "请继续"
        )
        return responses.random()
    }
} 