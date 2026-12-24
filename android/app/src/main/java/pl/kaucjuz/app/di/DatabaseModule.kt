package pl.kaucjuz.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pl.kaucjuz.app.data.local.KaucDatabase
import pl.kaucjuz.app.data.local.MIGRATION_2_3
import pl.kaucjuz.app.data.local.MIGRATION_3_4
import pl.kaucjuz.app.data.local.MIGRATION_4_5
import pl.kaucjuz.app.data.local.dao.NetworkDao
import pl.kaucjuz.app.data.local.dao.ShareDao
import pl.kaucjuz.app.data.local.dao.VoucherDao
import javax.inject.Singleton

private val Context.kaucDataStore: DataStore<Preferences> by preferencesDataStore(name = "kaucjuz_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): KaucDatabase {
        return Room.databaseBuilder(
            context,
            KaucDatabase::class.java,
            KaucDatabase.DATABASE_NAME
        )
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .fallbackToDestructiveMigrationFrom(1)
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }

    @Provides
    fun provideVoucherDao(database: KaucDatabase): VoucherDao = database.voucherDao()

    @Provides
    fun provideNetworkDao(database: KaucDatabase): NetworkDao = database.networkDao()

    @Provides
    fun provideShareDao(database: KaucDatabase): ShareDao = database.shareDao()

    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = context.kaucDataStore
}
