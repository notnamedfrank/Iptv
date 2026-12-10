package com.notnamedfrank.iptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import com.notnamedfrank.iptv.ui.AppTheme
import com.notnamedfrank.iptv.ui.GuideScreen
import com.notnamedfrank.iptv.ui.LoginScreen
import com.notnamedfrank.iptv.ui.PlayerScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { App(vm) } }
    }

    override fun onStart() {
        super.onStart()
        vm.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        vm.onAppBackground()
    }
}

@Composable
private fun App(vm: MainViewModel) {
    // Kept here so the guide remembers where you were scrolled after watching something.
    val guideListState = rememberLazyListState()
    when (vm.screen) {
        Screen.Login -> LoginScreen(vm)
        Screen.Guide -> GuideScreen(vm, guideListState)
        Screen.Player -> PlayerScreen(vm)
    }
}
