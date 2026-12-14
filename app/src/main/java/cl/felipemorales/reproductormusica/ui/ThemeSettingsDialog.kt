package cl.felipemorales.reproductormusica.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import cl.felipemorales.reproductormusica.ui.vibraMenuSurface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import cl.felipemorales.reproductormusica.ui.theme.VibraTheme
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState

@Composable
fun ThemeSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val selected = VibraThemeState.selectedTheme
    val interval = VibraThemeState.transitionSeconds

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.vibraMenuSurface(),
        shape = RoundedCornerShape(18.dp),
        title = { Text("Personaliza VibraLibre", color = PlayerTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("TEMAS", color = PlayerTextSecondary, fontWeight = FontWeight.Bold)
                VibraTheme.entries.forEach { theme ->
                    Button(
                        onClick = { VibraThemeState.select(context, theme) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, theme.primary),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected == theme) theme.deep else PlayerBackground,
                            contentColor = theme.primary
                        )
                    ) {
                        Text(if (selected == theme) "✓  ${theme.label}" else theme.label)
                    }
                }
                Text("TRANSICIÓN DE FONDOS: $interval segundos", color = PlayerTextPrimary, fontWeight = FontWeight.SemiBold)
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
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo", color = PlayerPrimary) } },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        titleContentColor = PlayerTextPrimary,
        textContentColor = PlayerTextSecondary
    )
}
