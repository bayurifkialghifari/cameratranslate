package com.karuhundeveloper.cameratranslate

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.karuhundeveloper.cameratranslate.ui.CameraTranslateRoot
import com.karuhundeveloper.cameratranslate.ui.theme.CameraTranslateTheme

class MainActivity : ComponentActivity() {
    private val openModelsTrigger = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (intent?.getBooleanExtra(EXTRA_OPEN_MODELS, false) == true) {
            openModelsTrigger.intValue++
        }
        val prefs = (application as CameraTranslateApp).prefs
        setContent {
            CameraTranslateTheme {
                CameraTranslateRoot(
                    prefs = prefs,
                    openModelsTrigger = openModelsTrigger.intValue,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_MODELS, false)) {
            openModelsTrigger.intValue++
        }
    }

    companion object {
        const val EXTRA_OPEN_MODELS = "open_models"
    }
}
