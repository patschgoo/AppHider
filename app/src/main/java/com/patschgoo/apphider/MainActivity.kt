package com.patschgoo.apphider

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.patschgoo.apphider.ui.AppListScreen
import com.patschgoo.apphider.ui.MainViewModel
import com.patschgoo.apphider.ui.theme.AppHiderTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppHiderTheme {
                AppListScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Shizuku may have been started (or stopped) while we were away.
        viewModel.onResume()
    }
}
