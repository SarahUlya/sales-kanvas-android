package com.mhyddnn.mubarokappmobile.feature.visit.data

import androidx.room.*

/** Cache kunjungan dari server, per user - daftar & detail tetap bisa dibuka offline. */
@Entity(tableName = "visit_cache", primaryKeys = ["owner", "id"])
data class VisitEntity(
    val owner: String,
    val id: Int,
    /** Urutan tampil sesuai server (halaman × limit + index). */
    val position: Int,
    val json: String,
)

/** Master form kunjungan terakhir, per user — agar form bisa dibuka offline. */
@Entity(tableName = "visit_master_cache")
data class VisitMasterEntity(
    @PrimaryKey val owner: String,
    val json: String,
)

@Dao
interface VisitDao {

    @Query("SELECT * FROM visit_cache WHERE owner = :owner ORDER BY position")
    suspend fun all(owner: String): List<VisitEntity>

    @Query("SELECT * FROM visit_cache WHERE owner = :owner AND id = :id")
    suspend fun get(owner: String, id: Int): VisitEntity?

    @Upsert
    suspend fun upsert(items: List<VisitEntity>)

    @Query("DELETE FROM visit_cache WHERE owner = :owner")
    suspend fun clear(owner: String)

    /** Halaman 1 sukses = data terbaru → ganti seluruh cache user ini. */
    @Transaction
    suspend fun replace(owner: String, items: List<VisitEntity>) {
        clear(owner)
        upsert(items)
    }

    @Query("SELECT * FROM visit_master_cache WHERE owner = :owner")
    suspend fun master(owner: String): VisitMasterEntity?

    @Upsert
    suspend fun upsertMaster(item: VisitMasterEntity)
}
