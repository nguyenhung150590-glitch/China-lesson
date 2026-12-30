package com.hskflashcard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.hskflashcard.ui.navigation.AppNavHost
import com.hskflashcard.ui.theme.HskFlashcardTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as HskFlashcardApplication).container
        setContent {
            HskFlashcardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(appContainer = appContainer)
                }
            }
        }
    }
}
