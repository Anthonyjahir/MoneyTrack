package com.example.moneytrack

import android.content.Context
import androidx.room.Database
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "movimientos")
data class Movimiento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descripcion: String,
    val centavos: Long,
    val esIngreso: Boolean,
    val fecha: Long = System.currentTimeMillis()
)

@Dao
interface MovimientoDao {
    @Query("SELECT * FROM movimientos ORDER BY fecha DESC, id DESC")
    fun observar(): Flow<List<Movimiento>>

    @Insert
    suspend fun insertar(movimiento: Movimiento)

    @Delete
    suspend fun eliminar(movimiento: Movimiento)
}

@Database(entities = [Movimiento::class], version = 1, exportSchema = false)
abstract class MoneyDatabase : RoomDatabase() {
    abstract fun movimientos(): MovimientoDao

    companion object {
        @Volatile private var instancia: MoneyDatabase? = null

        fun obtener(context: Context): MoneyDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoneyDatabase::class.java,
                    "moneytrack.db"
                ).build().also { instancia = it }
            }
    }
}