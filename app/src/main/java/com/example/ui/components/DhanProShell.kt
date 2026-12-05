package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppThemeMode
import com.example.ui.theme.LocalDhanProColors
import kotlinx.coroutines.launch

enum class DhanProPage(
    val route: String,
    val label: String,
    val shortLabel: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
) {
    DASHBOARD("dashboard", "Dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    ROADMAP("roadmap", "Learning Roadmap", "Roadmap", Icons.Rounded.Route, Icons.Outlined.Route),
    MIND_MAP("mind_map", "Mind Mapping", "Mind Map", Icons.Rounded.Hub, Icons.Outlined.Hub),
    AI_CHAT("ai_chat", "AI Assistant", "AI Chat", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NOTES("notes", "Notes", "Notes", Icons.Rounded.Description, Icons.Outlined.Description),
    SCHEDULE("schedule", "Jadwal", "Jadwal", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    CALENDAR("calendar", "Kalender", "Kalender", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    WISH_TREE("wish_tree", "Pohon Harapan", "Harapan", Icons.Rounded.Park, Icons.Outlined.Park),
}

private val BottomPrimaryTabs = listOf(
    DhanProPage.DASHBOARD,
    DhanProPage.ROADMAP,
    DhanProPage.NOTES,
    DhanProPage.SCHEDULE,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DhanProShell(
    currentPage: DhanProPage,
    userDisplayName: String,
    userEmail: String,
    isOnline: Boolean,
    isOfflineLocalMode: Boolean,
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    hasActiveReminder: Boolean,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onQuickToggleTheme: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenWelcomeNotice: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onNavigate: (DhanProPage) -> Unit,
    onSignOutOrSwitchToGoogle: () -> Unit,
    content: @Composable (isWideScreen: Boolean) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    DhanProAmbientBackground(isDark = isDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Surface(
                        modifier = Modifier
                            .width(274.dp)
                            .fillMaxHeight(),
                        color = dhanProGlassContainerColor(alpha = if (isDarkTheme) 0.80f else 0.86f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                    ) {
                        SidebarContent(
                            currentPage = currentPage,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            isOnline = isOnline,
                            isOfflineLocalMode = isOfflineLocalMode,
                            themeMode = themeMode,
                            hasActiveReminder = hasActiveReminder,
                            onChangeThemeMode = onChangeThemeMode,
                            onSelect = onNavigate,
                            onOpenReminders = onOpenReminders,
                            onOpenWelcomeNotice = onOpenWelcomeNotice,
                            onSignOutOrSwitchToGoogle = onSignOutOrSwitchToGoogle,
                            modifier = Modifier
                                .dhanProGlassSheen(isDark = isDarkTheme)
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                        )
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            content(true)
                        }
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = currentPage != DhanProPage.ROADMAP && currentPage != DhanProPage.MIND_MAP,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(304.dp),
                            drawerContainerColor = dhanProGlassContainerColor(alpha = if (isDarkTheme) 0.88f else 0.92f),
                        ) {
                            SidebarContent(
                                currentPage = currentPage,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                isOnline = isOnline,
                                isOfflineLocalMode = isOfflineLocalMode,
                                themeMode = themeMode,
                                hasActiveReminder = hasActiveReminder,
                                onChangeThemeMode = onChangeThemeMode,
                                onSelect = { page ->
                                    scope.launch { drawerState.close() }
                                    onNavigate(page)
                                },
                                onOpenReminders = {
                                    scope.launch { drawerState.close() }
                                    onOpenReminders()
                                },
                                onOpenWelcomeNotice = {
                                    scope.launch { drawerState.close() }
                                    onOpenWelcomeNotice()
                                },
                                onSignOutOrSwitchToGoogle = {
                                    scope.launch { drawerState.close() }
                                    onSignOutOrSwitchToGoogle()
                                },
                                modifier = Modifier
                                    .dhanProGlassSheen(isDark = isDarkTheme)
                                    .windowInsetsPadding(WindowInsets.navigationBars),
                            )
                        }
                    },
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Column(modifier = Modifier.dhanProGrainOverlay(isDark = isDarkTheme, alpha = 0.30f)) {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = dhanProGlassContainerColor(alpha = if (isDarkTheme) 0.82f else 0.88f),
                                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_button"),
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Buka Menu")
                                    }
                                },
                                title = {
                                    Column {
                                        Text(
                                            text = currentPage.label,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "DhanPro",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.mutedText,
                                            )
                                            OfflineStatusPill(
                                                isOnline = isOnline,
                                                isOfflineLocalMode = isOfflineLocalMode,
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    Box(modifier = Modifier.padding(end = 2.dp)) {
                                        IconButton(
                                            onClick = onOpenReminders,
                                            modifier = Modifier.testTag("topbar_reminder_button"),
                                        ) {
                                            Icon(
                                                imageVector = if (hasActiveReminder) {
                                                    Icons.Rounded.NotificationsActive
                                                } else {
                                                    Icons.Outlined.NotificationsActive
                                                },
                                                contentDescription = "Notifikasi & Pengingat",
                                                tint = if (hasActiveReminder) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    semantic.mutedText
                                                },
                                            )
                                        }
                                        if (hasActiveReminder) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 9.dp, end = 9.dp)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(semantic.success),
                                            )
                                        }
                                    }
                                    ThemeToggleIconButton(
                                        isDark = isDarkTheme,
                                        onToggle = onQuickToggleTheme,
                                        modifier = Modifier.padding(end = 10.dp),
                                    )
                                },
                            )
                            HorizontalDivider(color = semantic.border)
                        }
                    },
                    bottomBar = {
                        FloatingDockBottomBar(
                            currentPage = currentPage,
                            onNavigate = onNavigate,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                        )
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        content(false)
                    }
                }
            }
        }
    }
}
}

@Composable
private fun FloatingDockBottomBar(
    currentPage: DhanProPage,
    onNavigate: (DhanProPage) -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Pill Navigation Dock (Frosted Glass + Subtle Grain)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.82f else 0.88f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                shadowElevation = 8.dp,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dhanProGlassSheen(isDark = semantic.isDark, grainAlpha = 0.32f)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BottomPrimaryTabs.forEach { tab ->
                        val selected = currentPage == tab
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onNavigate(tab) }
                                .testTag("bottom_tab_${tab.route}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = tab.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    val inMore = currentPage !in BottomPrimaryTabs && currentPage != DhanProPage.AI_CHAT
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (inMore) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenDrawer)
                            .testTag("bottom_tab_more"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (inMore) currentPage.activeIcon else Icons.Rounded.MoreHoriz,
                                contentDescription = "Menu Lainnya",
                                tint = if (inMore) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (inMore) currentPage.shortLabel else "Menu",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (inMore) FontWeight.Bold else FontWeight.Medium,
                                color = if (inMore) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Detached Radiant AI Action Circle (Glass Rim + Micro-Grain)
            val aiSelected = currentPage == DhanProPage.AI_CHAT
            Surface(
                shape = CircleShape,
                shadowElevation = 8.dp,
                border = BorderStroke(
                    width = if (aiSelected) 2.dp else 1.2.dp,
                    color = Color.White.copy(alpha = if (aiSelected) 0.95f else 0.45f),
                ),
                modifier = Modifier
                    .size(54.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { onNavigate(DhanProPage.AI_CHAT) }
                    .testTag("topbar_ai_shortcut"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    Color(0xFF7C3AED),
                                )
                            )
                        )
                        .dhanProGrainOverlay(isDark = true, alpha = 0.28f),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarContent(
    currentPage: DhanProPage,
    userDisplayName: String,
    userEmail: String,
    isOnline: Boolean,
    isOfflineLocalMode: Boolean,
    themeMode: AppThemeMode,
    hasActiveReminder: Boolean,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onSelect: (DhanProPage) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenWelcomeNotice: () -> Unit,
    onSignOutOrSwitchToGoogle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.dhanpro_icon_1796390682026),
                contentDescription = "Logo DhanPro",
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DhanPro",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Personal Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText,
                )
            }
            OfflineStatusPill(isOnline = isOnline, isOfflineLocalMode = isOfflineLocalMode)
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = semantic.border)
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            SectionEyebrow(
                text = "Navigasi",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            DhanProPage.entries.forEach { page ->
                val selected = currentPage == page
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(page) }
                        .testTag("drawer_item_${page.route}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                        )
                        Icon(
                            imageVector = if (selected) page.activeIcon else page.inactiveIcon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else semantic.mutedText,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = page.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasActiveReminder) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    semantic.subtleSurface
                },
                border = BorderStroke(
                    1.dp,
                    if (hasActiveReminder) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else semantic.border,
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenReminders)
                    .testTag("sidebar_reminders_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Pengingat",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Pengingat",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.border),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenWelcomeNotice)
                    .testTag("sidebar_about_dhanpro_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Tentang DhanPro",
                        tint = semantic.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tentang",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionEyebrow(
            text = "Tampilan",
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        ThemeModeSelectorRow(
            themeMode = themeMode,
            onSelectMode = onChangeThemeMode,
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = semantic.border)
        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = semantic.subtleSurface,
            border = BorderStroke(1.dp, semantic.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = userDisplayName.firstOrNull()?.uppercase() ?: "D",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userDisplayName.ifBlank { "Pengguna" },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isOfflineLocalMode) "Penyimpanan Lokal Offline" else userEmail.ifBlank { "Workspace Privat" },
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onSignOutOrSwitchToGoogle,
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = if (isOfflineLocalMode) Icons.AutoMirrored.Rounded.Login else Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = if (isOfflineLocalMode) "Masuk Akun Google" else "Keluar",
                        tint = if (isOfflineLocalMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Email: $DHANPRO_CONTACT_EMAIL",
            style = MaterialTheme.typography.labelSmall,
            color = semantic.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
