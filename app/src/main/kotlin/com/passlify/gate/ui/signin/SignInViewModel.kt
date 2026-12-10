package com.passlify.gate.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.session.Authenticator
import com.passlify.gate.ui.DemoControls
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val auth: Authenticator,
    demo: DemoControls,
) : ViewModel() {
    val demoOperator: String? = demo.demoOperator

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    fun signIn() {
        if (_loading.value) return
        viewModelScope.launch {
            _loading.value = true
            auth.signIn()
            _loading.value = false
        }
    }
}
