package com.abusaeed.rytmo.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.abusaeed.rytmo.domain.BandReply
import com.abusaeed.rytmo.domain.Biokoop
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** A device the phone already knows. */
data class FoundDevice(val address: String, val name: String, val connected: Boolean)

/** How far the last attempt to connect got. */
enum class LinkStep { NONE, CONNECTING, FINDING_SERVICE, SUBSCRIBING, READY, NO_SERVICE, LOST, FAILED }

/**
 * A second, listening line to the band. Android shares one Bluetooth link between apps, so Kstyle OS
 * can stay connected. Rytmo subscribes to what the band says and sends only the requests in
 * [Biokoop.Query]. It never turns the subscription off, because that could silence it for Kstyle too.
 *
 * All callbacks arrive on the main thread.
 */
@SuppressLint("MissingPermission")
class BandLink(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private var gatt: BluetoothGatt? = null
    private var writer: BluetoothGattCharacteristic? = null
    private var ready: CompletableDeferred<Boolean>? = null
    private var waiting: Pair<Biokoop.Query, CompletableDeferred<BandReply>>? = null
    private val collector = Biokoop.Collector()

    var onStep: (LinkStep) -> Unit = {}

    /** Every answer the band gives, whether Rytmo or Kstyle asked for it. */
    var onReply: (BandReply) -> Unit = {}

    var step = LinkStep.NONE
        private set
    var status = 0
        private set

    /** The largest packet agreed on, or 0 if the phone did not say. */
    var mtu = 0
        private set

    /** Packets received, counted by their first four bytes. No contents are kept. */
    val received = sortedMapOf<String, Int>()

    fun allowed() = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun bluetoothOn() = allowed() && manager.adapter?.isEnabled == true

    /** Devices connected to the phone now, then paired ones. */
    fun devices(): List<FoundDevice> {
        if (!bluetoothOn()) return emptyList()
        val connected = manager.getConnectedDevices(BluetoothProfile.GATT)
        val paired = manager.adapter?.bondedDevices.orEmpty()
            .filter { it.type != BluetoothDevice.DEVICE_TYPE_CLASSIC }
        return (connected + paired).distinctBy { it.address }.map { device ->
            FoundDevice(device.address, device.name ?: device.address, connected.any { it.address == device.address })
        }
    }

    suspend fun connect(address: String): Boolean {
        close()
        received.clear()
        val device = manager.adapter?.getRemoteDevice(address) ?: return false
        val result = CompletableDeferred<Boolean>()
        ready = result
        move(LinkStep.CONNECTING)
        gatt = device.connectGatt(
            context, false, callback, BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, main,
        )
        val ok = withTimeoutOrNull(20_000) { result.await() } == true
        if (!ok) {
            if (step != LinkStep.NO_SERVICE && step != LinkStep.LOST) move(LinkStep.FAILED)
            release()
        }
        return ok
    }

    /** Asks for one thing. Null if no whole answer came in time. */
    suspend fun read(query: Biokoop.Query, from: Instant, to: Instant): BandReply? {
        val characteristic = writer ?: return null
        val answer = CompletableDeferred<BandReply>()
        waiting = query to answer
        var sent = false
        // Android refuses a write while it is still busy with another one.
        for (attempt in 1..5) {
            sent = write(characteristic, Biokoop.request(query, from, to))
            if (sent) break
            delay(300)
        }
        val reply = if (sent) withTimeoutOrNull(8_000) { answer.await() } else null
        waiting = null
        return reply
    }

    fun close() {
        release()
        move(LinkStep.NONE)
    }

    private fun release() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        writer = null
        ready?.complete(false)
        ready = null
    }

    private fun move(next: LinkStep) {
        step = next
        onStep(next)
    }

    @Suppress("DEPRECATION")
    private fun write(characteristic: BluetoothGattCharacteristic, value: ByteArray): Boolean {
        val line = gatt ?: return false
        val type = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        return if (Build.VERSION.SDK_INT >= 33) {
            line.writeCharacteristic(characteristic, value, type) == 0
        } else {
            characteristic.writeType = type
            characteristic.value = value
            line.writeCharacteristic(characteristic)
        }
    }

    @Suppress("DEPRECATION")
    private fun subscribe(line: BluetoothGatt) {
        val service = line.getService(UUID.fromString(Biokoop.SERVICE))
        val notify = service?.getCharacteristic(UUID.fromString(Biokoop.NOTIFY))
        writer = service?.getCharacteristic(UUID.fromString(Biokoop.WRITE))
        if (notify == null || writer == null) {
            move(LinkStep.NO_SERVICE)
            ready?.complete(false)
            return
        }
        move(LinkStep.SUBSCRIBING)
        line.setCharacteristicNotification(notify, true)
        val descriptor = notify.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
        val asked = descriptor != null && if (Build.VERSION.SDK_INT >= 33) {
            line.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == 0
        } else {
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            line.writeDescriptor(descriptor)
        }
        // Where Kstyle has already subscribed, listening works without the answer to this.
        if (!asked) finish()
    }

    private fun finish() {
        if (step == LinkStep.READY) return
        move(LinkStep.READY)
        ready?.complete(true)
    }

    private fun take(packet: ByteArray) {
        if (Biokoop.isPrivate(packet)) return
        val header = packet.take(4).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        received[header] = (received[header] ?: 0) + 1
        val reply = collector.add(packet) ?: return
        onReply(reply)
        waiting?.let { (query, answer) -> if (Biokoop.answers(packet) == query) answer.complete(reply) }
    }

    private val callback = object : BluetoothGattCallback() {
        private var discovering = false

        override fun onConnectionStateChange(line: BluetoothGatt, code: Int, newState: Int) {
            status = code
            if (newState == BluetoothProfile.STATE_CONNECTED && code == BluetoothGatt.GATT_SUCCESS) {
                discovering = false
                move(LinkStep.FINDING_SERVICE)
                // Long answers need large packets. Where the answer to this never comes, go on anyway.
                if (!line.requestMtu(517)) discover(line)
                else main.postDelayed({ discover(line) }, 3_000)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                move(LinkStep.LOST)
                writer = null
                ready?.complete(false)
            }
        }

        private fun discover(line: BluetoothGatt) {
            if (discovering || line !== gatt) return
            discovering = true
            line.discoverServices()
        }

        override fun onMtuChanged(line: BluetoothGatt, size: Int, code: Int) {
            mtu = size
            discover(line)
        }

        override fun onServicesDiscovered(line: BluetoothGatt, code: Int) {
            status = code
            subscribe(line)
        }

        override fun onDescriptorWrite(line: BluetoothGatt, descriptor: BluetoothGattDescriptor, code: Int) {
            status = code
            finish()
        }

        // Android 13 and newer.
        override fun onCharacteristicChanged(
            line: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid.toString() == Biokoop.NOTIFY) take(value)
        }

        @Deprecated("Used before Android 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(line: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33 && characteristic.uuid.toString() == Biokoop.NOTIFY) {
                characteristic.value?.let { take(it) }
            }
        }
    }
}
