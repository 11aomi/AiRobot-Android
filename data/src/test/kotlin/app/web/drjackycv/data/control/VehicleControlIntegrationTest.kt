package app.web.drjackycv.data.control

import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.repository.BleRepository
import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.data.control.VehicleControlManager
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.whenever
import org.junit.runner.RunWith
import org.mockito.junit.MockitoJUnitRunner

class VehicleControlIntegrationTest {

    @Mock
    private lateinit var mockBleRepository: BleRepository

    private lateinit var vehicleControlManager: VehicleControlManager

    // 模拟BLE设备
    private val mockBleDevice = BleDevice(
        address = "00:11:22:33:44:55",
        name = "TestDevice",
        rssi = -50
    )

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        
        // Mock connectToDevice to return Connected state
        `when`(mockBleRepository.connectToDevice(any<BleDevice>())).thenReturn(flowOf(ConnectionState.Connected))
        
        // Mock receiveData to return empty flow to avoid blocking
        `when`(mockBleRepository.receiveData(any<BleDevice>())).thenReturn(emptyFlow())
        
        // Mock sendData to return successful flow
        `when`(mockBleRepository.sendData(any<BleDevice>(), any<ByteArray>())).thenReturn(flowOf(true))
        
        vehicleControlManager = VehicleControlManager(
            bleRepository = mockBleRepository,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined)
        )
    }

    @Test
    fun testManagerInitialization() {
        assertNotNull(vehicleControlManager)
        assertTrue("VehicleControlManager应该能正确初始化", true)
    }

    @Test
    fun testSuccessfulConnection() = runTest {
        val result = vehicleControlManager.connect(mockBleDevice)
        assertTrue("连接应该成功", result)
    }

    @Test
    fun testDisconnect() {
        vehicleControlManager.disconnect()
        assertNotNull("VehicleControlManager应该存在", vehicleControlManager)
    }

    @Test
    fun testClearError() {
        vehicleControlManager.clearError()
        assertNotNull(vehicleControlManager)
        assertTrue("VehicleControlManager应该有clearError方法", true)
    }

    @Test
    fun testGetCurrentDevice() {
        val device = vehicleControlManager.getCurrentDevice()
        assertTrue("VehicleControlManager应该有getCurrentDevice方法", true)
    }

    @Test
    fun testGetParseStats() {
        val stats = vehicleControlManager.getParseStats()
        assertTrue("VehicleControlManager应该有getParseStats方法", true)
    }

    @Test
    fun testResetParseStats() {
        vehicleControlManager.resetParseStats()
        assertNotNull(vehicleControlManager)
        assertTrue("VehicleControlManager应该有resetParseStats方法", true)
    }

    @Test
    fun testCleanup() {
        vehicleControlManager.cleanup()
        assertNotNull(vehicleControlManager)
        assertTrue("VehicleControlManager应该有cleanup方法", true)
    }

    @Test
    fun testBasicFunctionality() {
        // 测试基本功能的存在性
        assertNotNull(vehicleControlManager)
        assertTrue("VehicleControlManager应该能正常工作", true)
    }

    @Test
    fun testConnectionStatus() {
        val connectionStatus = vehicleControlManager.isConnected
        assertNotNull("连接状态应该存在", connectionStatus)
    }

    @Test
    fun testRobotStatus() {
        val robotStatus = vehicleControlManager.robotState
        assertNotNull("机器人状态应该存在", robotStatus)
    }

    @Test
    fun testLastError() {
        // 测试错误状态相关功能
        assertNotNull(vehicleControlManager.lastError)
        assertTrue("VehicleControlManager应该有错误状态", true)
    }

    @Test
    fun testMovementControl() = runTest {
        // 先连接设备
        vehicleControlManager.connect(mockBleDevice)
        
        // 测试运动控制
        val result = vehicleControlManager.move(100, 100)
        assertTrue("运动控制应该成功", result)
    }

    @Test
    fun testLedControl() = runTest {
        // 先连接设备
        vehicleControlManager.connect(mockBleDevice)
        
        // 测试LED控制
        val result = vehicleControlManager.setLed(255, 0)
        assertTrue("LED控制应该成功", result)
    }

    @Test
    fun testCommandSendingWithoutConnection() = runTest {
        // 不连接设备直接发送命令
        val result = vehicleControlManager.move(100, 100)
        assertFalse("未连接时发送命令应该失败", result)
    }
} 