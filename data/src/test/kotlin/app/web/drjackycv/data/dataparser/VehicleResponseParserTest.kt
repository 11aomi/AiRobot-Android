package app.web.drjackycv.data.dataparser

import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.model.toRobotStatus
import org.junit.Test
import org.junit.Assert.*

/**
 * VehicleResponseParser 单元测试类
 * 
 * 测试 BLE 返回字符串解析逻辑是否正确映射到 RobotStatus 对象，
 * 确保协议解析的准确性和容错性。
 */
class VehicleResponseParserTest {

    @Test
    fun `should_parse_voltage_data_when_input_v11_85`() {
        // Given
        val voltageResponse = "v11.85"
        
        // When
        val status = voltageResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.battery)
        assertEquals(11.85, status.battery!!.voltage, 0.01)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(voltageResponse, status.rawData)
    }

    @Test
    fun `should_parse_sonar_distance_when_input_s25_4`() {
        // Given
        val sonarResponse = "s25.4"
        
        // When
        val status = sonarResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.sonar)
        assertEquals(25.4, status.sonar!!.distance, 0.01)
        assertNull(status.battery)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(sonarResponse, status.rawData)
    }

    @Test
    fun `should_parse_wheel_speed_when_input_w125_5_comma_130_2`() {
        // Given
        val wheelResponse = "w125.5,130.2"
        
        // When
        val status = wheelResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.wheelSpeed)
        assertEquals(125.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(130.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(wheelResponse, status.rawData)
    }

    @Test
    fun `should_parse_ready_state_when_input_r`() {
        // Given
        val readyResponse = "r"
        
        // When
        val status = readyResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.readyState)
        assertTrue(status.readyState!!.isReady)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.featureConfig)
        assertEquals(readyResponse, status.rawData)
    }

    @Test
    fun `should_parse_feature_flags_when_input_fRTR_TT_v_i_s_wf_lf_lb`() {
        // Given
        val featureResponse = "fRTR_TT:v:i:s:wf:lf:lb:"
        
        // When
        val status = featureResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s:wf:lf:lb:", status.featureConfig!!.rawFeatures)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertEquals(featureResponse, status.rawData)
    }

    @Test
    fun `should_handle_invalid_voltage_data_when_input_vabc`() {
        // Given
        val invalidVoltageResponse = "vabc"
        
        // When
        val status = invalidVoltageResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(invalidVoltageResponse, status.rawData)
    }

    @Test
    fun `should_handle_invalid_sonar_data_when_input_sxyz`() {
        // Given
        val invalidSonarResponse = "sxyz"
        
        // When
        val status = invalidSonarResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(invalidSonarResponse, status.rawData)
    }

    @Test
    fun `should_handle_invalid_wheel_speed_data_when_input_w125_5`() {
        // Given
        val invalidWheelResponse = "w125.5"
        
        // When
        val status = invalidWheelResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(invalidWheelResponse, status.rawData)
    }

    @Test
    fun `should_handle_invalid_wheel_speed_data_when_input_w125_5_comma`() {
        // Given
        val invalidWheelResponse = "w125.5,"
        
        // When
        val status = invalidWheelResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(invalidWheelResponse, status.rawData)
    }

    @Test
    fun `should_handle_empty_data_when_input_empty_string`() {
        // Given
        val emptyResponse = ""
        
        // When
        val status = emptyResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(emptyResponse, status.rawData)
    }

    @Test
    fun `should_handle_unknown_data_when_input_xyz123`() {
        // Given
        val unknownResponse = "xyz123"
        
        // When
        val status = unknownResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(unknownResponse, status.rawData)
    }

    @Test
    fun `should_parse_negative_wheel_speeds_when_input_w_50_5_comma_75_2`() {
        // Given
        val negativeWheelResponse = "w-50.5,75.2"
        
        // When
        val status = negativeWheelResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.wheelSpeed)
        assertEquals(-50.5, status.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(75.2, status.wheelSpeed!!.rightSpeed, 0.01)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(negativeWheelResponse, status.rawData)
    }

    @Test
    fun `should_parse_zero_values_when_input_v0_s0_w0_comma_0`() {
        // Given
        val zeroVoltageResponse = "v0"
        val zeroSonarResponse = "s0"
        val zeroWheelResponse = "w0,0"
        
        // When
        val voltageStatus = zeroVoltageResponse.toRobotStatus()
        val sonarStatus = zeroSonarResponse.toRobotStatus()
        val wheelStatus = zeroWheelResponse.toRobotStatus()
        
        // Then
        assertNotNull(voltageStatus.battery)
        assertEquals(0.0, voltageStatus.battery!!.voltage, 0.01)
        
        assertNotNull(sonarStatus.sonar)
        assertEquals(0.0, sonarStatus.sonar!!.distance, 0.01)
        
        assertNotNull(wheelStatus.wheelSpeed)
        assertEquals(0.0, wheelStatus.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(0.0, wheelStatus.wheelSpeed!!.rightSpeed, 0.01)
    }

    @Test
    fun `should_parse_large_values_when_input_v99_99_s999_99_w999_99_comma_999_99`() {
        // Given
        val largeVoltageResponse = "v99.99"
        val largeSonarResponse = "s999.99"
        val largeWheelResponse = "w999.99,999.99"
        
        // When
        val voltageStatus = largeVoltageResponse.toRobotStatus()
        val sonarStatus = largeSonarResponse.toRobotStatus()
        val wheelStatus = largeWheelResponse.toRobotStatus()
        
        // Then
        assertNotNull(voltageStatus.battery)
        assertEquals(99.99, voltageStatus.battery!!.voltage, 0.01)
        
        assertNotNull(sonarStatus.sonar)
        assertEquals(999.99, sonarStatus.sonar!!.distance, 0.01)
        
        assertNotNull(wheelStatus.wheelSpeed)
        assertEquals(999.99, wheelStatus.wheelSpeed!!.leftSpeed, 0.01)
        assertEquals(999.99, wheelStatus.wheelSpeed!!.rightSpeed, 0.01)
    }

    @Test
    fun `should_parse_feature_flags_without_colon_suffix_when_input_fRTR_TT_v_i_s`() {
        // Given
        val featureResponse = "fRTR_TT:v:i:s"
        
        // When
        val status = featureResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT:v:i:s", status.featureConfig!!.rawFeatures)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertEquals(featureResponse, status.rawData)
    }

    @Test
    fun `should_parse_feature_flags_with_empty_features_when_input_fRTR_TT`() {
        // Given
        val featureResponse = "fRTR_TT"
        
        // When
        val status = featureResponse.toRobotStatus()
        
        // Then
        assertNotNull(status.featureConfig)
        assertEquals("RTR_TT", status.featureConfig!!.rawFeatures)
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertEquals(featureResponse, status.rawData)
    }

    @Test
    fun `should_handle_malformed_feature_data_when_input_f`() {
        // Given
        val malformedFeatureResponse = "f"
        
        // When
        val status = malformedFeatureResponse.toRobotStatus()
        
        // Then
        assertNull(status.battery)
        assertNull(status.sonar)
        assertNull(status.wheelSpeed)
        assertNull(status.readyState)
        assertNull(status.featureConfig)
        assertEquals(malformedFeatureResponse, status.rawData)
    }
} 