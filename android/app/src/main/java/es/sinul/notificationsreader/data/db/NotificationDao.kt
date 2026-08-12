package es.sinul.notificationsreader.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Nada de valores por defecto en los parámetros: Room genera la implementación de esta
 * interfaz y los argumentos por defecto de Kotlin se compilan a un método sintético que no
 * sabe implementar. Los estados se pasan siempre explícitos desde el repositorio.
 */
@Dao
interface NotificationDao {

    /**
     * `IGNORE` y no `REPLACE`: si el listener vuelve a ver una notificación que ya está en la
     * cola (pasa al reconectarse el servicio), reemplazarla reiniciaría su estado a PENDING y
     * se enviaría dos veces.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(notificacion: NotificationEntity): Long

    @Query("SELECT * FROM notifications WHERE status = :estado ORDER BY postedAt ASC LIMIT :limite")
    suspend fun porEstado(estado: SyncStatus, limite: Int): List<NotificationEntity>

    @Query("UPDATE notifications SET status = :estado, lastError = NULL WHERE id IN (:ids)")
    suspend fun marcarEstado(ids: List<Long>, estado: SyncStatus)

    @Query("UPDATE notifications SET attempts = attempts + 1, lastError = :error WHERE id IN (:ids)")
    suspend fun registrarIntentoFallido(ids: List<Long>, error: String)

    @Query("UPDATE notifications SET status = :estado, lastError = :error, attempts = attempts + 1 WHERE id IN (:ids)")
    suspend fun marcarFallo(ids: List<Long>, estado: SyncStatus, error: String)

    @Query("UPDATE notifications SET status = :nuevo, lastError = NULL WHERE status = :actual")
    suspend fun cambiarEstadoGlobal(actual: SyncStatus, nuevo: SyncStatus)

    @Query("SELECT * FROM notifications ORDER BY postedAt DESC LIMIT :limite")
    fun historial(limite: Int): Flow<List<NotificationEntity>>

    @Query("SELECT status, COUNT(*) AS total FROM notifications GROUP BY status")
    fun contadores(): Flow<List<ContadorEstado>>

    @Query("SELECT COUNT(*) FROM notifications WHERE status = :estado")
    suspend fun cuantas(estado: SyncStatus): Int

    /**
     * Poda de las ya enviadas. El histórico completo vive en el servidor; mantenerlo también
     * aquí haría crecer la base local sin límite en un móvil que recibe cientos de
     * notificaciones al día.
     */
    @Query("DELETE FROM notifications WHERE status = :estado AND postedAt < :anteriorA")
    suspend fun podar(estado: SyncStatus, anteriorA: Long): Int
}

data class ContadorEstado(val status: SyncStatus, val total: Int)
