package dev.supergooey.materialglass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.supergooey.materialglass.diet.DietStore
import dev.supergooey.materialglass.diet.NourishApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = DietStore(applicationContext)
        setContent { NourishApp(store) }
    }
}
