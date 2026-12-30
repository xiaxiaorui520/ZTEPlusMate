package com.rui.zteplus.mate

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(val code: String?, msg: String) : Exception(msg)

object ZteApi {
    private const val PREFS = "zteplus_mate_prefs"
    private const val KEY_HOST = "host"
    private const val KEY_PASSWORD = "password"
    private const val KEY_REMEMBER = "remember"
    private const val KEY_COOKIE = "cookie"
    private const val KEY_CSRF = "csrf"
    private const val DEFAULT_HOST = ""

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context
    private var client: OkHttpClient? = null
    var baseUrl: String = DEFAULT_HOST
        private set
    var csrfToken: String = ""
        private set
    val savedHost: String get() = prefs.getString(KEY_HOST, DEFAULT_HOST) ?: DEFAULT_HOST
    val savedPassword: String get() = prefs.getString(KEY_PASSWORD, "") ?: ""
    val savedRemember: String get() = prefs.getString(KEY_REMEMBER, "30d") ?: "30d"
    val hasSession: Boolean get() = !prefs.getString(KEY_COOKIE, "").isNullOrBlank()
    fun sessionCookie(): String = prefs.getString(KEY_COOKIE, "") ?: ""

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        baseUrl = savedHost
        csrfToken = prefs.getString(KEY_CSRF, "") ?: ""
        val jar = object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val session = cookies.firstOrNull { it.name == "zteplus_session" }
                if (session != null) {
                    prefs.edit().putString(KEY_COOKIE, session.toString()).apply()
                } else if (cookies.any { it.expiresAt <= System.currentTimeMillis() }) {
                    prefs.edit().remove(KEY_COOKIE).apply()
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                val raw = prefs.getString(KEY_COOKIE, "") ?: return emptyList()
                return Cookie.parse(url, raw)?.let { listOf(it) } ?: emptyList()
            }
        }
        client = OkHttpClient.Builder()
            .cookieJar(jar)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun setConnection(host: String, password: String, remember: String) {
        var h = host.trim().trimEnd('/')
        if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://$h"
        baseUrl = h
        prefs.edit().putString(KEY_HOST, h).putString(KEY_PASSWORD, password).putString(KEY_REMEMBER, remember).apply()
    }

    private fun http(): OkHttpClient = client ?: throw IllegalStateException("ZteApi not initialized")

    private fun endpoint(path: String): String = "$baseUrl/api/v1$path"

    private fun parseBody(raw: String): JSONObject {
        return try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw ApiException("invalid_json", "后台返回了非 JSON 数据（可能不是 ZTEPlus 后台）")
        }
    }

    private fun errorFrom(raw: String, code: Int): ApiException {
        return try {
            val j = JSONObject(raw)
            val err = j.optJSONObject("error")
            val msg = err?.optString("message") ?: j.optString("message") ?: "请求失败"
            ApiException(err?.optString("code") ?: j.optString("code"), msg)
        } catch (e: Exception) {
            ApiException("http_$code", "服务器返回 $code")
        }
    }

    fun authState(): AuthState {
        val r = requestRaw("GET", "/auth/state", null, false)
        return AuthState.from(parseBody(r))
    }

    fun login(password: String, remember: String): LoginResult {
        val body = JSONObject().put("password", password).put("remember", remember)
        val raw = requestRaw("POST", "/auth/login", body, false)
        val res = LoginResult.from(parseBody(raw))
        csrfToken = res.csrfToken
        prefs.edit().putString(KEY_CSRF, csrfToken).apply()
        return res
    }

    fun restoreSession(): LoginResult? {
        if (!hasSession) return null
        return try {
            val raw = requestRaw("GET", "/auth/session", null, false)
            val j = parseBody(raw)
            if (!j.bool("authenticated")) return null
            val res = LoginResult.from(j)
            csrfToken = res.csrfToken
            prefs.edit().putString(KEY_CSRF, csrfToken).apply()
            res
        } catch (e: Exception) {
            null
        }
    }

    fun logout() {
        try { requestRaw("POST", "/auth/logout", JSONObject(), true) } catch (_: Exception) {}
        csrfToken = ""
        prefs.edit().remove(KEY_COOKIE).remove(KEY_CSRF).apply()
    }

    private fun requestRaw(method: String, path: String, body: JSONObject?, useCsrf: Boolean): String {
        val builder = Request.Builder().url(endpoint(path))
        if (useCsrf && csrfToken.isNotBlank()) builder.header("X-CSRF-Token", csrfToken)
        val payload = body?.toString()?.toRequestBody("application/json; charset=utf-8".toMediaType())
        builder.method(method, payload)
        try {
            http().newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string() ?: ""
                if (!resp.isSuccessful) throw errorFrom(raw, resp.code)
                return raw
            }
        } catch (e: ApiException) {
            if (useCsrf && (e.code == "csrf_invalid" || e.code == "unauthorized")) {
                // refresh CSRF from session endpoint once
                try {
                    val s = parseBody(requestRaw("GET", "/auth/session", null, false))
                    if (s.bool("authenticated")) {
                        csrfToken = s.str("csrf_token")
                        prefs.edit().putString(KEY_CSRF, csrfToken).apply()
                        val retry = Request.Builder().url(endpoint(path))
                            .header("X-CSRF-Token", csrfToken)
                            .method(method, payload).build()
                        http().newCall(retry).execute().use { resp2 ->
                            val raw2 = resp2.body?.string() ?: ""
                            if (!resp2.isSuccessful) throw errorFrom(raw2, resp2.code)
                            return raw2
                        }
                    }
                } catch (_: Exception) {}
            }
            throw e
        } catch (e: IOException) {
            throw ApiException("network", "无法连接路由器：$baseUrl（请确认手机在同一局域网）")
        }
    }

    fun get(path: String): JSONObject = parseBody(requestRaw("GET", path, null, false))
    fun post(path: String, body: JSONObject = JSONObject()): JSONObject = parseBody(requestRaw("POST", path, body, true))
    fun put(path: String, body: JSONObject): JSONObject = parseBody(requestRaw("PUT", path, body, true))
    fun patch(path: String, body: JSONObject): JSONObject = parseBody(requestRaw("PATCH", path, body, true))
    fun delete(path: String): JSONObject = parseBody(requestRaw("DELETE", path, null, true))
    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
    fun postArray(path: String, body: JSONObject = JSONObject()): JSONArray {
        val raw = requestRaw("POST", path, body, true)
        return try { JSONArray(raw) } catch (e: Exception) { throw ApiException("invalid_json", "后台返回了非数组数据") }
    }
    fun postRaw(path: String, body: JSONObject = JSONObject()): String = requestRaw("POST", path, body, true)

    // ---- typed endpoints ----
    fun status(): Status = Status.from(get("/status"))
    fun systemInfo(): SystemInfo = SystemInfo.from(get("/system/info"))
    fun devices(): List<Device> = get("/devices").arr("devices")?.objects()?.map { Device.from(it) } ?: emptyList()
    fun live(): List<LiveSample> = get("/telemetry/live?limit=60").arr("samples")?.objects()?.map {
        LiveSample(it.str("time"), it.longNum("rx_bps"), it.longNum("tx_bps"), it.num("cpu_percent"),
            it.longNum("mem_total_bytes"), it.longNum("mem_available_bytes"), it.integer("conntrack_entries"))
    } ?: emptyList()
    fun history(range: String): List<HistoryPoint> = get("/telemetry/history?range=$range").arr("points")?.objects()?.map {
        HistoryPoint(it.str("time"), it.longNum("rx_bytes"), it.longNum("tx_bytes"), it.num("sampled_seconds"))
    } ?: emptyList()
    fun trafficDevices(days: Int): Pair<JSONObject, List<TrafficDevice>> {
        val j = get("/traffic/devices?days=$days")
        return j to (j.arr("devices")?.objects()?.map { TrafficDevice.from(it) } ?: emptyList())
    }
    fun dns(): JSONObject = get("/dns")
    fun rpkg(): List<RpkgItem> = get("/rpkg").arr("items")?.objects()?.map { RpkgItem.from(it) } ?: emptyList()
    fun adblock(): AdblockInfo = AdblockInfo.from(get("/adblock"))
    fun notifications(): JSONObject = get("/notifications")
    fun health(): HealthInfo = get("/system/health").let {
        HealthInfo(it.str("status"), it.str("mode"), it.bool("safe_mode"), it.bool("sec_guard"))
    }
    fun networkSummary(): JSONObject = get("/system/network-summary")
    fun automation(): JSONObject = get("/system/automation")
    fun vendors(): JSONObject = get("/vendors")
    fun sideStore(): JSONObject = get("/sidestore")
    fun snapshots(): Pair<JSONObject, List<Snapshot>> {
        val j = get("/system/snapshots")
        return j to (j.arr("snapshots")?.objects()?.map {
            Snapshot(it.str("id"), it.str("name"), it.str("note"), it.str("created_at"),
                it.bool("pinned"), it.longNum("size_bytes"))
        } ?: emptyList())
    }
    fun adblockLogs(limit: Int = 20): JSONArray? = get("/adblock/logs?limit=$limit").arr("entries")
    fun feedInfo(): JSONObject = get("/feeds/adblock")
    fun feedAction(body: JSONObject): JSONObject = post("/feeds/adblock", body)
    fun feedListAction(key: String, act: String): JSONObject = post("/feeds/$key", JSONObject().put("action", act))
    fun dnsOptimizeProbe(body: JSONObject = JSONObject()): JSONObject = post("/dns/probe", body)
    fun market(query: String = ""): JSONArray = postArray("/rpkg/market", JSONObject().put("query", query))
    fun marketRepo(repo: String): JSONObject = post("/rpkg/market", JSONObject().put("repo", repo))
    fun marketInstall(repo: String, packageId: Long): JSONObject = post("/rpkg/market",
        JSONObject().put("repo", repo).put("package", packageId).put("key", 0).put("install", true))
    fun aiInfo(): JSONObject = get("/ai")
    fun systemUpdate(): JSONObject = get("/system/update")
    fun ipv6Info(): JSONObject = get("/ipv6")

    // ---- plugin management ----
    fun rpkgRaw(): JSONArray = get("/rpkg").arr("items") ?: JSONArray()
    fun pluginConfig(id: String): JSONObject = get("/rpkg/${enc(id)}/config")
    fun savePluginConfig(id: String, body: JSONObject): JSONObject = put("/rpkg/${enc(id)}/config", body)
    fun pluginLogs(id: String): String = get("/rpkg/${enc(id)}/logs").str("logs")
    fun pluginAction(id: String, action: String): JSONObject = post("/rpkg/${enc(id)}/action/${enc(action)}")
    fun usbInfo(): JSONObject = get("/rpkg/usb")

    fun installPluginFile(uri: android.net.Uri): JSONObject {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException("file", "无法读取选择的插件文件")
        var name = "plugin.rpkg"
        runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
            }
        }
        val mp = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart("package", name, bytes.toRequestBody("application/octet-stream".toMediaType()))
            .build()
        val req = Request.Builder().url(endpoint("/rpkg/install"))
            .header("X-CSRF-Token", csrfToken).post(mp).build()
        http().newCall(req).execute().use { resp ->
            val raw = resp.body?.string() ?: ""
            if (!resp.isSuccessful) throw errorFrom(raw, resp.code)
            return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        }
    }
}
