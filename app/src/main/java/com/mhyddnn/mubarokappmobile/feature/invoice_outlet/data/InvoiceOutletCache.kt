package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(
    tableName = "invoice_outlet_cache",
    primaryKeys = ["owner", "id"]
)
data class InvoiceOutletEntity(
    val owner: String,
    val id: Int,
    val position: Int,
    val json: String
)

@Dao
interface InvoiceOutletDao {

    @Query(
        """
        SELECT * FROM invoice_outlet_cache
        WHERE owner = :owner
        ORDER BY position ASC
        """
    )
    suspend fun getAll(owner: String): List<InvoiceOutletEntity>

    @Query(
        """
        SELECT * FROM invoice_outlet_cache
        WHERE owner = :owner AND id = :id
        LIMIT 1
        """
    )
    suspend fun getById(
        owner: String,
        id: Int
    ): InvoiceOutletEntity?

    @Upsert
    suspend fun upsertAll(items: List<InvoiceOutletEntity>)

    @Upsert
    suspend fun upsert(item: InvoiceOutletEntity)

    @Query("DELETE FROM invoice_outlet_cache WHERE owner = :owner")
    suspend fun clear(owner: String)

    @androidx.room.Transaction
    suspend fun replaceAll(
        owner: String,
        items: List<InvoiceOutletEntity>
    ) {
        clear(owner)
        upsertAll(items)
    }

    @Query("SELECT * FROM invoice_outlet_master_cache WHERE owner = :owner LIMIT 1")
    suspend fun getMaster(owner: String): InvoiceOutletMasterEntity?

    @Upsert
    suspend fun upsertMaster(item: InvoiceOutletMasterEntity)
}

@Entity(tableName = "invoice_outlet_master_cache")
data class InvoiceOutletMasterEntity(
    @PrimaryKey val owner: String,
    val json: String,
)
