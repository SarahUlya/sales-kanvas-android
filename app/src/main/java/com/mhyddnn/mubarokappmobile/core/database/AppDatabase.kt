package com.mhyddnn.mubarokappmobile.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueApi
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueDao
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.plan.data.PlanDao
import com.mhyddnn.mubarokappmobile.feature.plan.data.PlanEntity
import com.mhyddnn.mubarokappmobile.feature.plan.data.MasterDataEntity
import com.mhyddnn.mubarokappmobile.feature.visit.data.VisitDao
import com.mhyddnn.mubarokappmobile.feature.visit.data.VisitEntity
import com.mhyddnn.mubarokappmobile.feature.visit.data.VisitMasterEntity
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data.InvoiceOutletDao
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data.InvoiceOutletEntity
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data.InvoiceOutletMasterEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase


/**
 * Database lokal `mubarok.db`: cache baca (daftar plan, master form plan) + antrean sinkron
 * (data tulis yang menunggu sinkron). Semua tabel disaring per `username`.
 *
 * Ubah schema (entity baru / kolom baru) — saat ini v1, belum ada Migration:
 * 1. Tambahkan ke `entities`, NAIKKAN `version`.
 * 2. Tulis `MIGRATION_<lama>_<baru>` dan daftarkan di [DatabaseModule.provideDatabase].
 *    DDL disalin PERSIS dari `createSql` di `app/schemas/.../<baru>.json` (Room memvalidasi schema
 *    saat DB dibuka dan crash bila beda). Kolom NOT NULL baru wajib DEFAULT agar baris antrean sinkron
 *    lama tetap valid.
 * 3. Build → commit `app/schemas/.../<versi>.json` (dihasilkan plugin Room).
 * 4. Buat `MigrationTest` (androidTest, `MigrationTestHelper`) lalu jalankan `connectedDebugAndroidTest`.
 *
 * Cache boleh hilang (diambil ulang dari server), antrean sinkron TIDAK — karena itu tidak ada migrasi
 * destruktif sama sekali.
 */
@Database(
    entities = [
        SyncQueueEntity::class,
        PlanEntity::class,
        MasterDataEntity::class,
        VisitEntity::class,
        VisitMasterEntity::class,
        InvoiceOutletEntity::class,
        InvoiceOutletMasterEntity::class
    ],
    version = 5,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun syncQueueDao(): SyncQueueDao // data offline
    abstract fun planDao(): PlanDao // data dari server
    abstract fun visitDao(): VisitDao
    abstract fun invoiceOutletDao(): InvoiceOutletDao

}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `visit_cache` (
                `owner` TEXT NOT NULL,
                `id` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                `json` TEXT NOT NULL,
                PRIMARY KEY(`owner`, `id`)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `visit_master_cache` (
                `owner` TEXT NOT NULL,
                `json` TEXT NOT NULL,
                PRIMARY KEY(`owner`)
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Tidak ada perubahan schema antara versi 2 dan 3.
    }
}

internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `invoice_outlet_cache` (
                `owner` TEXT NOT NULL,
                `id` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                `json` TEXT NOT NULL,
                PRIMARY KEY(`owner`, `id`)
            )
            """.trimIndent()
        )
    }
}

internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `invoice_outlet_master_cache` (
                `owner` TEXT NOT NULL,
                `json` TEXT NOT NULL,
                PRIMARY KEY(`owner`)
            )
            """.trimIndent()
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "mubarok.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()

    // DAO tanpa @Singleton: Room sudah meng-cache instance DAO di dalam AppDatabase.
    @Provides
    fun provideSyncQueueDao(db: AppDatabase): SyncQueueDao = db.syncQueueDao()

    @Provides
    fun providePlanDao(db: AppDatabase): PlanDao = db.planDao()

    @Provides
    fun provideVisitDao(db: AppDatabase): VisitDao = db.visitDao()

    @Provides
    fun provideInvoiceOutletDao(db: AppDatabase): InvoiceOutletDao = db.invoiceOutletDao()

    /** Di sini (bukan modul terpisah) karena `core/sync` tidak punya modul Hilt sendiri. */
    @Provides
    @Singleton
    fun provideSyncQueueApi(retrofit: Retrofit): SyncQueueApi = retrofit.create(SyncQueueApi::class.java)
}
