package com.example.moneytrack

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Fondo = Color(0xFF101713)
private val Tarjeta = Color(0xFF1B2820)
private val Verde = Color(0xFF42DB82)
private val VerdeOscuro = Color(0xFF173F2A)
private val Blanco = Color(0xFFF3F8F5)
private val Gris = Color(0xFFA8BDB0)
private val Rojo = Color(0xFFFF8585)
private val Tema = darkColorScheme(
    primary = Verde, onPrimary = Fondo,
    background = Fondo, onBackground = Blanco,
    surface = Tarjeta, onSurface = Blanco,
    surfaceVariant = Tarjeta, onSurfaceVariant = Gris,
    error = Rojo
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = MoneyDatabase.obtener(this).movimientos()
        setContent { MaterialTheme(colorScheme = Tema) { MoneyTrack(dao) } }
    }
}

private fun dinero(centavos: Long): String =
    NumberFormat.getCurrencyInstance(Locale("es", "MX"))
        .format(BigDecimal.valueOf(centavos, 2))

private fun fecha(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale("es", "MX")).format(Date(millis))

@Composable
private fun MoneyTrack(dao: MovimientoDao) {
    val movimientos by dao.observar().collectAsState(initial = emptyList())
    val ingresos = movimientos.filter { it.esIngreso }.sumOf { it.centavos }
    val gastos = movimientos.filterNot { it.esIngreso }.sumOf { it.centavos }
    var pantalla by rememberSaveable { mutableStateOf("Inicio") }
    var anterior by rememberSaveable { mutableStateOf("Inicio") }
    var seleccionado by remember { mutableStateOf<Movimiento?>(null) }
    var guardando by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    fun aviso(texto: String) = Toast.makeText(contexto, texto, Toast.LENGTH_SHORT).show()
    fun nuevo() { anterior = pantalla; pantalla = "Nuevo" }
    BackHandler(pantalla != "Inicio") {
        pantalla = if (pantalla == "Nuevo") anterior else "Inicio"
    }
    Scaffold(
        containerColor = Fondo,
        bottomBar = {
            if (pantalla != "Nuevo") {
                NavigationBar(containerColor = Tarjeta) {
                    listOf("Inicio" to "⌂", "Historial" to "≡", "Perfil" to "●").forEach { (nombre, simbolo) ->
                        NavigationBarItem(
                            selected = pantalla == nombre,
                            onClick = { pantalla = nombre },
                            icon = { Text(simbolo, fontSize = 22.sp) },
                            label = { Text(nombre) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = VerdeOscuro,
                                selectedIconColor = Verde,
                                selectedTextColor = Verde,
                                unselectedIconColor = Gris,
                                unselectedTextColor = Gris
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (pantalla) {
                "Inicio" -> Inicio(movimientos, ingresos, gastos, ::nuevo)
                "Nuevo" -> Formulario(guardando, { pantalla = anterior }) { concepto, cantidad, ingreso ->
                    if (!guardando) {
                        guardando = true
                        scope.launch {
                            try {
                                dao.insertar(Movimiento(descripcion = concepto, centavos = cantidad, esIngreso = ingreso))
                                aviso("Movimiento guardado")
                                pantalla = "Historial"
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { aviso("No se pudo guardar") }
                            finally { guardando = false }
                        }
                    }
                }
                "Historial" -> Historial(movimientos, ingresos - gastos, ::nuevo) { seleccionado = it }
                "Perfil" -> Perfil {
                    val texto = "MoneyTrack\nIngresos: ${dinero(ingresos)}\nGastos: ${dinero(gastos)}\nSaldo: ${dinero(ingresos - gastos)}"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, texto)
                    }
                    contexto.startActivity(Intent.createChooser(intent, "Compartir resumen"))
                }
            }
        }
    }
    seleccionado?.let { movimiento ->
        AlertDialog(
            onDismissRequest = { seleccionado = null },
            title = { Text("Eliminar movimiento") },
            text = { Text("¿Deseas eliminar ${movimiento.descripcion}?") },
            confirmButton = {
                TextButton(onClick = {
                    seleccionado = null
                    scope.launch {
                        try { dao.eliminar(movimiento); aviso("Movimiento eliminado") }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { aviso("No se pudo eliminar") }
                    }
                }) { Text("Eliminar", color = Rojo) }
            },
            dismissButton = { TextButton(onClick = { seleccionado = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun Titulo(texto: String, subtitulo: String? = null) {
    Column {
        Text(texto, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Blanco)
        subtitulo?.let { Text(it, color = Gris, fontSize = 14.sp) }
    }
}

@Composable
private fun Boton(texto: String, habilitado: Boolean = true, accion: () -> Unit) {
    Button(onClick = accion, enabled = habilitado,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp)) { Text(texto, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Saldo(cantidad: Long) {
    Card(colors = CardDefaults.cardColors(containerColor = VerdeOscuro),
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Saldo disponible", color = Gris)
            Text(dinero(cantidad), fontSize = 34.sp, color = Blanco, fontWeight = FontWeight.Bold)
            Text("MXN · Saldo actual", color = Gris, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Resumen(modifier: Modifier, titulo: String, cantidad: Long, color: Color) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Tarjeta)) {
        Column(Modifier.padding(14.dp)) {
            Text(titulo, color = Gris, fontSize = 13.sp)
            Text(dinero(cantidad), color = color, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Fila(m: Movimiento, eliminar: (() -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = Tarjeta), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val color = if (m.esIngreso) Verde else Rojo
            Text(if (m.esIngreso) "↗" else "↘", color = color, fontSize = 24.sp,
                modifier = Modifier.background(VerdeOscuro, RoundedCornerShape(10.dp)).padding(8.dp))
            Column(Modifier.weight(1f)) {
                Text(m.descripcion, fontWeight = FontWeight.SemiBold)
                Text(fecha(m.fecha), color = Gris, fontSize = 12.sp)
            }
            Text((if (m.esIngreso) "+" else "−") + dinero(m.centavos), color = color, fontWeight = FontWeight.Bold)
            if (eliminar != null) TextButton(onClick = eliminar, contentPadding = PaddingValues(2.dp)) { Text("×", color = Rojo, fontSize = 22.sp) }
        }
    }
}

@Composable
private fun Inicio(movimientos: List<Movimiento>, ingresos: Long, gastos: Long, nuevo: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("MoneyTrack", color = Verde, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        item { Titulo("Hola, Anthony", "Este es tu resumen financiero.") }
        item { Saldo(ingresos - gastos) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Resumen(Modifier.weight(1f), "Ingresos", ingresos, Verde)
            Resumen(Modifier.weight(1f), "Gastos", gastos, Rojo)
        } }
        item { Text("Movimientos recientes", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        if (movimientos.isEmpty()) item { Text("Todavía no tienes movimientos.", color = Gris) }
        items(movimientos.take(2), key = { it.id }) { Fila(it) }
        item { Boton("+ Nuevo movimiento", accion = nuevo) }
    }
}

@Composable
private fun Formulario(guardando: Boolean, cancelar: () -> Unit, guardar: (String, Long, Boolean) -> Unit) {
    var descripcion by rememberSaveable { mutableStateOf("") }
    var cantidad by rememberSaveable { mutableStateOf("") }
    var ingreso by rememberSaveable { mutableStateOf(false) }
    val contexto = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { Titulo("Nuevo movimiento", "Registra tus ingresos o gastos.") }
        item { Text("Tipo de movimiento", color = Gris) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(selected = ingreso, onClick = { ingreso = true }, label = { Text("Ingreso") }, modifier = Modifier.weight(1f))
            FilterChip(selected = !ingreso, onClick = { ingreso = false }, label = { Text("Gasto") }, modifier = Modifier.weight(1f))
        } }
        item { OutlinedTextField(value = cantidad, onValueChange = { cantidad = it }, label = { Text("Cantidad (MXN)") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = descripcion, onValueChange = { descripcion = it }, label = { Text("Descripción") },
            singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { Text("El movimiento se guardará en tu historial.", color = Gris, fontSize = 14.sp) }
        item { Boton(if (guardando) "Guardando..." else "Guardar movimiento", !guardando) {
            val centavos = runCatching {
                BigDecimal(cantidad.trim().replace(',', '.')).movePointRight(2).longValueExact()
            }.getOrNull()
            if (descripcion.isBlank() || centavos == null || centavos <= 0 || centavos > 100_000_000_00L) {
                Toast.makeText(contexto, "Escribe una descripción y una cantidad válida", Toast.LENGTH_SHORT).show()
            } else guardar(descripcion.trim(), centavos, ingreso)
        } }
        item { TextButton(onClick = cancelar, enabled = !guardando, modifier = Modifier.fillMaxWidth()) { Text("Cancelar", color = Gris) } }
    }
}

@Composable
private fun Historial(movimientos: List<Movimiento>, saldo: Long, nuevo: () -> Unit, eliminar: (Movimiento) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Titulo("Historial", "Consulta tus ingresos y gastos.") }
        item { Saldo(saldo) }
        if (movimientos.isEmpty()) item { Text("No hay movimientos registrados.", color = Gris) }
        items(movimientos, key = { it.id }) { m -> Fila(m) { eliminar(m) } }
        item { Boton("+ Agregar movimiento", accion = nuevo) }
    }
}

@Composable
private fun Perfil(compartir: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Titulo("Mi perfil") }
        item { Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painter = painterResource(R.drawable.perfil), contentDescription = "Imagen de perfil", modifier = Modifier.size(112.dp))
            Spacer(Modifier.height(20.dp))
            Text("Anthony", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Usuario de MoneyTrack", color = Gris)
        } }
        item { Card(colors = CardDefaults.cardColors(containerColor = Tarjeta), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Almacenamiento", color = Gris)
                Text("Local · Sin conexión", fontWeight = FontWeight.Medium)
            }
        } }
        item { Boton("Compartir resumen", accion = compartir) }
    }
}
