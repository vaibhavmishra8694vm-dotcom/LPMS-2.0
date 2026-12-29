package com.lpms.app

import androidx.lifecycle.ViewModel
import com.lpms.app.navigation.MainTab
import com.lpms.app.navigation.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LpmsViewModel : ViewModel() {

    private val _backStack = MutableStateFlow<List<Screen>>(listOf(Screen.Home))
    val backStack: StateFlow<List<Screen>> = _backStack.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openTab(tab: MainTab) {
        _selectedTab.value = tab
        _backStack.value = listOf(Screen.Home)
    }

    fun navigateTo(screen: Screen) {
        _backStack.update { stack ->
            val top = stack.lastOrNull()
            val isSameScreen = top == screen ||
                (top is Screen.CaseDiary && screen is Screen.CaseDiary && top.initialDate == screen.initialDate)
            if (isSameScreen) {
                stack
            } else {
                stack + screen
            }
        }
    }

    fun navigateBack(): Boolean {
        var popped = false
        _backStack.update { stack ->
            if (stack.size > 1) {
                popped = true
                stack.dropLast(1)
            } else {
                stack
            }
        }
        return popped
    }
}
