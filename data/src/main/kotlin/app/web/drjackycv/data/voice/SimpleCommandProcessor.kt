package app.web.drjackycv.data.voice

import app.web.drjackycv.domain.chat.entity.ApiState
import app.web.drjackycv.domain.chat.entity.ApiType
import app.web.drjackycv.domain.chat.entity.Message
import app.web.drjackycv.domain.chat.repository.ChatRepository
import app.web.drjackycv.domain.voice.CommandProcessor
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceResponse
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.last
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SimpleCommandProcessor @Inject constructor(
    private val chatRepository: ChatRepository
) : CommandProcessor {

    companion object {
        private const val TAG = "CommandProcessor"
    }

    override fun parseCommand(text: String): VoiceCommand {
        val normalizedText = text.lowercase().trim()
        
        return when {
            isTimeQuery(normalizedText) -> VoiceCommand.TimeQuery(text)
            isWeatherQuery(normalizedText) -> VoiceCommand.WeatherQuery(text)
            isVehicleControl(normalizedText) -> VoiceCommand.VehicleControl(text)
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
            is VoiceCommand.VehicleControl -> processVehicleControl(command)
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

    private fun isVehicleControl(text: String): Boolean {
        val vehicleKeywords = setOf(
            "前进", "向前", "往前", "前行", "向前走", "往前走",
            "后退", "向后", "往后", "后行", "向后走", "往后走", "倒退",
            "左转", "向左", "往左", "左拐", "向左转", "往左转", "左转弯",
            "右转", "向右", "往右", "右拐", "向右转", "往右转", "右转弯",
            "停止", "停车", "刹车", "停下", "停住", "不动",
            "开灯", "头灯", "灯光", "打开灯", "开头灯", "开大灯",
            "关灯", "关头灯", "关大灯", "关闭灯", "关闭头灯",
            "开始", "启动", "运行", "行驶", "走", "动",
            "巡逻", "巡航", "自动", "跟随", "追踪"
        )
        return vehicleKeywords.any { text.contains(it) }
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
        return try {
            Timber.d("未知命令，尝试使用LLM处理: ${command.text}")
            
            // 创建用户消息
            val userMessage = Message(
                chatId = 0, // 使用默认聊天ID
                content = command.text,
                platformType = null // 用户消息没有platformType
            )
            
            // 使用DeepSeek作为默认提供商（速度快、成本低）
            val responseFlow = chatRepository.completeDeepSeekChat(userMessage, emptyList())
            
            // 收集流中的文本响应
            val responseBuilder = StringBuilder()
            
            responseFlow.collect { apiState ->
                when (apiState) {
                    is ApiState.Success -> {
                        responseBuilder.append(apiState.textChunk)
                    }
                    is ApiState.Error -> {
                        Timber.e("LLM响应错误: ${apiState.message}")
                        throw Exception(apiState.message)
                    }
                    is ApiState.Loading -> {
                        // 加载中，继续等待
                    }
                    is ApiState.Done -> {
                        // 完成，退出循环
                        return@collect
                    }
                }
            }
            
            val finalResponse = responseBuilder.toString().trim()
            if (finalResponse.isNotEmpty()) {
                Timber.d("LLM响应: $finalResponse")
                VoiceResponse(text = finalResponse, shouldSpeak = true)
            } else {
                // 如果LLM没有返回有效响应，回退到默认响应
                getFallbackResponse()
            }
            
        } catch (e: Exception) {
            Timber.w(e, "LLM处理失败，使用默认响应")
            getFallbackResponse()
        }
    }
    
    private fun getFallbackResponse(): VoiceResponse {
        val responses = listOf(
            "抱歉，我不太明白您的意思",
            "能再说一遍吗？",
            "我还在学习中，这个我暂时不懂",
            "您可以问我时间或天气"
        )
        val response = responses.random()
        Timber.d("回退响应: $response")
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
    
    private suspend fun processVehicleControl(command: VoiceCommand.VehicleControl): VoiceResponse {
        Timber.d("处理车辆控制命令: ${command.text}")
        
        // 根据命令文本确定动作类型和响应
        val (action, response) = when {
            command.text.contains("前进") || command.text.contains("向前") || command.text.contains("往前") -> 
                "前进" to "小车正在前进"
            command.text.contains("后退") || command.text.contains("向后") || command.text.contains("往后") || command.text.contains("倒退") -> 
                "后退" to "小车正在后退"
            command.text.contains("左转") || command.text.contains("向左") || command.text.contains("往左") -> 
                "左转" to "小车正在左转"
            command.text.contains("右转") || command.text.contains("向右") || command.text.contains("往右") -> 
                "右转" to "小车正在右转"
            command.text.contains("停止") || command.text.contains("停车") || command.text.contains("刹车") -> 
                "停止" to "小车已停止"
            command.text.contains("开灯") || command.text.contains("头灯") || command.text.contains("打开灯") -> 
                "开灯" to "头灯已打开"
            command.text.contains("关灯") || command.text.contains("关头灯") || command.text.contains("关闭灯") -> 
                "关灯" to "头灯已关闭"
            command.text.contains("巡逻") || command.text.contains("巡航") -> 
                "巡逻" to "小车开始巡逻模式"
            command.text.contains("跟随") || command.text.contains("追踪") -> 
                "跟随" to "小车开始跟随模式"
            else -> 
                "执行车辆控制" to "正在执行车辆控制指令"
        }
        
        Timber.d("车辆控制动作: $action")
        return VoiceResponse(
            text = response,
            shouldSpeak = true
        )
    }
} 