package com.hamed.hamedos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.hamed.hamedos.ui.HamedOSApp

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Leave the splash (launch) theme for the normal app theme.
        setTheme(R.style.Theme_HamedOS)
        super.onCreate(savedInstanceState)
        val bar = Color.parseColor("#0B1014")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(bar),
            navigationBarStyle = SystemBarStyle.dark(bar),
        )
        setContent { HamedOSApp(vm) }
    }

    override fun onResume() {
        super.onResume()
        // Never trust a remembered "Running": re-check the real state.
        vm.refreshStatus()
    }
}
