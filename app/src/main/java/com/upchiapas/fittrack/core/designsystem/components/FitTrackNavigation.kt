package com.upchiapas.fittrack.core.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.R
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.upchiapas.fittrack.ui.theme.FitTrackColors

data class FitTrackDestination(
    val id: String,
    val label: String,
    val icon: @Composable () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitTrackTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    if (onBack != null) {
        Row(
            modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .background(FitTrackColors.Surface, MaterialTheme.shapes.small)
                    .semantics { contentDescription = "Volver" }
            ) {
                if (backIcon != null) backIcon()
                else Icon(painterResource(R.drawable.ic_auth_back), null, tint = FitTrackColors.OnPrimaryContainer)
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            actions()
        }
        return
    }
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        modifier = modifier,
        actions = actions
    )
}

@Composable
fun FitTrackBottomBar(
    destinations: List<FitTrackDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(modifier = modifier, containerColor = FitTrackColors.Surface) {
        destinations.forEach { destination ->
            NavigationBarItem(
                selected = destination.id == selectedId,
                onClick = { onSelect(destination.id) },
                icon = destination.icon,
                label = { Text(destination.label) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = FitTrackColors.OnPrimaryContainer,
                    selectedTextColor = FitTrackColors.OnPrimaryContainer,
                    indicatorColor = FitTrackColors.PrimaryContainer,
                    unselectedIconColor = FitTrackColors.TextSecondary,
                    unselectedTextColor = FitTrackColors.TextSecondary
                )
            )
        }
    }
}
