package com.cookingplastic.triskeledu.ui.screens.login

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cookingplastic.triskeledu.ui.components.MensajeError
import com.cookingplastic.triskeledu.ui.theme.TriskeleduTheme

//P01: "Servidor: …" bajo el acceso rápido. Al tocarlo se elige entre Local y la búsqueda automática en la red
@Composable
fun AjusteServidor(viewModel: ServidorViewModel = viewModel(factory = ServidorViewModel.Factory)) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AjusteServidorContent(estado = estado, onEvent = viewModel::onEvent)
}

@Composable
fun AjusteServidorContent(estado: ServidorUiState, onEvent: (ServidorUiEvent) -> Unit) {
    TextButton(onClick = { onEvent(ServidorUiEvent.OnAbrir) }) {
        Text(
            text = "Servidor: ${if (estado.modoLocal) "Local" else "automático"} · ${estado.actual}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (!estado.dialogoAbierto) return

    AlertDialog(
        onDismissRequest = { onEvent(ServidorUiEvent.OnCerrar) },
        title = { Text("Servidor") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Local", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = estado.modoLocal,
                        onCheckedChange = { onEvent(ServidorUiEvent.OnLocalChange(it)) },
                        enabled = !estado.buscando
                    )
                }
                Text(
                    text = if (estado.modoLocal) {
                        "El backend corre en este computador: emulador o teléfono por USB con adb reverse."
                    } else {
                        "La app busca sola el servidor en la red del celular. No hay que escribir ninguna dirección."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                when {
                    estado.buscando -> Text(
                        if (estado.modoLocal) "Probando el servidor local…" else "Buscando el servidor en la red… (puede tardar hasta medio minuto)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    estado.responde == true -> Text(
                        "Conectado a ${estado.actual}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    else -> MensajeError(mensaje = estado.mensaje)
                }
                if (!estado.modoLocal && !estado.buscando) {
                    TextButton(onClick = { onEvent(ServidorUiEvent.OnBuscar) }) { Text("Buscar de nuevo") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(ServidorUiEvent.OnCerrar) }) { Text("Listo") }
        }
    )
}

@Preview(name = "Diálogo del servidor", showBackground = true)
@Composable
private fun AjusteServidorPreview() {
    TriskeleduTheme {
        Surface {
            AjusteServidorContent(
                estado = ServidorUiState(
                    actual = "http://192.168.43.25:8090", deFabrica = "http://10.0.2.2:8080",
                    modoLocal = false, dialogoAbierto = true, responde = true
                ),
                onEvent = {}
            )
        }
    }
}
