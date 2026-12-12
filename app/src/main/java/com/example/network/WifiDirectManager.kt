package com.example.network

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WifiDirectPeerItem(
    val deviceName: String,
    val deviceAddress: String,
    val statusTextFa: String
)

data class WifiDirectState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val isDiscovering: Boolean = false,
    val peers: List<WifiDirectPeerItem> = emptyList(),
    val isConnected: Boolean = false,
    val isGroupOwner: Boolean = false,
    val groupOwnerAddress: String? = null,
    val statusNoteFa: String = "آماده اتصال مستقیم Wi-Fi Direct"
)

class WifiDirectManager(private val context: Context) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false

    private val _state = MutableStateFlow(WifiDirectState(isSupported = manager != null))
    val state: StateFlow<WifiDirectState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val p2pState = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    val enabled = p2pState == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    _state.value = _state.value.copy(
                        isEnabled = enabled,
                        statusNoteFa = if (enabled) "Wi-Fi Direct فعال است." else "لطفاً Wi-Fi دستگاه را روشن کنید."
                    )
                }

                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    val ch = channel ?: return
                    runCatching {
                        manager?.requestPeers(ch) { peerList ->
                            val mapped = peerList.deviceList.map { dev ->
                                WifiDirectPeerItem(
                                    deviceName = dev.deviceName.ifBlank { "دستگاه اندرویدی" },
                                    deviceAddress = dev.deviceAddress,
                                    statusTextFa = statusToFa(dev.status)
                                )
                            }
                            _state.value = _state.value.copy(
                                peers = mapped,
                                statusNoteFa = if (mapped.isEmpty()) "دستگاهی در اطراف پیدا نشد." else "${mapped.size} دستگاه پیدا شد."
                            )
                        }
                    }
                }

                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    val ch = channel ?: return
                    runCatching {
                        manager?.requestConnectionInfo(ch) { info: WifiP2pInfo? ->
                            if (info != null && info.groupFormed) {
                                _state.value = _state.value.copy(
                                    isConnected = true,
                                    isGroupOwner = info.isGroupOwner,
                                    groupOwnerAddress = info.groupOwnerAddress?.hostAddress,
                                    statusNoteFa = if (info.isGroupOwner) {
                                        "گروه Wi-Fi Direct ساخته شد (شما میزبان شبکه هستید)"
                                    } else {
                                        "اتصال به میزبان Wi-Fi Direct برقرار شد (${info.groupOwnerAddress?.hostAddress})"
                                    }
                                )
                            } else {
                                _state.value = _state.value.copy(
                                    isConnected = false,
                                    isGroupOwner = false,
                                    groupOwnerAddress = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun initialize() {
        if (manager == null || receiverRegistered) return
        channel = manager.initialize(context, Looper.getMainLooper(), null)
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        receiverRegistered = true
    }

    @SuppressLint("MissingPermission")
    fun createGroupAsHost() {
        initialize()
        val ch = channel ?: return
        runCatching {
            manager?.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.value = _state.value.copy(statusNoteFa = "گروه Wi-Fi Direct ایجاد شد؛ سایر دستگاه‌ها متصل شوند.")
                }

                override fun onFailure(reason: Int) {
                    _state.value = _state.value.copy(statusNoteFa = "خطا در ایجاد گروه Wi-Fi Direct (کد $reason)")
                }
            })
        }
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        initialize()
        val ch = channel ?: return
        _state.value = _state.value.copy(isDiscovering = true, statusNoteFa = "در حال جست‌وجوی دستگاه‌های نزدیک...")
        runCatching {
            manager?.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.value = _state.value.copy(isDiscovering = false)
                }

                override fun onFailure(reason: Int) {
                    _state.value = _state.value.copy(
                        isDiscovering = false,
                        statusNoteFa = "جست‌وجوی Wi-Fi Direct ناموفق بود (کد $reason). مجوز دستگاه‌های نزدیک را بررسی کنید."
                    )
                }
            })
        }.onFailure {
            _state.value = _state.value.copy(isDiscovering = false, statusNoteFa = "مجوز Wi-Fi Direct صادر نشده است.")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(deviceAddress: String) {
        initialize()
        val ch = channel ?: return
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
        }
        runCatching {
            manager?.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.value = _state.value.copy(statusNoteFa = "درخواست اتصال Wi-Fi Direct ارسال شد...")
                }

                override fun onFailure(reason: Int) {
                    _state.value = _state.value.copy(statusNoteFa = "اتصال Wi-Fi Direct برقرار نشد (کد $reason)")
                }
            })
        }
    }

    fun shutdown() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        val ch = channel
        if (ch != null) {
            runCatching { manager?.removeGroup(ch, null) }
        }
    }

    private fun statusToFa(status: Int): String = when (status) {
        WifiP2pDevice.AVAILABLE -> "در دسترس"
        WifiP2pDevice.INVITED -> "دعوت‌شده"
        WifiP2pDevice.CONNECTED -> "متصل"
        WifiP2pDevice.FAILED -> "ناموفق"
        else -> "نامشخص"
    }
}
