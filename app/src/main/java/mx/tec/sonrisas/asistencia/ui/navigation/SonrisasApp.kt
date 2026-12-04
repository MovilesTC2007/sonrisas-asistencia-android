package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import java.time.LocalDate
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.EmployeeRequestRepository
import mx.tec.sonrisas.asistencia.data.local.TokenStore
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.SonrisasBottomBar
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.MyAttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestHistoryItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestType
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestsScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.DetailStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ResponsableHomeScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.StaffScreen
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme

private const val NAV_ANIM_MS = 300 // screens Transition
private const val FADE_MS = 220 // mismo movimiento de transicion

@Composable
fun SonrisasApp(
    role: UserRole,
    modifier: Modifier = Modifier,
    startAtLogin: Boolean = true,
    startAtWelcome: Boolean = false,
    navController: NavHostController = rememberNavController(),
    // Indica al llamador (MainActivity) que el rol vino del login
    onRoleResolved: (UserRole) -> Unit = {},
) {
    val backStackEntry by navController.currentBackStackEntryAsState()

    val sessionExpired by TokenStore.sessionExpired.collectAsState()
    val showSessionExpiredToast = rememberSonrisasToast("Tu sesión expiró, inicia sesión de nuevo")
    LaunchedEffect(sessionExpired) {
        if (sessionExpired) {
            navController.goToLogin()
            showSessionExpiredToast()
            TokenStore.consumeSessionExpired()
        }
    }

    // Pestañas del rol; lastTab mantiene marcada la ultima mientras se ve una pantalla sin barra.
    val tabs = role.tabs
    val currentTab = tabs.firstOrNull { tab ->
        backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
    }
    var lastTab by rememberSaveable(role) { mutableStateOf(tabs.first()) }
    LaunchedEffect(currentTab) {
        if (currentTab != null) lastTab = currentTab
    }

    // para que no se anime al entrar la barra
    val showBottomBar = if (backStackEntry == null) !startAtLogin else currentTab != null

    Scaffold(
        modifier = modifier,
        containerColor = BgCream,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = expandVertically(tween(NAV_ANIM_MS), expandFrom = Alignment.Top) +
                    fadeIn(tween(NAV_ANIM_MS)),
                exit = shrinkVertically(tween(NAV_ANIM_MS), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(NAV_ANIM_MS)),
            ) {
                SonrisasBottomBar(
                    items = tabs,
                    selected = currentTab ?: lastTab,
                    onItemClick = { tab ->
                        val returnedToHome = tab == SonrisasTab.Inicio &&
                            navController.popBackStack(tab.route, inclusive = false, saveState = true)
                        if (!returnedToHome) navController.navigateToTab(tab)
                    },
                )
            }
        },
    ) { innerPadding ->

        SonrisasNavHost(
            navController = navController,
            role = role,
            startAtLogin = startAtLogin,
            startAtWelcome = startAtWelcome,
            onRoleResolved = onRoleResolved,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

// Grafo de acceso (sin sesion), grafo principal (con sesion) y el aviso de privacidad, que usan ambos.
@Composable
private fun SonrisasNavHost(
    navController: NavHostController,
    role: UserRole,
    startAtLogin: Boolean,
    startAtWelcome: Boolean,
    onRoleResolved: (UserRole) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = if (startAtLogin) SonrisasRoutes.ACCESS_GRAPH else SonrisasRoutes.MAIN_GRAPH,
        modifier = modifier,
        enterTransition = { fadeIn(tween(FADE_MS)) },
        exitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        accessGraph(navController = navController, startAtWelcome = startAtWelcome, onRoleResolved = onRoleResolved)
        mainGraph(navController = navController, role = role)
        privacyNoticeRoute(navController)
    }
}

// Pestañas y pantallas del grafo principal; el contenido de cada pestaña depende del rol.
private fun NavGraphBuilder.mainGraph(navController: NavHostController, role: UserRole) {
    navigation(startDestination = SonrisasTab.Inicio.route, route = SonrisasRoutes.MAIN_GRAPH) {
        composable(SonrisasTab.Inicio.route) { entry ->
            when (role) {
                UserRole.Empleado -> EmpleadoHomeDestination(
                    navController = navController,
                    entry = entry,
                    attendanceRepository = remember { AttendanceRepository() },
                )

                UserRole.Responsable -> ResponsableHomeScreen(
                    onIncidenceClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.INCIDENCE_LIST) }
                    },
                    onRequestsClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.REQUESTS_LIST) }
                    },
                    onRegisterMultipleClick = {
                        entry.ifResumed { navController.navigate(SonrisasRoutes.REGISTER_STAFF) }
                    },
                    // Para mover a alguien primero hay que elegir a la persona en Personal.
                    onMovePersonClick = { entry.ifResumed { navController.navigateToTab(SonrisasTab.Personal) } },
                    onViewTodayListClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.TODAY_LIST) }
                    },
                )
                UserRole.Direccion -> DireccionHomeDestination(navController, entry)
            }
        }

        composable(SonrisasTab.Asistencias.route) {
            MyAttendanceScreen()
        }

        composable(SonrisasTab.Personal.route) { entry ->
            StaffScreen(
                onStaffClick = { staffId ->
                    entry.ifResumed { navController.navigate(SonrisasRoutes.staffDetail(staffId)) }
                },
                // El codigo se genera al dar de alta a la persona (POST /invitations).
                onGenerateInviteCode = {
                    entry.ifResumed { navController.navigate(ManagementRoutes.NEW_STAFF) }
                },
                onAddStaff = { entry.ifResumed { navController.navigate(ManagementRoutes.NEW_STAFF) } },
            )
        }

        composable(SonrisasTab.Turnos.route) { entry ->
            AreasDestination(
                onAddAreaClick = { entry.ifResumed { navController.navigate(ManagementRoutes.NEW_AREA) } },
            )
        }

        composable(SonrisasTab.Solicitudes.route) {
            EmployeeRequestsDestination()
        }

        estanciasGraph(navController)
        reportesGraph(navController)
        direccionProfileRoutes(navController)
        nuevoResponsableRoutes(navController)
        responsableRoutes(navController)
        empleadoRoutes(navController)

        if (role != UserRole.Direccion) {
            composable(SonrisasTab.Perfil.route) {
                when (role) {
                    UserRole.Responsable -> ManagerProfileDestination(navController)
                    else -> EmployeeProfileDestination(navController)
                }
            }
        }

        pushComposable(SonrisasRoutes.REGISTER_STAFF) { entry ->
            RegisterStaffDestination(onBack = { entry.ifResumed { navController.popBackStack() } })
        }
        pushComposable(
            route = SonrisasRoutes.STAFF_DETAIL,
            arguments = listOf(navArgument(SonrisasRoutes.STAFF_ID_ARG) { type = NavType.StringType }),
        ) { entry ->
            val staffId = entry.arguments?.getString(SonrisasRoutes.STAFF_ID_ARG).orEmpty()
            DetailStaffScreen(
                staffId = staffId,
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onEdit = { entry.ifResumed { navController.navigate(ManagementRoutes.assignShift(staffId)) } },
                onTransfer = { entry.ifResumed { navController.navigate(ManagementRoutes.transferStaff(staffId)) } },
                onDeactivate = { entry.ifResumed { navController.navigate(ManagementRoutes.deactivate(staffId)) } },
                onCorrectRecord = {
                    entry.ifResumed { navController.navigate(ManagementRoutes.correctRecord(staffId)) }
                },
            )
        }
    }
}

@Composable
private fun EmployeeRequestsDestination() {
    val scope = rememberCoroutineScope()
    val showSent = rememberSonrisasToast("Solicitud enviada")
    val showError = rememberSonrisasToast("No se pudo enviar la solicitud")
    var selectedType by rememberSaveable { mutableStateOf(RequestType.Permission) }
    var reason by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(emptyList<RequestHistoryItem>()) }
    var retryKey by remember { mutableStateOf(0) }

    LaunchedEffect(retryKey) {
        EmployeeRequestRepository.myRequests().onSuccess { history = it }
    }

    RequestsScreen(
        selectedType = selectedType,
        dateText = spanishDate(LocalDate.now()),
        reason = reason,
        history = history,
        onTypeSelected = { selectedType = it },
        onReasonChange = { reason = it },
        onSendClick = {
            if (!isSending) {
                isSending = true
                scope.launch {
                    EmployeeRequestRepository.submitRequest(selectedType, reason)
                        .onSuccess {
                            reason = ""
                            showSent()
                            retryKey++
                        }
                        .onFailure { showError() }
                    isSending = false
                }
            }
        },
    )
}

// Cambio de pestaña conservando la pila de cada una:
// https://developer.android.com/guide/navigation/backstack/multi-back-stacks
// El botón "atrás" desde cualquier pestaña regresa a Inicio y desde Inicio sale de la app.
internal fun NavHostController.navigateToTab(tab: SonrisasTab) {
    navigate(tab.route) {
        popUpTo(SonrisasTab.Inicio.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

internal inline fun NavBackStackEntry.ifResumed(action: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) action()
}
internal fun NavGraphBuilder.pushComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                tween(NAV_ANIM_MS),
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(NAV_ANIM_MS),
            )
        },
        content = content,
    )
}

// Vista previa de la app con cada rol.

@Preview(name = "App · Empleado", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SonrisasAppEmpleadoPreview() {
    SonrisasAsistenciasTheme {
        SonrisasApp(role = UserRole.Empleado, startAtLogin = false)
    }
}

@Preview(name = "App · Responsable", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun SonrisasAppResponsablePreview() {
    SonrisasAsistenciasTheme {
        SonrisasApp(role = UserRole.Responsable, startAtLogin = false)
    }
}

@Preview(name = "App · Dirección", showBackground = true, widthDp = 360, heightDp = 1000)
@Composable
private fun SonrisasAppDireccionPreview() {
    SonrisasAsistenciasTheme {
        SonrisasApp(role = UserRole.Direccion, startAtLogin = false)
    }
}

@Preview(name = "App · Arranque en login", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SonrisasAppLoginPreview() {
    SonrisasAsistenciasTheme {
        SonrisasApp(role = UserRole.Empleado)
    }
}
