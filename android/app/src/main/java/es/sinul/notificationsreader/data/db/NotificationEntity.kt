package es.sinul.notificationsreader.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SyncStatus {
    /** Capturada, todavía no confirmada por el servidor. */
    PENDING,

    /** El servidor la aceptó (o ya la tenía). */
    SENT,

    /** El servidor la rechazó de forma definitiva; reintentar no la va a arreglar. */
    FAILED,
}

/**
 * Una notificación capturada. Se guarda siempre en local **antes** de intentar enviarla: esa
 * es toda la razón de que exista esta tabla. Si se enviara directamente desde el listener, un
 * móvil sin cobertura perdería la notificación sin dejar rastro.
 */
@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["status", "postedAt"]),
        // Misma clave que el @@unique del backend: evita reencolar la misma notificación si el
        // listener la vuelve a ver (ocurre al reconectarse el servicio).
        Index(value = ["notifKey", "postedAt"], unique = true),
    ],
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String?,
    val notifKey: String,
    val title: String?,
    val text: String?,
    val subText: String?,
    val category: String?,
    /** `StatusBarNotification.postTime`, en milisegundos desde epoch. */
    val postedAt: Long,
    val status: SyncStatus = SyncStatus.PENDING,
    val attempts: Int = 0,
    /** Último error de envío, para poder mirar qué pasó desde la propia app. */
    val lastError: String? = null,
)
