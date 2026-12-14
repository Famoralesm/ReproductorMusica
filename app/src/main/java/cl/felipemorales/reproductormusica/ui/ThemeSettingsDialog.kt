package cl.felipemorales.reproductormusica.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import cl.felipemorales.reproductormusica.ui.theme.VibraTheme
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState

@Composable
fun ThemeSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val selectedTheme = VibraThemeState.selectedTheme
    val interval = VibraThemeState.transitionSeconds

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().vibraMenuSurface(),
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(PlayerPrimary, cl.felipemorales.reproductormusica.ui.theme.PlayerAccentViolet)
            ))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Personaliza VibraLibre",
                    color = PlayerTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text("TEMAS", color = PlayerTextSecondary, fontWeight = FontWeight.Bold)
                VibraTheme.entries.forEach { theme ->
                    val isSelected = selectedTheme == theme
                    val themeLabel = when (theme) {
                        VibraTheme.GALAXY -> "Galaxia"
                        VibraTheme.FOREST -> "Bosque eléctrico"
                        VibraTheme.DESERT -> "Desierto"
                        VibraTheme.RIVER -> "Río"
                        VibraTheme.OCEAN -> "Océano"
                    }
                    Button(
                        onClick = { VibraThemeState.select(context, theme) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, theme.primary),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) theme.deep else PlayerBackground.copy(alpha = 0.72f),
                            contentColor = theme.primary
                        )
                    ) {
                        Text(if (isSelected) "✓  $themeLabel" else themeLabel)
                    }
                }
                Text(
                    "TRANSICIÓN DE FONDOS: $interval segundos",
                    color = PlayerTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = interval.toFloat(),
                    onValueChange = { VibraThemeState.setTransitionSeconds(context, it.toInt()) },
                    valueRange = 10f..120f,
                    steps = 10
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("10 s", color = PlayerTextSecondary)
                    Text("120 s", color = PlayerTextSecondary)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.End)
                ) {
                    Text("Listo", color = PlayerPrimary)
                }
            }
        }
    }
}
