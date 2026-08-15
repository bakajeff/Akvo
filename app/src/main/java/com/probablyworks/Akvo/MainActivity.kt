package com.probablyworks.Akvo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.home.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WaterTheme {
                HomeScreen()
            }
        }
    }
}
