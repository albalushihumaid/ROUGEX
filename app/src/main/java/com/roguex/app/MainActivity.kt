package com.roguex.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val vm: AppVm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { RogueApp(vm) }
    }

    override fun onStart() {
        super.onStart()
        vm.appVisible(true)
    }

    override fun onStop() {
        vm.appVisible(false)
        super.onStop()
    }
}
