package com.upchiapas.fittrack.features.contact.di

import com.upchiapas.fittrack.features.contact.data.ContactApi
import com.upchiapas.fittrack.features.contact.data.ContactRepositoryImpl
import com.upchiapas.fittrack.features.contact.domain.ContactRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ContactModule {
    @Binds abstract fun repository(implementation: ContactRepositoryImpl): ContactRepository

    companion object {
        @Provides fun api(retrofit: Retrofit): ContactApi = retrofit.create(ContactApi::class.java)
    }
}
