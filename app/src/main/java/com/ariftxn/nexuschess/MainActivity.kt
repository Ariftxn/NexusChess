package com.ariftxn.nexuschess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ariftxn.nexuschess.ui.MainScreen
import com.ariftxn.nexuschess.ui.MainViewModel
import com.ariftxn.nexuschess.ui.theme.BgDeep
import com.ariftxn.nexuschess.ui.theme.NexusChessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexusChessTheme {
                Box(
                    modifier = Modifier
                        .background(BgDeep)
                        .safeDrawingPadding()
                ) {
                    val vm: MainViewModel = viewModel()
                    MainScreen(viewModel = vm)
                }
            }
        }
    }
}
