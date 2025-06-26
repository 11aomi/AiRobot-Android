package app.web.drjackycv.data.chat.network.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.DEFAULT
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/**
 * 网络客户端封装类
 *
 * 提供配置好的Ktor HTTP客户端实例，用于进行网络请求
 * 支持内容协商、超时处理、日志记录和默认请求头
 * 单例设计，确保应用中只有一个HTTP客户端实例
 */
@Singleton
class NetworkClient @Inject constructor(
    private val httpEngine: HttpClientEngineFactory<*>
) {

    /**
     * 延迟初始化的HTTP客户端
     *
     * 使用提供的引擎工厂创建配置好的HTTP客户端
     * 包含了内容协商、超时、日志和默认请求头配置
     * 此客户端对象在首次访问时才会被初始化
     */
    private val client by lazy {
        HttpClient(httpEngine) {
            expectSuccess = true

            // 安装内容协商插件，支持JSON序列化/反序列化
            install(ContentNegotiation) {
                json(
                    Json {
                        isLenient = true
                        ignoreUnknownKeys = true
                        allowSpecialFloatingPointValues = true
                        useArrayPolymorphism = true
                    }
                )
            }

            // 配置请求超时，默认为5分钟
            install(HttpTimeout) {
                requestTimeoutMillis = TIMEOUT.toLong()
            }

            // 配置日志记录，隐藏Authorization头中的敏感信息
            install(Logging) {
                logger = Logger.DEFAULT
                level = LogLevel.ALL
                sanitizeHeader { header -> header == HttpHeaders.Authorization }
            }

            // 设置默认请求头，Content-Type为application/json
            install(DefaultRequest) {
                header(HttpHeaders.ContentType, ContentType.Application.Json)
            }
        }
    }

    /**
     * 重载invoke操作符，使实例可以直接作为函数调用
     *
     * @return 配置好的HTTP客户端实例，提供所有HTTP请求功能
     */
    operator fun invoke(): HttpClient = client

    companion object {
        /** 请求超时时间：5分钟 */
        private const val TIMEOUT = 1_000 * 60 * 5
    }
}

