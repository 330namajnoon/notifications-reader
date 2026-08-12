package es.sinul.notificationsreader.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Convertidores {
    @TypeConverter
    fun deEstado(estado: SyncStatus): String = estado.name

    @TypeConverter
    fun aEstado(valor: String): SyncStatus = SyncStatus.valueOf(valor)
}

@Database(entities = [NotificationEntity::class], version = 1, exportSchema = false)
@TypeConverters(Convertidores::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var instancia: AppDatabase? = null

        /**
         * Una sola instancia para todo el proceso. Importa más de lo habitual aquí: el
         * NotificationListenerService y los workers viven en el mismo proceso pero se crean
         * por caminos distintos, y abrir dos bases sobre el mismo fichero da errores de
         * bloqueo de SQLite que aparecen de forma intermitente.
         */
        fun obtener(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notifications.db",
                ).build().also { instancia = it }
            }
    }
}
