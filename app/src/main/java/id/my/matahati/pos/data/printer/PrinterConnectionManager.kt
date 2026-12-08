package id.my.matahati.pos.data.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import id.my.matahati.pos.model.LocalPrinter
import id.my.matahati.pos.model.PrinterType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

class PrinterConnectionManager(private val context: Context) {
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    private fun connectBluetoothSocket(device: BluetoothDevice): BluetoothSocket {
        return try {
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            socket
        } catch (e1: IOException) {
            Log.w("PrinterConnection", "Standard SPP connection failed, attempting reflection fallback to port 1: ${e1.message}")
            try {
                val fallbackSocket = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    .invoke(device, 1) as BluetoothSocket
                fallbackSocket.connect()
                fallbackSocket
            } catch (e2: Exception) {
                throw e1
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun testConnection(printer: LocalPrinter): Result<String> = withContext(Dispatchers.IO) {
        if (printer.type == PrinterType.TCP_IP) {
            try {
                val ip = printer.address
                val port = printer.port ?: 9100
                val socket = Socket()
                socket.soTimeout = 5000
                socket.connect(InetSocketAddress(ip, port), 5000)
                socket.close()
                Result.success("Printer ${printer.name} (TCP/IP) berhasil terhubung.")
            } catch (e: Exception) {
                Log.e("PrinterConnection", "TCP/IP connection failed: ${e.message}", e)
                Result.failure(Exception("Tidak dapat terhubung ke printer. Periksa jaringan, IP address, dan port."))
            }
        } else {
            // Bluetooth
            var socket: BluetoothSocket? = null
            try {
                if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
                    return@withContext Result.failure(Exception("Bluetooth tidak aktif atau tidak didukung di perangkat ini."))
                }

                val device = bluetoothAdapter.getRemoteDevice(printer.address)
                socket = connectBluetoothSocket(device)
                Result.success("Printer ${printer.name} (Bluetooth) berhasil terhubung.")
            } catch (e: IOException) {
                Log.e("PrinterConnection", "Bluetooth connection failed: ${e.message}", e)
                Result.failure(Exception("Koneksi Bluetooth gagal. Pastikan printer nyala, sudah di-pair, dan tidak terkunci aplikasi lain."))
            } catch (e: IllegalArgumentException) {
                Result.failure(Exception("Alamat Bluetooth tidak valid."))
            } finally {
                try {
                    socket?.close()
                } catch (e: Exception) {
                    // ignore
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printData(printer: LocalPrinter, data: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val copies = printer.copies.coerceAtLeast(1)
        val maxRetries = 3
        var lastException: Exception? = null

        if (printer.type == PrinterType.TCP_IP) {
            val ip = printer.address
            val port = printer.port ?: 9100

            for (attempt in 1..maxRetries) {
                var socket: Socket? = null
                try {
                    socket = Socket()
                    socket.soTimeout = 5000
                    socket.connect(InetSocketAddress(ip, port), 5000)
                    val out = socket.getOutputStream()
                    repeat(copies) { i ->
                        out.write(data)
                        out.flush()
                        if (i < copies - 1) {
                            kotlinx.coroutines.delay(500)
                        }
                    }
                    // Delay 350ms to ensure all TCP ACK packets reach printer hardware memory
                    kotlinx.coroutines.delay(350)
                    return@withContext Result.success(Unit)
                } catch (e: Exception) {
                    lastException = e
                    Log.w("PrinterConnection", "TCP/IP print attempt $attempt/$maxRetries failed for ${printer.name}: ${e.message}")
                    if (attempt < maxRetries) {
                        kotlinx.coroutines.delay(attempt * 600L) // Backoff delay (600ms, 1200ms)
                    }
                } finally {
                    try {
                        socket?.close()
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }

            Log.e("PrinterConnection", "All TCP/IP print retries failed: ${lastException?.message}", lastException)
            return@withContext Result.failure(
                Exception("Gagal mencetak ke printer TCP/IP (${printer.name}). Periksa jaringan Wi-Fi/LAN dan IP ${printer.address}.")
            )
        } else {
            // Bluetooth
            if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
                return@withContext Result.failure(Exception("Bluetooth tidak aktif atau tidak didukung."))
            }

            for (attempt in 1..maxRetries) {
                var socket: BluetoothSocket? = null
                try {
                    val device = bluetoothAdapter.getRemoteDevice(printer.address)
                    socket = connectBluetoothSocket(device)
                    val out = socket.outputStream
                    repeat(copies) { i ->
                        out.write(data)
                        out.flush()
                        if (i < copies - 1) {
                            kotlinx.coroutines.delay(500)
                        }
                    }
                    kotlinx.coroutines.delay(350)
                    return@withContext Result.success(Unit)
                } catch (e: Exception) {
                    lastException = e
                    Log.w("PrinterConnection", "Bluetooth print attempt $attempt/$maxRetries failed for ${printer.name}: ${e.message}")
                    if (attempt < maxRetries) {
                        kotlinx.coroutines.delay(attempt * 800L)
                    }
                } finally {
                    try {
                        socket?.close()
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }

            Log.e("PrinterConnection", "All Bluetooth print retries failed: ${lastException?.message}", lastException)
            return@withContext Result.failure(
                Exception("Gagal mencetak ke printer Bluetooth (${printer.name}). Pastikan printer nyala, di-pair, dan tidak terkunci aplikasi lain.")
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothDevices(): List<BluetoothDevice> {
        return try {
            bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }
}