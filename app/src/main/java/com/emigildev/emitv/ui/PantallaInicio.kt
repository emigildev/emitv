package com.emigildev.emitv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.emigildev.emitv.R

/** La imagen de EmiTV a pantalla completa, con un texto abajo (ej: "Cargando canales…"). */
@Composable
fun PantallaInicio(texto: String) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.inicio),
            contentDescription = "EmiTV",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            texto,
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFFC8D2DC),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp),
        )
    }
}
