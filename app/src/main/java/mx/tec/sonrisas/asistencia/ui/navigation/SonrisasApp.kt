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
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.local.TokenStore
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.SonrisasBottomBar
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceConfirmationScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.DayRecord
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.MyAttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.dateKey
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestType
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestsScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.ShiftStatus
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.CreateAccountScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.LocationRequestScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.LoginScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.DetailStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerHomeScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.RegisterStaffScreen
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
    navController: NavHostController = rememberNavController(),
    // Indica al llamador (MainActivity) que el rol vino del login
    onRoleResolved: (UserRole) -> Unit = {},
) {
    // los siguientes comandos son para navegacion continua y actualizacion del Scaffold a tiempo real no fake yo no lo descargo porque ya lo tengo
    val backStackEntry by navController.currentBackStackEntryAsState()

    val sessionExpired by TokenStore.sessionExpired.collectAsState()
    val showSessionExpiredToast = rememberSonrisasToast("Tu sesión expiró, inicia sesión de nuevo")
    LaunchedEffect(sessionExpired) {
        if (sessionExpired) {
            navController.navigate(SonrisasRoutes.ACCESS_GRAPH) {
                popUpTo(SonrisasRoutes.MAIN_GRAPH) { inclusive = true }
            }
            showSessionExpiredToast()
            TokenStore.consumeSessionExpired()
        }
    }

    // corroboracion de rol para su pantalla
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
            // animacion de entrada al cambio de pantalla, igual y la quito para mejorarla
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
            onRoleResolved = onRoleResolved,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

// MAPA DE RUTAS: Cambiar cuando agreguemos las nuevas pantallas faltantes
@Composable
private fun SonrisasNavHost(
    navController: NavHostController,
    role: UserRole,
    startAtLogin: Boolean,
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
        accessGraph(navController = navController, role = role, onRoleResolved = onRoleResolved)
        mainGraph(navController = navController, role = role)
    }
}

private fun NavGraphBuilder.accessGraph(
    navController: NavHostController,
    role: UserRole,
    onRoleResolved: (UserRole) -> Unit,
) {
    navigation(startDestination = SonrisasRoutes.LOGIN, route = SonrisasRoutes.ACCESS_GRAPH) {
        composable(SonrisasRoutes.LOGIN) { entry ->
            val scope = rememberCoroutineScope()
            var isLoading by rememberSaveable { mutableStateOf(false) }
            var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

            LoginScreen(
                isLoading = isLoading,
                errorMessage = errorMessage,
                onLogin = onLogin@{ email, password ->
                    if (isLoading) return@onLogin
                    isLoading = true
                    errorMessage = null
                    scope.launch {
                        AuthRepository.login(email, password)
                            .onSuccess { signedInRole ->
                                isLoading = false
                                onRoleResolved(signedInRole)
                                entry.ifResumed { navController.onSignedIn(signedInRole) }
                            }
                            .onFailure { error ->
                                isLoading = false
                                errorMessage = error.message ?: "No se pudo iniciar sesión"
                            }
                    }
                },
                onInviteCode = { entry.ifResumed { navController.navigate(SonrisasRoutes.CREATE_ACCOUNT) } },
            )
        }
        pushComposable(SonrisasRoutes.CREATE_ACCOUNT) { entry ->
            CreateAccountScreen(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onActivate = { _, _, _, _ -> entry.ifResumed { navController.onSignedIn(role) } },
            )
        }
        pushComposable(SonrisasRoutes.LOCATION_PERMISSION) { entry ->
            LocationRequestScreen(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onAllowLocation = {
                    entry.ifResumed {
                        navController.enterMainGraph()
                    }
                },
            )
        }
    }
}

// REGISTRO DE LAS RUTAS ASIGNADAS POR ROL
private fun NavGraphBuilder.mainGraph(navController: NavHostController, role: UserRole) {
    navigation(startDestination = SonrisasTab.Inicio.route, route = SonrisasRoutes.MAIN_GRAPH) {
        composable(SonrisasTab.Inicio.route) { entry ->
            val scope = rememberCoroutineScope()
            val attendanceRepository = remember { AttendanceRepository() }
            var clockingIn by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { attendanceRepository.syncPending() }
            val showNoConnectionToast =
                rememberSonrisasToast("Sin conexión: tu entrada quedó guardada y se enviará al reconectar")
            val showClockInRejectedToast =
                rememberSonrisasToast("No se pudo registrar tu entrada (¿ya la registraste hoy?)")
            when (role) {
                UserRole.Empleado -> AttendanceScreen(
                    userName = MockData.EMPLOYEE_NAME,
                    shiftSchedule = MockData.SHIFT_SCHEDULE,
                    shiftRole = MockData.SHIFT_ROLE,
                    shiftStatus = ShiftStatus.NotClockedIn,
                    recentRecords = MockData.recentRecords,
                    isOnline = MockData.IS_ONLINE,
                    pendingRecordsCount = MockData.PENDING_RECORDS,
                    onClockActionClick = {
                        if (!clockingIn) {
                            clockingIn = true
                            scope.launch {
                                val result = attendanceRepository.clockIn()
                                clockingIn = false
                                when (result.syncState) {
                                    SyncState.Synced -> entry.ifResumed {
                                        navController.navigate(SonrisasRoutes.ATTENDANCE_CONFIRMATION)
                                    }
                                    SyncState.Pending -> showNoConnectionToast()
                                    SyncState.Failed -> showClockInRejectedToast()
                                }
                            }
                        }
                    },
                )

                UserRole.Responsable -> ManagerHomeScreen(
                    managerName = MockData.MANAGER_NAME,
                    presentCount = MockData.PRESENT_COUNT,
                    delayedCount = MockData.DELAYED_COUNT,
                    absentCount = MockData.ABSENT_COUNT,
                    coverage = MockData.areaCoverage,
                    pendingRequestsCount = MockData.PENDING_REQUESTS,
                    onIncidenceClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.INCIDENCE_LIST) }
                    },
                    onRequestsClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.REQUESTS_LIST) }
                    },
                    onRegisterMultipleClick = {
                        entry.ifResumed { navController.navigate(SonrisasRoutes.REGISTER_STAFF) }
                    },
                    onMovePersonClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.ASSIGN_SHIFT) }
                    },
                    onViewTodayListClick = {
                        entry.ifResumed { navController.navigate(ManagementRoutes.TODAY_LIST) }
                    },
                )
                UserRole.Direccion -> DireccionHomeDestination(navController, entry)
            }
        }

        composable(SonrisasTab.Asistencias.route) {
            val repository = remember { AttendanceRepository() }
            var myRecords by remember { mutableStateOf<Map<Int, DayRecord>?>(null) }
            LaunchedEffect(Unit) {
                val list = repository.getMyAttendanceRecords()
                if (list.isNotEmpty()) {
                    val mapped = list.mapNotNull { item ->
                        val parts = item.attendanceDate.split("-")
                        if (parts.size == 3) {
                            val year = parts[0].toIntOrNull()
                            val month = parts[1].toIntOrNull()
                            val day = parts[2].toIntOrNull()
                            if (year != null && month != null && day != null) {
                                val key = dateKey(year, month, day)
                                val status = when (item.status) {
                                    AttendanceApiStatus.Late -> AttendanceStatus.MinorDelay
                                    AttendanceApiStatus.Absent -> AttendanceStatus.Absent
                                    else -> AttendanceStatus.OnTime
                                }
                                val checkInTime = item.checkIn?.takeLast(8)?.take(5) ?: "7:55"
                                key to DayRecord(status, "Entrada $checkInTime")
                            } else null
                        } else null
                    }.toMap()
                    myRecords = mapped
                }
            }
            MyAttendanceScreen(records = myRecords)
        }

        composable(SonrisasTab.Personal.route) { entry ->
            StaffScreen(
                onStaffClick = { staffId ->
                    entry.ifResumed { navController.navigate(SonrisasRoutes.staffDetail(staffId)) }
                },
                onGenerateInviteCode = {
                    entry.ifResumed { navController.navigate(ManagementRoutes.INVITE_CODE) }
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

        if (role != UserRole.Direccion) {
            composable(SonrisasTab.Perfil.route) {
                when (role) {
                    UserRole.Responsable -> ManagerProfileDestination(navController)
                    else -> EmployeeProfileDestination(navController)
                }
            }
        }

        pushComposable(SonrisasRoutes.ATTENDANCE_CONFIRMATION) { entry ->
            AttendanceConfirmationScreen(
                onBackToHome = {
                    entry.ifResumed {
                        navController.popBackStack(SonrisasTab.Inicio.route, inclusive = false)
                    }
                },
            )
        }

        pushComposable(SonrisasRoutes.REGISTER_STAFF) { entry ->
            RegisterStaffScreen(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                // PARA Mockup
                onRegisterEntry = { _ -> entry.ifResumed { navController.popBackStack() } },
            )
        }
        pushComposable(
            route = SonrisasRoutes.STAFF_DETAIL,
            arguments = listOf(navArgument(SonrisasRoutes.STAFF_ID_ARG) { type = NavType.IntType }),
        ) { entry ->
            DetailStaffScreen(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onEdit = { entry.ifResumed { navController.navigate(ManagementRoutes.ASSIGN_SHIFT) } },
                onTransfer = { entry.ifResumed { navController.navigate(ManagementRoutes.TRANSFER_STAFF) } },
                onDeactivate = { entry.ifResumed { navController.navigate(ManagementRoutes.DEACTIVATE) } },
                onCorrectRecord = { entry.ifResumed { navController.navigate(ManagementRoutes.CORRECT_RECORD) } },
            )
        }
    }
}

@Composable
private fun EmployeeRequestsDestination() {
    var selectedType by rememberSaveable { mutableStateOf(RequestType.Permission) }
    var reason by rememberSaveable { mutableStateOf("") }

    RequestsScreen(
        selectedType = selectedType,
        dateText = MockData.REQUEST_DATE,
        reason = reason,
        history = MockData.requestHistory,
        onTypeSelected = { selectedType = it },
        onReasonChange = { reason = it },
        // Mockup
        onSendClick = { reason = "" },
    )
}

// SECCION DE MANEJO DE PESTAÑAS
// OBTENIDO DE: https://developer.android.com/guide/navigation/backstack/multi-back-stacks?hl=es-419
// El botón "atrás" desde cualquier pestaña regresa a Inicio y desde Inicio sale de la app.
internal fun NavHostController.navigateToTab(tab: SonrisasTab) {
    navigate(tab.route) {
        popUpTo(SonrisasTab.Inicio.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.onSignedIn(role: UserRole) {
    when (role) {
        UserRole.Empleado -> navigate(SonrisasRoutes.LOCATION_PERMISSION)
        UserRole.Responsable, UserRole.Direccion -> enterMainGraph()
    }
}

private fun NavHostController.enterMainGraph() {
    navigate(SonrisasRoutes.MAIN_GRAPH) {
        popUpTo(SonrisasRoutes.ACCESS_GRAPH) { inclusive = true }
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

// CASOS DE ROLES DE CANELA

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
