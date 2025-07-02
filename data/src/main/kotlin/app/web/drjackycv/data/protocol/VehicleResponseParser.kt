package app.web.drjackycv.data.protocol

import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.model.toRobotStatus
import app.web.drjackycv.domain.model.merge
import android.util.Log

/**
 * OpenBot ASCII 协议响应解析器
 * 
 * 该类负责解析从 OpenBot ESP32 设备接收到的 ASCII 协议响应数据，
 * 将原始字节流转换为结构化的 RobotStatus 对象。
 * 
 * 支持的响应格式：
 * - 电压数据：v12.5\n
 * - 声纳数据：s25.4\n
 * - 轮速数据：w125.5,130.2\n
 * - 准备状态：r\n
 * - 功能配置：fRTR_TT:v:i:s:lf:\n
 * - 混合数据包：多行响应
 */
object VehicleResponseParser {
    
    private const val TAG = "VehicleResponseParser"
    
    /**
     * 解析从设备接收到的原始字节数据
     * 
     * @param data 原始字节数组
     * @return 解析后的机器人状态对象，如果解析失败返回包含原始数据的空状态
     */
    fun parse(data: ByteArray): RobotStatus {
        return try {
            // 尝试将字节数组转换为UTF-8字符串
            val rawString = String(data, Charsets.UTF_8)
            // 检查是否包含有效的字符（非控制字符，除了换行符）
            val isValidUtf8 = rawString.all { char ->
                char.isLetterOrDigit() || char in ".,:-_\n\r\t "
            }
            
            if (isValidUtf8) {
                Log.d(TAG, "解析原始数据: \"$rawString\"")
                parse(rawString)
            } else {
                // 如果不是有效的UTF-8或包含无效字符，返回十六进制表示
                Log.w(TAG, "检测到非UTF-8字节数据，转换为十六进制表示")
                val hexString = data.joinToString("") { "%02X".format(it) }
                RobotStatus(
                    rawData = hexString,
                    timestamp = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "解析字节数据时发生异常: ${e.message}", e)
            // 返回包含十六进制数据的空状态
            val hexString = data.joinToString("") { "%02X".format(it) }
            RobotStatus(
                rawData = hexString,
                timestamp = System.currentTimeMillis()
            )
        }
    }
    
    /**
     * 解析ASCII协议响应字符串
     * 
     * @param response 从设备接收到的ASCII响应字符串
     * @return 解析后的机器人状态对象
     */
    fun parse(response: String): RobotStatus {
        if (response.isBlank()) {
            Log.w(TAG, "收到空响应")
            return RobotStatus(rawData = response, timestamp = System.currentTimeMillis())
        }
        
        Log.d(TAG, "解析响应字符串: \"$response\"")
        
        return try {
            // 清理响应字符串，移除多余的空白字符
            val cleanResponse = response.trim()
            
            // 检查是否为多行响应
            if (cleanResponse.contains('\n')) {
                parseMultiLineResponse(response, cleanResponse)  // 传递原始和清理后的响应
            } else {
                parseSingleLineResponse(response, cleanResponse)  // 传递原始和清理后的响应
            }
        } catch (e: Exception) {
            Log.e(TAG, "解析响应时发生异常: ${e.message}", e)
            RobotStatus(rawData = response, timestamp = System.currentTimeMillis())
        }
    }
    
    /**
     * 解析单行响应
     */
    private fun parseSingleLineResponse(originalResponse: String, cleanResponse: String): RobotStatus {
        Log.d(TAG, "解析单行响应: \"$cleanResponse\"")
        
        val status = cleanResponse.toRobotStatus().copy(rawData = originalResponse)
        Log.d(TAG, "解析结果: ${status.getStatusSummary()}")
        
        return status
    }
    
    /**
     * 解析多行响应
     */
    private fun parseMultiLineResponse(originalResponse: String, cleanResponse: String): RobotStatus {
        Log.d(TAG, "解析多行响应")
        
        // 分割成多行并逐行解析
        val lines = cleanResponse.split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        
        Log.d(TAG, "分割后的行数: ${lines.size}")
        lines.forEachIndexed { index, line ->
            Log.d(TAG, "第${index + 1}行: \"$line\"")
        }
        
        // 解析每一行并合并结果
        val statusList = lines.map { line ->
            val status = line.toRobotStatus()
            Log.d(TAG, "行解析结果: ${status.getStatusSummary()}")
            status
        }
        
        // 合并所有状态为一个完整状态
        val mergedStatus = statusList.merge().copy(rawData = originalResponse)
        Log.d(TAG, "合并后的最终状态: ${mergedStatus.getStatusSummary()}")
        
        return mergedStatus
    }
    
    /**
     * 解析增量状态更新
     * 
     * 用于将新接收到的状态数据与现有状态合并，
     * 只更新发生变化的部分，保留其他部分的数据。
     * 
     * @param currentState 当前状态
     * @param newData 新接收到的数据
     * @return 合并后的新状态
     */
    fun parseIncremental(currentState: RobotStatus, newData: ByteArray): RobotStatus {
        val newStatus = parse(newData)
        return mergeStates(currentState, newStatus)
    }
    
    /**
     * 解析增量状态更新（字符串版本）
     */
    fun parseIncremental(currentState: RobotStatus, newResponse: String): RobotStatus {
        val newStatus = parse(newResponse)
        return mergeStates(currentState, newStatus)
    }
    
    /**
     * 合并两个状态对象
     * 
     * 新状态中的非空字段会覆盖当前状态中的对应字段，
     * 新状态中的空字段会保留当前状态中的值。
     */
    private fun mergeStates(currentState: RobotStatus, newState: RobotStatus): RobotStatus {
        Log.d(TAG, "合并状态:")
        Log.d(TAG, "  当前状态: ${currentState.getStatusSummary()}")
        Log.d(TAG, "  新状态: ${newState.getStatusSummary()}")
        
        val mergedState = RobotStatus(
            battery = newState.battery ?: currentState.battery,
            sonar = newState.sonar ?: currentState.sonar,
            wheelSpeed = newState.wheelSpeed ?: currentState.wheelSpeed,
            readyState = newState.readyState ?: currentState.readyState,
            featureConfig = newState.featureConfig ?: currentState.featureConfig,
            rawData = if (newState.rawData.isNotBlank()) {
                newState.rawData
            } else {
                currentState.rawData
            },
            timestamp = System.currentTimeMillis()
        )
        
        Log.d(TAG, "  合并结果: ${mergedState.getStatusSummary()}")
        return mergedState
    }
    
    /**
     * 验证响应格式是否正确
     * 
     * @param response 响应字符串
     * @return 是否为有效的协议响应
     */
    fun isValidResponse(response: String): Boolean {
        if (response.isBlank()) return false
        
        val trimmed = response.trim()
        
        // 检查单行响应
        if (!trimmed.contains('\n')) {
            return isValidSingleLineResponse(trimmed)
        }
        
        // 检查多行响应
        val lines = trimmed.split('\n')
        
        // 检查是否包含空行或只有空白字符的行
        for (line in lines) {
            if (line.trim().isEmpty()) {
                return false  // 包含空行视为无效
            }
        }
        
        // 验证所有非空行都是有效的单行响应
        return lines.map { it.trim() }.all { isValidSingleLineResponse(it) }
    }
    
    /**
     * 验证单行响应格式
     */
    private fun isValidSingleLineResponse(line: String): Boolean {
        if (line.isEmpty()) return false
        
        return when (line[0]) {
            'v' -> isValidVoltageResponse(line)
            's' -> isValidSonarResponse(line)
            'w' -> isValidWheelSpeedResponse(line)
            'r' -> line == "r"
            'f' -> isValidFeatureResponse(line)
            else -> {
                Log.d(TAG, "未识别的响应格式: \"$line\"")
                false
            }
        }
    }
    
    /**
     * 验证电压响应格式: v12.5
     */
    private fun isValidVoltageResponse(response: String): Boolean {
        val regex = Regex("^v\\d+(\\.\\d+)?$")
        return regex.matches(response)
    }
    
    /**
     * 验证声纳响应格式: s25.4
     */
    private fun isValidSonarResponse(response: String): Boolean {
        val regex = Regex("^s\\d+(\\.\\d+)?$")
        return regex.matches(response)
    }
    
    /**
     * 验证轮速响应格式: w125.5,130.2
     */
    private fun isValidWheelSpeedResponse(response: String): Boolean {
        val regex = Regex("^w-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?$")
        return regex.matches(response)
    }
    
    /**
     * 验证功能响应格式: fRTR_TT:v:i:s:lf:
     */
    private fun isValidFeatureResponse(response: String): Boolean {
        val regex = Regex("^f[a-zA-Z0-9_:]+$")
        return regex.matches(response)
    }
    
    /**
     * 解析统计信息
     */
    data class ParseStats(
        val totalReceived: Int = 0,
        val successfullyParsed: Int = 0,
        val parseErrors: Int = 0,
        val lastParseTime: Long = 0L
    ) {
        val successRate: Double
            get() = if (totalReceived > 0) successfullyParsed.toDouble() / totalReceived else 0.0
        
        val errorRate: Double
            get() = if (totalReceived > 0) parseErrors.toDouble() / totalReceived else 0.0
    }
    
    // 解析统计 - 添加线程安全支持
    @Volatile
    private var parseStats = ParseStats()
    
    /**
     * 获取解析统计信息
     */
    @Synchronized
    fun getParseStats(): ParseStats = parseStats
    
    /**
     * 重置解析统计
     */
    @Synchronized
    fun resetParseStats() {
        parseStats = ParseStats()
    }
    
    /**
     * 更新解析统计 - 线程安全版本
     */
    @Synchronized
    private fun updateStats(success: Boolean) {
        parseStats = parseStats.copy(
            totalReceived = parseStats.totalReceived + 1,
            successfullyParsed = if (success) parseStats.successfullyParsed + 1 else parseStats.successfullyParsed,
            parseErrors = if (!success) parseStats.parseErrors + 1 else parseStats.parseErrors,
            lastParseTime = System.currentTimeMillis()
        )
    }
    
    /**
     * 检查解析是否成功
     */
    private fun isParseSuccessful(response: String, result: RobotStatus): Boolean {
        // 如果是有效的响应格式，且至少有一个字段被解析出来，认为是成功的
        if (isValidResponse(response)) {
            return result.battery != null || 
                   result.sonar != null || 
                   result.wheelSpeed != null || 
                   result.readyState != null || 
                   result.featureConfig != null
        }
        return false
    }
    
    /**
     * 解析并更新统计（带统计的版本）
     */
    fun parseWithStats(data: ByteArray): RobotStatus {
        val result = parse(data)
        val dataString = try {
            String(data, Charsets.UTF_8)
        } catch (e: Exception) {
            data.joinToString("") { "%02X".format(it) }
        }
        val success = isParseSuccessful(dataString, result)
        updateStats(success)
        return result
    }
    
    /**
     * 解析并更新统计（字符串版本）
     */
    fun parseWithStats(response: String): RobotStatus {
        val result = parse(response)
        val success = isParseSuccessful(response, result)
        updateStats(success)
        return result
    }
} 