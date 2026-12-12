package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.OpenFuelTheme

class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenFuelTheme {
                val glass = LocalGlassTokens.current
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(glass.canvas)
                        .safeDrawingPadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "OpenFuel & Health Connect",
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "OpenFuel speichert alle Daten ausschließlich lokal auf deinem Gerät – ohne Cloud, Account oder Tracking. Wenn du Health Connect optional aktivierst, liest OpenFuel deine Aktivkalorien, Schritte, dein Gewicht und deinen Körperfettanteil für dein genaues Tagesziel und schreibt auf Wunsch deine eingetragene Ernährung und dein Gewicht lokal in Health Connect zurück.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = glass.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { finish() },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Schließen")
                    }
                }
            }
        }
    }
}
