package app.web.drjackycv.domain.command

/**
 * 指令编码系统
 * 格式: [分类前缀][4位数字] 如 F0109, G0101, H0102
 */
data class CommandCode(
    val category: CommandCategory,
    val id: String
) {
    val fullCode: String get() = "${category.prefix}$id"
    
    companion object {
        fun parse(code: String): CommandCode? {
            if (code.length != 5) return null
            val prefix = code.substring(0, 1)
            val id = code.substring(1)
            val category = CommandCategory.fromPrefix(prefix) ?: return null
            return CommandCode(category, id)
        }
    }
}

/**
 * 指令分类枚举
 */
enum class CommandCategory(val prefix: String, val description: String) {
    FUNCTION("F", "功能性指令"),      // 相机控制、音量调节、系统操作等
    INTERACTION("G", "交互性指令"),   // 问候、感谢、结束对话等
    QUERY("H", "查询性指令");        // 时间、天气、电量查询等
    
    companion object {
        fun fromPrefix(prefix: String): CommandCategory? = 
            values().find { it.prefix.equals(prefix, ignoreCase = true) }
    }
}

/**
 * 指令上下文信息
 */
data class CommandContext(
    val conversationHistory: List<String> = emptyList(),
    val userPreferences: Map<String, Any> = emptyMap(),
    val systemState: Map<String, Any> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * 指令处理结果
 */
data class CommandResult(
    val success: Boolean,
    val response: String,
    val shouldSpeak: Boolean = true,
    val additionalData: Map<String, Any> = emptyMap(),
    val nextAction: NextAction? = null
)

/**
 * 后续动作类型
 */
sealed class NextAction {
    object None : NextAction()
    object ContinueListening : NextAction()
    object EndConversation : NextAction()
    data class SwitchMode(val mode: String) : NextAction()
    data class ExecuteFunction(val function: String, val params: Map<String, Any>) : NextAction()
}

/**
 * 统一指令接口
 */
interface Command {
    val code: CommandCode
    val name: String
    val description: String
    val triggerPatterns: List<String>          // 触发词模式
    val contextKeywords: List<String>          // 上下文关键词
    val requiredPermissions: List<String>      // 所需权限
    
    /**
     * 判断输入是否匹配此指令
     */
    fun matches(input: String, context: CommandContext? = null): MatchResult
    
    /**
     * 获取匹配置信度 (0.0 - 1.0)
     */
    fun getConfidence(input: String, context: CommandContext? = null): Float
}

/**
 * 匹配结果
 */
data class MatchResult(
    val matched: Boolean,
    val confidence: Float,
    val extractedParams: Map<String, Any> = emptyMap()
)

/**
 * 指令处理器接口
 */
interface CommandHandler<T : Command> {
    /**
     * 处理指令
     */
    suspend fun handle(command: T, input: String, context: CommandContext): CommandResult
    
    /**
     * 检查是否能处理该指令
     */
    fun canHandle(command: Command): Boolean
}

/**
 * 指令注册表接口
 */
interface CommandRegistry {
    /**
     * 注册指令
     */
    fun registerCommand(command: Command)
    
    /**
     * 注册指令处理器
     */
    fun <T : Command> registerHandler(commandClass: Class<T>, handler: CommandHandler<T>)
    
    /**
     * 查找匹配的指令
     */
    fun findMatchingCommands(input: String, context: CommandContext? = null): List<Pair<Command, MatchResult>>
    
    /**
     * 获取最佳匹配指令
     */
    fun getBestMatch(input: String, context: CommandContext? = null): Pair<Command, MatchResult>?
    
    /**
     * 获取指令处理器
     */
    fun <T : Command> getHandler(command: T): CommandHandler<T>?
}

/**
 * 指令系统门面接口
 */
interface CommandSystem {
    /**
     * 处理用户输入
     */
    suspend fun processInput(input: String, context: CommandContext? = null): CommandResult
    
    /**
     * 获取可用指令列表
     */
    fun getAvailableCommands(): List<Command>
    
    /**
     * 获取指令帮助信息
     */
    fun getCommandHelp(commandCode: String): String?
} 