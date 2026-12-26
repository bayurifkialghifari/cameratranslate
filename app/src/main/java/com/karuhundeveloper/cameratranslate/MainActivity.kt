package com.karuhundeveloper.cameratranslate

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.karuhundeveloper.cameratranslate.ui.CameraTranslateRoot
import com.karuhundeveloper.cameratranslate.ui.theme.CameraTranslateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val prefs = (application as CameraTranslateApp).prefs
        setContent {
            CameraTranslateTheme {
                CameraTranslateRoot(prefs = prefs)
            }
        }
    }
}
