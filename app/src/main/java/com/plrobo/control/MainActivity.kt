package com.plrobo.control

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

// =========================
// UDP DISCOVERY
// =========================
fun discoverEsp(onFound: (String) -> Unit) {
    Thread {
        try {
            Log.d("UDP", "Discovery started")

            val socket = DatagramSocket()
            socket.broadcast = true

            val msg = "DISCOVER_ESP".toByteArray()

            val packet = DatagramPacket(
                msg,
                msg.size,
                InetAddress.getByName("255.255.255.255"),
                3333
            )

            socket.send(packet)
            Log.d("UDP", "Discovery broadcast sent")

            val buf = ByteArray(64)
            val response = DatagramPacket(buf, buf.size)

            socket.soTimeout = 2500
            socket.receive(response)

            val text = String(response.data, 0, response.length)

            if (text == "ESP_HERE") {
                val ip = response.address.hostAddress
                Log.d("UDP", "ESP FOUND: $ip")
                onFound(ip)
            }

            socket.close()
        } catch (e: Exception) {
            Log.e("UDP", "Discovery error", e)
        }
    }.start()
}

// =========================
// UDP THROTTLE STATE
// =========================
private var lastSendTime = 0L

fun sendUdp(ip: String?, direction: Int, speed: Int, camera: Int) {
    if (ip.isNullOrEmpty()) return

    val now = System.currentTimeMillis()
    if (now - lastSendTime < 30) return // Throttle
    lastSendTime = now

    // IMPORTANT: Networking must be on a background thread
    Thread {
        try {
            UdpClient.connect(ip)
            UdpClient.sendRaw(dir = direction, speed = speed, cam = camera)
        } catch (e: Exception) {
            Log.e("UDP", "Error sending: ${e.message}")
        }
    }.start()
}

// =========================
// DPAD
// =========================
@Composable
fun DPad(
    title: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    fun press(dir: Int) = Modifier.pointerInput(Unit) {
        detectTapGestures(
            onPress = {
                onChange(dir)
                tryAwaitRelease()
                onChange(0)
            }
        )
    }

    // Adjust these to change the "spread" of the buttons
    val dpadSize = 160.dp
    val buttonSize = 48.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = Color.White, modifier = Modifier.padding(bottom = 12.dp))

        Box(
            modifier = Modifier.size(dpadSize)
        ) {
            // UP
            Box(
                Modifier
                    .size(buttonSize)
                    .align(Alignment.TopCenter)
                    .then(press(1)),
                contentAlignment = Alignment.Center
            ) { Text("↑", color = Color.White, fontSize = 24.sp) }

            // LEFT
            Box(
                Modifier
                    .size(buttonSize)
                    .align(Alignment.CenterStart)
                    .then(press(3)),
                contentAlignment = Alignment.Center
            ) { Text("←", color = Color.White, fontSize = 24.sp) }

            // RIGHT
            Box(
                Modifier
                    .size(buttonSize)
                    .align(Alignment.CenterEnd)
                    .then(press(4)),
                contentAlignment = Alignment.Center
            ) { Text("→", color = Color.White, fontSize = 24.sp) }

            // DOWN
            Box(
                Modifier
                    .size(buttonSize)
                    .align(Alignment.BottomCenter)
                    .then(press(2)),
                contentAlignment = Alignment.Center
            ) { Text("↓", color = Color.White, fontSize = 24.sp) }
        }
    }
}

// =========================
// MJPEG STREAM (DISABLED)
// =========================
// @Composable
// fun MjpegStream(ip: String, modifier: Modifier = Modifier) {
//     var viewRef by remember { mutableStateOf<MjpegView?>(null) }
//     val url = "http://$ip:8080/stream"
//
//     DisposableEffect(Unit) {
//         onDispose { viewRef?.stopStream() }
//     }
//
//     AndroidView(
//         modifier = modifier,
//         factory = { ctx ->
//             MjpegView(ctx).apply {
//                 viewRef = this
//                 setMode(MjpegView.MODE_FIT_WIDTH)
//                 setAdjustHeight(true)
//                 setUrl(url)
//                 startStream()
//             }
//         },
//         update = { view ->
//             view.setUrl(url)
//             view.startStream()
//         }
//     )
// }

// =========================
// MAIN UI
// =========================
@Composable
fun ControlApp() {

    var direction by remember { mutableStateOf(0) }
    var camera by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(0f) }

    var ip by remember { mutableStateOf<String?>(null) }
    var tempIp by remember { mutableStateOf(TextFieldValue("")) }
    var showDialog by remember { mutableStateOf(true) }
    var connectionStatus by remember { mutableStateOf("Idle") }

    fun pushUpdate() {
        sendUdp(ip, direction, camera, speed.toInt())
    }

    LaunchedEffect(ip) {
        while (ip != null) {
            UdpClient.sendRaw(direction, speed.toInt(), camera)
            delay(20) // Send every 20ms (50Hz)
        }
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface {
                Column(Modifier.padding(16.dp)) {

                    Text("Connect to ESP")

                    Spacer(Modifier.height(8.dp))

                    TextField(
                        value = tempIp,
                        onValueChange = { tempIp = it },
                        placeholder = { Text("192.168.x.x") }
                    )

                    /**                    Spacer(Modifier.height(12.dp))

                    Button(onClick = {
                    discovering = true

                    discoverEsp { foundIp ->
                    Log.d("UDP", "Connected via discovery: $foundIp")

                    ip = foundIp
                    tempIp = TextFieldValue(foundIp)
                    connectionStatus = "Connected: $foundIp"

                    if (!ip.isNullOrEmpty()) {
                    UdpClient.connect(ip!!)
                    }

                    discovering = false
                    showDialog = false
                    }
                    }) {
                    Text(if (discovering) "Searching..." else "Auto Discover ESP")
                    }    **/

                    Spacer(Modifier.height(8.dp))

                    Button(onClick = {
                        ip = tempIp.text.trim()

                        if (!ip.isNullOrEmpty()) {
                            UdpClient.connect(ip!!)
                            Log.d("UDP", "Manual connect: $ip")
                            connectionStatus = "Connected: $ip"
                        }

                        showDialog = false
                    }) {
                        Text("Use Manual IP")
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (ip == null) {
                Text("Waiting for ESP...", color = Color.White)
            } else {
                Text(
                    text = connectionStatus,
                    color = Color.Green,
                    fontSize = 10.sp, // Smaller font
                    modifier = Modifier
                        .padding(12.dp)
                        .align(Alignment.TopStart)
                )

                // MjpegStream(ip!!) // disabled
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {

            DPad(
                title = "Cam",
                onChange = { camera = it }
            )

            Row(verticalAlignment = Alignment.Bottom) {

                DPad(
                    title = "Move",
                    onChange = { direction = it }
                )

                Spacer(Modifier.width(16.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {

                    Text(speed.toInt().toString(), color = Color.White)

                    Box(
                        modifier = Modifier
                            .height(300.dp)
                            .width(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Slider(
                            value = speed,
                            onValueChange = { speed = it },
                            valueRange = 0f..100f,
                            modifier = Modifier
                                .rotate(-90f)
                                .width(300.dp)
                                .scale(2f, 1f)
                        )
                    }
                }
            }
        }
    }
}

// =========================
// ACTIVITY
// =========================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ControlApp()
            }
        }
    }
}