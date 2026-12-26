package com.faresblur.app.services.vpn

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog
import com.faresblur.app.database.EventKind
import com.faresblur.app.database.ProtectionAction
import com.faresblur.app.network.DnsMessage
import com.faresblur.app.network.SafeSearchPolicy
import com.faresblur.app.services.protection_manager.FaresNotifications
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * FARES SAFE WEB ENGINE runtime: a DNS-only VpnService.
 *
 * Design (deliberately *not* a full traffic proxy):
 *  - The tun interface is created with a single /32 route to a virtual resolver
 *    address. Only DNS packets enter the tunnel; all other traffic never leaves
 *    the device through FARES BLUR.
 *  - Queries for blocked domains are answered locally (0.0.0.0 / NXDOMAIN) —
 *    nothing is resolved, so nothing can load.
 *  - Queries for SafeSearch-capable hosts are answered with the provider's safe
 *    edge IP when the user enabled SafeSearch.
 *  - Everything else is relayed to the device's own resolver through a protected
 *    socket, so normal browsing keeps working exactly as before.
 *
 * Honest limits (shown in the UI): DNS-over-HTTPS inside a browser bypasses this
 * layer, and a domain's sub-pages cannot be filtered at DNS level.
 */
class FaresVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.faresblur.app.action.VPN_START"
        const val ACTION_STOP = "com.faresblur.app.action.VPN_STOP"

        private const val VPN_ADDRESS = "10.111.222.1"
        private const val DNS_PORT = 53

        @Volatile
        var isRunning: Boolean = false
            private set

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private val _blockedCount = MutableStateFlow(0L)
        val blockedCount: StateFlow<Long> = _blockedCount.asStateFlow()

        fun start(context: Context): Boolean {
            if (prepare(context) != null) {
                FLog.w("Vpn", "start refused: consent missing")
                return false
            }
            val intent = Intent(context, FaresVpnService::class.java).setAction(ACTION_START)
            return runCatching {
                context.startService(intent)
                true
            }.getOrElse { error ->
                FLog.e("Vpn", "start failed: ${error.message}")
                false
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FaresVpnService::class.java).setAction(ACTION_STOP))
        }
    }

    private var tunInterface: ParcelFileDescriptor? = null
    private var readerThread: Thread? = null
    private var input: FileInputStream? = null
    private var output: FileOutputStream? = null
    private val writeLock = Any()
    private val running = AtomicBoolean(false)
    private val executor = Executors.newFixedThreadPool(3)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Latest settings snapshot, kept fresh by a collector. The packet path
     * reads this volatile field instead of blocking on DataStore for every
     * single DNS query (the previous behaviour stalled lookups under load).
     */
    @Volatile
    private var latestSettings: FaresSettings = FaresSettings()
    private val blocked = AtomicLong()
    private val forwarded = AtomicLong()

    private lateinit var settingsRepository: SettingsRepository
    private val container by lazy { (application as FaresApplication).container }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = container.settingsRepository
        ioScope.launch {
            try {
                settingsRepository.settings.collect { latestSettings = it }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                FLog.w("Vpn", "settings collector stopped: ${error.message}")
            }
        }
        FaresNotifications.ensureChannels(this, FaresNotifications.stringsFor(this, container.currentLanguage()))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel("user request")
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                if (!establish()) {
                    FLog.e("Vpn", "establish failed")
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundIfPossible()
            }
        }
        return START_STICKY
    }

    private fun startForegroundIfPossible() {
        // VpnService itself is exempt from foreground-service type rules; Android
        // already shows the mandatory VPN key notification. We only add our own
        // status notification when it is meaningful.
        runCatching {
            val strings = FaresNotifications.stringsFor(this, container.currentLanguage())
            val count = runBlocking { runCatching { container.blocklistRepository.matcher().size }.getOrDefault(0) }
            val notification = FaresNotifications.vpnNotification(this, strings, count)
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager?.notify(FaresNotifications.ID_VPN, notification)
        }.onFailure { FLog.w("Vpn", "notification failed: ${it.message}") }
    }

    private fun establish(): Boolean {
        if (running.get()) return true
        return runCatching {
            val builder = Builder()
                .setSession("FARES BLUR")
                .addAddress(VPN_ADDRESS, 32)
                .addDnsServer(VPN_ADDRESS)
                .addRoute(VPN_ADDRESS, 32)
                .setMtu(1500)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            val iface = builder.establish() ?: error("VpnService.establish() returned null")
            tunInterface = iface
            input = FileInputStream(iface.fileDescriptor)
            output = FileOutputStream(iface.fileDescriptor)
            running.set(true)
            isRunning = true
            _running.value = true

            readerThread = Thread({ readLoop() }, "fares-dns-tunnel").apply {
                priority = Thread.NORM_PRIORITY
                start()
            }

            runBlocking {
                runCatching { container.blocklistRepository.ensureSeedLoaded() }
                runCatching { container.blocklistRepository.rebuildMatcher() }
                runCatching {
                    container.historyRepository.record(
                        kind = EventKind.SYSTEM,
                        action = ProtectionAction.STARTED,
                        category = "DNS_FILTER",
                        detail = "vpn established",
                    )
                }
            }
            FLog.i("Vpn", "DNS tunnel established at $VPN_ADDRESS")
            true
        }.getOrElse { error ->
            FLog.e("Vpn", "establish error: ${error.message}")
            stopTunnel("establish error")
            false
        }
    }

    private fun readLoop() {
        val buffer = ByteArray(32_767)
        val stream = input ?: return
        while (running.get()) {
            val length = try {
                stream.read(buffer)
            } catch (error: Exception) {
                if (running.get()) FLog.w("Vpn", "tunnel read ended: ${error.message}")
                break
            }
            if (length <= 0) continue
            val packet = buffer.copyOf(length)
            executor.execute { handlePacket(packet, length) }
        }
    }

    private fun handlePacket(packet: ByteArray, length: Int) {
        val datagram = IpPacket.parseUdp(packet, length) ?: return
        if (datagram.destinationPort != DNS_PORT) return

        val query = DnsMessage.parse(datagram.payload) ?: return
        if (query.isResponse) return

        val settings = latestSettings

        // 1) blocked domain
        if (settings.websiteFilterEnabled && container.blocklistRepository.isBlocked(query.name)) {
            val response = if (query.type == DnsMessage.TYPE_A) {
                DnsMessage.buildAddressResponse(query, IpPacket.ZERO_ADDRESS, ttlSeconds = 30)
            } else {
                DnsMessage.buildNxdomain(query)
            }
            writeReply(datagram, response)
            blocked.incrementAndGet()
            _blockedCount.value = blocked.get()
            // Recording touches disk/DB — keep it off the packet thread.
            ioScope.launch {
                runCatching { container.blocklistRepository.recordHit(query.name) }
                runCatching {
                    container.historyRepository.record(
                        kind = EventKind.WEBSITE,
                        action = ProtectionAction.BLOCKED,
                        appPackage = com.faresblur.app.monitoring.ForegroundAppTracker.snapshot(),
                        category = "DOMAIN",
                        confidence = 1f,
                        detail = query.name.take(80),
                        throttleMillis = 2_000L,
                    )
                }
            }
            showBlockingPageIfUseful(settings, query.name)
            FLog.d("Vpn", "blocked ${query.name}")
            return
        }

        // 2) forced SafeSearch
        if (settings.safeSearchEnabled && query.type == DnsMessage.TYPE_A) {
            val directive = SafeSearchPolicy.directiveFor(query.name)
            val forced = directive?.let { IpPacket.ipv4Of(it.forcedIpv4) }
            if (forced != null) {
                writeReply(datagram, DnsMessage.buildAddressResponse(query, forced, ttlSeconds = 300))
                return
            }
        }

        // 3) transparent forward
        forward(datagram, query)
    }

    /**
     * "Blocking page" layer: when a blocked lookup happens inside a known browser,
     * the DNS filter cannot render anything itself, so the protective overlay
     * shows an explicit block notice for a few seconds. This is the honest maximum
     * at DNS level (DNS cannot rewrite HTTPS content).
     */
    private fun showBlockingPageIfUseful(
        settings: com.faresblur.app.settings.FaresSettings,
        host: String,
    ) {
        if (!settings.showBlockPage) return
        val foreground = com.faresblur.app.monitoring.ForegroundAppTracker.snapshot() ?: return
        val app = com.faresblur.app.features.social_protection.SocialAppRegistry.find(foreground) ?: return
        if (app.category != com.faresblur.app.features.social_protection.AppCategory.BROWSER) return
        val overlay = container.overlayManager
        if (!overlay.canDrawOverlays()) return
        if (overlay.state.value.reason == com.faresblur.app.blur.BlurOverlayManager.OverlayReason.BLOCKED_SITE) return
        overlay.show(
            snapshot = null,
            intensity = com.faresblur.app.blur.BlurIntensity.of(settings.blurIntensity),
            reason = com.faresblur.app.blur.BlurOverlayManager.OverlayReason.BLOCKED_SITE,
            packageName = foreground,
            blockPage = true,
            autoHideSeconds = 5,
        )
        FLog.d("Vpn", "blocking page shown for ${host.take(60)}")
    }

    private fun forward(datagram: IpPacket.UdpDatagram, query: DnsMessage.Query) {
        val upstream = resolveUpstream() ?: run {
            writeReply(datagram, DnsMessage.buildServfail(query))
            return
        }
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            // Keep our own resolver traffic out of the tunnel.
            protect(socket)
            socket.soTimeout = 4_000
            socket.send(
                DatagramPacket(
                    datagram.payload,
                    datagram.payload.size,
                    upstream,
                    DNS_PORT,
                ),
            )
            val responseBuffer = ByteArray(4_096)
            val response = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(response)
            val payload = response.data.copyOfRange(response.offset, response.offset + response.length)
            writeReply(datagram, payload)
            forwarded.incrementAndGet()
        } catch (error: Exception) {
            FLog.w("Vpn", "forward failed for ${query.name}: ${error.message}")
            writeReply(datagram, DnsMessage.buildServfail(query))
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun writeReply(request: IpPacket.UdpDatagram, payload: ByteArray) {
        val packet = IpPacket.buildUdpReply(request, payload)
        synchronized(writeLock) {
            try {
                output?.write(packet)
                output?.flush()
            } catch (error: Exception) {
                FLog.w("Vpn", "tunnel write failed: ${error.message}")
            }
        }
    }

    private fun resolveUpstream(): InetAddress? = runCatching {
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val active = connectivity?.activeNetwork
        val properties = active?.let { connectivity.getLinkProperties(it) }
        val ipv4 = properties?.dnsServers?.filterIsInstance<Inet4Address>()?.firstOrNull()
        ipv4 ?: InetAddress.getByName("1.1.1.1")
    }.getOrElse { InetAddress.getByName("1.1.1.1") }

    override fun onRevoke() {
        FLog.w("Vpn", "VPN revoked by system/user")
        stopTunnel("revoked")
        runCatching {
            val strings = FaresNotifications.stringsFor(this, container.currentLanguage())
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager?.notify(
                FaresNotifications.ID_ALERT,
                FaresNotifications.vpnStoppedAlert(this, strings),
            )
        }
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel("service destroyed")
        ioScope.cancel()
        super.onDestroy()
    }

    private fun stopTunnel(reason: String) {
        if (!running.getAndSet(false)) return
        isRunning = false
        _running.value = false
        runCatching { readerThread?.interrupt() }
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { tunInterface?.close() }
        runCatching { executor.shutdownNow() }
        input = null
        output = null
        tunInterface = null
        runBlocking {
            runCatching {
                container.historyRepository.record(
                    kind = EventKind.SYSTEM,
                    action = ProtectionAction.STOPPED,
                    category = "DNS_FILTER",
                    detail = reason.take(80),
                )
            }
        }
        FLog.i("Vpn", "DNS tunnel stopped: $reason")
    }

}
