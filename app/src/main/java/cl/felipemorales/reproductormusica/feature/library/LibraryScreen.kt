package cl.felipemorales.reproductormusica.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.felipemorales.reproductormusica.ui.theme.PlayerOutline
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurfaceElevated
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "SONORA",
                    color = PlayerPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Tu biblioteca",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                color = PlayerSurfaceElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "♫",
                        color = PlayerPrimary,
                        fontSize = 24.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "TU MÚSICA.\nSIN INTERRUPCIONES.",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            lineHeight = 39.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Toda tu colección local, organizada en un solo lugar.",
            style = MaterialTheme.typography.bodyLarge,
            color = PlayerTextSecondary
        )

        Spacer(modifier = Modifier.height(28.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = PlayerSurfaceElevated)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .background(PlayerSurface, CircleShape)
                        .border(1.dp, PlayerOutline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "♫",
                        color = PlayerPrimary,
                        fontSize = 48.sp
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "Tu música comienza aquí",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Cuando habilitemos el acceso a tus archivos de audio, tus canciones aparecerán en esta biblioteca.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlayerTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PlayerSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
                ) {
                    Text(
                        text = "BIBLIOTECA LOCAL",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        color = PlayerPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "HECHO PARA ESCUCHAR",
            color = PlayerTextSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureTile(
                title = "Sin anuncios",
                detail = "Solo música",
                modifier = Modifier.weight(1f)
            )
            FeatureTile(
                title = "Privado",
                detail = "Todo local",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun FeatureTile(
    title: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = PlayerTextSecondary
            )
        }
    }
}
