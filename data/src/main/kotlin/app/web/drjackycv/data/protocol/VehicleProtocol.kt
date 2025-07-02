package app.web.drjackycv.data.protocol

/**
 * OpenBot ASCII 控制协议封装
 * 
 * 该对象提供了与 OpenBot ESP32 设备通信的所有 ASCII 协议指令生成方法。
 * 所有生成的指令字符串都以 '\n' 结尾，确保与 ESP32 解析协议一致。
 * 
 * 协议格式：
 * - 运动控制：c<左轮>,<右轮>\n
 * - 转向指示：i<左>,<右>\n
 * - LED灯光：l<前灯>,<后灯>\n
 * - 状态LED：n<颜色>,<状态>\n
 * - 心跳包：h<超时>\n
 * - 功能查询：f\n
 * - 传感器速率：<类型><间隔>\n
 */
object VehicleProtocol {
    
    // 协议参数范围常量
    private const val MIN_MOTOR_SPEED = -255
    private const val MAX_MOTOR_SPEED = 255
    private const val MIN_LED_BRIGHTNESS = 0
    private const val MAX_LED_BRIGHTNESS = 255
    private const val MIN_INDICATOR_STATE = 0
    private const val MAX_INDICATOR_STATE = 1
    private const val MIN_STATUS_LED_STATE = 0
    private const val MAX_STATUS_LED_STATE = 2
    private const val MIN_HEARTBEAT_TIMEOUT = 1
    private const val MAX_HEARTBEAT_TIMEOUT = 10000
    private const val MIN_SENSOR_INTERVAL = 0
    private const val MAX_SENSOR_INTERVAL = 10000
    
    // 有效的状态LED颜色
    private val VALID_LED_COLORS = setOf('r', 'g', 'b', 'y', 'c', 'm', 'w')
    
    // 有效的传感器类型
    private val VALID_SENSOR_TYPES = setOf('s', 'v', 'b', 'w', 't', 'a', 'g', 'c')
    
    /**
     * 生成车辆运动控制指令
     * 
     * @param left 左轮速度，范围 -255 到 255
     *             正值：前进，负值：后退，0：停止
     * @param right 右轮速度，范围 -255 到 255
     *              正值：前进，负值：后退，0：停止
     * @return 运动控制指令字符串，格式："c<left>,<right>\n"
     * @throws IllegalArgumentException 当参数超出有效范围时
     * 
     * 示例：
     * - move(100, 100) → "c100,100\n" (直线前进)
     * - move(-100, -100) → "c-100,-100\n" (直线后退)
     * - move(100, -100) → "c100,-100\n" (右转)
     * - move(-100, 100) → "c-100,100\n" (左转)
     * - move(0, 0) → "c0,0\n" (停止)
     */
    fun move(left: Int, right: Int): String {
        require(left in MIN_MOTOR_SPEED..MAX_MOTOR_SPEED) {
            "左轮速度 $left 超出有效范围 [$MIN_MOTOR_SPEED, $MAX_MOTOR_SPEED]"
        }
        require(right in MIN_MOTOR_SPEED..MAX_MOTOR_SPEED) {
            "右轮速度 $right 超出有效范围 [$MIN_MOTOR_SPEED, $MAX_MOTOR_SPEED]"
        }
        
        // 限制速度范围在 -255 到 255 之间（双重保护）
        val leftSpeed = left.coerceIn(MIN_MOTOR_SPEED, MAX_MOTOR_SPEED)
        val rightSpeed = right.coerceIn(MIN_MOTOR_SPEED, MAX_MOTOR_SPEED)
        return "c$leftSpeed,$rightSpeed\n"
    }
    
    /**
     * 生成转向指示灯控制指令
     * 
     * @param left 左转向灯状态，范围 0 到 1
     *             0：关闭，1：开启
     * @param right 右转向灯状态，范围 0 到 1
     *              0：关闭，1：开启
     * @return 转向指示灯控制指令字符串，格式："i<left>,<right>\n"
     * @throws IllegalArgumentException 当参数超出有效范围时
     * 
     * 示例：
     * - indicate(1, 0) → "i1,0\n" (左转向灯开启)
     * - indicate(0, 1) → "i0,1\n" (右转向灯开启)
     * - indicate(1, 1) → "i1,1\n" (双闪警示灯)
     * - indicate(0, 0) → "i0,0\n" (关闭所有转向灯)
     */
    fun indicate(left: Int, right: Int): String {
        require(left in MIN_INDICATOR_STATE..MAX_INDICATOR_STATE) {
            "左转向灯状态 $left 无效，必须为 0 或 1"
        }
        require(right in MIN_INDICATOR_STATE..MAX_INDICATOR_STATE) {
            "右转向灯状态 $right 无效，必须为 0 或 1"
        }
        
        // 限制状态值为 0 或 1（双重保护）
        val leftState = if (left > 0) 1 else 0
        val rightState = if (right > 0) 1 else 0
        return "i$leftState,$rightState\n"
    }
    
    /**
     * 生成 LED 灯光控制指令
     * 
     * @param front 前灯亮度，范围 0 到 255
     *              0：关闭，255：最大亮度
     * @param back 后灯亮度，范围 0 到 255
     *             0：关闭，255：最大亮度
     * @return LED 灯光控制指令字符串，格式："l<front>,<back>\n"
     * @throws IllegalArgumentException 当参数超出有效范围时
     * 
     * 示例：
     * - led(255, 128) → "l255,128\n" (前灯最亮，后灯中等亮度)
     * - led(0, 255) → "l0,255\n" (前灯关闭，后灯最亮)
     * - led(0, 0) → "l0,0\n" (关闭所有灯光)
     * - led(128, 64) → "l128,64\n" (前灯中等亮度，后灯较暗)
     */
    fun led(front: Int, back: Int): String {
        require(front in MIN_LED_BRIGHTNESS..MAX_LED_BRIGHTNESS) {
            "前灯亮度 $front 超出有效范围 [$MIN_LED_BRIGHTNESS, $MAX_LED_BRIGHTNESS]"
        }
        require(back in MIN_LED_BRIGHTNESS..MAX_LED_BRIGHTNESS) {
            "后灯亮度 $back 超出有效范围 [$MIN_LED_BRIGHTNESS, $MAX_LED_BRIGHTNESS]"
        }
        
        // 限制亮度范围在 0 到 255 之间（双重保护）
        val frontBrightness = front.coerceIn(MIN_LED_BRIGHTNESS, MAX_LED_BRIGHTNESS)
        val backBrightness = back.coerceIn(MIN_LED_BRIGHTNESS, MAX_LED_BRIGHTNESS)
        return "l$frontBrightness,$backBrightness\n"
    }
    
    /**
     * 生成状态 LED 控制指令
     * 
     * @param color LED 颜色标识符
     *              'r'：红色，'g'：绿色，'b'：蓝色，'y'：黄色
     *              'c'：青色，'m'：洋红色，'w'：白色
     * @param state LED 状态，范围 0 到 2
     *              0：关闭，1：常亮，2：闪烁
     * @return 状态 LED 控制指令字符串，格式："s_<color><state>\n"
     * @throws IllegalArgumentException 当参数无效时
     * 
     * 示例：
     * - statusLed('y', 1) → "s_y1\n" (黄色 LED 常亮)
     * - statusLed('r', 2) → "s_r2\n" (红色 LED 闪烁)
     * - statusLed('g', 0) → "s_g0\n" (绿色 LED 关闭)
     * - statusLed('b', 1) → "s_b1\n" (蓝色 LED 常亮)
     */
    fun statusLed(color: Char, state: Int): String {
        require(color in VALID_LED_COLORS) {
            "LED颜色 '$color' 无效，有效颜色为: ${VALID_LED_COLORS.joinToString(", ")}"
        }
        require(state in MIN_STATUS_LED_STATE..MAX_STATUS_LED_STATE) {
            "LED状态 $state 无效，有效状态为: $MIN_STATUS_LED_STATE-$MAX_STATUS_LED_STATE"
        }
        
        // 限制状态值在有效范围内（双重保护）
        val ledState = state.coerceIn(MIN_STATUS_LED_STATE, MAX_STATUS_LED_STATE)
        return "s_$color$ledState\n"
    }
    
    /**
     * 生成心跳包指令，用于维持设备连接状态
     * 
     * @param timeout 心跳超时时间，单位：毫秒，默认5000ms，范围 1 到 10000
     *                设备在超时时间内未收到心跳包将认为连接丢失
     * @return 心跳指令字符串，格式："h<timeout>\n"
     * @throws IllegalArgumentException 当超时时间超出有效范围时
     * 
     * 心跳包用于：
     * 1. 确认控制端与设备的连接状态
     * 2. 防止通信超时导致的安全停止
     * 3. 监控网络延迟和通信质量
     * 
     * 推荐使用频率：每1-2秒发送一次
     * 
     * 示例：
     * - heartbeat() → "h5000\n" (默认5秒心跳超时)
     * - heartbeat(2500) → "h2500\n" (2.5秒心跳超时)
     * - heartbeat(1) → "h1\n" (1毫秒心跳超时，用于测试)
     */
    fun heartbeat(timeout: Int = 5000): String {
        require(timeout in MIN_HEARTBEAT_TIMEOUT..MAX_HEARTBEAT_TIMEOUT) {
            "心跳超时时间 $timeout 超出有效范围 [$MIN_HEARTBEAT_TIMEOUT, $MAX_HEARTBEAT_TIMEOUT]"
        }
        
        // 确保超时时间在合理范围内，最小1ms，最大10000ms（双重保护）
        val heartbeatTimeout = timeout.coerceIn(MIN_HEARTBEAT_TIMEOUT, MAX_HEARTBEAT_TIMEOUT)
        return "h$heartbeatTimeout\n"
    }
    
    /**
     * 生成设备功能查询指令
     * 
     * @return 功能查询指令字符串，格式："f\n"
     * 
     * 发送此指令后，设备将返回其支持的功能列表，
     * 包括传感器类型、执行器能力等信息。
     * 
     * 示例：
     * - requestFeatures() → "f\n"
     * 
     * 典型响应格式：
     * - "fRTR_TT:v:i:s:lf:\n" (支持遥控、电压监测、转向灯、声纳、前灯)
     */
    fun requestFeatures(): String {
        return "f\n"
    }
    
    /**
     * 生成传感器数据上报速率设置指令
     * 
     * @param type 传感器类型标识符
     *             's'：速度传感器
     *             'v'：电压传感器
     *             'b'：电池传感器
     *             'w'：轮子编码器
     *             't'：温度传感器
     *             'a'：加速度计
     *             'g'：陀螺仪
     *             'c'：指南针/磁力计
     * @param interval 数据上报间隔，单位：毫秒，范围 0 到 10000
     *                 0：停止上报
     *                 建议范围：100-5000ms
     * @return 传感器速率设置指令字符串，格式："d_<type><interval>\n"
     * @throws IllegalArgumentException 当参数无效时
     * 
     * 示例：
     * - setSensorRate('s', 100) → "d_s100\n" (速度传感器每100ms上报一次)
     * - setSensorRate('v', 500) → "d_v500\n" (电压传感器每500ms上报一次)
     * - setSensorRate('b', 200) → "d_b200\n" (电池传感器每200ms上报一次)
     * - setSensorRate('w', 0) → "d_w0\n" (停止轮子编码器数据上报)
     * - setSensorRate('t', 1000) → "d_t1000\n" (温度传感器每1秒上报一次)
     */
    fun setSensorRate(type: Char, interval: Int): String {
        require(type in VALID_SENSOR_TYPES) {
            "传感器类型 '$type' 无效，有效类型为: ${VALID_SENSOR_TYPES.joinToString(", ")}"
        }
        require(interval in MIN_SENSOR_INTERVAL..MAX_SENSOR_INTERVAL) {
            "传感器间隔 $interval 超出有效范围 [$MIN_SENSOR_INTERVAL, $MAX_SENSOR_INTERVAL]"
        }
        
        // 确保间隔在有效范围内（双重保护）
        val reportInterval = interval.coerceIn(MIN_SENSOR_INTERVAL, MAX_SENSOR_INTERVAL)
        return "d_$type$reportInterval\n"
    }
    
    /**
     * 预定义常用指令组合
     * 提供一些常见操作的快捷方法
     */
    object Commands {
        
        /** 停止所有运动 */
        fun stop(): String = VehicleProtocol.move(0, 0)
        
        /** 直线前进 */
        fun forward(speed: Int = 150): String = VehicleProtocol.move(speed, speed)
        
        /** 直线后退 */
        fun backward(speed: Int = 150): String = VehicleProtocol.move(-speed, -speed)
        
        /** 原地左转 */
        fun turnLeft(speed: Int = 100): String = VehicleProtocol.move(-speed, speed)
        
        /** 原地右转 */
        fun turnRight(speed: Int = 100): String = VehicleProtocol.move(speed, -speed)
        
        /** 前进左转 */
        fun curveLeft(speed: Int = 150): String = VehicleProtocol.move(speed / 2, speed)
        
        /** 前进右转 */
        fun curveRight(speed: Int = 150): String = VehicleProtocol.move(speed, speed / 2)
        
        /** 开启前灯 */
        fun headlightsOn(): String = VehicleProtocol.led(255, 0)
        
        /** 开启尾灯 */
        fun taillightsOn(): String = VehicleProtocol.led(0, 255)
        
        /** 关闭所有灯光 */
        fun lightsOff(): String = VehicleProtocol.led(0, 0)
        
        /** 双闪警示灯 */
        fun hazardLights(): String = VehicleProtocol.indicate(1, 1)
        
        /** 关闭转向灯 */
        fun indicatorsOff(): String = VehicleProtocol.indicate(0, 0)
        
        /** 左转向灯 */
        fun leftIndicator(): String = VehicleProtocol.indicate(1, 0)
        
        /** 右转向灯 */
        fun rightIndicator(): String = VehicleProtocol.indicate(0, 1)
        
        /** 标准心跳包 (2秒超时) */
        fun standardHeartbeat(): String = VehicleProtocol.heartbeat(2000)
        
        /** 快速心跳包 (1秒超时) */
        fun fastHeartbeat(): String = VehicleProtocol.heartbeat(1000)
        
        /** 慢速心跳包 (5秒超时) */
        fun slowHeartbeat(): String = VehicleProtocol.heartbeat(5000)
        
        /** 红色状态LED警告 */
        fun warningLed(): String = VehicleProtocol.statusLed('r', 2)
        
        /** 绿色状态LED正常 */
        fun normalLed(): String = VehicleProtocol.statusLed('g', 1)
        
        /** 黄色状态LED注意 */
        fun cautionLed(): String = VehicleProtocol.statusLed('y', 1)
        
        /** 关闭状态LED */
        fun statusLedOff(): String = VehicleProtocol.statusLed('w', 0)
        
        /** 启用基本传感器监控 */
        fun enableBasicSensors(): List<String> = listOf(
            VehicleProtocol.setSensorRate('s', 500),   // 速度每500ms
            VehicleProtocol.setSensorRate('v', 1000),  // 电压每1秒
            VehicleProtocol.setSensorRate('w', 200)    // 轮速每200ms
        )
        
        /** 启用完整传感器监控 */
        fun enableFullSensors(): List<String> = listOf(
            VehicleProtocol.setSensorRate('v', 1000),  // 电压每1秒
            VehicleProtocol.setSensorRate('s', 200),   // 速度每200ms
            VehicleProtocol.setSensorRate('b', 2000),  // 电池每2秒
            VehicleProtocol.setSensorRate('w', 100),   // 轮子编码器每100ms
            VehicleProtocol.setSensorRate('t', 5000),  // 温度每5秒
            VehicleProtocol.setSensorRate('a', 100),   // 加速度计每100ms
            VehicleProtocol.setSensorRate('g', 100),   // 陀螺仪每100ms
            VehicleProtocol.setSensorRate('c', 1000)   // 指南针每1秒
        )
        
        /** 禁用所有传感器 */
        fun disableAllSensors(): List<String> = listOf(
            VehicleProtocol.setSensorRate('v', 0),
            VehicleProtocol.setSensorRate('s', 0),
            VehicleProtocol.setSensorRate('b', 0),
            VehicleProtocol.setSensorRate('w', 0),
            VehicleProtocol.setSensorRate('t', 0),
            VehicleProtocol.setSensorRate('a', 0),
            VehicleProtocol.setSensorRate('g', 0),
            VehicleProtocol.setSensorRate('c', 0)
        )
    }
    
    /**
     * 协议验证工具
     * 用于验证生成的指令是否符合协议规范
     */
    object Validator {
        
        /** 验证指令格式是否正确 */
        fun isValidCommand(command: String): Boolean {
            if (command.isEmpty() || !command.endsWith('\n')) return false
            
            val trimmed = command.trim()
            if (trimmed.isEmpty()) return false
            
            return when {
                trimmed.startsWith('c') -> isValidMoveCommand(trimmed)
                trimmed.startsWith('i') -> isValidIndicateCommand(trimmed)
                trimmed.startsWith('l') -> isValidLedCommand(trimmed)
                trimmed.startsWith("s_") -> isValidStatusLedCommand(trimmed)
                trimmed.startsWith('h') -> isValidHeartbeatCommand(trimmed)
                trimmed == "f" -> true
                trimmed.startsWith("d_") -> isValidSensorCommand(trimmed)
                else -> false
            }
        }
        
        private fun isValidMoveCommand(cmd: String): Boolean {
            val regex = Regex("^c-?\\d+,-?\\d+$")
            return regex.matches(cmd)
        }
        
        private fun isValidIndicateCommand(cmd: String): Boolean {
            val regex = Regex("^i[01],[01]$")
            return regex.matches(cmd)
        }
        
        private fun isValidLedCommand(cmd: String): Boolean {
            val regex = Regex("^l\\d+,\\d+$")
            return regex.matches(cmd)
        }
        
        private fun isValidStatusLedCommand(cmd: String): Boolean {
            val regex = Regex("^s_[rgbycmw][012]$")
            return regex.matches(cmd)
        }
        
        private fun isValidHeartbeatCommand(cmd: String): Boolean {
            val regex = Regex("^h\\d+$")
            return regex.matches(cmd)
        }
        
        private fun isValidSensorCommand(cmd: String): Boolean {
            val regex = Regex("^d_[svbwtacg]\\d+$")
            return regex.matches(cmd)
        }
    }
} 