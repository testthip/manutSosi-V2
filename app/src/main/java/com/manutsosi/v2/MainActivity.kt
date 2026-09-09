package com.manutsosi.v2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.manutsosi.v2.ui.ManutSosiApp
import com.manutsosi.v2.ui.theme.ManutSosiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ManutSosiTheme {
                ManutSosiApp()
            }
        }
    }
}
