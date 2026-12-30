package com.rui.zteplus.mate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class ScannedRouter(
    val host: String,
    val model: String,
    val version: String,
    val setupRequired: Boolean,
    val authenticated: Boolean,
) {
    val info: String
        get() = "${model.ifBlank { "ZTE 路由器" }} · ZTEPlus ${version.ifBlank { "?" }}"
}

sealed interface ScanEvent {
    data class Progress(val done: Int, val total: Int) : ScanEvent
    data class Done(val routers: List<ScannedRouter>) : ScanEvent
}

/**
 * 扫描手机所在局域网（/24）内开放 ZTEPlus 面板端口、且 /api/v1/auth/state 返回有效 ZTEPlus 状态的路由器。
 */
object LanScanner {
    const val DEFAULT_PORT = 9099
    private const val CONCURRENCY = 64

    private data class Subnet(val prefix: String, val selfIp: String?)

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(900, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .callTimeout(1800, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    /** 手机当前所有可用的局域网 IPv4 网段（跳过回环、蜂窝、VPN 等接口）。 */
    fun localSubnets(): List<String> = collectSubnets().map { "${it.prefix}.0/24" }

    private fun collectSubnets(): List<Subnet> {
        val result = LinkedHashMap<String, Subnet>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return emptyList()
        for (nif in Collections.list(interfaces)) {
            val up = runCatching { nif.isUp }.getOrDefault(false)
            val loopback = runCatching { nif.isLoopback }.getOrDefault(true)
            if (!up || loopback) continue
            val name = nif.name.lowercase()
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") ||
                name.startsWith("ppp") || name.startsWith("dummy") || name.startsWith("p2p")
            ) continue
            for (addr in Collections.list(nif.inetAddresses)) {
                if (addr !is Inet4Address || addr.isLoopbackAddress || !addr.isSiteLocalAddress) continue
                val b = addr.address
                val o0 = b[0].toInt() and 0xFF
                val o1 = b[1].toInt() and 0xFF
                if (o0 == 169 && o1 == 254) continue // link-local
                val prefix = "$o0.$o1.${b[2].toInt() and 0xFF}"
                result.putIfAbsent(prefix, Subnet(prefix, addr.hostAddress))
            }
        }
        return result.values.toList()
    }

    /**
     * 逐台探测并发射进度，最终以 [ScanEvent.Done] 结束。收集该 Flow 的协程被取消时扫描立即停止。
     */
    fun scan(port: Int = DEFAULT_PORT): Flow<ScanEvent> = channelFlow {
        val targets = ArrayList<String>()
        for (subnet in collectSubnets()) {
            for (i in 1..254) {
                val ip = "${subnet.prefix}.$i"
                if (ip != subnet.selfIp) targets.add(ip)
            }
        }
        val total = targets.size
        if (total == 0) {
            send(ScanEvent.Done(emptyList()))
            return@channelFlow
        }
        val done = AtomicInteger(0)
        val found = Collections.synchronizedList(mutableListOf<ScannedRouter>())
        val gate = Semaphore(CONCURRENCY)
        coroutineScope {
            targets.forEach { ip ->
                launch(Dispatchers.IO) {
                    gate.withPermit {
                        val router = probe(ip, port)
                        if (router != null) {
                            found.add(router)
                            send(ScanEvent.Progress(done.incrementAndGet(), total))
                        } else {
                            val d = done.incrementAndGet()
                            if (d % 8 == 0) send(ScanEvent.Progress(d, total))
                        }
                    }
                }
            }
        }
        send(ScanEvent.Done(found.sortedBy { it.host }))
    }

    private fun portOpen(ip: String, port: Int): Boolean = try {
        Socket().use { s ->
            s.connect(InetSocketAddress(ip, port), 260)
            true
        }
    } catch (_: Exception) {
        false
    }

    private fun probe(ip: String, port: Int): ScannedRouter? {
        if (!portOpen(ip, port)) return null
        return try {
            val req = Request.Builder()
                .url("http://$ip:$port/api/v1/auth/state")
                .header("Accept", "application/json")
                .build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string() ?: return null
                val j = runCatching { JSONObject(raw) }.getOrNull() ?: return null
                // ZTEPlus 的 auth/state 一定包含这三个字段，其他同端口服务不会被误判
                if (!j.has("version") || !j.has("authenticated") || !j.has("setup_required")) return null
                ScannedRouter(
                    host = "http://$ip:$port",
                    model = j.optString("model"),
                    version = j.optString("version"),
                    setupRequired = j.optBoolean("setup_required"),
                    authenticated = j.optBoolean("authenticated"),
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
