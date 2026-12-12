package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutlet

data class InvoiceOutletDetailUiState(
    val isLoading: Boolean = true,
    val invoice: InvoiceOutlet? = null,
    val errorMessage: String? = null,
    val offlineMessage: String? = null,
)
