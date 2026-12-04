package mx.tec.sonrisas.asistencia.data

// Estado de una carga de red, para que cada pantalla muestre carga, error o datos.
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Error(val message: String) : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
}
