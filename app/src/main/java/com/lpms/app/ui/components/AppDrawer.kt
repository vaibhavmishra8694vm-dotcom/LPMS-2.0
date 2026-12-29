package com.lpms.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PillShape
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.navigation.Screen
import com.lpms.app.util.BusinessCardExporter

@Composable
fun AppDrawer(
    currentScreen: Screen,
    profile: AdvocateProfileEntity? = null,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLegalToolsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val photoImage = remember(profile?.photoPath) {
        BusinessCardExporter.loadProfileBitmap(profile?.photoPath)?.asImageBitmap()
    }
    val displayName = profile?.formattedAdvocateName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_name)
    val displaySubtitle = profile?.designation?.trim()?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_subtitle)
    val initials = remember(profile?.fullName) {
        profile?.fullName
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotBlank() }
            ?.take(2)
            ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
            ?.joinToString("")
            .orEmpty()
    }

    ModalDrawerSheet(
        modifier = modifier.widthIn(max = 312.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (photoImage != null) {
                    Image(
                        bitmap = photoImage,
                        contentDescription = stringResource(R.string.cd_profile_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (initials.isNotBlank()) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = displayName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = displaySubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline,
        )

        Spacer(modifier = Modifier.height(12.dp))

        val itemColors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
        )

        val isProfileSelected = currentScreen == Screen.Profile
        NavigationDrawerItem(
            label = {
                Text(
                    text = stringResource(R.string.nav_profile),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isProfileSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            },
            selected = isProfileSelected,
            onClick = onProfileClick,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.cd_profile_icon),
                )
            },
            shape = PillShape,
            colors = itemColors,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_item_profile"),
        )

        Spacer(modifier = Modifier.height(4.dp))

        val isSettingsSelected = currentScreen == Screen.Settings
        NavigationDrawerItem(
            label = {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSettingsSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            },
            selected = isSettingsSelected,
            onClick = onSettingsClick,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings_icon),
                )
            },
            shape = PillShape,
            colors = itemColors,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_item_settings"),
        )

        Spacer(modifier = Modifier.height(4.dp))

        val isToolsSelected = currentScreen == Screen.LegalTools
        NavigationDrawerItem(
            label = {
                Text(
                    text = "Legal Tools",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isToolsSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            },
            selected = isToolsSelected,
            onClick = onLegalToolsClick,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = "Legal Tools",
                )
            },
            shape = PillShape,
            colors = itemColors,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_item_legal_tools"),
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}
