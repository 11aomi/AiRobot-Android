package app.web.drjackycv.data.protocol

import app.web.drjackycv.domain.model.RobotStatus
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

/**
 * VehicleResponseParser 单元测试类
 * 
 * 测试 OpenBot ASCII 协议响应解析器的各种功能：
 * - 字节数组解析
 * - 字符串解析
 * - 单行/多行响应解析
 * - 增量状态更新
 * - 格式验证
 * - 错误处理
 * - 解析统计
 */
class VehicleResponseParserTest {

    @Before
    fun setUp() {
        // 重置解析统计
        VehicleResponseParser.resetParseStats()
    }

    // ==================== 字节数组解析测试 ====================

    @Test
    fun `should_parse_voltage_byte_array_when_input_v11_85`() {
        // Given
        val voltageData = "v11.85".toByteArray(Charsets.UTF_8)
        
        // When
        val status = VehicleResponseParser.parse(voltageData)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals("v11.85", status.rawData)
        assertTrue(status.timestamp > 0)
    }

    @Test
    fun `should_parse_sonar_byte_array_when_input_s25_4`() {
        // Given
        val sonarData = "s25.4".toByteArray(Charsets.UTF_8)
        
        // When
        val status = VehicleResponseParser.parse(sonarData)
        
        // Then
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNull(status.battery)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals("s25.4", status.rawData)
    }

    @Test
    fun `should_parse_wheel_speed_byte_array_when_input_w125_5_comma_130_2`() {
        // Given
        val wheelData = "w125.5,130.2".toByteArray(Charsets.UTF_8)
        
        // When
        val status = VehicleResponseParser.parse(wheelData)
        
        // Then
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals("w125.5,130.2", status.rawData)
    }

    @Test
    fun `should_parse_ready_state_byte_array_when_input_r`() {
        // Given
        val readyData = "r".toByteArray(Charsets.UTF_8)
        
        // When
        val status = VehicleResponseParser.parse(readyData)
        
        // Then
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.featureConfig)
        assertEquals("r", status.rawData)
    }

    @Test
    fun `should_parse_feature_config_byte_array_when_input_fRTR_TT_v_i_s`() {
        // Given
        val featureData = "fRTR_TT:v:i:s".toByteArray(Charsets.UTF_8)
        
        // When
        val status = VehicleResponseParser.parse(featureData)
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s", status.featureConfig!!.rawFeatures)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertEquals("fRTR_TT:v:i:s", status.rawData)
    }

    @Test
    fun `should_handle_invalid_utf8_byte_array_when_input_binary_data`() {
        // Given
        val binaryData = byteArrayOf(0x00.toByte(), 0x01.toByte(), 0x02.toByte(), 0xFF.toByte(), 0xFE.toByte())
        
        // When
        val status = VehicleResponseParser.parse(binaryData)
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals("000102FFFE", status.rawData)
        assertTrue(status.timestamp > 0)
    }

    // ==================== 字符串解析测试 ====================

    @Test
    fun `should_parse_voltage_string_when_input_v11_85`() {
        // Given
        val voltageResponse = "v11.85"
        
        // When
        val status = VehicleResponseParser.parse(voltageResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertEquals(voltageResponse, status.rawData)
    }

    @Test
    fun `should_parse_sonar_string_when_input_s25_4`() {
        // Given
        val sonarResponse = "s25.4"
        
        // When
        val status = VehicleResponseParser.parse(sonarResponse)
        
        // Then
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertEquals(sonarResponse, status.rawData)
    }

    @Test
    fun `should_parse_wheel_speed_string_when_input_w125_5_comma_130_2`() {
        // Given
        val wheelResponse = "w125.5,130.2"
        
        // When
        val status = VehicleResponseParser.parse(wheelResponse)
        
        // Then
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertEquals(wheelResponse, status.rawData)
    }

    @Test
    fun `should_parse_ready_state_string_when_input_r`() {
        // Given
        val readyResponse = "r"
        
        // When
        val status = VehicleResponseParser.parse(readyResponse)
        
        // Then
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertEquals(readyResponse, status.rawData)
    }

    @Test
    fun `should_parse_feature_config_string_when_input_fRTR_TT_v_i_s`() {
        // Given
        val featureResponse = "fRTR_TT:v:i:s"
        
        // When
        val status = VehicleResponseParser.parse(featureResponse)
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s", status.featureConfig!!.rawFeatures)
        assertEquals(featureResponse, status.rawData)
    }

    // ==================== 多行响应解析测试 ====================

    @Test
    fun `should_parse_multi_line_response_when_input_voltage_and_sonar`() {
        // Given
        val multiLineResponse = "v11.85\ns25.4"
        
        // When
        val status = VehicleResponseParser.parse(multiLineResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(multiLineResponse, status.rawData)
    }

    @Test
    fun `should_parse_multi_line_response_when_input_all_data_types`() {
        // Given
        val multiLineResponse = "v11.85\ns25.4\nw125.5,130.2\nr\nfRTR_TT:v:i:s"
        
        // When
        val status = VehicleResponseParser.parse(multiLineResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s", status.featureConfig!!.rawFeatures)
        assertEquals(multiLineResponse, status.rawData)
    }

    @Test
    fun `should_parse_multi_line_response_with_empty_lines`() {
        // Given
        val multiLineResponse = "v11.85\n\ns25.4\n  \nw125.5,130.2"
        
        // When
        val status = VehicleResponseParser.parse(multiLineResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertEquals(multiLineResponse, status.rawData)
    }

    @Test
    fun `should_parse_multi_line_response_with_whitespace`() {
        // Given
        val multiLineResponse = "  v11.85  \n  s25.4  \n  w125.5,130.2  "
        
        // When
        val status = VehicleResponseParser.parse(multiLineResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertEquals(multiLineResponse, status.rawData)
    }

    // ==================== 增量状态更新测试 ====================

    @Test
    fun `should_merge_incremental_voltage_update`() {
        // Given
        val currentState = RobotStatus(
            battery = RobotStatus.Battery(10.0),
            sonar = RobotStatus.SonarData(20.0),
            wheelSpeed = RobotStatus.WheelSpeed(100.0, 110.0),
            readyState = RobotStatus.ReadyState(true),
            featureConfig = RobotStatus.FeatureConfig("RTR_TT:v:i:s", mapOf("RTR_TT" to true, "v" to true, "i" to true, "s" to true)),
            rawData = "previous_data",
            timestamp = 1000L
        )
        val newData = "v12.5".toByteArray(Charsets.UTF_8)
        
        // When
        val mergedState = VehicleResponseParser.parseIncremental(currentState, newData)
        
        // Then
        assertNotNull(mergedState.battery)
        assertEquals(12.5, mergedState.battery!!.voltage, 0.01)
        assertNotNull(mergedState.sonar)
        assertEquals(20.0, mergedState.sonar!!.distance, 0.01)
        assertNotNull(mergedState.wheelSpeed)
        assertEquals(100.0, mergedState.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(110.0, mergedState.wheelSpeed!!.rightSpeed, 0.01)
        assertNotNull(mergedState.readyState)
        assertTrue(mergedState.readyState!!.isReady)
        assertNotNull(mergedState.featureConfig)
        assertEquals("RTR_TT:v:i:s", mergedState.featureConfig!!.rawFeatures)
        assertEquals("v12.5", mergedState.rawData)
        assertTrue(mergedState.timestamp > currentState.timestamp)
    }

    @Test
    fun `should_merge_incremental_sonar_update`() {
        // Given
        val currentState = RobotStatus(
            battery = RobotStatus.Battery(10.0),
            sonar = RobotStatus.SonarData(20.0),
            wheelSpeed = RobotStatus.WheelSpeed(100.0, 110.0),
            readyState = RobotStatus.ReadyState(true),
            featureConfig = RobotStatus.FeatureConfig("RTR_TT:v:i:s", mapOf("RTR_TT" to true, "v" to true, "i" to true, "s" to true)),
            rawData = "previous_data",
            timestamp = 1000L
        )
        val newResponse = "s30.5"
        
        // When
        val mergedState = VehicleResponseParser.parseIncremental(currentState, newResponse)
        
        // Then
        assertNotNull(mergedState.battery)
        assertEquals(10.0, mergedState.battery!!.voltage, 0.01)
        assertNotNull(mergedState.sonar)
        assertEquals(30.5, mergedState.sonar!!.distance, 0.01)
        assertNotNull(mergedState.wheelSpeed)
        assertEquals(100.0, mergedState.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(110.0, mergedState.wheelSpeed!!.rightSpeed, 0.01)
        assertNotNull(mergedState.readyState)
        assertTrue(mergedState.readyState!!.isReady)
        assertNotNull(mergedState.featureConfig)
        assertEquals("RTR_TT:v:i:s", mergedState.featureConfig!!.rawFeatures)
        assertEquals("s30.5", mergedState.rawData)
        assertTrue(mergedState.timestamp > currentState.timestamp)
    }

    @Test
    fun `should_merge_incremental_wheel_speed_update`() {
        // Given
        val currentState = RobotStatus(
            battery = RobotStatus.Battery(10.0),
            sonar = RobotStatus.SonarData(20.0),
            wheelSpeed = RobotStatus.WheelSpeed(100.0, 110.0),
            readyState = RobotStatus.ReadyState(true),
            featureConfig = RobotStatus.FeatureConfig("RTR_TT:v:i:s", mapOf("RTR_TT" to true, "v" to true, "i" to true, "s" to true)),
            rawData = "previous_data",
            timestamp = 1000L
        )
        val newData = "w150.5,160.2".toByteArray(Charsets.UTF_8)
        
        // When
        val mergedState = VehicleResponseParser.parseIncremental(currentState, newData)
        
        // Then
        assertNotNull(mergedState.battery)
        assertEquals(10.0, mergedState.battery!!.voltage, 0.01)
        assertNotNull(mergedState.sonar)
        assertEquals(20.0, mergedState.sonar!!.distance, 0.01)
        assertNotNull(mergedState.wheelSpeed)
        assertEquals(150.5, mergedState.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(160.2, mergedState.wheelSpeed!!.rightSpeed, 0.01)
        assertNotNull(mergedState.readyState)
        assertTrue(mergedState.readyState!!.isReady)
        assertNotNull(mergedState.featureConfig)
        assertEquals("RTR_TT:v:i:s", mergedState.featureConfig!!.rawFeatures)
        assertEquals("w150.5,160.2", mergedState.rawData)
        assertTrue(mergedState.timestamp > currentState.timestamp)
    }

    // ==================== 格式验证测试 ====================

    @Test
    fun `should_validate_voltage_response_format`() {
        // Valid formats
        assertTrue(VehicleResponseParser.isValidResponse("v12.5"))
        assertTrue(VehicleResponseParser.isValidResponse("v0"))
        assertTrue(VehicleResponseParser.isValidResponse("v99.99"))
        
        // Invalid formats
        assertFalse(VehicleResponseParser.isValidResponse("v"))
        assertFalse(VehicleResponseParser.isValidResponse("vabc"))
        assertFalse(VehicleResponseParser.isValidResponse("v12.5.6"))
        assertFalse(VehicleResponseParser.isValidResponse("V12.5"))
    }

    @Test
    fun `should_validate_sonar_response_format`() {
        // Valid formats
        assertTrue(VehicleResponseParser.isValidResponse("s25.4"))
        assertTrue(VehicleResponseParser.isValidResponse("s0"))
        assertTrue(VehicleResponseParser.isValidResponse("s999.99"))
        
        // Invalid formats
        assertFalse(VehicleResponseParser.isValidResponse("s"))
        assertFalse(VehicleResponseParser.isValidResponse("sabc"))
        assertFalse(VehicleResponseParser.isValidResponse("s25.4.5"))
        assertFalse(VehicleResponseParser.isValidResponse("S25.4"))
    }

    @Test
    fun `should_validate_wheel_speed_response_format`() {
        // Valid formats
        assertTrue(VehicleResponseParser.isValidResponse("w125.5,130.2"))
        assertTrue(VehicleResponseParser.isValidResponse("w0,0"))
        assertTrue(VehicleResponseParser.isValidResponse("w-50.5,75.2"))
        assertTrue(VehicleResponseParser.isValidResponse("w999.99,999.99"))
        
        // Invalid formats
        assertFalse(VehicleResponseParser.isValidResponse("w"))
        assertFalse(VehicleResponseParser.isValidResponse("w125.5"))
        assertFalse(VehicleResponseParser.isValidResponse("w125.5,"))
        assertFalse(VehicleResponseParser.isValidResponse("w,130.2"))
        assertFalse(VehicleResponseParser.isValidResponse("wabc,def"))
        assertFalse(VehicleResponseParser.isValidResponse("W125.5,130.2"))
    }

    @Test
    fun `should_validate_ready_state_response_format`() {
        // Valid formats
        assertTrue(VehicleResponseParser.isValidResponse("r"))
        
        // Invalid formats
        assertFalse(VehicleResponseParser.isValidResponse("R"))
        assertFalse(VehicleResponseParser.isValidResponse("ready"))
        assertFalse(VehicleResponseParser.isValidResponse("r1"))
    }

    @Test
    fun `should_validate_feature_response_format`() {
        // Valid formats
        assertTrue(VehicleResponseParser.isValidResponse("fRTR_TT:v:i:s"))
        assertTrue(VehicleResponseParser.isValidResponse("fRTR_TT"))
        assertTrue(VehicleResponseParser.isValidResponse("fRTR_TT:v:i:s:lf:"))
        assertTrue(VehicleResponseParser.isValidResponse("fABC_123:test:flag"))
        
        // Invalid formats
        assertFalse(VehicleResponseParser.isValidResponse("f"))
        assertFalse(VehicleResponseParser.isValidResponse("F"))
        assertFalse(VehicleResponseParser.isValidResponse("fRTR_TT@v:i:s"))
        assertFalse(VehicleResponseParser.isValidResponse("fRTR_TT v:i:s"))
    }

    @Test
    fun `should_validate_multi_line_response_format`() {
        // Valid multi-line
        assertTrue(VehicleResponseParser.isValidResponse("v12.5\ns25.4\nw125.5,130.2"))
        assertTrue(VehicleResponseParser.isValidResponse("v12.5\nr\nfRTR_TT:v:i:s"))
        
        // Invalid multi-line (contains invalid line)
        assertFalse(VehicleResponseParser.isValidResponse("v12.5\ninvalid\nw125.5,130.2"))
        assertFalse(VehicleResponseParser.isValidResponse("v12.5\n\nw125.5,130.2"))
    }

    @Test
    fun `should_validate_empty_and_blank_responses`() {
        assertFalse(VehicleResponseParser.isValidResponse(""))
        assertFalse(VehicleResponseParser.isValidResponse("   "))
        assertFalse(VehicleResponseParser.isValidResponse("\n"))
        assertFalse(VehicleResponseParser.isValidResponse("\n\n"))
    }

    // ==================== 错误处理测试 ====================

    @Test
    fun `should_handle_empty_string_response`() {
        // Given
        val emptyResponse = ""
        
        // When
        val status = VehicleResponseParser.parse(emptyResponse)
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(emptyResponse, status.rawData)
        assertTrue(status.timestamp > 0)
    }

    @Test
    fun `should_handle_blank_string_response`() {
        // Given
        val blankResponse = "   \n  \n  "
        
        // When
        val status = VehicleResponseParser.parse(blankResponse)
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(blankResponse, status.rawData)
        assertTrue(status.timestamp > 0)
    }

    @Test
    fun `should_handle_unknown_response_format`() {
        // Given
        val unknownResponse = "xyz123"
        
        // When
        val status = VehicleResponseParser.parse(unknownResponse)
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(unknownResponse, status.rawData)
        assertTrue(status.timestamp > 0)
    }

    @Test
    fun `should_handle_malformed_voltage_response`() {
        // Given
        val malformedResponse = "vabc"
        
        // When
        val status = VehicleResponseParser.parse(malformedResponse)
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(malformedResponse, status.rawData)
        assertTrue(status.timestamp > 0)
    }

    @Test
    fun `should_handle_malformed_sonar_response`() {
        // Given
        val malformedResponse = "sxyz"
        
        // When
        val status = VehicleResponseParser.parse(malformedResponse)
        
        // Then
        assertNull(status.sonar)
        assertEquals(malformedResponse, status.rawData)
    }

    @Test
    fun `should_handle_malformed_wheel_speed_response`() {
        // Given
        val malformedResponse = "w125.5"
        
        // When
        val status = VehicleResponseParser.parse(malformedResponse)
        
        // Then
        assertNull(status.wheelSpeed)
        assertEquals(malformedResponse, status.rawData)
    }

    @Test
    fun `should_handle_malformed_wheel_speed_response_with_comma`() {
        // Given
        val malformedResponse = "w125.5,"
        
        // When
        val status = VehicleResponseParser.parse(malformedResponse)
        
        // Then
        assertNull(status.wheelSpeed)
        assertEquals(malformedResponse, status.rawData)
    }

    // ==================== 解析统计测试 ====================

    @Test
    fun `should_track_parse_stats_for_successful_parsing`() {
        // Given
        val validResponse = "v12.5"
        
        // When
        VehicleResponseParser.parseWithStats(validResponse)
        
        // Then
        val stats = VehicleResponseParser.getParseStats()
        assertEquals(1, stats.totalReceived)
        assertEquals(1, stats.successfullyParsed)
        assertEquals(0, stats.parseErrors)
        assertEquals(1.0, stats.successRate, 0.01)
        assertEquals(0.0, stats.errorRate, 0.01)
        assertTrue(stats.lastParseTime > 0)
    }

    @Test
    fun `should_track_parse_stats_for_failed_parsing`() {
        // Given
        val invalidResponse = "invalid_data"
        
        // When
        VehicleResponseParser.parseWithStats(invalidResponse)
        
        // Then
        val stats = VehicleResponseParser.getParseStats()
        assertEquals(1, stats.totalReceived)
        assertEquals(0, stats.successfullyParsed)
        assertEquals(1, stats.parseErrors)
        assertEquals(0.0, stats.successRate, 0.01)
        assertEquals(1.0, stats.errorRate, 0.01)
        assertTrue(stats.lastParseTime > 0)
    }

    @Test
    fun `should_track_parse_stats_for_byte_array_parsing`() {
        // Given
        val validData = "v12.5".toByteArray(Charsets.UTF_8)
        
        // When
        VehicleResponseParser.parseWithStats(validData)
        
        // Then
        val stats = VehicleResponseParser.getParseStats()
        assertEquals(1, stats.totalReceived)
        assertEquals(1, stats.successfullyParsed)
        assertEquals(0, stats.parseErrors)
        assertEquals(1.0, stats.successRate, 0.01)
    }

    @Test
    fun `should_track_parse_stats_for_multiple_parsings`() {
        // Given
        val validResponses = listOf("v12.5", "s25.4", "w125.5,130.2")
        val invalidResponses = listOf("invalid1", "invalid2")
        
        // When
        validResponses.forEach { VehicleResponseParser.parseWithStats(it) }
        invalidResponses.forEach { VehicleResponseParser.parseWithStats(it) }
        
        // Then
        val stats = VehicleResponseParser.getParseStats()
        assertEquals(5, stats.totalReceived)
        assertEquals(3, stats.successfullyParsed)
        assertEquals(2, stats.parseErrors)
        assertEquals(0.6, stats.successRate, 0.01)
        assertEquals(0.4, stats.errorRate, 0.01)
    }

    @Test
    fun `should_reset_parse_stats`() {
        // Given
        VehicleResponseParser.parseWithStats("v12.5")
        VehicleResponseParser.parseWithStats("invalid")
        
        // When
        VehicleResponseParser.resetParseStats()
        
        // Then
        val stats = VehicleResponseParser.getParseStats()
        assertEquals(0, stats.totalReceived)
        assertEquals(0, stats.successfullyParsed)
        assertEquals(0, stats.parseErrors)
        assertEquals(0.0, stats.successRate, 0.01)
        assertEquals(0.0, stats.errorRate, 0.01)
        assertEquals(0L, stats.lastParseTime)
    }

    // ==================== 边界值测试 ====================

    @Test
    fun `should_parse_zero_values`() {
        // Given
        val zeroResponse = "v0\ns0\nw0,0"
        
        // When
        val status = VehicleResponseParser.parse(zeroResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(0.0, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(0.0, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(0.0, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(0.0, status.wheelSpeed!!.rightSpeed, 0.01)
    }

    @Test
    fun `should_parse_negative_wheel_speeds`() {
        // Given
        val negativeResponse = "w-50.5,-75.2"
        
        // When
        val status = VehicleResponseParser.parse(negativeResponse)
        
        // Then
        assertNotNull(status.wheelSpeed)
        assertEquals(-50.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(-75.2, status.wheelSpeed!!.rightSpeed, 0.01)
    }

    @Test
    fun `should_parse_large_values`() {
        // Given
        val largeResponse = "v99.99\ns999.99\nw999.99,999.99"
        
        // When
        val status = VehicleResponseParser.parse(largeResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(99.99, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(999.99, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(999.99, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(999.99, status.wheelSpeed!!.rightSpeed, 0.01)
    }

    @Test
    fun `should_parse_decimal_values`() {
        // Given
        val decimalResponse = "v12.345\ns67.890\nw123.456,789.012"
        
        // When
        val status = VehicleResponseParser.parse(decimalResponse)
        
        // Then
        assertNotNull(status.battery)
        assertEquals(12.345, status.battery!!.voltage, 0.001)
        assertNotNull(status.sonar)
        assertEquals(67.890, status.sonar!!.distance, 0.001)
        assertNotNull(status.wheelSpeed)
        assertEquals(123.456, status.wheelSpeed!!.leftSpeed, 0.001)
        assertEquals(789.012, status.wheelSpeed!!.rightSpeed, 0.001)
    }

    // ==================== 特殊字符测试 ====================

    @Test
    fun `should_parse_feature_config_with_special_characters`() {
        // Given
        val featureResponse = "fRTR_TT:v:i:s:lf:rb:"
        
        // When
        val status = VehicleResponseParser.parse(featureResponse)
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s:lf:rb:", status.featureConfig!!.rawFeatures)
        assertEquals(featureResponse, status.rawData)
    }

    @Test
    fun `should_parse_feature_config_with_numbers`() {
        // Given
        val featureResponse = "fRTR_TT:v:i:s:123:456"
        
        // When
        val status = VehicleResponseParser.parse(featureResponse)
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s:123:456", status.featureConfig!!.rawFeatures)
        assertEquals(featureResponse, status.rawData)
    }

    @Test
    fun `should_parse_feature_config_with_underscores`() {
        // Given
        val featureResponse = "fRTR_TT_v_i_s_lf_lb"
        
        // When
        val status = VehicleResponseParser.parse(featureResponse)
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT_v_i_s_lf_lb", status.featureConfig!!.rawFeatures)
        assertEquals(featureResponse, status.rawData)
    }
} 