package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.withResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.local.DeviceFlags
import mx.tec.sonrisas.asistencia.data.remote.ApiError
import mx.tec.sonrisas.asistencia.data.remote.ApiException
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.location.hasLocationPermission
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.AccountDetail
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.AccountReadyScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.CreateAccountScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.LocationRequestScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.LoginScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.PrivacyNoticeSections
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.PrivacyPolicyScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.WelcomeScreen

// Antes de tener sesion. Primera vez en el telefono: Bienvenida -> Activar cuenta -> Cuenta lista
// -> (permiso de ubicacion si es personal) -> Inicio. Si ya se inicio sesion antes: Login.
internal fun NavGraphBuilder.accessGraph(
    navController: NavHostController,
    startAtWelcome: Boolean,
    onRoleResolved: (UserRole) -> Unit,
) {
    navigation(
        startDestination = if (startAtWelcome) SonrisasRoutes.WELCOME else SonrisasRoutes.LOGIN,
        route = SonrisasRoutes.ACCESS_GRAPH,
    ) {
        composable(SonrisasRoutes.WELCOME) { entry ->
            WelcomeScreen(
                onStartClick = { entry.ifResumed { navController.navigate(SonrisasRoutes.CREATE_ACCOUNT) } },
                onLoginClick = { entry.ifResumed { navController.navigate(SonrisasRoutes.LOGIN) } },
            )
        }
        pushComposable(SonrisasRoutes.LOGIN) { entry ->
            val context = LocalContext.current
            LoginDestination(
                onSignedIn = { role ->
                    onRoleResolved(role)
                    entry.ifResumed { navController.onSignedIn(role, hasLocationPermission(context)) }
                },
                onInviteCode = { entry.ifResumed { navController.navigate(SonrisasRoutes.CREATE_ACCOUNT) } },
            )
        }
        pushComposable(SonrisasRoutes.CREATE_ACCOUNT) { entry ->
            CreateAccountDestination(
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onReadPrivacyNotice = { entry.ifResumed { navController.navigate(SonrisasRoutes.PRIVACY_NOTICE) } },
                onAccountCreated = { role ->
                    onRoleResolved(role)
                    entry.ifResumed {
                        navController.navigate(SonrisasRoutes.ACCOUNT_READY) {
                            popUpTo(SonrisasRoutes.CREATE_ACCOUNT) { inclusive = true }
                        }
                    }
                },
            )
        }
        pushComposable(SonrisasRoutes.ACCOUNT_READY) { entry ->
            val context = LocalContext.current
            val role = remember { AuthRepository.cachedRole() ?: UserRole.Empleado }
            AccountReadyDestination(
                role = role,
                onContinue = { entry.ifResumed { navController.onSignedIn(role, hasLocationPermission(context)) } },
            )
        }
        pushComposable(SonrisasRoutes.LOCATION_PERMISSION) { entry ->
            val scope = rememberCoroutineScope()
            // La sesion ya existe: regresar no vuelve al Login, entra sin permiso.
            val skip = { entry.ifResumed { navController.enterMainGraph() } }
            BackHandler(onBack = skip)
            // El resultado del permiso llega antes de que la pantalla vuelva a RESUMED: se espera.
            LocationRequestScreen(
                onBack = skip,
                onContinue = { scope.launch { entry.lifecycle.withResumed { navController.enterMainGraph() } } },
            )
        }
    }
}

// Aviso de privacidad de solo lectura; se abre desde Activar cuenta y desde los perfiles.
internal fun NavGraphBuilder.privacyNoticeRoute(navController: NavHostController) {
    pushComposable(SonrisasRoutes.PRIVACY_NOTICE) { entry ->
        PrivacyPolicyScreen(
            sections = PrivacyNoticeSections,
            accepted = true,
            onAcceptedChange = {},
            showAcceptance = false,
            onBackClick = { entry.ifResumed { navController.popBackStack() } },
        )
    }
}

// Cerrar sesion o sesion vencida: Login sin nada detras (atras sale de la app).
internal fun NavHostController.goToLogin() {
    navigate(SonrisasRoutes.LOGIN) {
        popUpTo(graph.id) { inclusive = true }
    }
}

// Valida los campos y bloquea un minuto tras 5 intentos fallidos (ver DeviceFlags).
@Composable
private fun LoginDestination(onSignedIn: (UserRole) -> Unit, onInviteCode: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var lockedUntil by remember { mutableLongStateOf(DeviceFlags.loginLockedUntil()) }
    var lockedSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedUntil) {
        while (true) {
            val left = lockedUntil - System.currentTimeMillis()
            lockedSeconds = if (left > 0) ((left + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt() else 0
            if (left <= 0) break
            delay(MILLIS_PER_SECOND)
        }
    }

    LoginScreen(
        isLoading = isLoading,
        errorMessage = errorMessage,
        lockedSeconds = lockedSeconds,
        onLogin = onLogin@{ email, password ->
            if (isLoading || lockedSeconds > 0) return@onLogin
            if (email.isBlank() || password.isBlank()) {
                errorMessage = "Escribe tu correo y tu contraseña."
                return@onLogin
            }
            isLoading = true
            errorMessage = null
            scope.launch {
                val result = AuthRepository.login(email.trim(), password)
                // navigate() toca el Lifecycle del back stack y exige el hilo principal;
                // el resultado puede llegar desde el pool de IO, así que se fuerza aquí.
                withContext(Dispatchers.Main) {
                    result
                        .onSuccess {
                            DeviceFlags.resetFailedLogins()
                            onSignedIn(it)
                        }
                        .onFailure { error ->
                            val failure = registerLoginFailure(error)
                            failure.lockedUntil?.let { lockedUntil = it }
                            errorMessage = failure.message
                        }
                    isLoading = false
                }
            }
        },
        onForgotPassword = {
            errorMessage = "La contraseña no se puede recuperar desde la app. Pide ayuda a tu responsable."
        },
        onInviteCode = onInviteCode,
    )
}

private const val MILLIS_PER_SECOND = 1_000L
private const val LOW_ATTEMPTS = 2

private data class LoginFailure(val message: String, val lockedUntil: Long?)

// Solo un rechazo del servidor cuenta como intento; sin internet no.
private fun registerLoginFailure(error: Throwable): LoginFailure {
    val message = error.message ?: "No se pudo iniciar sesión"
    if ((error as? ApiException)?.error !is ApiError.Server) return LoginFailure(message, null)
    val serverLimited = "429" in message || "Rate limit" in message
    val lockedUntil = DeviceFlags.registerFailedLogin(serverLimited)
    val attemptsLeft = DeviceFlags.loginAttemptsLeft()
    val text = when {
        attemptsLeft == 1 -> "$message. Te queda 1 intento."
        attemptsLeft <= LOW_ATTEMPTS -> "$message. Te quedan $attemptsLeft intentos."
        else -> message
    }
    return LoginFailure(text, lockedUntil.takeIf { it > 0 })
}

@Composable
private fun CreateAccountDestination(
    onBack: () -> Unit,
    onReadPrivacyNotice: () -> Unit,
    onAccountCreated: (UserRole) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    CreateAccountScreen(
        isLoading = isLoading,
        errorMessage = errorMessage,
        onBack = onBack,
        onReadPrivacyNotice = onReadPrivacyNotice,
        onActivate = { code, email, password ->
            isLoading = true
            errorMessage = null
            scope.launch {
                AuthRepository.redeemInvitation(code, email, password)
                    .onSuccess(onAccountCreated)
                    .onFailure { errorMessage = it.message ?: "No se pudo activar la cuenta" }
                isLoading = false
            }
        },
    )
}

// Muestra los datos que trajo la invitacion. Atras equivale a continuar: la cuenta ya existe.
@Composable
private fun AccountReadyDestination(role: UserRole, onContinue: () -> Unit) {
    val user = rememberSessionUser()
    var daycareName by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        daycareName = DaycareRepository.currentUserDaycare().getOrNull()?.name?.displayName()
        position = AttendanceRepository().myPositionName()
    }
    BackHandler(onBack = onContinue)
    AccountReadyScreen(
        greetingName = user?.name?.substringBefore(' ').orEmpty(),
        details = listOf(
            AccountDetail("Nombre", user.displayName()),
            AccountDetail("Correo", user?.email.orEmpty()),
            AccountDetail("Estancia", daycareName ?: "…"),
            AccountDetail("Puesto", position?.capitalized() ?: role.label),
        ),
        onContinueClick = onContinue,
    )
}

private val UserRole.label: String
    get() = when (this) {
        UserRole.Empleado -> "Personal"
        UserRole.Responsable -> "Responsable"
        UserRole.Direccion -> "Dirección"
    }

// El personal pasa por el permiso de ubicacion (solo se usa al registrar entrada),
// salvo que ya lo haya concedido.
private fun NavHostController.onSignedIn(role: UserRole, locationGranted: Boolean) {
    if (role == UserRole.Empleado && !locationGranted) {
        navigate(SonrisasRoutes.LOCATION_PERMISSION)
    } else {
        enterMainGraph()
    }
}

private fun NavHostController.enterMainGraph() {
    navigate(SonrisasRoutes.MAIN_GRAPH) {
        popUpTo(SonrisasRoutes.ACCESS_GRAPH) { inclusive = true }
    }
}
