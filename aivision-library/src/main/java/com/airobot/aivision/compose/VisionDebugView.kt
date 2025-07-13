package com.airobot.aivision.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.airobot.aivision.core.*
import com.airobot.aivision.viewmodel.DebugInfo
import com.airobot.aivision.viewmodel.PerformanceStats
import com.airobot.aivision.viewmodel.VisionViewModel
import java.text.SimpleDateFormat
import java.util.*

/**
 * AI视觉识别调试视图 - 提供全面的调试信息和性能监控
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisionDebugView(
    viewModel: VisionViewModel,
    modifier: Modifier = Modifier,
    onExportDebugReport: (String) -> Unit = {}
) {
    val detectorState by viewModel.detectorState.collectAsState()
    val currentConfig by viewModel.currentConfig.collectAsState()
    val performanceStats by viewModel.performanceStats.collectAsState()
    val debugInfo by viewModel.debugInfo.collectAsState()
    val errorState by viewModel.errorState.collectAsState()
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部工具栏
        DebugToolbar(
            onResetStats = { viewModel.resetPerformanceStats() },
            onExportReport = { onExportDebugReport(viewModel.getDebugReport()) },
            onClearError = { viewModel.clearError() }
        )
        
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 检测器状态卡片
            item {
                DetectorStatusCard(
                    state = detectorState,
                    config = currentConfig,
                    error = errorState
                )
            }
            
            // 性能统计卡片
            item {
                PerformanceStatsCard(stats = performanceStats)
            }
            
            // 调试信息卡片
            item {
                DebugInfoCard(debugInfo = debugInfo)
            }
            
            // 配置信息卡片
            currentConfig?.let { config ->
                item {
                    ConfigurationCard(config = config)
                }
            }
            
            // 委托切换控件
            currentConfig?.let { config ->
                item {
                    DelegateControlCard(
                        currentDelegate = config.delegateType,
                        onDelegateChanged = { viewModel.switchDelegate(it) }
                    )
                }
            }
            
            // 置信度调整控件
            currentConfig?.let { config ->
                item {
                    ConfidenceControlCard(
                        currentConfidence = config.confidence,
                        onConfidenceChanged = { viewModel.adjustConfidence(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DebugToolbar(
    onResetStats: () -> Unit,
    onExportReport: () -> Unit,
    onClearError: () -> Unit
) {
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "调试工具",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            
            IconButton(onClick = onResetStats) {
                Icon(Icons.Default.Refresh, contentDescription = "重置统计")
            }
            
            IconButton(onClick = onExportReport) {
                Icon(Icons.Default.Share, contentDescription = "导出报告")
            }
            
            IconButton(onClick = onClearError) {
                Icon(Icons.Default.Clear, contentDescription = "清除错误")
            }
        }
    }
}

@Composable
private fun DetectorStatusCard(
    state: DetectorState,
    config: DetectorConfig?,
    error: String?
) {
    InfoCard(
        title = "检测器状态",
        icon = Icons.Default.Settings
    ) {
        StatusRow(
            label = "当前状态",
            value = when (state) {
                is DetectorState.Uninitialized -> "未初始化"
                is DetectorState.Initializing -> "初始化中..."
                is DetectorState.Ready -> "就绪"
                is DetectorState.Processing -> "处理中"
                is DetectorState.Error -> "错误: ${state.message}"
            },
            valueColor = when (state) {
                is DetectorState.Ready -> MaterialTheme.colorScheme.primary
                is DetectorState.Error -> MaterialTheme.colorScheme.error
                is DetectorState.Initializing, is DetectorState.Processing -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
        
        if (error != null) {
            StatusRow(
                label = "错误信息",
                value = error,
                valueColor = MaterialTheme.colorScheme.error
            )
        }
        
        if (config != null) {
            StatusRow(
                label = "检测类型",
                value = config.detectionType.name
            )
        }
    }
}

@Composable
private fun PerformanceStatsCard(stats: PerformanceStats) {
    InfoCard(
        title = "性能统计",
        icon = Icons.Default.Settings
    ) {
        StatusRow(
            label = "总推理次数",
            value = "${stats.totalInferences}"
        )
        
        StatusRow(
            label = "平均推理时间",
            value = "${stats.averageInferenceTime}ms"
        )
        
        StatusRow(
            label = "最小/最大时间",
            value = "${stats.minInferenceTime}ms / ${stats.maxInferenceTime}ms"
        )
        
        StatusRow(
            label = "平均FPS",
            value = String.format("%.1f", stats.fps),
            valueColor = if (stats.fps > 20) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        
        StatusRow(
            label = "最后推理时间",
            value = "${stats.lastInferenceTime}ms"
        )
    }
}

@Composable
private fun DebugInfoCard(debugInfo: DebugInfo) {
    InfoCard(
        title = "调试信息",
        icon = Icons.Default.Info
    ) {
        StatusRow(
            label = "初始化耗时",
            value = "${debugInfo.initializationDuration}ms"
        )
        
        StatusRow(
            label = "总检测次数",
            value = "${debugInfo.totalDetections}"
        )
        
        StatusRow(
            label = "成功检测次数",
            value = "${debugInfo.successfulDetections}"
        )
        
        val successRate = if (debugInfo.totalDetections > 0) {
            (debugInfo.successfulDetections * 100f) / debugInfo.totalDetections
        } else 0f
        
        StatusRow(
            label = "成功率",
            value = "${String.format("%.1f", successRate)}%",
            valueColor = if (successRate > 80) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        
        StatusRow(
            label = "检测频率",
            value = "${String.format("%.1f", debugInfo.averageDetectionsPerSecond)} 次/秒"
        )
        
        StatusRow(
            label = "委托切换次数",
            value = "${debugInfo.delegateSwitchCount}"
        )
        
        StatusRow(
            label = "模型状态",
            value = if (debugInfo.modelLoaded) "已加载" else "未加载",
            valueColor = if (debugInfo.modelLoaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        
        if (debugInfo.lastErrorMessage != null) {
            StatusRow(
                label = "最近错误",
                value = debugInfo.lastErrorMessage,
                valueColor = MaterialTheme.colorScheme.error
            )
            
            StatusRow(
                label = "错误时间",
                value = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    .format(Date(debugInfo.lastErrorTime))
            )
        }
    }
}

@Composable
private fun ConfigurationCard(config: DetectorConfig) {
    InfoCard(
        title = "当前配置",
        icon = Icons.Default.Settings
    ) {
        StatusRow(
            label = "委托类型",
            value = config.delegateType.name
        )
        
        StatusRow(
            label = "置信度阈值",
            value = "${config.confidence}"
        )
        
        StatusRow(
            label = "运行模式",
            value = config.runningMode.name
        )
        
        StatusRow(
            label = "最大结果数",
            value = "${config.maxResults}"
        )
        
        StatusRow(
            label = "关键点检测",
            value = if (config.enableKeypoints) "启用" else "禁用"
        )
        
        if (config.modelPath != null) {
            StatusRow(
                label = "模型路径",
                value = config.modelPath
            )
        }
    }
}

@Composable
private fun DelegateControlCard(
    currentDelegate: DelegateType,
    onDelegateChanged: (DelegateType) -> Unit
) {
    InfoCard(
        title = "委托控制",
        icon = Icons.Default.Settings
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "当前使用: ${currentDelegate.name}",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DelegateType.values().forEach { delegateType ->
                    FilterChip(
                        onClick = { onDelegateChanged(delegateType) },
                        label = { Text(delegateType.name) },
                        selected = delegateType == currentDelegate
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfidenceControlCard(
    currentConfidence: Float,
    onConfidenceChanged: (Float) -> Unit
) {
    InfoCard(
        title = "置信度控制",
        icon = Icons.Default.Settings
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "当前阈值: ${String.format("%.2f", currentConfidence)}",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Slider(
                value = currentConfidence,
                onValueChange = onConfidenceChanged,
                valueRange = 0.1f..0.9f,
                steps = 8
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0.1", style = MaterialTheme.typography.bodySmall)
                Text("0.9", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            content()
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace
            ),
            color = valueColor
        )
    }
} 