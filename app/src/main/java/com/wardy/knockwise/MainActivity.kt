package com.wardy.knockwise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import com.wardy.knockwise.ui.KnockwiseNavHost
import com.wardy.knockwise.ui.theme.KnockwiseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { KnockwiseTheme { Surface { KnockwiseNavHost() } } }
    }
}
