package id.my.feira.app.hris.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HrisMobileTheme {
                FoundationShell()
            }
        }
    }
}

@Composable
private fun HrisMobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}

@Composable
fun FoundationShell() {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = "HRIS Mobile", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Fondasi aplikasi siap untuk integrasi yang diotorisasi.",
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "Versi ${BuildConfig.VERSION_NAME} · ${BuildConfig.BUILD_TYPE}",
                modifier = Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FoundationShellPreview() {
    HrisMobileTheme {
        FoundationShell()
    }
}

