package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import id.my.matahati.pos.ui.theme.AppPrimaryLight
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

private enum class BirthStep { YEAR, MONTH, DAY }

private val MonthNames = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)

// Urutan kolom kalender, dimulai dari Minggu (sama dengan Calendar.DAY_OF_WEEK)
private val DayNames = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
private val FullDayNames = listOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")

private const val FirstDecade = 1920
private const val DefaultDecade = 1990

private fun daysInMonth(year: Int, month: Int): Int =
    GregorianCalendar(year, month - 1, 1).getActualMaximum(Calendar.DAY_OF_MONTH)

/** Indeks hari dalam seminggu: 0 = Minggu ... 6 = Sabtu. */
private fun dayOfWeek(year: Int, month: Int, day: Int): Int =
    GregorianCalendar(year, month - 1, day).get(Calendar.DAY_OF_WEEK) - 1

/**
 * Pemilih tanggal lahir 3 langkah: Tahun -> Bulan -> Tanggal.
 * [initialDate] dan hasil [onDateSelected] berformat yyyy-MM-dd.
 */
@Composable
fun BirthDatePickerDialog(
    initialDate: String,
    onDateSelected: (String) -> Unit,
    onClear: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val today = remember { Calendar.getInstance() }
    val currentYear = today.get(Calendar.YEAR)
    val currentMonth = today.get(Calendar.MONTH) + 1
    val currentDay = today.get(Calendar.DAY_OF_MONTH)

    val initialParts = remember(initialDate) {
        initialDate.take(10).split("-").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
    }

    var year by remember { mutableStateOf(initialParts?.get(0)) }
    var month by remember { mutableStateOf(initialParts?.get(1)) }
    var day by remember { mutableStateOf(initialParts?.get(2)) }
    var step by remember { mutableStateOf(BirthStep.YEAR) }

    val decades = remember(currentYear) { (FirstDecade..currentYear step 10).toList() }
    var decade by remember {
        mutableIntStateOf(
            ((initialParts?.get(0) ?: DefaultDecade) / 10 * 10).coerceIn(decades.first(), decades.last())
        )
    }

    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600 && configuration.screenHeightDp >= 480

    val cellHeight: Dp = if (isTablet) 56.dp else 44.dp
    val cellFontSize: TextUnit = if (isTablet) 18.sp else 15.sp
    val contentPadding: Dp = if (isTablet) 24.dp else 16.dp

    fun format(y: Int, m: Int, d: Int) = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)

    // Buang bulan/tanggal yang jadi tidak valid setelah tahun atau bulan diganti (mis. 29 Feb).
    fun dropInvalidSelection() {
        val y = year ?: return
        val m = month ?: return
        if (y == currentYear && m > currentMonth) {
            month = null
            day = null
            return
        }
        val d = day ?: return
        if (d > daysInMonth(y, m) || (y == currentYear && m == currentMonth && d > currentDay)) {
            day = null
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = if (isTablet) 520.dp else 380.dp)
                .fillMaxWidth()
        ) {
            Column {
                // Header: judul + 3 kotak pilihan yang bisa diketuk untuk pindah langkah
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppPrimaryColor)
                        .padding(horizontal = contentPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tanggal Lahir",
                        color = Color.White,
                        fontSize = if (isTablet) 18.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StepBox(
                            label = "Tahun",
                            value = year?.toString(),
                            isActive = step == BirthStep.YEAR,
                            enabled = true,
                            onClick = { step = BirthStep.YEAR },
                            modifier = Modifier.weight(1f)
                        )
                        StepBox(
                            label = "Bulan",
                            value = month?.let { MonthNames.getOrNull(it - 1) },
                            isActive = step == BirthStep.MONTH,
                            enabled = year != null,
                            onClick = { step = BirthStep.MONTH },
                            modifier = Modifier.weight(1.4f)
                        )
                        val selectedDayName = year?.let { y ->
                            month?.let { m -> day?.let { d -> FullDayNames[dayOfWeek(y, m, d)] } }
                        }
                        StepBox(
                            label = selectedDayName ?: "Tanggal",
                            value = day?.toString(),
                            isActive = step == BirthStep.DAY,
                            enabled = year != null && month != null,
                            onClick = { step = BirthStep.DAY },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Isi sesuai langkah; bisa digulir bila layar pendek (phone landscape)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (step) {
                        BirthStep.YEAR -> {
                            val decadeListState = rememberLazyListState(
                                initialFirstVisibleItemIndex = (decades.indexOf(decade) - 1).coerceAtLeast(0)
                            )
                            LazyRow(
                                state = decadeListState,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(decades) { _, item ->
                                    FilterChip(
                                        selected = item == decade,
                                        onClick = { decade = item },
                                        label = { Text("${item}an", fontSize = cellFontSize) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AppPrimaryColor,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            PickerGrid(
                                values = (decade..decade + 9).toList(),
                                columns = 5,
                                cellHeight = cellHeight,
                                fontSize = cellFontSize,
                                label = { it.toString() },
                                isSelected = { it == year },
                                isEnabled = { it <= currentYear },
                                onClick = {
                                    year = it
                                    dropInvalidSelection()
                                    step = BirthStep.MONTH
                                }
                            )
                        }

                        BirthStep.MONTH -> {
                            PickerGrid(
                                values = (1..12).toList(),
                                columns = if (isTablet) 4 else 3,
                                cellHeight = cellHeight,
                                fontSize = cellFontSize,
                                label = { MonthNames[it - 1] },
                                isSelected = { it == month },
                                isEnabled = { year != currentYear || it <= currentMonth },
                                onClick = {
                                    month = it
                                    dropInvalidSelection()
                                    step = BirthStep.DAY
                                }
                            )
                        }

                        BirthStep.DAY -> {
                            val y = year
                            val m = month
                            if (y != null && m != null) {
                                DayNameRow(fontSize = if (isTablet) 14.sp else 12.sp)
                                PickerGrid(
                                    values = (1..daysInMonth(y, m)).toList(),
                                    columns = 7,
                                    leadingBlanks = dayOfWeek(y, m, 1),
                                    cellHeight = cellHeight,
                                    fontSize = cellFontSize,
                                    label = { it.toString() },
                                    isSelected = { it == day },
                                    isEnabled = { y != currentYear || m != currentMonth || it <= currentDay },
                                    onClick = {
                                        // Ketuk tanggal langsung menyimpan, tanpa tombol konfirmasi
                                        day = it
                                        onDateSelected(format(y, m, it))
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFEEEEEE))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (initialDate.isNotEmpty()) {
                        TextButton(onClick = onClear) {
                            Text("Hapus", color = Color.Gray, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismissRequest) {
                        Text("Batal", color = AppPrimaryColor, fontWeight = FontWeight.Bold)
                    }
                    // Dipakai saat hanya mengubah tahun/bulan dari tanggal yang sudah ada
                    TextButton(
                        enabled = year != null && month != null && day != null,
                        onClick = {
                            val y = year
                            val m = month
                            val d = day
                            if (y != null && m != null && d != null) onDateSelected(format(y, m, d))
                        }
                    ) {
                        Text("Oke", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepBox(
    label: String,
    value: String?,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (isActive) AppPrimaryColor else Color.White
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) Color.White else Color.White.copy(alpha = 0.15f))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 11.sp, color = contentColor.copy(alpha = 0.8f))
        Text(
            text = value ?: "-",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun DayNameRow(fontSize: TextUnit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayNames.forEachIndexed { index, name ->
            Text(
                text = name,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = if (index == 0) AppPrimaryColor else Color.Gray,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PickerGrid(
    values: List<Int>,
    columns: Int,
    cellHeight: Dp,
    fontSize: TextUnit,
    label: (Int) -> String,
    isSelected: (Int) -> Boolean,
    isEnabled: (Int) -> Boolean,
    onClick: (Int) -> Unit,
    leadingBlanks: Int = 0
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // null = sel kosong sebelum nilai pertama (mis. tanggal 1 jatuh di hari Rabu)
        val cells: List<Int?> = List(leadingBlanks) { null } + values
        cells.chunked(columns).forEach { rowValues ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowValues.forEach { value ->
                    if (value == null) {
                        Spacer(modifier = Modifier.weight(1f))
                        return@forEach
                    }
                    val selected = isSelected(value)
                    val enabled = isEnabled(value)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) AppPrimaryColor else AppPrimaryLight,
                        border = if (selected) null else BorderStroke(1.dp, AppPrimaryColor.copy(alpha = 0.15f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(cellHeight)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = enabled) { onClick(value) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label(value),
                                fontSize = fontSize,
                                fontWeight = FontWeight.Medium,
                                color = when {
                                    selected -> Color.White
                                    enabled -> Color(0xFF222222)
                                    else -> Color.LightGray
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
                // Sel kosong agar baris terakhir tetap rata dengan baris lain
                repeat(columns - rowValues.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
