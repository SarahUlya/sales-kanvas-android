
package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class InvoiceOutletModule {

    @Binds
    @Singleton
    abstract fun bindInvoiceOutletRepository(
        impl: InvoiceOutletRepoImpl
    ): InvoiceOutletRepository

    companion object {
        @Provides
        @Singleton
        fun provideInvoiceOutletApi(
            retrofit: Retrofit
        ): InvoiceOutletApi = retrofit.create(InvoiceOutletApi::class.java)
    }
}
