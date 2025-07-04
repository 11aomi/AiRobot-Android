package app.web.drjackycv.data.protocol

import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.model.toRobotStatus
import org.junit.Test
import org.junit.Assert.*

/**
 * 车辆协议测试类
 * 
 * 测试 OpenBot ASCII 协议的生成和解析功能，
 * 确保协议的正确性和兼容性。
 */
class VehicleProtocolTest {
    
    @Test
    fun `should_return_c100_comma_50_newline_when_input_move_100_negative_50`() {
        // Given
        val left = 100
        val right = -50
        
        // When
        val result = VehicleProtocol.move(left, right)
        
        // Then
        assertEquals("c100,-50\n", result)
    }
    
    @Test
    fun `should_return_i1_comma_0_newline_when_input_indicate_1_0`() {
        // Given
        val left = 1
        val right = 0
        
        // When
        val result = VehicleProtocol.indicate(left, right)
        
        // Then
        assertEquals("i1,0\n", result)
    }
    
    @Test
    fun `should_return_l255_comma_128_newline_when_input_led_255_128`() {
        // Given
        val front = 255
        val back = 128
        
        // When
        val result = VehicleProtocol.led(front, back)
        
        // Then
        assertEquals("l255,128\n", result)
    }
    
    @Test
    fun `should_return_ny_comma_1_newline_when_input_statusLed_y_1`() {
        val result = VehicleProtocol.statusLed('y', 1)
        assertEquals("s_y1\n", result)
    }
    
    @Test
    fun `should_return_h1000_newline_when_input_heartbeat_1000`() {
        // Given
        val timeout = 1000
        
        // When
        val result = VehicleProtocol.heartbeat(timeout)
        
        // Then
        assertEquals("h1000\n", result)
    }
    
    @Test
    fun `should_return_f_newline_when_input_requestFeatures`() {
        // When
        val result = VehicleProtocol.requestFeatures()
        
        // Then
        assertEquals("f\n", result)
    }
    
    // 额外的测试用例，保持原有的全面测试覆盖
    
    @Test
    fun `should_return_c0_comma_0_newline_when_input_move_0_0`() {
        val result = VehicleProtocol.move(0, 0)
        assertEquals("c0,0\n", result)
    }
    
    @Test
    fun `should_return_c255_comma_255_newline_when_input_move_255_255`() {
        val result = VehicleProtocol.move(255, 255)
        assertEquals("c255,255\n", result)
    }
    
    @Test
    fun `should_return_c_255_comma_255_newline_when_input_move_negative_255_negative_255`() {
        val result = VehicleProtocol.move(-255, -255)
        assertEquals("c-255,-255\n", result)
    }
    
    @Test
    fun `should_return_l0_comma_0_newline_when_input_led_0_0`() {
        val result = VehicleProtocol.led(0, 0)
        assertEquals("l0,0\n", result)
    }
    
    @Test
    fun `should_return_l255_comma_255_newline_when_input_led_255_255`() {
        val result = VehicleProtocol.led(255, 255)
        assertEquals("l255,255\n", result)
    }
    
    @Test
    fun `should_return_i0_comma_1_newline_when_input_indicate_0_1`() {
        val result = VehicleProtocol.indicate(0, 1)
        assertEquals("i0,1\n", result)
    }
    
    @Test
    fun `should_return_i1_comma_1_newline_when_input_indicate_1_1`() {
        val result = VehicleProtocol.indicate(1, 1)
        assertEquals("i1,1\n", result)
    }
    
    @Test
    fun `should_return_i0_comma_0_newline_when_input_indicate_0_0`() {
        val result = VehicleProtocol.indicate(0, 0)
        assertEquals("i0,0\n", result)
    }
    
    @Test
    fun `should_return_h5000_newline_when_input_heartbeat_without_parameter`() {
        val result = VehicleProtocol.heartbeat()
        assertEquals("h5000\n", result)
    }
    
    @Test
    fun `should_return_h100_newline_when_input_heartbeat_100`() {
        val result = VehicleProtocol.heartbeat(100)
        assertEquals("h100\n", result)
    }
    
    // 状态LED测试
    @Test
    fun `should_return_nr_comma_1_newline_when_input_statusLed_r_1`() {
        val result = VehicleProtocol.statusLed('r', 1)
        assertEquals("s_r1\n", result)
    }
    
    @Test
    fun `should_return_ng_comma_1_newline_when_input_statusLed_g_1`() {
        val result = VehicleProtocol.statusLed('g', 1)
        assertEquals("s_g1\n", result)
    }
    
    @Test
    fun `should_return_nb_comma_1_newline_when_input_statusLed_b_1`() {
        val result = VehicleProtocol.statusLed('b', 1)
        assertEquals("s_b1\n", result)
    }
    
    @Test
    fun `should_return_ny_comma_2_newline_when_input_statusLed_y_2`() {
        val result = VehicleProtocol.statusLed('y', 2)
        assertEquals("s_y2\n", result)
    }
    
    @Test
    fun `should_return_nw_comma_0_newline_when_input_statusLed_w_0`() {
        val result = VehicleProtocol.statusLed('w', 0)
        assertEquals("s_w0\n", result)
    }
    
    // 传感器配置测试
    @Test
    fun `should_return_d_s200_newline_when_input_setSensorRate_s_200`() {
        val result = VehicleProtocol.setSensorRate('s', 200)
        assertEquals("d_s200\n", result)
    }
    
    @Test
    fun `should_return_d_v1000_newline_when_input_setSensorRate_v_1000`() {
        val result = VehicleProtocol.setSensorRate('v', 1000)
        assertEquals("d_v1000\n", result)
    }
    
    @Test
    fun `should_return_d_w100_newline_when_input_setSensorRate_w_100`() {
        val result = VehicleProtocol.setSensorRate('w', 100)
        assertEquals("d_w100\n", result)
    }
    
    @Test
    fun `should_return_d_s0_newline_when_input_setSensorRate_s_0`() {
        val result = VehicleProtocol.setSensorRate('s', 0)
        assertEquals("d_s0\n", result)
    }
    
    // 预定义命令集测试
    @Test
    fun `should_contain_sonar_command_when_enableBasicSensors`() {
        val commands = VehicleProtocol.Commands.enableBasicSensors()
        assertTrue(commands.any { it.contains("d_s") })
    }
    
    @Test
    fun `should_contain_voltage_command_when_enableBasicSensors`() {
        val commands = VehicleProtocol.Commands.enableBasicSensors()
        assertTrue(commands.any { it.contains("d_v") })
    }
    
    @Test
    fun `should_contain_wheel_speed_command_when_enableBasicSensors`() {
        val commands = VehicleProtocol.Commands.enableBasicSensors()
        assertTrue(commands.any { it.contains("d_w") })
    }
    
    @Test
    fun `should_have_more_commands_when_enableFullSensors`() {
        val basicCommands = VehicleProtocol.Commands.enableBasicSensors()
        val fullCommands = VehicleProtocol.Commands.enableFullSensors()
        assertTrue(fullCommands.size >= basicCommands.size)
    }
    
    @Test
    fun `should_have_zero_intervals_when_disableAllSensors`() {
        val commands = VehicleProtocol.Commands.disableAllSensors()
        assertTrue(commands.all { it.contains("0\n") })
    }
    
    // 响应解析测试
    @Test
    fun `should_parse_voltage_data_when_input_v12_5`() {
        val voltageResponse = "v12.5"
        val status = voltageResponse.toRobotStatus()
        
        assertNotNull(status.battery)
        assertEquals(12.5, status.battery!!.voltage, 0.01)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertEquals(voltageResponse, status.rawData)
    }
    
    @Test
    fun `should_parse_sonar_data_when_input_s25_4`() {
        val sonarResponse = "s25.4"
        val status = sonarResponse.toRobotStatus()
        
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNull(status.battery)
        assertNull(status.wheelSpeed)
        assertEquals(sonarResponse, status.rawData)
    }
    
    @Test
    fun `should_parse_wheel_speed_data_when_input_w125_5_comma_130_2`() {
        val wheelResponse = "w125.5,130.2"
        val status = wheelResponse.toRobotStatus()
        
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertEquals(wheelResponse, status.rawData)
    }
    
    @Test
    fun `should_parse_negative_wheel_speeds_when_input_w_50_5_comma_75_2`() {
        val negativeWheelResponse = "w-50.5,75.2"
        val status = negativeWheelResponse.toRobotStatus()
        
        assertNotNull(status.wheelSpeed)
        assertEquals(-50.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(75.2, status.wheelSpeed!!.rightSpeed, 0.01)
    }
    
    @Test
    fun `should_parse_ready_state_when_input_r`() {
        val readyResponse = "r"
        val status = readyResponse.toRobotStatus()
        
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertEquals(readyResponse, status.rawData)
    }
    
    @Test
    fun `should_parse_feature_config_when_input_fRTR_TT_v_i_s_lf`() {
        val featureResponse = "fRTR_TT:v:i:s:lf:"
        val status = featureResponse.toRobotStatus()
        
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s:lf:", status.featureConfig!!.rawFeatures)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertEquals(featureResponse, status.rawData)
    }
    
    @Test
    fun `should_handle_invalid_data_when_input_xyz123`() {
        val invalidResponse = "xyz123"
        val status = invalidResponse.toRobotStatus()
        
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(invalidResponse, status.rawData)
    }
    
    @Test
    fun `should_handle_empty_data_when_input_empty_string`() {
        val emptyResponse = ""
        val status = emptyResponse.toRobotStatus()
        
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(emptyResponse, status.rawData)
    }
    
    // VehicleResponseParser 测试
    @Test
    fun `should_validate_correct_responses_when_input_valid_data`() {
        assertTrue(VehicleResponseParser.isValidResponse("v12.5"))
        assertTrue(VehicleResponseParser.isValidResponse("s25.4"))
        assertTrue(VehicleResponseParser.isValidResponse("w125.5,130.2"))
        assertTrue(VehicleResponseParser.isValidResponse("r"))
        assertTrue(VehicleResponseParser.isValidResponse("fRTR_TT:v:i:s:lf:"))
    }
    
    @Test
    fun `should_reject_invalid_responses_when_input_invalid_data`() {
        assertFalse(VehicleResponseParser.isValidResponse(""))
        assertFalse(VehicleResponseParser.isValidResponse("xyz"))
        assertFalse(VehicleResponseParser.isValidResponse("v"))
        assertFalse(VehicleResponseParser.isValidResponse("s"))
        assertFalse(VehicleResponseParser.isValidResponse("w125.5"))
        assertFalse(VehicleResponseParser.isValidResponse("w125.5,"))
    }
    
    @Test
    fun `should_accept_multi_line_responses_when_input_multi_line_data`() {
        val multiLineResponse = "v12.5\ns25.4\nw125.5,130.2"
        assertTrue(VehicleResponseParser.isValidResponse(multiLineResponse))
    }
    
    @Test
    fun `should_parse_multi_line_data_when_input_multi_line_response`() {
        val multiLineResponse = "v12.5\ns25.4\nw125.5,130.2\nr"
        val status = VehicleResponseParser.parse(multiLineResponse)
        
        assertNotNull(status.battery)
        assertEquals(12.5, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertTrue(status.rawData.contains("v12.5"))
        assertTrue(status.rawData.contains("s25.4"))
        assertTrue(status.rawData.contains("w125.5,130.2"))
        assertTrue(status.rawData.contains("r"))
    }
    
    @Test
    fun `should_parse_incremental_data_when_input_new_status`() {
        val initialStatus = RobotStatus(
            battery = RobotStatus.Battery(11.8),
            sonar = RobotStatus.SonarData(30.0),
            rawData = "s30.0",
            timestamp = System.currentTimeMillis()
        )
        
        val newStatus = VehicleResponseParser.parseIncremental(initialStatus, "v12.2")
        
        assertEquals(12.2, newStatus.battery!!.voltage, 0.01)
        assertEquals(30.0, newStatus.sonar!!.distance, 0.01)
    }
    
    @Test
    fun `should_track_parse_statistics_when_parsing_data`() {
        VehicleResponseParser.resetParseStats()
        
        VehicleResponseParser.parseWithStats("v12.5")
        VehicleResponseParser.parseWithStats("s25.4")
        VehicleResponseParser.parseWithStats("invalid_data")
        
        val stats = VehicleResponseParser.getParseStats()
        
        assertEquals(3, stats.totalReceived)
        assertEquals(2, stats.successfullyParsed)
        assertEquals(1, stats.parseErrors)
        assertTrue(stats.successRate > 0.5)
        assertTrue(stats.errorRate < 0.5)
        assertTrue(stats.lastParseTime > 0)
    }
    
    @Test
    fun `should_parse_byte_array_when_input_byte_array_data`() {
        val testData = "v12.5\ns25.4".toByteArray(Charsets.UTF_8)
        val status = VehicleResponseParser.parse(testData)
        
        assertNotNull(status.battery)
        assertEquals(12.5, status.battery!!.voltage, 0.01)
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertTrue(status.rawData.contains("v12.5"))
        assertTrue(status.rawData.contains("s25.4"))
    }
    
    @Test
    fun `should_handle_malformed_byte_array_when_input_non_utf8_data`() {
        val malformedData = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0xFD.toByte())
        val status = VehicleResponseParser.parse(malformedData)
        
        assertNotNull(status.rawData)
        assertTrue(status.rawData.contains("FF"))
        assertTrue(status.rawData.contains("FE"))
        assertTrue(status.rawData.contains("FD"))
    }
}