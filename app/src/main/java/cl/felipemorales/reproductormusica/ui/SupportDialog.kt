package cl.felipemorales.reproductormusica.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary

@Composable
fun SupportDialog(
    holder: String,
    rut: String,
    accountNumber: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Apoya a VibraLibre 💜", color = PlayerTextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Si disfrutas VibraLibre y quieres apoyar su desarrollo, puedes realizar un aporte voluntario. La aplicación seguirá siendo gratuita y sin anuncios.",
                    color = PlayerTextSecondary
                )
                Text("Transferencia bancaria", color = PlayerTextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Banco: BancoEstado", color = PlayerTextPrimary)
                Text("Tipo de cuenta: CuentaRUT", color = PlayerTextPrimary)
                if (holder.isNotBlank()) Text("Titular: $holder", color = PlayerTextPrimary)
                Text("RUT: $rut", color = PlayerTextPrimary, fontWeight = FontWeight.SemiBold)
                if (accountNumber.isNotBlank()) {
                    Text("Número de cuenta: $accountNumber", color = PlayerTextPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { copyValue(context, "RUT", rut) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlayerPrimary,
                            contentColor = PlayerBackground
                        )
                    ) {
                        Text("Copiar RUT")
                    }
                    if (accountNumber.isNotBlank()) {
                        Button(
                            onClick = { copyValue(context, "Número de cuenta", accountNumber) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayerPrimary,
                                contentColor = PlayerBackground
                            )
                        ) {
                            Text("Copiar cuenta")
                        }
                    }
                }
                Text(
                    "Gracias por apoyar un reproductor independiente.",
                    color = PlayerTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = PlayerPrimary)
            }
        },
        containerColor = PlayerBackground,
        shape = RoundedCornerShape(24.dp)
    )
}

private fun copyValue(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label copiado", Toast.LENGTH_SHORT).show()
}
