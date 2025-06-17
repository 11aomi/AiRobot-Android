package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.data.products.datasource.ProductsPagingSource
import app.web.drjackycv.data.products.datasource.ProductsPagingSourceByCoroutine
import app.web.drjackycv.data.products.remote.ProductsApi
import app.web.drjackycv.data.products.repository.BleRepositoryImpl
import app.web.drjackycv.data.products.repository.ProductsListRepositoryImpl
import app.web.drjackycv.domain.products.repository.BleRepository
import app.web.drjackycv.domain.products.repository.ProductsListRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindBleRepository(impl: BleRepositoryImpl): BleRepository
}

@Module
@InstallIn(ViewModelComponent::class)
class ViewModelRepositoryModule {
    
    companion object {
        @Provides
        @ViewModelScoped
        fun productsList(
            pagingSource: ProductsPagingSource,
            pagingSourceByCoroutine: ProductsPagingSourceByCoroutine,
            productsApi: ProductsApi
        ): ProductsListRepository =
            ProductsListRepositoryImpl(
                pagingSource = pagingSource,
                pagingSourceByCoroutine = pagingSourceByCoroutine,
                productsApi = productsApi
            )
    }
}