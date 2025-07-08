package app.web.drjackycv.presentation.emotion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.web.drjackycv.presentation.chat.ChatViewModel
import app.web.drjackycv.domain.emotion.*
import kotlinx.coroutines.delay
import timber.log.Timber

/**
 * 功能场景表情测试界面
 * 提供全面的功能场景表情测试
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FunctionalEmotionTestScreen(
    chatViewModel: ChatViewModel = hiltViewModel()
) {
    val chatState by chatViewModel.chatState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        
        // 标题
        Text(
            text = "🎭 功能场景表情测试",
            style = MaterialTheme.typography.headlineMedium
        )
        
        // 当前表情显示
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "当前表情",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${chatState.currentEmotion.displayName} (${chatState.currentEmotion.name})",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (chatState.emotionChangeReason.isNotEmpty()) {
                    Text(
                        text = "原因: ${chatState.emotionChangeReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        
        // 🚗 小车控制场景测试
        VehicleControlTestSection(chatViewModel)
        
        // ⏰ 时间查询场景测试
        TimeQueryTestSection(chatViewModel)
        
        // 🔊 音量控制场景测试
        VolumeControlTestSection(chatViewModel)
        
        // 🔍 系统查询场景测试
        SystemQueryTestSection(chatViewModel)
        
        // 🎯 综合场景测试
        ComprehensiveTestSection(chatViewModel)
        
        // ⚡ 快速测试套件
        QuickTestSuiteSection(chatViewModel)
    }
}

/**
 * 小车控制测试部分
 */
@Composable
private fun VehicleControlTestSection(chatViewModel: ChatViewModel) {
    var isRunning by remember { mutableStateOf(false) }
    
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🚗 小车控制场景测试",
                style = MaterialTheme.typography.titleMedium
            )
            
            // 运动控制测试
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "前进",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("前进")
                }
                TestButton(
                    text = "后退",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("后退")
                }
                TestButton(
                    text = "左转",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("左转")
                }
                TestButton(
                    text = "右转",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("右转")
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "停止",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("停止")
                }
                TestButton(
                    text = "开灯",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("开灯")
                }
                TestButton(
                    text = "关灯",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("关灯")
                }
                TestButton(
                    text = "状态查询",
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("小车状态")
                }
            }
            
            // 自动化测试
            Button(
                onClick = {
                    isRunning = true
                    chatViewModel.testVehicleControlSequence {
                        isRunning = false
                    }
                },
                enabled = !isRunning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRunning) "运行中..." else "🔄 自动化小车控制测试")
            }
        }
    }
}

/**
 * 时间查询测试部分
 */
@Composable
private fun TimeQueryTestSection(chatViewModel: ChatViewModel) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "⏰ 时间查询场景测试",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "几点了",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("几点了")
                }
                TestButton(
                    text = "今天几号",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("今天几号")
                }
                TestButton(
                    text = "今天星期几",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("今天星期几")
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "设置闹钟",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("8点设置闹钟")
                }
                TestButton(
                    text = "详细时间",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("详细时间信息")
                }
            }
        }
    }
}

/**
 * 音量控制测试部分
 */
@Composable
private fun VolumeControlTestSection(chatViewModel: ChatViewModel) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🔊 音量控制场景测试",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "音量调高",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("音量调高")
                }
                TestButton(
                    text = "音量调低",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("音量调低")
                }
                TestButton(
                    text = "静音",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("静音")
                }
                TestButton(
                    text = "取消静音",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("取消静音")
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "当前音量",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("当前音量")
                }
                TestButton(
                    text = "音量50%",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("音量设置为50%")
                }
            }
        }
    }
}

/**
 * 系统查询测试部分
 */
@Composable
private fun SystemQueryTestSection(chatViewModel: ChatViewModel) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🔍 系统查询场景测试",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "电量查询",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("电量多少")
                }
                TestButton(
                    text = "网络状态",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("网络状态")
                }
                TestButton(
                    text = "天气查询",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("今天天气")
                }
                TestButton(
                    text = "系统信息",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("系统版本")
                }
            }
        }
    }
}

/**
 * 综合场景测试部分
 */
@Composable
private fun ComprehensiveTestSection(chatViewModel: ChatViewModel) {
    var isRunning by remember { mutableStateOf(false) }
    
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🎯 综合场景测试",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestButton(
                    text = "错误场景",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("系统出现错误")
                }
                TestButton(
                    text = "维护场景",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("系统维护")
                }
                TestButton(
                    text = "混合命令",
                    modifier = Modifier.weight(1f)
                ) {
                    chatViewModel.processVoiceCommand("前进，然后查询时间")
                }
            }
            
            // 全功能测试序列
            Button(
                onClick = {
                    isRunning = true
                    chatViewModel.testAllFunctionalScenarios {
                        isRunning = false
                    }
                },
                enabled = !isRunning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRunning) "测试运行中..." else "🚀 全功能场景测试")
            }
        }
    }
}

/**
 * 快速测试套件部分
 */
@Composable
private fun QuickTestSuiteSection(chatViewModel: ChatViewModel) {
    var testResults by remember { mutableStateOf<List<TestResult>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }
    
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "⚡ 快速测试套件",
                style = MaterialTheme.typography.titleMedium
            )
            
            Button(
                onClick = {
                    isRunning = true
                    chatViewModel.runQuickTestSuite { results ->
                        testResults = results
                        isRunning = false
                    }
                },
                enabled = !isRunning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRunning) "运行中..." else "🧪 运行快速测试 (50个测试用例)")
            }
            
            // 显示测试结果
            if (testResults.isNotEmpty()) {
                Text(
                    text = "测试结果:",
                    style = MaterialTheme.typography.titleSmall
                )
                val passedCount = testResults.count { it.passed }
                val totalCount = testResults.size
                Text(
                    text = "通过: $passedCount/$totalCount (${(passedCount * 100 / totalCount)}%)",
                    color = if (passedCount == totalCount) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.error
                )
                
                // 显示失败的测试
                testResults.filter { !it.passed }.take(3).forEach { result ->
                    Text(
                        text = "❌ ${result.testName}: ${result.errorMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * 测试按钮组件
 */
@Composable
private fun TestButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * 测试结果数据类
 */
data class TestResult(
    val testName: String,
    val passed: Boolean,
    val errorMessage: String = "",
    val expectedEmotion: EmotionType? = null,
    val actualEmotion: EmotionType? = null
)

/**
 * ChatViewModel扩展函数 - 测试相关方法
 */
fun ChatViewModel.testVehicleControlSequence(onComplete: () -> Unit) {
    // 这里应该实现小车控制测试序列
    Timber.d("开始小车控制测试序列")
    // 实际实现应该在ChatViewModel中
}

fun ChatViewModel.testAllFunctionalScenarios(onComplete: () -> Unit) {
    // 这里应该实现全功能场景测试
    Timber.d("开始全功能场景测试")
    // 实际实现应该在ChatViewModel中
}

fun ChatViewModel.runQuickTestSuite(onResult: (List<TestResult>) -> Unit) {
    // 这里应该实现快速测试套件
    Timber.d("开始运行快速测试套件")
    
    // 模拟测试结果
    val results = listOf(
        TestResult("前进命令", true),
        TestResult("时间查询", true),
        TestResult("音量调节", true),
        TestResult("电量查询", false, "获取电量失败"),
        TestResult("网络状态", true)
    )
    
    onResult(results)
} 