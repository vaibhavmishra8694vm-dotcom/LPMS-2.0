package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ModuleColorPair(
    val container: Color,
    val content: Color,
    val onAccent: Color,
)

@Immutable
data class StatusColorSet(
    val container: Color,
    val content: Color,
    val border: Color,
)

@Immutable
data class LpmsModuleColors(
    val diary: ModuleColorPair,
    val caseFiles: ModuleColorPair,
    val drafts: ModuleColorPair,
    val clients: ModuleColorPair,
    val research: ModuleColorPair,
    val caseList: ModuleColorPair,
    val homeNav: ModuleColorPair,
    val statusActive: StatusColorSet,
    val statusDisposed: StatusColorSet,
    val destructive: StatusColorSet,
    val quickAccessCardBg: Color,
    val tonalCardBg: Color,
)

val LightModuleColors = LpmsModuleColors(
    diary = ModuleColorPair(
        container = Color(0xFFFFF1D6),
        content = Color(0xFFE08A00),
        onAccent = Color(0xFFFFFFFF),
    ),
    caseFiles = ModuleColorPair(
        container = Color(0xFFD9F2EE),
        content = Color(0xFF0F9D8A),
        onAccent = Color(0xFFFFFFFF),
    ),
    drafts = ModuleColorPair(
        container = Color(0xFFDDF3E4),
        content = Color(0xFF2E9E5B),
        onAccent = Color(0xFFFFFFFF),
    ),
    clients = ModuleColorPair(
        container = Color(0xFFEBE3FA),
        content = Color(0xFF7C4DDB),
        onAccent = Color(0xFFFFFFFF),
    ),
    research = ModuleColorPair(
        container = Color(0xFFFFE3DD),
        content = Color(0xFFE5543A),
        onAccent = Color(0xFFFFFFFF),
    ),
    caseList = ModuleColorPair(
        container = Color(0xFFDDF0FC),
        content = Color(0xFF1E88C9),
        onAccent = Color(0xFFFFFFFF),
    ),
    homeNav = ModuleColorPair(
        container = Color(0xFFE8EAED),
        content = Color(0xFF1F2328),
        onAccent = Color(0xFFFFFFFF),
    ),
    statusActive = StatusColorSet(
        container = Color(0xFFE6F4EA),
        content = Color(0xFF137333),
        border = Color(0xFFCEEAD6),
    ),
    statusDisposed = StatusColorSet(
        container = Color(0xFFF1F3F4),
        content = Color(0xFF5F6368),
        border = Color(0xFFE3E6EA),
    ),
    destructive = StatusColorSet(
        container = Color(0xFFFCE8E6),
        content = Color(0xFFC5221F),
        border = Color(0xFFF6AEA9),
    ),
    quickAccessCardBg = Color(0xFFF1F3F4),
    tonalCardBg = Color(0xFFF3F5F7),
)

val DarkModuleColors = LpmsModuleColors(
    diary = ModuleColorPair(
        container = Color(0xFF3A2A0A),
        content = Color(0xFFFFB547),
        onAccent = Color(0xFF1E1400),
    ),
    caseFiles = ModuleColorPair(
        container = Color(0xFF0C2F2B),
        content = Color(0xFF4FD6C2),
        onAccent = Color(0xFF04211E),
    ),
    drafts = ModuleColorPair(
        container = Color(0xFF11301D),
        content = Color(0xFF5CD68A),
        onAccent = Color(0xFF042111),
    ),
    clients = ModuleColorPair(
        container = Color(0xFF2A1F45),
        content = Color(0xFFB79CFF),
        onAccent = Color(0xFF1C1036),
    ),
    research = ModuleColorPair(
        container = Color(0xFF3D1F1A),
        content = Color(0xFFFF8A75),
        onAccent = Color(0xFF290C07),
    ),
    caseList = ModuleColorPair(
        container = Color(0xFF12293A),
        content = Color(0xFF6CC3F5),
        onAccent = Color(0xFF041B29),
    ),
    homeNav = ModuleColorPair(
        container = Color(0xFF2E3033),
        content = Color(0xFFE8EAED),
        onAccent = Color(0xFF0F0F10),
    ),
    statusActive = StatusColorSet(
        container = Color(0xFF132E1C),
        content = Color(0xFF81C995),
        border = Color(0xFF224A2F),
    ),
    statusDisposed = StatusColorSet(
        container = Color(0xFF242426),
        content = Color(0xFF9AA0A6),
        border = Color(0xFF2E3033),
    ),
    destructive = StatusColorSet(
        container = Color(0xFF3C1B19),
        content = Color(0xFFF28B82),
        border = Color(0xFF6E2C28),
    ),
    quickAccessCardBg = Color(0xFF1B1B1D),
    tonalCardBg = Color(0xFF1B1B1D),
)

val LightMonochromeModuleColors = LightModuleColors.copy(
    diary = LightModuleColors.homeNav,
    caseFiles = LightModuleColors.homeNav,
    drafts = LightModuleColors.homeNav,
    clients = LightModuleColors.homeNav,
    research = LightModuleColors.homeNav,
    caseList = LightModuleColors.homeNav,
)

val DarkMonochromeModuleColors = DarkModuleColors.copy(
    diary = DarkModuleColors.homeNav,
    caseFiles = DarkModuleColors.homeNav,
    drafts = DarkModuleColors.homeNav,
    clients = DarkModuleColors.homeNav,
    research = DarkModuleColors.homeNav,
    caseList = DarkModuleColors.homeNav,
)

val LocalModuleColors = staticCompositionLocalOf { LightModuleColors }
