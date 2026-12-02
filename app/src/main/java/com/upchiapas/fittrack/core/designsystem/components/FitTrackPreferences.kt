package com.upchiapas.fittrack.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors

@Composable
internal fun FitTrackSecondaryScreen(
    title: String,
    back: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier.fillMaxSize(), color = FitTrackColors.Background, contentColor = FitTrackColors.TextPrimary) {
        Column {
            FitTrackTopBar(title, onBack = back)
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

@Composable
internal fun FitTrackPreferenceCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = FitTrackColors.Surface,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(12.dp), content = content)
    }
}

@Composable
internal fun FitTrackPreferenceRow(
    title: String,
    subtitle: String,
    icon: Int,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = FitTrackColors.OnPrimaryContainer)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)
        }
        trailing()
        if (onClick != null) Icon(
            painterResource(R.drawable.ic_settings_chevron), null, Modifier.size(16.dp),
            tint = FitTrackColors.TextSecondary
        )
    }
}

@Composable
internal fun FitTrackPreferenceSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = label },
        colors = SwitchDefaults.colors(
            checkedTrackColor = FitTrackColors.Primary,
            checkedThumbColor = FitTrackColors.OnPrimary,
            uncheckedTrackColor = FitTrackColors.SurfaceElevated,
            uncheckedBorderColor = FitTrackColors.Outline
        )
    )
}

@Composable
internal fun FitTrackPreferenceNote(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    accent: Color = FitTrackColors.OnPrimaryContainer
) {
    Surface(
        modifier.fillMaxWidth(),
        color = FitTrackColors.SurfaceElevated,
        shape = MaterialTheme.shapes.small
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.ic_settings_info), null, Modifier.size(18.dp), tint = accent)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
                Text(message, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
