package vn.hcmut.culesverse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import vn.hcmut.culesverse.ui.CulesNavHost
import vn.hcmut.culesverse.ui.theme.CulesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CulesTheme {
                CulesNavHost()
            }
        }
    }
}
