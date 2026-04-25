package com.plrobo.control

import android.util.Log
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

object UdpClient {
    private var socket: DatagramSocket? = null
    private var ip: InetAddress? = null
    private const val PORT = 3333

    fun connect(targetIp: String) {
        Thread {
            try {
                ip = InetAddress.getByName(targetIp)
                if (socket == null || socket!!.isClosed) {
                    socket = DatagramSocket()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun sendRaw(dir: Int, speed: Int, cam: Int) {
        val sock = socket ?: return
        val addr = ip ?: return

        // Pack 3 integers into 12 bytes (Little Endian for ESP32 compatibility)
        val buffer = ByteBuffer.allocate(12).apply {
            order(ByteOrder.LITTLE_ENDIAN)
            putInt(dir)
            putInt(speed)
            putInt(cam)
        }

        Log.d("UDP", "Sending: Dir=$dir, Spd=$speed, Cam=$cam to ${addr.hostAddress}")
        val data = buffer.array()
        Thread {
            try {
                val packet = DatagramPacket(data, data.size, addr, PORT)
                sock.send(packet)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }
}