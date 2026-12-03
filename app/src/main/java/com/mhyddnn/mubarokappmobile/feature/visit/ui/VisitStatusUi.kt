package com.mhyddnn.mubarokappmobile.feature.visit.ui

import com.mhyddnn.mubarokappmobile.core.designsystem.ChipSpec
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitStatus

object VisitStatusUi {
    fun status(status: String): ChipSpec = when (status.uppercase()) {
        VisitStatus.DIRENCANAKAN -> ChipSpec("Direncanakan", StatusTone.Info)
        VisitStatus.SELESAI -> ChipSpec("Selesai", StatusTone.Success)
        VisitStatus.CANCELLED -> ChipSpec("Batal", StatusTone.Danger)
        else -> ChipSpec(status, StatusTone.Neutral)
    }
}
