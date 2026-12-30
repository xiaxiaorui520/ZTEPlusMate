package com.rui.zteplus.mate

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.str(key: String, def: String = ""): String =
    if (isNull(key)) def else optString(key, def)
internal fun JSONObject.num(key: String, def: Double = 0.0): Double =
    if (isNull(key)) def else optDouble(key, def)
internal fun JSONObject.integer(key: String, def: Int = 0): Int =
    if (isNull(key)) def else optInt(key, def)
internal fun JSONObject.longNum(key: String, def: Long = 0L): Long =
    if (isNull(key)) def else optLong(key, def)
internal fun JSONObject.bool(key: String, def: Boolean = false): Boolean =
    if (isNull(key)) def else optBoolean(key, def)
internal fun JSONObject.obj(key: String): JSONObject? = optJSONObject(key)
internal fun JSONObject.arr(key: String): JSONArray? = optJSONArray(key)
internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
internal fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { optString(it) }

data class AuthState(val setupRequired: Boolean, val authenticated: Boolean, val version: String, val model: String) {
    companion object {
        fun from(j: JSONObject) = AuthState(
            j.bool("setup_required"), j.bool("authenticated"), j.str("version"), j.str("model")
        )
    }
}

data class LoginResult(val csrfToken: String, val username: String, val remember: String, val version: String, val expiresAt: String) {
    companion object {
        fun from(j: JSONObject) = LoginResult(
            j.str("csrf_token"), j.str("username"), j.str("remember"), j.str("version"), j.str("expires_at")
        )
    }
}

data class WanInfo(
    val iface: String, val rxBps: Long, val txBps: Long,
    val rxTotal: Long, val txTotal: Long, val dailyRx: Long, val dailyTx: Long,
    val conntrack: Int, val pcdnAlert: Boolean, val uploadRatio: Double
)

data class MeshNode(
    val id: String, val name: String, val model: String, val mac: String,
    val online: Boolean, val backhaul: String, val interfaceName: String,
    val portLabel: String, val linkMbps: Int, val clientCount: Int,
    val uptimeSeconds: Long, val hops: Int
)

data class MeshInfo(val enabled: Boolean, val role: String, val onlineCount: Int, val totalCount: Int, val mainClients: Int, val nodes: List<MeshNode>)

data class AdblockInfo(
    val enabled: Boolean, val paused: Boolean, val pauseRemaining: Int,
    val realRunning: Boolean, val captureActive: Boolean, val blockMode: String,
    val blockedToday: Int, val allowedToday: Int, val errorsToday: Int,
    val blocklistDomains: Int, val whitelistDomains: Int, val blacklistDomains: Int,
    val lists: List<String>
) {
    companion object {
        fun from(j: JSONObject) = AdblockInfo(
            enabled = j.bool("enabled"), paused = j.bool("paused"),
            pauseRemaining = j.integer("pause_remaining_seconds"),
            realRunning = j.bool("real_running"), captureActive = j.bool("capture_active"),
            blockMode = j.str("block_mode"), blockedToday = j.integer("blocked_today"),
            allowedToday = j.integer("allowed_today"), errorsToday = j.integer("errors_today"),
            blocklistDomains = j.integer("blocklist_domains"),
            whitelistDomains = j.integer("whitelist_domains"),
            blacklistDomains = j.integer("blacklist_domains"),
            lists = j.arr("lists")?.strings() ?: emptyList()
        )
    }
}

data class RadioInfo(val iface: String, val band: String, val channel: Int, val widthMhz: Int, val txPowerDbm: Int, val clientCount: Int, val mlo: Boolean)
data class PortInfo(val name: String, val maxSpeedMbps: Int, val role: String, val linkUp: Boolean)

data class Status(
    val version: String, val build: String, val uptimeSeconds: Long, val mode: String,
    val safeMode: Boolean, val time: String,
    val wan: WanInfo, val mesh: MeshInfo, val adblock: AdblockInfo,
    val devicesTotal: Int, val devicesOnline: Int,
    val pluginsInstalled: Int, val pluginsRunning: Int, val memoryCapMb: Int, val memoryUsedMb: Int,
    val pluginFreeBytes: Long, val runtimeFreeBytes: Long,
    val pluginTotalBytes: Long, val pluginInstalledBytes: Long, val platformFreeBytes: Long,
    val stewards: List<StewardInfo>, val wans: List<WanInterfaceInfo>
) {
    companion object {
        fun from(j: JSONObject): Status {
            val w = j.obj("wan")
            val m = j.obj("mesh")
            val a = j.obj("adblock")
            val d = j.obj("devices")
            val p = j.obj("plugins")
            val s = j.obj("storage")
            return Status(
                version = j.str("version"),
                build = j.str("build"),
                uptimeSeconds = j.longNum("uptime_seconds"),
                mode = j.str("mode"),
                safeMode = j.bool("safe_mode"),
                time = j.str("time"),
                wan = WanInfo(
                    iface = w?.str("iface") ?: "",
                    rxBps = w?.longNum("rx_bps") ?: 0,
                    txBps = w?.longNum("tx_bps") ?: 0,
                    rxTotal = w?.longNum("rx_bytes_total") ?: 0,
                    txTotal = w?.longNum("tx_bytes_total") ?: 0,
                    dailyRx = w?.longNum("daily_rx_bytes") ?: 0,
                    dailyTx = w?.longNum("daily_tx_bytes") ?: 0,
                    conntrack = w?.integer("conntrack_entries") ?: 0,
                    pcdnAlert = w?.bool("pcdn_alert") ?: false,
                    uploadRatio = w?.num("upload_download_ratio") ?: 0.0
                ),
                mesh = MeshInfo(
                    enabled = m?.bool("enabled") ?: false,
                    role = m?.str("role") ?: "",
                    onlineCount = m?.integer("online_count") ?: 0,
                    totalCount = m?.integer("total_count") ?: 0,
                    mainClients = m?.integer("main_clients") ?: 0,
                    nodes = (m?.arr("nodes")?.objects() ?: emptyList()).map {
                        MeshNode(
                            it.str("id"), it.str("name"), it.str("model"), it.str("mac"),
                            it.bool("online"), it.str("backhaul"), it.str("interface"),
                            it.str("port_label"), it.integer("link_mbps"), it.integer("client_count"),
                            it.longNum("uptime_seconds"), it.integer("hops")
                        )
                    }
                ),
                adblock = AdblockInfo(
                    enabled = a?.bool("enabled") ?: false,
                    paused = a?.bool("paused") ?: false,
                    pauseRemaining = a?.integer("pause_remaining_seconds") ?: 0,
                    realRunning = a?.bool("real_running") ?: false,
                    captureActive = a?.bool("capture_active") ?: false,
                    blockMode = a?.str("block_mode") ?: "",
                    blockedToday = a?.integer("blocked_today") ?: 0,
                    allowedToday = a?.integer("allowed_today") ?: 0,
                    errorsToday = a?.integer("errors_today") ?: 0,
                    blocklistDomains = a?.integer("blocklist_domains") ?: 0,
                    whitelistDomains = a?.integer("whitelist_domains") ?: 0,
                    blacklistDomains = a?.integer("blacklist_domains") ?: 0,
                    lists = a?.arr("lists")?.strings() ?: emptyList()
                ),
                devicesTotal = d?.integer("total") ?: 0,
                devicesOnline = d?.integer("online") ?: 0,
                pluginsInstalled = p?.integer("installed") ?: 0,
                pluginsRunning = p?.integer("running") ?: 0,
                memoryCapMb = p?.integer("memory_cap_mb") ?: 0,
                memoryUsedMb = p?.integer("memory_used_mb") ?: 0,
                pluginFreeBytes = s?.longNum("plugin_free_bytes") ?: 0,
                runtimeFreeBytes = s?.longNum("runtime_free_bytes") ?: 0,
                pluginTotalBytes = s?.longNum("plugin_total_bytes") ?: 0,
                pluginInstalledBytes = s?.longNum("plugin_installed_bytes") ?: 0,
                platformFreeBytes = s?.longNum("platform_free_bytes") ?: 0,
                stewards = j.arr("stewards")?.objects()?.map {
                    StewardInfo(it.str("id"), it.str("name"), it.bool("enabled"), it.str("state"), it.str("summary"))
                } ?: emptyList(),
                wans = j.arr("wans")?.objects()?.map {
                    WanInterfaceInfo(
                        it.str("id"), it.str("name"), it.bool("up"),
                        it.longNum("rx_bps"), it.longNum("tx_bps"), it.str("ipv4"), it.str("ipv6")
                    )
                } ?: emptyList()
            )
        }
    }
}

data class StewardInfo(val id: String, val name: String, val enabled: Boolean, val state: String, val summary: String)
data class WanInterfaceInfo(val id: String, val name: String, val up: Boolean, val rxBps: Long, val txBps: Long, val ipv4: String, val ipv6: String)

data class SystemInfo(
    val firmware: String, val model: String, val kernel: String, val apiVersion: String,
    val cpuName: String, val cpuCores: Int, val ramMb: Int, val flashMb: Int,
    val memTotalBytes: Long, val uptimeSeconds: Long,
    val ports: List<PortInfo>, val radios: List<RadioInfo>,
    val usbPresent: Boolean, val usbPorts: Int, val features: Map<String, Boolean>
) {
    companion object {
        fun from(j: JSONObject): SystemInfo {
            val hw = j.obj("hardware")
            val f = j.obj("features")
            return SystemInfo(
                firmware = j.str("firmware"), model = j.str("model"), kernel = j.str("kernel"),
                apiVersion = j.str("api_version"),
                cpuName = hw?.str("cpu_name") ?: "", cpuCores = hw?.integer("cpu_cores") ?: 0,
                ramMb = hw?.integer("ram_mb") ?: 0, flashMb = hw?.integer("flash_mb") ?: 0,
                memTotalBytes = hw?.longNum("mem_total_bytes") ?: 0,
                uptimeSeconds = j.longNum("uptime_seconds"),
                ports = hw?.arr("ports")?.objects()?.map {
                    PortInfo(it.str("name"), it.integer("max_speed_mbps"), it.str("role"), it.bool("link_up"))
                } ?: emptyList(),
                radios = hw?.arr("radios")?.objects()?.map {
                    RadioInfo(it.str("iface"), it.str("band"), it.integer("channel"), it.integer("width_mhz"),
                        it.integer("tx_power_dbm"), it.integer("client_count"), it.bool("mlo"))
                } ?: emptyList(),
                usbPresent = hw?.obj("usb")?.bool("present") ?: false,
                usbPorts = hw?.obj("usb")?.integer("ports") ?: 0,
                features = f?.keys()?.asSequence()?.associateWith { f.bool(it) } ?: emptyMap()
            )
        }
    }
}

data class Device(
    val mac: String, val ip: String, val hostname: String, val alias: String,
    val icon: String, val role: String, val vendor: String, val interfaceName: String,
    val connectionType: String, val wifiBand: String, val ipv6: String,
    val online: Boolean, val known: Boolean, val lastSeen: String,
    val uptimeSeconds: Long, val signalDbm: Int, val linkMbps: Double,
    val wifiMode: String, val rxBps: Long, val txBps: Long, val connCount: Int,
    val internetPaused: Boolean, val pauseUntil: String, val adblockBypass: Boolean,
    val smartHome: Boolean, val uuCoexist: Boolean
) {
    val displayName: String get() = alias.ifBlank { hostname.ifBlank { vendor.ifBlank { ip.ifBlank { mac } } } }
    companion object {
        fun from(j: JSONObject) = Device(
            mac = j.str("mac"), ip = j.str("ip"), hostname = j.str("hostname"),
            alias = j.str("alias"), icon = j.str("icon"), role = j.str("role"),
            vendor = j.str("vendor"), interfaceName = j.str("interface"),
            connectionType = j.str("connection_type"), wifiBand = j.str("wifi_band"),
            ipv6 = j.str("ipv6"), online = j.bool("online"), known = j.bool("known"),
            lastSeen = j.str("last_seen"), uptimeSeconds = j.longNum("uptime_seconds"),
            signalDbm = j.integer("signal_dbm"), linkMbps = j.num("link_mbps"),
            wifiMode = j.str("wifi_mode"), rxBps = j.longNum("rx_bps"), txBps = j.longNum("tx_bps"),
            connCount = j.integer("conn_count"), internetPaused = j.bool("internet_paused"),
            pauseUntil = j.str("pause_until"), adblockBypass = j.bool("adblock_bypass"),
            smartHome = j.bool("smart_home"), uuCoexist = j.bool("uu_coexist")
        )
    }
}

data class LiveSample(val time: String, val rxBps: Long, val txBps: Long, val cpuPercent: Double, val memTotalBytes: Long, val memAvailableBytes: Long, val conntrackEntries: Int)
data class HistoryPoint(val time: String, val rxBytes: Long, val txBytes: Long, val sampledSeconds: Double = 0.0)
data class TrafficDevice(
    val mac: String, val name: String, val ip: String, val vendor: String,
    val online: Boolean, val rxBytes: Long, val txBytes: Long, val totalBytes: Long,
    val uploadRatio: Double, val pcdnSuspect: Boolean, val daysActive: Int, val source: String
) {
    companion object {
        fun from(j: JSONObject) = TrafficDevice(
            j.str("mac"), j.str("name"), j.str("ip"), j.str("vendor"),
            j.bool("online"), j.longNum("rx_bytes"), j.longNum("tx_bytes"), j.longNum("total_bytes"),
            j.num("upload_ratio"), j.bool("pcdn_suspect"), j.integer("days_active"), j.str("source")
        )
    }
}

data class DnsConfig(
    val strategy: String, val cacheEnabled: Boolean, val cacheSize: Int,
    val antiPollution: Boolean, val antiDot: Boolean, val quicReject: Boolean,
    val upstreams: List<String>, val hostsCount: Int
) {
    companion object {
        fun from(j: JSONObject): DnsConfig {
            val c = j.obj("config") ?: j
            return DnsConfig(
                strategy = c.str("strategy"), cacheEnabled = c.bool("cache_enabled"),
                cacheSize = c.integer("cache_size"), antiPollution = c.bool("anti_pollution"),
                antiDot = c.bool("anti_dot"), quicReject = c.bool("quic_reject"),
                upstreams = c.arr("upstreams")?.strings() ?: emptyList(),
                hostsCount = c.arr("hosts")?.length() ?: 0
            )
        }
    }
}

data class RpkgItem(
    val id: String, val name: String, val version: String, val description: String,
    val author: String, val state: String, val running: Boolean, val autostart: Boolean,
    val rssBytes: Long, val signatureStatus: String, val canAutoUpdate: Boolean,
    val webUiTitle: String,
    val kind: String = "service",
    val webUiPath: String = "",
    val directUiUrl: String = "",
    val runtimeSummary: String = "",
    val dnsActive: Boolean = false,
    val redirectActive: Boolean = false,
    val activeDnsPort: Long = 0,
    val activeRedirectTcp: Long = 0,
    val mcpEnabled: Boolean = false,
    val networkDnsScope: String = "off",
    val networkRedirectScope: String = "off",
    val menuActions: List<Pair<String, String>> = emptyList()
) {
    val hasUi: Boolean get() = webUiPath.isNotBlank() && (running || kind == "page")
    val isRuntime: Boolean get() = kind == "runtime"
    val isPage: Boolean get() = kind == "page"
    val canOperate: Boolean get() = !isRuntime && !isPage
    val canConfigure: Boolean get() = !isRuntime
    companion object {
        fun from(j: JSONObject): RpkgItem {
            val mf = j.obj("manifest") ?: JSONObject()
            val ui = mf.obj("web_ui")
            val net = j.obj("network_status")
            val netCfg = j.obj("network_config")
            val summary = j.obj("runtime_summary")
            val acts = mf.arr("actions")?.objects() ?: emptyList()
            return RpkgItem(
                id = j.str("id", mf.str("id")), name = mf.str("name"), version = mf.str("version"),
                description = mf.str("description"), author = mf.str("author"),
                state = j.str("state"), running = j.bool("running"), autostart = j.bool("autostart"),
                rssBytes = j.longNum("rss_bytes"), signatureStatus = j.str("signature_status"),
                canAutoUpdate = j.bool("can_auto_update"), webUiTitle = ui?.str("title") ?: "",
                kind = mf.str("kind", "service"),
                webUiPath = j.str("web_ui_path"), directUiUrl = j.str("direct_ui_url"),
                runtimeSummary = summary?.str("text") ?: "",
                dnsActive = net?.bool("dns_active") ?: false,
                redirectActive = net?.bool("redirect_active") ?: false,
                activeDnsPort = j.longNum("active_dns_port"),
                activeRedirectTcp = j.longNum("active_redirect_tcp"),
                mcpEnabled = j.bool("mcp_enabled"),
                networkDnsScope = netCfg?.str("dns_scope", "off") ?: "off",
                networkRedirectScope = netCfg?.str("redirect_scope", "off") ?: "off",
                menuActions = acts.map { it.str("id") to it.str("label", it.str("id")) }
            )
        }
    }
}

data class Snapshot(val id: String, val name: String, val note: String, val createdAt: String, val pinned: Boolean, val sizeBytes: Long)
data class HealthInfo(val status: String, val mode: String, val safeMode: Boolean, val secGuard: Boolean)
data class NotificationChannel(val id: String, val enabled: Boolean, val target: String)

data class DnsHost(val domain: String, val ip: String, val enabled: Boolean = true) {
    companion object {
        fun from(j: JSONObject) = DnsHost(j.str("domain"), j.str("ip"), j.bool("enabled", true))
        fun toJson(h: DnsHost) = JSONObject().put("domain", h.domain).put("ip", h.ip).put("enabled", h.enabled)
    }
}

data class DnsPreset(val id: String, val name: String, val address: String, val role: String,
                     val protocol: String, val note: String, val provider: String) {
    companion object {
        fun from(j: JSONObject) = DnsPreset(j.str("id"), j.str("name"), j.str("address"),
            j.str("role"), j.str("protocol"), j.str("note"), j.str("provider"))
    }
}

data class UpstreamHealth(val id: String, val name: String, val address: String,
                          val queries: Int, val errors: Int, val ewmaMs: Double, val lastError: String) {
    companion object {
        fun from(j: JSONObject) = UpstreamHealth(j.str("id"), j.str("name"), j.str("address"),
            j.integer("queries"), j.integer("errors"), j.num("ewma_ms"), j.str("last_error"))
    }
}

data class FeedSource(val key: String, val preset: String, val url: String, val count: Int,
                      val exceptions: Int, val hours: Int, val online: Boolean,
                      val updated: String, val nextRefresh: String, val enabled: Boolean, val bytes: Long) {
    companion object {
        fun from(key: String, j: JSONObject) = FeedSource(
            key = key,
            preset = j.str("preset"),
            url = j.str("url"),
            count = j.integer("count"),
            exceptions = j.integer("exceptions"),
            hours = j.integer("hours"),
            online = j.bool("online", j.integer("count") > 0),
            updated = j.str("updated"),
            nextRefresh = j.str("next_refresh"),
            enabled = j.integer("count") > 0 || j.bool("online"),
            bytes = j.longNum("bytes")
        )
    }
}

data class FeedPreset(val id: String, val name: String, val description: String,
                      val url: String, val recommended: Boolean, val hours: Int) {
    companion object {
        fun from(j: JSONObject) = FeedPreset(j.str("id"), j.str("name"), j.str("description"),
            j.str("url"), j.bool("recommended"), j.integer("hours"))
    }
}

data class MarketRepo(val fullName: String, val description: String, val stars: Int,
                      val updatedAt: String, val htmlUrl: String) {
    companion object {
        fun from(j: JSONObject) = MarketRepo(j.str("full_name"), j.str("description"),
            j.integer("stargazers_count"), j.str("updated_at"), j.str("html_url"))
    }
}

internal data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
internal data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
internal data class Tuple6<A, B, C, D, E, F>(val a: A, val b: B, val c: C, val d: D, val e: E, val f: F)
