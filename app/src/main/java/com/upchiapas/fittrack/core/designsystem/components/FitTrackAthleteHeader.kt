package com.upchiapas.fittrack.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors

@Composable
internal fun FitTrackAthleteHeader(name: String, settings: () -> Unit) {
    FitTrackAccountHeader(name, "Atleta", settings)
}

@Composable
internal fun FitTrackAccountHeader(name: String, role: String, settings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FitTrackAvatar(initialsOf(name), size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(role, style = MaterialTheme.typography.labelMedium, color = FitTrackColors.OnPrimaryContainer)
            Text(name, style = MaterialTheme.typography.titleSmall)
        }
        IconButton(settings, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .background(FitTrackColors.Surface, MaterialTheme.shapes.small)) {
            Icon(painterResource(R.drawable.ic_athlete_settings), "Configuración", tint = FitTrackColors.OnPrimaryContainer)
        }
    }
}
