package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeEventDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeHistoryScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeKind
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.DireccionProfileScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaFilter
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciasListScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ExportContent
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.HistoryPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ManagementDashboardScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.NewResponsableScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportFormat
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportType
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportsScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportsView
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatisticsContent
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.filterChanges
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.filterEstancias
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.InviteCodeScreen
import mx.tec.sonrisas.asistencia.data.DireccionRepository
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.ui.components.LoadStateContent
import mx.tec.sonrisas.asistencia.ui.components.rememberLoad

// Panel
@Composable
internal fun DireccionHomeDestination(
    navController: NavHostController,
    entry: NavBackStackEntry,
) {
    // El nombre sale del perfil guardado al iniciar sesión: no hace falta otra llamada.
    var directorName by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        UserPreferencesRepository.currentUser()?.let { directorName = "${it.name} ${it.lastname}" }
    }
    val load = rememberLoad { DireccionRepository.overview() }

    LoadStateContent(load) { data ->
        ManagementDashboardScreen(
            directorName = directorName,
            dateLabel = todayLabel(),
            updatedLabel = remember(data) { updatedLabel() },
            isRefreshing = load.isRefreshing,
            onRefresh = load.reload,
            totalStaff = data.totalStaff,
            presentToday = data.presentToday,
            hiresThisMonth = data.hiresMonth,
            departuresThisMonth = data.departuresMonth,
            monthName = currentMonthName(),
            alertCount = data.alertCount,
            worstCoverage = remember(data) { data.worstCoverage.map { it.toListItem() } },
            totalEstancias = data.totalDaycares,
            weeklyAbsenteeism = remember(data) { data.weeklyAbsenteeism.map { it.toModel() } },
            onAlertClick = {
                entry.ifResumed {
                    navController.navigate(SonrisasRoutes.estanciasList(EstanciaFilter.WithAlert.name))
                }
            },
            onEstanciaClick = { id ->
                entry.ifResumed { navController.navigate(SonrisasRoutes.estanciaDetail(id)) }
            },
            onViewAllClick = {
                entry.ifResumed { navController.navigate(SonrisasRoutes.estanciasList()) }
            },
            onNewResponsableClick = {
                entry.ifResumed { navController.navigate(SonrisasRoutes.NEW_RESPONSABLE) }
            },
        )
    }
}

// Estancias

// Pestaña Estancias de Dirección: la ruta del grafo ES la ruta de la pestaña,
// para que la barra inferior siga marcada en lista, detalle y persona.
internal fun NavGraphBuilder.estanciasGraph(navController: NavHostController) {
    navigation(
        startDestination = SonrisasRoutes.ESTANCIAS_LIST,
        route = SonrisasTab.Estancias.route,
    ) {
        composable(
            route = SonrisasRoutes.ESTANCIAS_LIST,
            arguments = listOf(
                navArgument(SonrisasRoutes.ESTANCIAS_FILTER_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val filterName = entry.arguments?.getString(SonrisasRoutes.ESTANCIAS_FILTER_ARG)
            EstanciasListDestination(
                initialFilter = EstanciaFilter.entries.firstOrNull { it.name == filterName } ?: EstanciaFilter.All,
                onEstanciaClick = { id ->
                    entry.ifResumed { navController.navigate(SonrisasRoutes.estanciaDetail(id)) }
                },
            )
        }

        pushComposable(
            route = SonrisasRoutes.ESTANCIA_DETAIL,
            arguments = listOf(navArgument(SonrisasRoutes.ESTANCIA_ID_ARG) { type = NavType.StringType }),
        ) { entry ->
            val estanciaId = entry.arguments?.getString(SonrisasRoutes.ESTANCIA_ID_ARG).orEmpty()
            val load = rememberLoad(estanciaId) { DireccionRepository.daycareSummary(estanciaId) }

            LoadStateContent(load) { summary ->
                val estancia = remember(summary) { summary.toDetail() }
                EstanciaDetailScreen(
                    estancia = estancia,
                    onBack = { entry.ifResumed { navController.popBackStack() } },
                    onPersonClick = { personId ->
                        entry.ifResumed { navController.navigate(SonrisasRoutes.personDetail(personId)) }
                    },
                    onViewReportsClick = {
                        entry.ifResumed {
                            navController.navigate(
                                SonrisasRoutes.reports(view = ReportsView.Export.name, estanciaId = estancia.id),
                            )
                        }
                    },
                    onViewHistoryClick = {
                        entry.ifResumed { navController.navigate(SonrisasRoutes.historyList(estancia.id)) }
                    },
                )
            }
        }

        pushComposable(
            route = SonrisasRoutes.PERSON_DETAIL,
            arguments = listOf(navArgument(SonrisasRoutes.PERSON_ID_ARG) { type = NavType.StringType }),
        ) { entry ->
            val personId = entry.arguments?.getString(SonrisasRoutes.PERSON_ID_ARG).orEmpty()
            val load = rememberLoad(personId) { DireccionRepository.userSummary(personId) }

            LoadStateContent(load) { summary ->
                val person = remember(summary) { summary.toDetail() }
                PersonDetailScreen(
                    person = person,
                    onBack = { entry.ifResumed { navController.popBackStack() } },
                )
            }
        }
        pushComposable(
            route = SonrisasRoutes.HISTORY_LIST,
            arguments = listOf(
                navArgument(SonrisasRoutes.HISTORY_ESTANCIA_ARG) {
                    type = NavType.StringType
                    defaultValue = SonrisasRoutes.NO_ESTANCIA
                },
            ),
        ) { entry ->
            val estanciaId = entry.arguments?.getString(SonrisasRoutes.HISTORY_ESTANCIA_ARG)
                ?: SonrisasRoutes.NO_ESTANCIA
            HistoryDestination(
                initialEstanciaId = estanciaId,
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onEventClick = { id ->
                    entry.ifResumed { navController.navigate(SonrisasRoutes.historyEvent(id)) }
                },
                onReportsClick = {
                    entry.ifResumed {
                        navController.navigate(
                            SonrisasRoutes.reports(view = ReportsView.Export.name, estanciaId = estanciaId),
                        )
                    }
                },
            )
        }

        pushComposable(
            route = SonrisasRoutes.HISTORY_EVENT,
            arguments = listOf(navArgument(SonrisasRoutes.HISTORY_EVENT_ID_ARG) { type = NavType.IntType }),
        ) { entry ->
            val event = entry.arguments
                ?.getInt(SonrisasRoutes.HISTORY_EVENT_ID_ARG)
                ?.let { MockData.changeEvent(it) }

            if (event == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                ChangeEventDetailScreen(
                    event = event,
                    onBack = { entry.ifResumed { navController.popBackStack() } },
                )
            }
        }
    }
}

@Composable
private fun EstanciasListDestination(
    initialFilter: EstanciaFilter,
    onEstanciaClick: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
    val load = rememberLoad { DireccionRepository.daycares() }

    LoadStateContent(load) { data ->
        val items = remember(data) { data.items.map { it.toListItem() } }
        EstanciasListScreen(
            estancias = filterEstancias(items, query, filter),
            query = query,
            onQueryChange = { query = it },
            selectedFilter = filter,
            onFilterChange = { filter = it },
            onEstanciaClick = onEstanciaClick,
        )
    }
}

// Reportes

// Pestaña Reportes de Dirección: igual que Estancias, la ruta del grafo es la de la de la pestaña.
internal fun NavGraphBuilder.reportesGraph(navController: NavHostController) {
    navigation(
        startDestination = SonrisasRoutes.REPORTS_HOME,
        route = SonrisasTab.Reportes.route,
    ) {
        composable(
            route = SonrisasRoutes.REPORTS_HOME,
            arguments = listOf(
                navArgument(SonrisasRoutes.REPORTS_VIEW_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SonrisasRoutes.REPORTS_ESTANCIA_ARG) {
                    type = NavType.StringType
                    defaultValue = SonrisasRoutes.NO_ESTANCIA
                },
            ),
        ) { entry ->
            val viewName = entry.arguments?.getString(SonrisasRoutes.REPORTS_VIEW_ARG)
            ReportsDestination(
                initialView = ReportsView.entries.firstOrNull { it.name == viewName } ?: ReportsView.Statistics,
                initialEstanciaId = entry.arguments?.getString(SonrisasRoutes.REPORTS_ESTANCIA_ARG)
                    ?: SonrisasRoutes.NO_ESTANCIA,
                onEstanciaClick = { id ->
                    entry.ifResumed { navController.navigate(SonrisasRoutes.estanciaDetail(id)) }
                },
            )
        }
    }
}

@Composable
private fun ReportsDestination(
    initialView: ReportsView,
    initialEstanciaId: String,
    onEstanciaClick: (String) -> Unit,
) {
    var view by rememberSaveable { mutableStateOf(initialView) }
    var statsPeriod by rememberSaveable { mutableStateOf(StatsPeriod.Today) }
    var reportType by rememberSaveable { mutableStateOf(ReportType.Turnover) }
    var estancia by rememberSaveable { mutableStateOf(MockData.exportEstanciaLabel(initialEstanciaId)) }
    var exportPeriod by rememberSaveable { mutableStateOf(ReportPeriod.Month) }
    var format by rememberSaveable { mutableStateOf(ReportFormat.Pdf) }

    ReportsScreen(
        view = view,
        onViewChange = { view = it },
        offlineSince = MockData.offlineSince,
    ) {
        when (view) {
            ReportsView.Statistics -> {
                val load = rememberLoad(statsPeriod) { DireccionRepository.statistics(statsPeriod.apiValue()) }
                LoadStateContent(load, embedded = true) { data ->
                    StatisticsContent(
                        period = statsPeriod,
                        onPeriodChange = { statsPeriod = it },
                        stats = remember(data) { data.toSummary() },
                        trend = remember(data) { data.weeklyAbsenteeism.map { it.toModel() } },
                        ranking = remember(data) { data.ranking.map { it.toListItem() } },
                        alerts = remember(data) { data.alerts.map { it.toModel() } },
                        onEstanciaClick = onEstanciaClick,
                    )
                }
            }

            ReportsView.Export -> ExportContent(
                reportType = reportType,
                onReportTypeChange = { reportType = it },
                estancia = estancia,
                estanciaOptions = MockData.exportEstanciaOptions,
                onEstanciaChange = { estancia = it },
                period = exportPeriod,
                onPeriodChange = { exportPeriod = it },
                format = format,
                onFormatChange = { format = it },
                canDownload = MockData.offlineSince == null,
                hasError = false,
                // La descarga real llega con el backend.
                onDownloadClick = {},
            )
        }
    }
}

@Composable
private fun HistoryDestination(
    initialEstanciaId: String,
    onBack: () -> Unit,
    onEventClick: (Int) -> Unit,
    onReportsClick: () -> Unit,
) {
    var estancia by rememberSaveable { mutableStateOf(MockData.historyEstanciaLabel(initialEstanciaId)) }
    var period by rememberSaveable { mutableStateOf(HistoryPeriod.Week) }
    var kind by rememberSaveable { mutableStateOf<ChangeKind?>(null) }

    ChangeHistoryScreen(
        events = filterChanges(MockData.changeEvents, estancia, period, kind),
        estanciaOptions = MockData.historyEstanciaOptions,
        estancia = estancia,
        onEstanciaChange = { estancia = it },
        period = period,
        onPeriodChange = { period = it },
        kind = kind,
        onKindChange = { kind = it },
        onBack = onBack,
        onEventClick = onEventClick,
        onReportsClick = onReportsClick,
    )
}

// Nuevo responsable (sin barra inferior): formulario y código de invitación.
internal fun NavGraphBuilder.nuevoResponsableRoutes(navController: NavHostController) {
    pushComposable(SonrisasRoutes.NEW_RESPONSABLE) { entry ->
        NewResponsableScreen(
            estanciaOptions = MockData.estancias.map { it.name },
            onBack = { entry.ifResumed { navController.popBackStack() } },
            onSaveClick = { name, estancia ->
                entry.ifResumed { navController.navigate(SonrisasRoutes.responsableInvite(name, estancia)) }
            },
        )
    }

    pushComposable(
        route = SonrisasRoutes.RESPONSABLE_INVITE,
        arguments = listOf(
            navArgument(SonrisasRoutes.RESPONSABLE_NAME_ARG) {
                type = NavType.StringType
                defaultValue = ""
            },
            navArgument(SonrisasRoutes.RESPONSABLE_ESTANCIA_ARG) {
                type = NavType.StringType
                defaultValue = ""
            },
        ),
    ) { entry ->
        val name = entry.arguments?.getString(SonrisasRoutes.RESPONSABLE_NAME_ARG).orEmpty()
        val estancia = entry.arguments?.getString(SonrisasRoutes.RESPONSABLE_ESTANCIA_ARG).orEmpty()
        InviteCodeScreen(
            recipientName = name,
            recipientDetail = "Responsable · $estancia",
            code = MockData.RESPONSABLE_INVITE_CODE,
            onBack = {
                entry.ifResumed { navController.popBackStack(SonrisasTab.Inicio.route, inclusive = false) }
            },
        )
    }
}

// Pestaña Perfil de Dirección
internal fun NavGraphBuilder.direccionProfileRoutes(navController: NavHostController) {
    navigation(
        startDestination = SonrisasRoutes.DIRECCION_PROFILE,
        route = SonrisasTab.Perfil.route,
    ) {
        composable(SonrisasRoutes.DIRECCION_PROFILE) {
            val scope = rememberCoroutineScope()
            DireccionProfileScreen(
                profile = MockData.direccionProfile,
                onLogoutClick = {
                    scope.launch {
                        AuthRepository.logout()
                        navController.signOut()
                    }
                },
            )
        }
    }
}

// para volver a login y cerrar sesion
private fun NavHostController.signOut() {
    navigate(SonrisasRoutes.ACCESS_GRAPH) {
        popUpTo(SonrisasRoutes.MAIN_GRAPH) { inclusive = true }
    }
}
