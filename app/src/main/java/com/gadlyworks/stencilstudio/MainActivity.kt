package com.gadlyworks.stencilstudio

import androidx.compose.material3.ExperimentalMaterial3Api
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

private val Background = Color(0xFF101114)
private val SurfaceDark = Color(0xFF1B1D22)
private val Accent = Color(0xFFB68CFF)
private val SecondaryText = Color(0xFF9B9DA6)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            StencilStudioApp()
        }
    }
}

data class AppPage(
    val title: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StencilStudioApp() {

    var currentPage by remember {
        mutableStateOf("Home")
    }

    val pages = listOf(
        AppPage("Home", Icons.Default.Home),
        AppPage("Studio", Icons.Default.Edit),
        AppPage("Print", Icons.Default.Print),
        AppPage("Projects", Icons.Default.Folder),
        AppPage("More", Icons.Default.GridView)
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            secondary = Color(0xFF8C78C7),
            background = Background,
            surface = SurfaceDark,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {

        Scaffold(
            containerColor = Background,

            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                "STENCIL STUDIO",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )

                            Text(
                                "PRO TATTOO WORKSPACE",
                                fontSize = 9.sp,
                                color = SecondaryText,
                                letterSpacing = 2.sp
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Background,
                        titleContentColor = Color.White
                    )
                )
            },

            bottomBar = {
                NavigationBar(
                    containerColor = SurfaceDark,
                    contentColor = Color.White
                ) {
                    pages.forEach { page ->

                        NavigationBarItem(
                            selected = currentPage == page.title,
                            onClick = {
                                currentPage = page.title
                            },
                            icon = {
                                Icon(
                                    page.icon,
                                    contentDescription = page.title
                                )
                            },
                            label = {
                                Text(page.title)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                indicatorColor = Color(0xFF34303F),
                                unselectedIconColor = SecondaryText,
                                unselectedTextColor = SecondaryText
                            )
                        )
                    }
                }
            }
        ) { padding ->

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Background)
                    .padding(padding)
            ) {

                when (currentPage) {

                    "Home" -> HomePage(
                        onNavigate = { currentPage = it }
                    )

                    "Studio" -> FeaturePage(
                        "Studio / Editor",
                        "Image editing and tattoo stencil processing"
                    )

                    "Print" -> FeaturePage(
                        "Print Workspace",
                        "Prepare and manage stencil print jobs"
                    )

                    "Projects" -> FeaturePage(
                        "My Projects",
                        "Your saved tattoo designs and stencil projects"
                    )

                    "More" -> MorePage(
                        onNavigate = { currentPage = it }
                    )

                    "Bluetooth" -> FeaturePage(
                        "Bluetooth Devices",
                        "Printer discovery and connection management"
                    )

                    "Settings" -> FeaturePage(
                        "Settings",
                        "Application, editor and printer preferences"
                    )

                    "Tools" -> FeaturePage(
                        "More Tools",
                        "Additional stencil production tools"
                    )
                }
            }
        }
    }
}

@Composable
fun HomePage(
    onNavigate: (String) -> Unit
) {

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {

        item {
            Text(
                "Welcome to your studio.",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Create, process and print tattoo stencils.",
                color = SecondaryText,
                fontSize = 13.sp
            )
        }

        item {
            StudioCard(
                title = "NEW STENCIL",
                description = "Start a new tattoo stencil project",
                icon = Icons.Default.Add,
                onClick = { onNavigate("Studio") }
            )
        }

        item {
            Text(
                "QUICK ACCESS",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                QuickCard(
                    "Studio",
                    Icons.Default.Edit,
                    Modifier.weight(1f)
                ) {
                    onNavigate("Studio")
                }

                QuickCard(
                    "Print",
                    Icons.Default.Print,
                    Modifier.weight(1f)
                ) {
                    onNavigate("Print")
                }

                QuickCard(
                    "Projects",
                    Icons.Default.Folder,
                    Modifier.weight(1f)
                ) {
                    onNavigate("Projects")
                }
            }
        }

        item {
            Text(
                "PRINTER STATUS",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onNavigate("Bluetooth")
                    }
            ) {

                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        Icons.Default.Bluetooth,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(30.dp)
                    )

                    Spacer(Modifier.width(14.dp))

                    Column {
                        Text(
                            "KEXIAONUO TY01B",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Not connected",
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    Text(
                        "CONNECT",
                        color = Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Text(
                "RECENT PROJECTS",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp)
                ) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = null,
                        tint = SecondaryText,
                        modifier = Modifier.size(35.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Text("No projects yet")

                    Text(
                        "Your saved designs will appear here.",
                        color = SecondaryText,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun StudioCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {

    Surface(
        color = Color(0xFF292333),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {

        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(
                icon,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(35.dp)
            )

            Spacer(Modifier.width(15.dp))

            Column {
                Text(
                    title,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    description,
                    color = SecondaryText,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun QuickCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clickable {
            onClick()
        }
    ) {

        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Icon(
                icon,
                contentDescription = title,
                tint = Accent,
                modifier = Modifier.size(25.dp)
            )

            Spacer(Modifier.height(8.dp))

            Text(
                title,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun MorePage(
    onNavigate: (String) -> Unit
) {

    LazyColumn(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        item {
            Text(
                "MORE FEATURES",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            FeatureCard(
                "Bluetooth Devices",
                "Manage your stencil printer",
                Icons.Default.Bluetooth
            ) {
                onNavigate("Bluetooth")
            }
        }

        item {
            FeatureCard(
                "Settings",
                "Customize your application",
                Icons.Default.Settings
            ) {
                onNavigate("Settings")
            }
        }

        item {
            FeatureCard(
                "More Tools",
                "Image and stencil utilities",
                Icons.Default.Build
            ) {
                onNavigate("Tools")
            }
        }
    }
}

@Composable
fun FeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {

        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(
                icon,
                contentDescription = null,
                tint = Accent
            )

            Spacer(Modifier.width(15.dp))

            Column {
                Text(
                    title,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    description,
                    color = SecondaryText,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = SecondaryText
            )
        }
    }
}

@Composable
fun FeaturePage(
    title: String,
    description: String
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Icon(
            Icons.Default.Construction,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.size(55.dp)
        )

        Spacer(Modifier.height(18.dp))

        Text(
            title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            description,
            color = SecondaryText
        )

        Spacer(Modifier.height(15.dp))

        Text(
            "Development stage: Foundation",
            color = Accent,
            fontSize = 12.sp
        )
    }
}
