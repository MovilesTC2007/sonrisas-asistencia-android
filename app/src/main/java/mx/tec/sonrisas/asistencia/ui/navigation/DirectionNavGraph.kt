package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.remote.ApiError
import mx.tec.sonrisas.asistencia.data.remote.ApiException
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeEventDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeHistoryScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeKind
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.DireccionProfileScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaFilter
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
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
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.TRANSFER_CODE_LENGTH
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.TransferAccountScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.TransferStep
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.filterChanges
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.filterEstancias
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.InviteCodeScreen
import mx.tec.sonrisas.asistencia.ui.theme.AccentOrange
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

private const val REFRESH_MOCK_MS = 800L

// Panel

@Composable
internal fun DireccionHomeDestination(
    navController: NavHostController,
    entry: NavBackStackEntry,
) {
    var isRefreshing by remember { mutableStateOf(false) }
    var updatedLabel by rememberSaveable { mutableStateOf(MockData.UPDATED_LABEL) }
    val sessionUser = rememberSessionUser()
    val scope = rememberCoroutineScope()

    ManagementDashboardScreen(
        directorName = sessionUser.displayName(),
        dateLabel = MockData.TODAY_LABEL,
        updatedLabel = updatedLabel,
        isRefreshing = isRefreshing,
        onRefresh = {
            scope.launch {
                isRefreshing = true
                delay(REFRESH_MOCK_MS)
                updatedLabel = "Actualizado hace un momento"
                isRefreshing = false
            }
        },
        totalStaff = MockData.TOTAL_STAFF,
        presentToday = MockData.PRESENT_TODAY,
        hiresThisMonth = MockData.HIRES_THIS_MONTH,
        departuresThisMonth = MockData.DEPARTURES_THIS_MONTH,
        monthName = MockData.MONTH_NAME,
        alertCount = MockData.alertCount,
        worstCoverage = MockData.worstCoverage,
        totalEstancias = MockData.TOTAL_ESTANCIAS,
        weeklyAbsenteeism = MockData.weeklyAbsenteeism,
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
            arguments = listOf(navArgument(SonrisasRoutes.ESTANCIA_ID_ARG) { type = NavType.IntType }),
        ) { entry ->
            val index = entry.arguments?.getInt(SonrisasRoutes.ESTANCIA_ID_ARG)
            val summary = index?.let { DaycareRepository.summaryAt(it) }

            if (index == null || summary == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                // Encabezado con datos reales del API (nombre, direccion, cobertura).
                // Areas / personal / metricas del mes quedan vacias hasta cablear los
                // endpoints de asistencia por estancia (ver issue #30).
                val estancia = EstanciaDetail(
                    id = index,
                    name = summary.name,
                    present = summary.activePersonnel,
                    total = summary.requiredStaff,
                    manager = "",
                    city = summary.address,
                    areas = emptyList(),
                    month = "",
                    metrics = emptyList(),
                    people = emptyList(),
                )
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
            arguments = listOf(navArgument(SonrisasRoutes.PERSON_ID_ARG) { type = NavType.IntType }),
        ) { entry ->
            val person = entry.arguments
                ?.getInt(SonrisasRoutes.PERSON_ID_ARG)
                ?.let { MockData.personDetail(it) }

            if (person == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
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
                    type = NavType.IntType
                    defaultValue = SonrisasRoutes.NO_ESTANCIA
                },
            ),
        ) { entry ->
            val estanciaId = entry.arguments?.getInt(SonrisasRoutes.HISTORY_ESTANCIA_ARG)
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
    onEstanciaClick: (Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(initialFilter) }

    // Estado de la carga desde el API (issue #30): la lista real, si esta cargando,
    // y el error de red si lo hubo. reloadKey se incrementa para reintentar.
    var estancias by remember { mutableStateOf<List<EstanciaListItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        error = null
        DaycareRepository.list()
            .onSuccess { list ->
                // El id es el indice en la lista cargada; DaycareRepository.daycareIdAt
                // lo traduce al UUID real al abrir el detalle.
                estancias = list.mapIndexed { index, d ->
                    EstanciaListItem(
                        id = index,
                        name = d.name,
                        city = d.address,
                        presentCount = d.activePersonnel,
                        requiredCount = d.requiredStaff,
                    )
                }
            }
            .onFailure { e -> error = (e as? ApiException)?.error ?: ApiError.Server(e.message ?: "Error") }
        isLoading = false
    }

    when {
        isLoading -> Box(
            modifier = Modifier.fillMaxSize().background(BgCream),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = AccentOrange)
        }

        error != null -> {
            val currentError = error
            val (icon, message) = when (currentError) {
                ApiError.NoConnection -> Icons.Outlined.CloudOff to "Sin conexión · No se pudieron cargar las estancias"
                ApiError.Timeout -> Icons.Outlined.HourglassEmpty to "Está tardando · Toca para reintentar"
                else ->
                    Icons.Outlined.ErrorOutline to
                        ((currentError as? ApiError.Server)?.message ?: "No se pudieron cargar las estancias")
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgCream)
                    .statusBarsPadding()
                    .padding(horizontal = Spacing.xl),
            ) {
                Spacer(Modifier.height(Spacing.md))
                SonrisasTopBar(title = "Estancias")
                Spacer(Modifier.height(Spacing.lg))
                SonrisasNoticeBanner(icon = icon, message = message, onClick = { reloadKey++ })
            }
        }

        else -> EstanciasListScreen(
            estancias = filterEstancias(estancias, query, filter),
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
                    type = NavType.IntType
                    defaultValue = SonrisasRoutes.NO_ESTANCIA
                },
            ),
        ) { entry ->
            val viewName = entry.arguments?.getString(SonrisasRoutes.REPORTS_VIEW_ARG)
            ReportsDestination(
                initialView = ReportsView.entries.firstOrNull { it.name == viewName } ?: ReportsView.Statistics,
                initialEstanciaId = entry.arguments?.getInt(SonrisasRoutes.REPORTS_ESTANCIA_ARG)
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
    initialEstanciaId: Int,
    onEstanciaClick: (Int) -> Unit,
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
            ReportsView.Statistics -> StatisticsContent(
                period = statsPeriod,
                onPeriodChange = { statsPeriod = it },
                stats = MockData.statistics(statsPeriod),
                trend = MockData.weeklyAbsenteeism,
                ranking = MockData.ranking,
                alerts = MockData.stayAlerts,
                onEstanciaClick = onEstanciaClick,
            )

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
    initialEstanciaId: Int,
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
        composable(SonrisasRoutes.DIRECCION_PROFILE) { entry ->
            val scope = rememberCoroutineScope()
            val sessionUser = rememberSessionUser()
            DireccionProfileScreen(
                profile = MockData.direccionProfile.copy(
                    fullName = sessionUser.displayName(),
                    email = sessionUser?.email.orEmpty(),
                ),
                onTransferClick = {
                    entry.ifResumed { navController.navigate(SonrisasRoutes.DIRECCION_TRANSFER) }
                },
                onLogoutClick = {
                    scope.launch {
                        AuthRepository.logout()
                        navController.signOut()
                    }
                },
            )
        }

        pushComposable(SonrisasRoutes.DIRECCION_TRANSFER) { entry ->
            TransferAccountDestination(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onFinished = { navController.signOut() },
            )
        }
    }
}

@Composable
private fun TransferAccountDestination(
    onBack: () -> Unit,
    onFinished: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(TransferStep.Details) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newEmail by rememberSaveable { mutableStateOf("") }
    // La contraseña y el código no se guardan en el estado restaurable a propósito.
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    val canContinue = when (step) {
        TransferStep.Details -> newName.isNotBlank() && newEmail.contains("@")
        TransferStep.Verify -> password.isNotBlank() && code.length == TRANSFER_CODE_LENGTH
        TransferStep.Done -> true
    }

    TransferAccountScreen(
        step = step,
        newName = newName,
        onNewNameChange = { newName = it },
        newEmail = newEmail,
        onNewEmailChange = { newEmail = it },
        password = password,
        onPasswordChange = { password = it },
        code = code,
        onCodeChange = { value -> code = value.filter(Char::isDigit).take(TRANSFER_CODE_LENGTH) },
        canContinue = canContinue,
        onContinue = {
            when (step) {
                TransferStep.Details -> step = TransferStep.Verify
                TransferStep.Verify -> step = TransferStep.Done
                TransferStep.Done -> onFinished()
            }
        },
        onBack = {
            if (step == TransferStep.Verify) step = TransferStep.Details else onBack()
        },
    )
}

// para volver a login y cerrar sesion
private fun NavHostController.signOut() {
    navigate(SonrisasRoutes.ACCESS_GRAPH) {
        popUpTo(SonrisasRoutes.MAIN_GRAPH) { inclusive = true }
    }
}
