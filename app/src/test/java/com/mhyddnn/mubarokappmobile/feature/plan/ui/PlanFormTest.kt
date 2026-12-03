package com.mhyddnn.mubarokappmobile.feature.plan.ui

import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.feature.plan.data.toRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanFormTest {

    @Test
    fun toNewPlan_missingRequired_errorsUseBackendPaths() {
        val (plan, errors) = PlanFormUiState(tanggal = "").toNewPlan()
        assertNull(plan)
        assertEquals(
            setOf(
                "id_karyawan", "id_kendaraan", "id_wilayah", "tanggal",
                "detailRencana.0.id_outlet",
            ),
            errors.keys,
        )
    }

    @Test
    fun toNewPlan_complete_serializesToBackendBody() {
        val state = PlanFormUiState(
            employeeId = 3,
            vehicleId = 2,
            marketAreaId = 1,
            tanggal = "2026-10-26",
            routes = listOf(RouteRow(outletId = 101, order = 1)),
        )
        val (plan, errors) = state.toNewPlan()
        assertEquals(emptyMap<String, String>(), errors)
        assertEquals(
            """{"id_karyawan":3,"id_kendaraan":2,"id_wilayah":1,"tanggal":"2026-10-26",""" +
                """"detailRencana":[{"id_outlet":101,"urutan":1}]}""",
            Gson().toJson(plan!!.toRequest()),
        )
    }
}
