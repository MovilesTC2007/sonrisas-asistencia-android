package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import java.time.LocalDate
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.AuthException
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.DireccionRepository
import mx.tec.sonrisas.asistencia.data.ReportFileSaver
import mx.tec.sonrisas.asistencia.data.SavedReport
import mx.tec.sonrisas.asistencia.data.local.CachedUser
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.ui.components.LoadStateContent
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDatePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.rememberLoad
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ALL_ESTANCIAS
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeEventDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeHistoryScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeKind
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.DireccionProfile
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.DireccionProfileScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetailScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaFilter
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciasListScreen
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ExportContent
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ExportStatus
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
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.PrivacyPolicyScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.samplePrivacySections
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.InviteCodeScreen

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
            weekLabel = weekRangeLabel(businessToday().mondayOfWeek()),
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
            // Mes que se está viendo (primer día, "yyyy-MM-dd"); arranca en el mes actual.
            var month by rememberSaveable { mutableStateOf(businessToday().withDayOfMonth(1).toString()) }
            val monthDate = LocalDate.parse(month)
            val load = rememberLoad(personId to month) {
                DireccionRepository.userSummary(personId, monthDate.toString().take(7))
            }

            LoadStateContent(load) { summary ->
                val person = remember(summary) { summary.toDetail() }
                val nextMonth = monthDate.plusMonths(1)
                PersonDetailScreen(
                    person = person,
                    onBack = { entry.ifResumed { navController.popBackStack() } },
                    onPreviousMonth = { month = monthDate.minusMonths(1).toString() },
                    onNextMonth = if (!nextMonth.isAfter(businessToday())) {
                        { month = nextMonth.toString() }
                    } else {
                        null
                    },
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
            arguments = listOf(navArgument(SonrisasRoutes.HISTORY_EVENT_ID_ARG) { type = NavType.StringType }),
        ) { entry ->
            val eventId = entry.arguments?.getString(SonrisasRoutes.HISTORY_EVENT_ID_ARG).orEmpty()
            val load = rememberLoad(eventId) { DireccionRepository.historyItem(eventId) }

            LoadStateContent(load) { item ->
                ChangeEventDetailScreen(
                    event = remember(item) { item.toChangeEvent() },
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

    ReportsScreen(
        view = view,
        onViewChange = { view = it },
    ) {
        when (view) {
            ReportsView.Statistics -> StatisticsDestination(onEstanciaClick = onEstanciaClick)
            ReportsView.Export -> ExportDestination(initialEstanciaId = initialEstanciaId)
        }
    }
}

// Estadísticas: Hoy, una semana o un mes elegibles. Nunca se navega al futuro.
@Suppress("CyclomaticComplexMethod")
@Composable
private fun StatisticsDestination(onEstanciaClick: (String) -> Unit) {
    val today = remember { businessToday() }
    var period by rememberSaveable { mutableStateOf(StatsPeriod.Today) }
    // Cualquier fecha dentro de la semana o mes elegido ("yyyy-MM-dd").
    var ref by rememberSaveable { mutableStateOf(today.toString()) }
    val refDate = LocalDate.parse(ref)

    val monday = refDate.mondayOfWeek()
    val firstOfMonth = refDate.withDayOfMonth(1)
    val apiRef = when (period) {
        StatsPeriod.Today -> null
        StatsPeriod.Week -> monday.toString()
        StatsPeriod.Month -> firstOfMonth.toString()
    }
    val rangeLabel = when (period) {
        StatsPeriod.Today -> today.longLabel()
        StatsPeriod.Week -> weekRangeLabel(monday)
        StatsPeriod.Month -> firstOfMonth.monthYearLabel()
    }
    val chartTitle = when (period) {
        StatsPeriod.Today -> "Ausentismo por día · ${weekRangeLabel(today.mondayOfWeek())}"
        StatsPeriod.Week -> "Ausentismo por día · ${weekRangeLabel(monday)}"
        StatsPeriod.Month -> "Ausentismo por semana · ${firstOfMonth.monthYearLabel()}"
    }
    val previous: (() -> Unit)? = when (period) {
        StatsPeriod.Today -> null
        StatsPeriod.Week -> {
            { ref = monday.minusWeeks(1).toString() }
        }
        StatsPeriod.Month -> {
            { ref = firstOfMonth.minusMonths(1).toString() }
        }
    }
    val nextStart = when (period) {
        StatsPeriod.Today -> null
        StatsPeriod.Week -> monday.plusWeeks(1)
        StatsPeriod.Month -> firstOfMonth.plusMonths(1)
    }
    val next: (() -> Unit)? = nextStart?.takeIf { !it.isAfter(today) }?.let { start -> { ref = start.toString() } }

    val load = rememberLoad(period to apiRef) { DireccionRepository.statistics(period.apiValue(), apiRef) }
    LoadStateContent(load, embedded = true) { data ->
        StatisticsContent(
            period = period,
            onPeriodChange = {
                period = it
                ref = today.toString()
            },
            stats = remember(data) { data.toSummary() },
            trend = remember(data) { data.chart.map { it.toModel() } },
            ranking = remember(data) { data.ranking.map { it.toListItem() } },
            alerts = remember(data) { data.alerts.map { it.toModel() } },
            rangeLabel = rangeLabel,
            chartTitle = chartTitle,
            onPrevious = previous,
            onNext = next,
            onEstanciaClick = onEstanciaClick,
        )
    }
}

// Exportar: el backend arma el PDF/Excel; aquí se eligen los filtros, se descarga y se guarda.
@Suppress("CyclomaticComplexMethod")
@Composable
private fun ExportDestination(initialEstanciaId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { businessToday() }

    var reportType by rememberSaveable { mutableStateOf(ReportType.Attendance) }
    var estanciaId by rememberSaveable { mutableStateOf(initialEstanciaId) } // "" = todas
    var period by rememberSaveable { mutableStateOf(ReportPeriod.Month) }
    var ref by rememberSaveable { mutableStateOf(today.toString()) }
    var customFrom by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var customTo by rememberSaveable { mutableStateOf(today.toString()) }
    var format by rememberSaveable { mutableStateOf(ReportFormat.Pdf) }
    var status by remember { mutableStateOf<ExportStatus>(ExportStatus.Idle) }
    var saved by remember { mutableStateOf<SavedReport?>(null) }
    var picking by remember { mutableStateOf<String?>(null) } // "from" | "to" | null

    var daycares by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        DireccionRepository.daycares().onSuccess { list ->
            daycares = list.items.map { it.id to it.name.displayName() }.sortedBy { it.second }
        }
    }

    // Cualquier cambio de filtro invalida el aviso del reporte anterior.
    fun changed() {
        if (status !is ExportStatus.Downloading) status = ExportStatus.Idle
    }

    val refDate = LocalDate.parse(ref)
    val monday = refDate.mondayOfWeek()
    val firstOfMonth = refDate.withDayOfMonth(1)
    val fromDate = LocalDate.parse(customFrom)
    val toDate = LocalDate.parse(customTo)
    val (rangeFrom, rangeTo) = when (period) {
        ReportPeriod.Week -> monday to monday.plusDays(6)
        ReportPeriod.Month -> firstOfMonth to firstOfMonth.plusMonths(1).minusDays(1)
        ReportPeriod.Custom -> fromDate to toDate
    }
    val rangeLabel = if (period == ReportPeriod.Week) weekRangeLabel(monday) else firstOfMonth.monthYearLabel()
    val nextStart = if (period == ReportPeriod.Week) monday.plusWeeks(1) else firstOfMonth.plusMonths(1)

    when (picking) {
        "from" -> SonrisasDatePickerDialog(
            title = "Desde",
            initialDate = fromDate,
            maximumDate = toDate,
            onConfirm = {
                customFrom = it.toString()
                picking = null
                changed()
            },
            onDismiss = { picking = null },
        )
        "to" -> SonrisasDatePickerDialog(
            title = "Hasta",
            initialDate = toDate,
            minimumDate = fromDate,
            maximumDate = today,
            onConfirm = {
                customTo = it.toString()
                picking = null
                changed()
            },
            onDismiss = { picking = null },
        )
    }

    ExportContent(
        reportType = reportType,
        onReportTypeChange = {
            reportType = it
            changed()
        },
        estancia = daycares.firstOrNull { it.first == estanciaId }?.second ?: ALL_ESTANCIAS,
        estanciaOptions = listOf(ALL_ESTANCIAS) + daycares.map { it.second },
        onEstanciaChange = { label ->
            estanciaId = daycares.firstOrNull { it.second == label }?.first ?: SonrisasRoutes.NO_ESTANCIA
            changed()
        },
        period = period,
        onPeriodChange = {
            period = it
            ref = today.toString()
            changed()
        },
        rangeLabel = rangeLabel,
        onPrevious = {
            ref = (if (period == ReportPeriod.Week) monday.minusWeeks(1) else firstOfMonth.minusMonths(1)).toString()
            changed()
        },
        onNext = if (!nextStart.isAfter(today)) {
            {
                ref = nextStart.toString()
                changed()
            }
        } else {
            null
        },
        customFromLabel = fromDate.mediumLabel(),
        customToLabel = toDate.mediumLabel(),
        onCustomFromClick = { picking = "from" },
        onCustomToClick = { picking = "to" },
        format = format,
        onFormatChange = {
            format = it
            changed()
        },
        status = status,
        onDownloadClick = {
            status = ExportStatus.Downloading
            scope.launch {
                DireccionRepository.exportReport(
                    type = reportType.apiValue(),
                    format = format.apiValue(),
                    from = rangeFrom.toString(),
                    to = rangeTo.toString(),
                    daycareId = estanciaId.ifEmpty { null },
                ).mapCatching { ReportFileSaver.save(context, it) }
                    .fold(
                        onSuccess = {
                            saved = it
                            status = ExportStatus.Saved(it.fileName, it.savedToDownloads)
                        },
                        onFailure = {
                            status = ExportStatus.Failed(
                                (it as? AuthException)?.message
                                    ?: "No se pudo descargar el reporte. Revisa tu conexión.",
                            )
                        },
                    )
            }
        },
        onOpenClick = { saved?.let { ReportFileSaver.open(context, it) } },
        onShareClick = { saved?.let { ReportFileSaver.share(context, it) } },
    )
}

// Historial: el periodo lo filtra el backend; estancia y tipo se filtran sobre lo que llegó.
@Composable
private fun HistoryDestination(
    initialEstanciaId: String,
    onBack: () -> Unit,
    onEventClick: (String) -> Unit,
    onReportsClick: () -> Unit,
) {
    var period by rememberSaveable { mutableStateOf(HistoryPeriod.Week) }
    var kind by rememberSaveable { mutableStateOf<ChangeKind?>(null) }
    // null = todavía no se elige: se usa la estancia con la que se abrió la pantalla.
    var estancia by rememberSaveable { mutableStateOf<String?>(null) }
    var daycares by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        DireccionRepository.daycares().onSuccess { list ->
            daycares = list.items.map { it.id to it.name.displayName() }.sortedBy { it.second }
        }
    }
    val selected = estancia ?: daycares.firstOrNull { it.first == initialEstanciaId }?.second ?: ALL_ESTANCIAS

    val load = rememberLoad(period) { DireccionRepository.history(period.apiValue()) }
    LoadStateContent(load) { data ->
        val events = remember(data) { data.items.map { it.toChangeEvent() } }
        val names = daycares.map { it.second }.ifEmpty { events.mapNotNull { it.estancia }.distinct().sorted() }
        ChangeHistoryScreen(
            events = filterChanges(events, selected, kind),
            estanciaOptions = listOf(ALL_ESTANCIAS) + names,
            estancia = selected,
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
            // Nombre y correo salen del perfil guardado al iniciar sesión (no hace falta otra llamada).
            var user by remember { mutableStateOf<CachedUser?>(null) }
            var totalEstancias by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(Unit) {
                user = UserPreferencesRepository.currentUser()
                // Si falla la red, el perfil se muestra igual sin el número.
                DireccionRepository.daycares().onSuccess { totalEstancias = it.total }
            }

            user?.let { current ->
                DireccionProfileScreen(
                    profile = DireccionProfile(
                        fullName = "${current.name} ${current.lastname}",
                        email = current.email,
                        scope = totalEstancias?.let { "Todas las estancias ($it)" } ?: "Todas las estancias",
                    ),
                    onPrivacyNoticeClick = {
                        entry.ifResumed { navController.navigate(SonrisasRoutes.DIRECCION_PRIVACY) }
                    },
                    onLogoutClick = {
                        scope.launch {
                            AuthRepository.logout()
                            navController.signOut()
                        }
                    },
                )
            }
        }

        pushComposable(SonrisasRoutes.DIRECCION_PRIVACY) { entry ->
            PrivacyPolicyScreen(
                sections = samplePrivacySections,
                accepted = true,
                onAcceptedChange = {},
                showAcceptance = false,
                onBackClick = { entry.ifResumed { navController.popBackStack() } },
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
