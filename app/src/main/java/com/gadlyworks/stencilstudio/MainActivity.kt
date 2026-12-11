
package com.gadlyworks.stencilstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StudioBackground = Color(0xFF101114)
private val StudioSurface = Color(0xFF1B1D22)
private val StudioSurface2 = Color(0xFF252730)
private val StudioAccent = Color(0xFFB68CFF)
private val StudioTextMuted = Color(0xFF999BA5)
private val StudioBorder = Color(0xFF30323A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StencilStudioApp()
        }
    }
}

private enum class StudioPage {
    HOME, STUDIO, PRINT, PROJECTS, MORE,
    BLUETOOTH, SETTINGS, TOOLS
}

private data class NavigationItem(
    val page: StudioPage,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StencilStudioApp() {
    var currentPage by remember {
        mutableStateOf(StudioPage.HOME)
    }

    val bottomItems = listOf(
        NavigationItem(StudioPage.HOME, "Home", Icons.Default.Home),
        NavigationItem(StudioPage.STUDIO, "Studio", Icons.Default.Edit),
        NavigationItem(StudioPage.PRINT, "Print", Icons.Default.Print),
        NavigationItem(StudioPage.PROJECTS, "Projects", Icons.Default.Folder),
        NavigationItem(StudioPage.MORE, "More", Icons.Default.GridView)
    )

    val pageTitle = when (currentPage) {
        StudioPage.HOME -> "STENCIL STUDIO"
        StudioPage.STUDIO -> "STUDIO"
        StudioPage.PRINT -> "PRINT WORKSPACE"
        StudioPage.PROJECTS -> "MY PROJECTS"
        StudioPage.MORE -> "MORE"
        StudioPage.BLUETOOTH -> "PRINTER CONNECTION"
        StudioPage.SETTINGS -> "SETTINGS"
        StudioPage.TOOLS -> "TOOLS"
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = StudioAccent,
            secondary = Color(0xFF9472C8),
            background = StudioBackground,
            surface = StudioSurface,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = StudioBackground,

            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                pageTitle,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )

                            Text(
                                "GADLY WORKS",
                                fontSize = 9.sp,
                                color = StudioTextMuted,
                                letterSpacing = 2.sp
                            )
                        }
                    },

                    navigationIcon = {
                        if (currentPage !in listOf(
                                StudioPage.HOME,
                                StudioPage.STUDIO,
                                StudioPage.PRINT,
                                StudioPage.PROJECTS,
                                StudioPage.MORE
                            )
                        ) {
                            IconButton(
                                onClick = {
                                    currentPage = StudioPage.MORE
                                }
                            ) {
                                Icon(
                                    Icons.Default.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },

                    actions = {
                        IconButton(
                            onClick = {
                                currentPage = StudioPage.SETTINGS
                            }
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = StudioTextMuted
                            )
                        }
                    },

                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioBackground,
                        titleContentColor = Color.White
                    )
                )
            },

            bottomBar = {
                NavigationBar(
                    containerColor = StudioSurface,
                    contentColor = Color.White
                ) {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentPage == item.page,

                            onClick = {
                                currentPage = item.page
                            },

                            icon = {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label
                                )
                            },

                            label = {
                                Text(
                                    item.label,
                                    fontSize = 10.sp
                                )
                            },

                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StudioAccent,
                                selectedTextColor = StudioAccent,
                                indicatorColor = Color(0xFF393044),
                                unselectedIconColor = StudioTextMuted,
                                unselectedTextColor = StudioTextMuted
                            )
                        )
                    }
                }
            }
        ) { padding ->

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioBackground)
                    .padding(padding)
            ) {

                when (currentPage) {

                    StudioPage.HOME -> HomeScreen(
                        onNavigate = {
                            currentPage = it
                        }
                    )

                    StudioPage.STUDIO -> ImageEditorScreen()

                    StudioPage.PRINT -> WorkspaceScreen(
                        title = "Print Workspace",
                        subtitle = "Prepare your stencil before printing.",
                        icon = Icons.Default.Print,
                        features = listOf(
                            "Print preview",
                            "Paper size and orientation",
                            "Darkness and density controls",
                            "Print queue",
                            "Large tattoo page tiling"
                        )
                    )

                    StudioPage.PROJECTS -> WorkspaceScreen(
                        title = "Your Projects",
                        subtitle = "Your saved stencil projects will appear here.",
                        icon = Icons.Default.FolderOpen,
                        features = listOf(
                            "Saved designs",
                            "Recent projects",
                            "Project search",
                            "Print history"
                        )
                    )

                    StudioPage.MORE -> MoreScreen(
                        onNavigate = {
                            currentPage = it
                        }
                    )

                    StudioPage.BLUETOOTH -> BluetoothScreen()

                    StudioPage.SETTINGS -> WorkspaceScreen(
                        title = "Application Settings",
                        subtitle = "Manage your application preferences.",
                        icon = Icons.Default.Settings,
                        features = listOf(
                            "General preferences",
                            "Editor preferences",
                            "Printer preferences",
                            "AI model management",
                            "About Stencil Studio"
                        )
                    )

                    StudioPage.TOOLS -> WorkspaceScreen(
                        title = "Stencil Tools",
                        subtitle = "Additional tools for tattoo preparation.",
                        icon = Icons.Default.Build,
                        features = listOf(
                            "Background remover",
                            "Image upscaler",
                            "Tattoo size calculator",
                            "DPI calculator",
                            "Stencil preview",
                            "Batch processing"
                        )
                    )
                }
            }
        }
    }
}
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioBackground)
                    .padding(padding)
            ) {
                when (currentPage) {

                    
                    StudioPage.HOME -> HomeScreen(
                    onNavigate = { currentPage = it }
    )

                    StudioPage.STUDIO -> ImageEditorScreen()

    StudioPage.PRINT -> WorkspaceScreen(
        title = "Print Workspace",
        subtitle = "Prepare your stencil before printing.",
        icon = Icons.Default.Print,
        features = listOf(
            "Print preview",
            "Paper size and orientation",
            "Darkness and density controls",
            "Print queue",
            "Large tattoo page tiling"
        )
    )

    StudioPage.PROJECTS -> WorkspaceScreen(
        title = "Your Projects",
        subtitle = "Your saved stencil projects will appear here.",
        icon = Icons.Default.FolderOpen,
        features = listOf(
            "Saved designs",
            "Recent projects",
            "Project search",
            "Print history"
        )
    )

    StudioPage.MORE -> MoreScreen(
        onNavigate = { currentPage = it }
    )

    StudioPage.BLUETOOTH -> BluetoothScreen()

    StudioPage.SETTINGS -> WorkspaceScreen(
        title = "Application Settings",
        subtitle = "Manage your application preferences.",
        icon = Icons.Default.Settings,
        features = listOf(
            "General preferences",
            "Editor preferences",
            "Printer preferences",
            "AI model management",
            "About Stencil Studio"
        )
    )

    StudioPage.TOOLS -> WorkspaceScreen(
        title = "Stencil Tools",
        subtitle = "Additional tools for tattoo preparation.",
        icon = Icons.Default.Build,
        features = listOf(
            "Background remover",
            "Image upscaler",
            "Tattoo size calculator",
            "DPI calculator",
            "Stencil preview",
            "Batch processing"
        )
    )
                }
                    )

                    StudioPage.STUDIO -> ImageEditorScreen()
                    )

                    StudioPage.PRINT -> WorkspaceScreen(
                        title = "Print Workspace",
                        subtitle = "Prepare your stencil before printing.",
                        icon = Icons.Default.Print,
                        features = listOf(
                            "Print preview",
                            "Paper size and orientation",
                            "Darkness and density controls",
                            "Print queue",
                            "Large tattoo page tiling"
                        )
                    )

                    StudioPage.PROJECTS -> WorkspaceScreen(
                        title = "Your Projects",
                        subtitle = "Your saved stencil projects will appear here.",
                        icon = Icons.Default.FolderOpen,
                        features = listOf(
                            "Saved designs",
                            "Recent projects",
                            "Project search",
                            "Print history"
                        )
                    )

                    StudioPage.MORE -> MoreScreen(
                        onNavigate = { currentPage = it }
                    )

                    StudioPage.BLUETOOTH -> BluetoothScreen()

                    StudioPage.SETTINGS -> WorkspaceScreen(
                        title = "Application Settings",
                        subtitle = "Manage your application preferences.",
                        icon = Icons.Default.Settings,
                        features = listOf(
                            "General preferences",
                            "Editor preferences",
                            "Printer preferences",
                            "AI model management",
                            "About Stencil Studio"
                        )
                    )

                    StudioPage.TOOLS -> WorkspaceScreen(
                        title = "Stencil Tools",
                        subtitle = "Additional tools for tattoo preparation.",
                        icon = Icons.Default.Build,
                        features = listOf(
                            "Background remover",
                            "Image upscaler",
                            "Tattoo size calculator",
                            "DPI calculator",
                            "Stencil preview",
                            "Batch processing"
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    onNavigate: (StudioPage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 18.dp,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Your creative workspace.",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Turn tattoo artwork into print-ready stencils.",
                    color = StudioTextMuted,
                    fontSize = 13.sp
                )
            }
        }

        item {
            Surface(
                color = Color(0xFF292333),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onNavigate(StudioPage.STUDIO)
                    }
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF403450),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = StudioAccent,
                                modifier = Modifier.padding(11.dp)
                                    .size(26.dp)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column {
                            Text(
                                "CREATE NEW STENCIL",
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                "Start a new tattoo project",
                                color = StudioTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onNavigate(StudioPage.STUDIO)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioAccent,
                            contentColor = Color(0xFF17131F)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Open Studio",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            SectionHeading("QUICK ACCESS")

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickAccessCard(
                    "Editor",
                    Icons.Default.Edit,
                    Modifier.weight(1f)
                ) {
                    onNavigate(StudioPage.STUDIO)
                }

                QuickAccessCard(
                    "Print",
                    Icons.Default.Print,
                    Modifier.weight(1f)
                ) {
                    onNavigate(StudioPage.PRINT)
                }

                QuickAccessCard(
                    "Projects",
                    Icons.Default.Folder,
                    Modifier.weight(1f)
                ) {
                    onNavigate(StudioPage.PROJECTS)
                }
            }
        }

        item {
            SectionHeading("PRINTER STATUS")

            Spacer(Modifier.height(10.dp))

            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    StudioBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onNavigate(StudioPage.BLUETOOTH)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Bluetooth,
                        contentDescription = null,
                        tint = StudioAccent,
                        modifier = Modifier.size(30.dp)
                    )

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "KEXIAONUO TY01B",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Not connected",
                            color = StudioTextMuted,
                            fontSize = 12.sp
                        )
                    }

                    Text(
                        "MANAGE",
                        color = StudioAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            SectionHeading("RECENT PROJECTS")

            Spacer(Modifier.height(10.dp))

            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    StudioBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = null,
                        tint = StudioTextMuted,
                        modifier = Modifier.size(35.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "No projects yet",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Create your first stencil to get started.",
                        color = StudioTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "STENCIL STUDIO",
                    color = StudioTextMuted,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp
                )
                Text(
                    "VERSION 1.0.0",
                    color = StudioTextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        title,
        color = StudioTextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun QuickAccessCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(15.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            StudioBorder
        ),
        modifier = modifier.clickable {
            onClick()
        }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 17.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = StudioAccent,
                modifier = Modifier.size(25.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MoreScreen(
    onNavigate: (StudioPage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Workspace tools",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Manage your printer and application.",
                color = StudioTextMuted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            MenuFeatureCard(
                "Bluetooth Devices",
                "Connect and manage your printer",
                Icons.Default.Bluetooth
            ) {
                onNavigate(StudioPage.BLUETOOTH)
            }
        }

        item {
            MenuFeatureCard(
                "More Tools",
                "Image utilities and stencil calculators",
                Icons.Default.Build
            ) {
                onNavigate(StudioPage.TOOLS)
            }
        }

        item {
            MenuFeatureCard(
                "Settings",
                "Application, editor and printer settings",
                Icons.Default.Settings
            ) {
                onNavigate(StudioPage.SETTINGS)
            }
        }
    }
}

@Composable
private fun BluetoothScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Bluetooth,
                    contentDescription = null,
                    tint = StudioAccent,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "KEXIAONUO TY01B",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "Connection not established",
                    color = StudioTextMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Bluetooth connection will be implemented in the printer integration stage.",
                    color = StudioTextMuted,
                    fontSize = 13.sp
                )
            }
        }

        Text(
            "DEVICE MANAGEMENT",
            color = StudioTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        MenuFeatureCard(
            "Printer protocol",
            "Transport and printing protocol verification",
            Icons.Default.Settings
        ) {}
    }
}

@Composable
private fun MenuFeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(15.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            StudioBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = StudioAccent,
                modifier = Modifier.size(26.dp)
            )

            Spacer(Modifier.width(15.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    description,
                    color = StudioTextMuted,
                    fontSize = 12.sp
                )
            }

            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = StudioTextMuted
            )
        }
    }
}

@Composable
private fun WorkspaceScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    features: List<String>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = Color(0xFF292333),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = StudioAccent,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        title,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        subtitle,
                        color = StudioTextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            SectionHeading("WORKSPACE MODULES")
        }

        items(features.size) { index ->
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(13.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    StudioBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CheckCircleOutline,
                        contentDescription = null,
                        tint = StudioAccent
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        features[index],
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            Text(
                "These modules will be connected to their working features in upcoming development stages.",
                color = StudioTextMuted,
                fontSize = 12.sp
            )
        }
    }
}
