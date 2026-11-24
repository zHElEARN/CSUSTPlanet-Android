package com.zhelearn.csustplanet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zhelearn.csustplanet.ui.theme.CSUSTPlanetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CSUSTPlanetTheme {
                CSUSTPlanetApp()
            }
        }
    }
}
