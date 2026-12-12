package com.mhyddnn.mubarokappmobile.feature.salescanvas

import androidx.compose.runtime.getValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui.InvoiceOutletFormScreen
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui.InvoiceOutletListScreen
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui.InvoiceOutletListViewModel
import com.mhyddnn.mubarokappmobile.feature.plan.ui.PlanDetailScreen
import com.mhyddnn.mubarokappmobile.feature.plan.ui.PlanFormScreen
import com.mhyddnn.mubarokappmobile.feature.plan.ui.PlanListScreen
import com.mhyddnn.mubarokappmobile.feature.salescanvas.ui.SalesCanvasPlaceholderScreen
import com.mhyddnn.mubarokappmobile.feature.salescanvas.ui.SalesCanvasScreen
import com.mhyddnn.mubarokappmobile.feature.visit.ui.VisitDetailScreen
import com.mhyddnn.mubarokappmobile.feature.visit.ui.VisitDetailViewModel
import com.mhyddnn.mubarokappmobile.feature.visit.ui.VisitFormScreen
import com.mhyddnn.mubarokappmobile.feature.visit.ui.VisitListScreen
import androidx.hilt.navigation.compose.hiltViewModel
import com.mhyddnn.mubarokappmobile.feature.visit.ui.VisitListViewModel
import com.mhyddnn.mubarokappmobile.feature.salescanvas.ui.SalesCanvasViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui.InvoiceOutletDetailScreen

object SalesCanvasRoutes {
    @Serializable data object Visit
    @Serializable data object VisitCreate
    @Serializable data class VisitDetail(val id: Int)
    @Serializable data object Hub
    @Serializable data object Plan
    @Serializable data object PlanCreate
    /** Dibaca `PlanDetailViewModel` lewat `SavedStateHandle.toRoute()`. */
    @Serializable data class PlanDetail(val id: Int)
    @Serializable data object Sale
    @Serializable data class InvoiceOutletDetail(val id: Int)
    @Serializable data object InvoiceOutletCreate
    @Serializable data object Return
    @Serializable data object Billing
}

/**
 * Semua layar Sales Kanvas. Didaftarkan di `AppNavHost`.
 */
fun NavGraphBuilder.salesCanvasGraph(navController: NavHostController) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable<SalesCanvasRoutes.Hub> {
        val accessViewModel: SalesCanvasViewModel = hiltViewModel()
        val canReadVisit by accessViewModel.canReadVisit.collectAsStateWithLifecycle()

        SalesCanvasScreen(
            onMenuClick = { navController.navigate(it) },
            onBack = onBack,
            canReadVisit = canReadVisit,
        )
    }
    composable<SalesCanvasRoutes.Plan> {
        PlanListScreen(
            onPlanClick = { navController.navigate(SalesCanvasRoutes.PlanDetail(it)) },
            onAddClick = { navController.navigate(SalesCanvasRoutes.PlanCreate) },
            onBack = onBack,
        )
    }
    composable<SalesCanvasRoutes.PlanCreate> {
        PlanFormScreen(
            onCreated = { id ->
                // Buat ulang daftar (agar plan baru ikut tampil), lalu buka detail di atasnya.
                navController.navigate(SalesCanvasRoutes.Plan) {
                    popUpTo<SalesCanvasRoutes.Plan> { inclusive = true }
                }
                navController.navigate(SalesCanvasRoutes.PlanDetail(id))
            },
            // Offline: plan belum punya id → kembali ke daftar, tampil sebagai "Belum terkirim".
            onQueued = onBack,
            onBack = onBack,
        )
    }
    composable<SalesCanvasRoutes.PlanDetail> {
        PlanDetailScreen(onBack = onBack)
    }
    composable<SalesCanvasRoutes.Sale> { backStackEntry ->
        val viewModel: InvoiceOutletListViewModel = hiltViewModel(backStackEntry)
        InvoiceOutletListScreen(
            onInvoiceClick = { id -> navController.navigate(SalesCanvasRoutes.InvoiceOutletDetail(id)) },
            onBack = onBack,
            onAddClick = { navController.navigate(SalesCanvasRoutes.InvoiceOutletCreate) },
            viewModel = viewModel,
        )
    }
    composable<SalesCanvasRoutes.InvoiceOutletDetail> {
        InvoiceOutletDetailScreen(onBack = onBack)
    }
    composable<SalesCanvasRoutes.InvoiceOutletCreate> {
        val invoiceListEntry = navController.getBackStackEntry<SalesCanvasRoutes.Sale>()
        val invoiceListViewModel: InvoiceOutletListViewModel = hiltViewModel(invoiceListEntry)

        InvoiceOutletFormScreen(
            onCreated = {
                invoiceListViewModel.refresh()
                navController.popBackStack()
            },
            onQueued = {
                invoiceListViewModel.refresh()
                navController.popBackStack()
            },
            onBack = onBack,
        )
    }
    composable<SalesCanvasRoutes.Return> {
        SalesCanvasPlaceholderScreen(title = "Retur", onBack = onBack)
    }
    composable<SalesCanvasRoutes.Billing> {
        SalesCanvasPlaceholderScreen(title = "Tagihan", onBack = onBack)
    }
    composable<SalesCanvasRoutes.Visit> { backStackEntry ->
        val viewModel: VisitListViewModel = hiltViewModel(backStackEntry)
        val accessViewModel: SalesCanvasViewModel = hiltViewModel()
        val canWriteVisit by accessViewModel.canWriteVisit.collectAsStateWithLifecycle()

        VisitListScreen(
            onVisitClick = { navController.navigate(SalesCanvasRoutes.VisitDetail(it)) },
            onAddClick = { navController.navigate(SalesCanvasRoutes.VisitCreate) },
            onBack = onBack,
            viewModel = viewModel,
            canWriteVisit = canWriteVisit,
        )
    }
    composable<SalesCanvasRoutes.VisitDetail> { backStackEntry ->
        val viewModel: VisitDetailViewModel = hiltViewModel(backStackEntry)
        val accessViewModel: SalesCanvasViewModel = hiltViewModel()
        val canWriteVisit by accessViewModel.canWriteVisit.collectAsStateWithLifecycle()

        VisitDetailScreen(
            onBack = onBack,
            viewModel = viewModel,
            canWriteVisit = canWriteVisit,
        )
    }

    composable<SalesCanvasRoutes.VisitCreate> {
        val visitListEntry = navController.getBackStackEntry<SalesCanvasRoutes.Visit>()
        val visitListViewModel: VisitListViewModel = hiltViewModel(visitListEntry)

        VisitFormScreen(
            onCreated = {
                visitListViewModel.refresh()
                onBack()
            },
            onQueued = onBack,
            onBack = onBack,
        )
    }
}
