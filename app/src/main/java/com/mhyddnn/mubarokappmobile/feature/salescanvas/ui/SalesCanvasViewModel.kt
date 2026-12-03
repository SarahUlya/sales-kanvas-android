
package com.mhyddnn.mubarokappmobile.feature.salescanvas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mhyddnn.mubarokappmobile.core.datastore.has
import com.mhyddnn.mubarokappmobile.feature.auth.domain.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SalesCanvasViewModel @Inject constructor(
    authRepository: AuthRepository,
) : ViewModel() {

    val canReadVisit = authRepository.session
        .map { session -> session?.has("visit:read") == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val canWriteVisit = authRepository.session
        .map { session -> session?.has("visit:write") == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}
