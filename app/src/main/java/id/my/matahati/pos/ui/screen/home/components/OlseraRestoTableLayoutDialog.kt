package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.matahati.pos.model.RestoTableItem
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import kotlinx.coroutines.delay

private val TabBarBg = AppPrimaryColor
private val ScreenBg = Color(0xFF2A080C) // Warna maroon/primary gelap yang elegan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OlseraRestoTableLayoutDialog(
    restoTables: List<RestoTableItem>,
    onDismiss: () -> Unit,
    onConfirmTable: (tableName: String, guestCount: Int) -> Unit
) {
    val areas = remember(restoTables) {
        restoTables.map { it.area.ifBlank { "Lainnya" } }.distinct()
    }

    var selectedAreaIndex by remember(areas) { mutableIntStateOf(0) }
    val currentArea = remember(areas, selectedAreaIndex) {
        if (areas.isNotEmpty() && selectedAreaIndex in areas.indices) areas[selectedAreaIndex] else ""
    }

    val currentTables = remember(restoTables, currentArea) {
        restoTables.filter { (it.area.ifBlank { "Lainnya" }) == currentArea }
    }

    var selectedTableForGuestInput by remember { mutableStateOf<RestoTableItem?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ScreenBg,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar & Room/Area Tabs
                Surface(
                    color = TabBarBg,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScrollableTabRow(
                            selectedTabIndex = selectedAreaIndex.coerceIn(0, maxOf(0, areas.size - 1)),
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            edgePadding = 12.dp,
                            divider = {},
                            indicator = { tabPositions ->
                                val safeIndex = selectedAreaIndex.coerceIn(0, maxOf(0, tabPositions.size - 1))
                                if (tabPositions.isNotEmpty()) {
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                                        height = 3.dp,
                                        color = Color.White
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            areas.forEachIndexed { index, areaName ->
                                Tab(
                                    selected = selectedAreaIndex == index,
                                    onClick = { selectedAreaIndex = index },
                                    text = {
                                        Text(
                                            text = areaName.uppercase(),
                                            fontSize = 13.sp,
                                            fontWeight = if (selectedAreaIndex == index) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selectedAreaIndex == index) Color.White else Color.White.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Main Table Grid Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp)
                ) {
                    if (currentTables.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada meja di area ini",
                                color = AppPrimaryColor.copy(alpha = 0.7f),
                                fontSize = 16.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 250.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(currentTables) { tableItem ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(1.dp, AppPrimaryColor.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .height(125.dp)
                                        .clickable {
                                            selectedTableForGuestInput = tableItem
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tableItem.tableName.ifBlank { "Meja ${tableItem.id}" },
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AppPrimaryColor,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Popup Modal Input Jumlah Tamu saat Meja Dipilih
    selectedTableForGuestInput?.let { tableItem ->
        TableGuestCountPopupModal(
            tableName = tableItem.tableName.ifBlank { "Meja ${tableItem.id}" },
            onDismiss = { selectedTableForGuestInput = null },
            onConfirm = { guestCount ->
                val finalTableName = tableItem.tableName.ifBlank { "Meja ${tableItem.id}" }
                selectedTableForGuestInput = null
                onConfirmTable(finalTableName, guestCount)
            }
        )
    }
}

@Composable
private fun TableGuestCountPopupModal(
    tableName: String,
    onDismiss: () -> Unit,
    onConfirm: (guestCount: Int) -> Unit
) {
    val defaultText = "1"
    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = defaultText,
                selection = TextRange(defaultText.length)
            )
        )
    }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(150)
        focusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            modifier = Modifier
                .width(420.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Header with Group Icon & Table Name Title
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AppPrimaryColor,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Text(
                        text = "Table $tableName",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF212121),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Masukkan jumlah tamu",
                    fontSize = 14.sp,
                    color = Color(0xFF757575)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        if (newValue.text.all { it.isDigit() }) {
                            textFieldValue = newValue
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppPrimaryColor,
                        unfocusedBorderColor = Color.LightGray
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "CANCEL",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF616161)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = {
                            val count = textFieldValue.text.toIntOrNull() ?: 1
                            onConfirm(if (count < 1) 1 else count)
                        }
                    ) {
                        Text(
                            text = "CONFIRM",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppPrimaryColor
                        )
                    }
                }
            }
        }
    }
}
