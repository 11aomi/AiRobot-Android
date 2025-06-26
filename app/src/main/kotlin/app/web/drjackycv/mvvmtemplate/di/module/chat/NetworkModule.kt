package app.web.drjackycv.mvvmtemplate.di.module.chat

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.data.chat.network.api.AnthropicAPI
import app.web.drjackycv.data.chat.network.client.NetworkClient
import app.web.drjackycv.data.chat.network.impl.AnthropicAPIImpl
import io.ktor.client.engine.okhttp.OkHttp
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideNetworkClient(): NetworkClient = NetworkClient(OkHttp)

    @Provides
    @Singleton
    fun provideAnthropicAPI(): AnthropicAPI = AnthropicAPIImpl(provideNetworkClient())

    // 可以添加其他API客户端的提供方法，如OpenAI、Google等
    // 根据实际需要添加
}