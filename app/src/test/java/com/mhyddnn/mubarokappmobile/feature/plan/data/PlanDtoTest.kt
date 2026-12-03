package com.mhyddnn.mubarokappmobile.feature.plan.data

import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.plan.domain.NewPlan
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PendingPlanStatus
import com.mhyddnn.mubarokappmobile.feature.plan.domain.deliveredStatuses
import com.mhyddnn.mubarokappmobile.feature.plan.domain.displayStatus
import com.mhyddnn.mubarokappmobile.feature.plan.domain.withDelivered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanDtoTest {

    @Test
    fun toDomain_parsesBackendJson() {
        val json = """
            {"id_rencana":12,"status":"DRAFT","tanggal":"2026-10-26T00:00:00.000Z",
             "kendaraan":{"nomor_plat":"K 1234 AB","jenis":"Truk"},"wilayahKanvas":{"nama_wilayah":"Pati"},
             "karyawan":{"nama":"Budi"},
             "detailRencana":[{"urutan":1,"outlet":{"nama_outlet":"Toko A"}}]}
        """.trimIndent()
        val plan = Gson().fromJson(json, PlanDto::class.java).toDomain()
        assertEquals("K 1234 AB · Truk", plan.vehicle)
        assertEquals("Budi", plan.employee)
        assertEquals("Toko A", plan.outlets.single().name)
    }

    @Test
    fun masterOptionDto_parsesAllBackendMasterFormats() {
        val empJson = """{"id_karyawan":3,"nama":"Budi"}"""
        val empOpt = Gson().fromJson(empJson, MasterOptionDto::class.java).toOption()
        assertEquals(3, empOpt.id)
        assertEquals("Budi", empOpt.label)

        val areaJson = """{"id_wilayah":1,"nama_wilayah":"Pati"}"""
        val areaOpt = Gson().fromJson(areaJson, MasterOptionDto::class.java).toOption()
        assertEquals(1, areaOpt.id)
        assertEquals("Pati", areaOpt.label)

        val vehJson = """{"id_kendaraan":7,"nomor_plat":"K 1234 AB"}"""
        val vehOpt = Gson().fromJson(vehJson, MasterOptionDto::class.java).toOption()
        assertEquals(7, vehOpt.id)
        assertEquals("K 1234 AB", vehOpt.label)

        val outJson = """{"id_outlet":101,"nama_outlet":"Toko Sulis"}"""
        val outOpt = Gson().fromJson(outJson, MasterOptionDto::class.java).toOption()
        assertEquals(101, outOpt.id)
        assertEquals("Toko Sulis", outOpt.label)
    }

    @Test
    fun toDomain_missingListsAreEmpty() {
        val plan = Gson().fromJson("""{"id_rencana":1,"status":"DRAFT"}""", PlanDto::class.java).toDomain()
        assertTrue(plan.outlets.isEmpty())
    }

    @Test
    fun pendingStatus_overridesUntilFailed() {
        val plan = Gson().fromJson("""{"id_rencana":12,"status":"DRAFT"}""", PlanDto::class.java).toDomain()
        val queued = SyncQueueEntity(
            id = "u1", owner = "a", kind = "plan-status", path = "plan/12/update-status",
            body = """{"status":"LOADING"}""", method = SyncQueueEntity.METHOD_PATCH,
        )
        val pending = queued.toPendingPlanStatus()
        assertEquals(12, pending.planId)
        assertEquals("LOADING", plan.displayStatus(listOf(pending)))
        val failed = queued.copy(status = SyncQueueEntity.STATUS_FAILED, error = "ditolak").toPendingPlanStatus()
        assertEquals("DRAFT", plan.displayStatus(listOf(failed)))
    }

    @Test
    fun deliveredStatus_keepsNewStatusAfterLeavingQueue() {
        val plan = Gson().fromJson("""{"id_rencana":12,"status":"DRAFT"}""", PlanDto::class.java).toDomain()
        val sent = PendingPlanStatus(id = "u1", planId = 12, status = "LOADING", failedMessage = null)
        val rejected = PendingPlanStatus(id = "u2", planId = 12, status = "BATAL", failedMessage = "ditolak")

        val delivered = deliveredStatuses(before = listOf(sent, rejected), after = emptyList())
        assertEquals(listOf(sent), delivered)
        assertEquals("LOADING", plan.withDelivered(delivered).status)
        assertEquals("DRAFT", plan.withDelivered(deliveredStatuses(listOf(sent), listOf(sent))).status)
    }

    @Test
    fun pendingPlan_readsQueuedRequest_withLabelsFromCachedMaster() {
        val request = NewPlan(
            employeeId = 3, vehicleId = 7, wilayahId = 3, tanggal = "2026-10-26",
            routes = emptyList(),
        ).toRequest()
        val queued = SyncQueueEntity(id = "k1", owner = "a", kind = "plan-create", path = "plan", body = Gson().toJson(request))
        val master = PlanMasterCacheDto(
            marketAreas = listOf(MasterOptionDto(3, name = "Pati")),
            vehicles = listOf(MasterOptionDto(7, name = "Truk 1", nopol = "K 1")),
        ).toDomain()

        val pending = queued.toPendingPlan(master)
        assertEquals("2026-10-26", pending.departDate)
        assertEquals("Pati", pending.marketArea)
        assertEquals("Truk 1 · K 1", pending.vehicle)
        assertEquals(null, pending.failedMessage)
        assertEquals(null, queued.toPendingPlan(null).marketArea)
    }
}
