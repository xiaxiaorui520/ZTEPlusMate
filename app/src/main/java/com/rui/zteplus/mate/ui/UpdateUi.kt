package com.rui.zteplus.mate.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rui.zteplus.mate.BuildConfig
import com.rui.zteplus.mate.ReleaseInfo
import com.rui.zteplus.mate.Updater
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 在线升级的界面状态。 */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val progress: Float,
        val downloaded: Long,
        val total: Long
    ) : UpdateState

    data class Ready(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(
        val message: String,
        val release: ReleaseInfo? = null,
        val duringDownload: Boolean = false
    ) : UpdateState
}

enum class InstallOutcome { LAUNCHED, NEEDS_PERMISSION, FAILED }

/**
 * 在线升级控制器：全局单例状态，设置页与更新弹窗共享。
 * 自动检查每 6 小时最多一次；发布新 Release 后，打开应用即会提示。
 */
object UpdateCenter {
    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null

    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set
    var dialogVisible by mutableStateOf(false)
    var installError by mutableStateOf<String?>(null)
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        Updater.init(appContext)
    }

    /** 进入主界面时调用：超过节流间隔才请求 GitHub。 */
    fun autoCheck() {
        if (!::appContext.isInitialized) return
        if (state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Ready) return
        if (!Updater.shouldAutoCheck()) return
        checkInternal(manual = false, notify = null)
    }

    /** 手动检查更新；结果同时通过 notify 以 Snackbar 提示。 */
    fun check(manual: Boolean = true, notify: (String) -> Unit = {}) {
        if (state is UpdateState.Checking || state is UpdateState.Downloading) return
        checkInternal(manual, notify)
    }

    private fun checkInternal(manual: Boolean, notify: ((String) -> Unit)?) {
        Updater.markChecked()
        state = UpdateState.Checking
        scope.launch {
            runCatching { withContextIo { Updater.fetchLatest() } }
                .onSuccess { rel ->
                    if (rel != null && Updater.isNewer(rel.versionName, BuildConfig.VERSION_NAME)) {
                        val cached = Updater.cachedApk(appContext, rel)
                        state = if (cached != null) UpdateState.Ready(rel, cached) else UpdateState.Available(rel)
                        if (manual || !Updater.isIgnored(rel.tag)) dialogVisible = true
                        notify?.invoke("发现新版本 v${rel.versionName}")
                    } else {
                        state = UpdateState.UpToDate
                        if (manual) notify?.invoke("已是最新版本 v${BuildConfig.VERSION_NAME}")
                    }
                }
                .onFailure { e ->
                    val msg = Updater.friendlyError(e)
                    state = UpdateState.Failed(msg)
                    if (manual) notify?.invoke(msg)
                }
        }
    }

    /** 开始下载（或从失败处重试）。 */
    fun download(release: ReleaseInfo) {
        if (state is UpdateState.Downloading) return
        downloadJob?.cancel()
        installError = null
        state = UpdateState.Downloading(release, 0f, 0L, release.apkSize)
        dialogVisible = true
        downloadJob = scope.launch {
            try {
                val file = withContextIo {
                    Updater.download(appContext, release) { p, done, total ->
                        scope.launch {
                            val cur = state
                            if (cur is UpdateState.Downloading && cur.release.tag == release.tag) {
                                state = cur.copy(progress = p, downloaded = done, total = total)
                            }
                        }
                    }
                }
                val err = withContextIo { Updater.verifyApk(appContext, file) }
                if (err != null) {
                    runCatching { file.delete() }
                    state = UpdateState.Failed(err, release, duringDownload = true)
                } else {
                    state = UpdateState.Ready(release, file)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                state = UpdateState.Failed(Updater.friendlyError(e), release, duringDownload = true)
            }
        }
    }

    fun cancelDownload() {
        val rel = (state as? UpdateState.Downloading)?.release
        downloadJob?.cancel()
        downloadJob = null
        runCatching { Updater.cleanupPartial(appContext) }
        state = if (rel != null) UpdateState.Available(rel) else UpdateState.Idle
    }

    fun retry() {
        when (val s = state) {
            is UpdateState.Failed -> if (s.duringDownload && s.release != null) download(s.release) else check(manual = true)
            is UpdateState.Available -> download(s.release)
            is UpdateState.Ready -> dialogVisible = true
            else -> check(manual = true)
        }
    }

    fun install(): InstallOutcome {
        val s = state as? UpdateState.Ready ?: return InstallOutcome.FAILED
        return try {
            if (Updater.install(appContext, s.file)) {
                installError = null
                InstallOutcome.LAUNCHED
            } else {
                InstallOutcome.NEEDS_PERMISSION
            }
        } catch (e: Exception) {
            installError = Updater.friendlyError(e)
            InstallOutcome.FAILED
        }
    }

    fun openDialog() {
        dialogVisible = true
    }

    /** 关闭弹窗；ignore=true 表示同一版本 24 小时内不再自动弹窗。 */
    fun dismissDialog(ignore: Boolean) {
        dialogVisible = false
        if (!ignore) return
        val rel = when (val s = state) {
            is UpdateState.Available -> s.release
            is UpdateState.Ready -> s.release
            is UpdateState.Failed -> s.release
            else -> null
        }
        if (rel != null) Updater.ignore(rel.tag)
    }

    private suspend fun <T> withContextIo(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { block() }
}

fun formatUpdateSize(bytes: Long): String {
    if (bytes <= 0L) return "未知大小"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}

/** 把 Release 正文里的 Markdown 标记（标题井号、加粗、行内代码）去掉，弹窗里显示更干净。 */
private fun prettyNotes(raw: String): String = raw.lineSequence()
    .joinToString("\n") { line ->
        var s = line.trimEnd()
        while (s.startsWith("#")) s = s.removePrefix("#")
        s = s.trimStart()
        s.replace("**", "").replace("`", "")
    }
    .trim()

/** 设置页「关于」卡片中的在线更新入口。 */
@Composable
fun UpdateAboutRow(onToast: (String) -> Unit) {
    val p = LocalPalette.current
    val state = UpdateCenter.state
    val rel = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Ready -> state.release
        is UpdateState.Failed -> state.release
        else -> null
    }
    val status = when (state) {
        UpdateState.Idle -> "自动检查 · 也可手动检查新版本"
        UpdateState.Checking -> "正在检查更新…"
        UpdateState.UpToDate -> "已是最新版本 v${BuildConfig.VERSION_NAME}"
        is UpdateState.Available -> "发现新版本 v${state.release.versionName} · ${formatUpdateSize(state.release.apkSize)}"
        is UpdateState.Downloading -> "正在下载 ${(state.progress * 100).toInt()}% · ${formatUpdateSize(state.downloaded)} / ${formatUpdateSize(state.total)}"
        is UpdateState.Ready -> "新版本 v${state.release.versionName} 已下载，等待安装"
        is UpdateState.Failed -> state.message
    }
    val btnText = when (state) {
        UpdateState.Checking -> "检查中…"
        is UpdateState.Available -> "立即更新"
        is UpdateState.Downloading -> "取消下载"
        is UpdateState.Ready -> "安装"
        is UpdateState.Failed -> if (state.duringDownload) "重试" else "检查更新"
        else -> "检查更新"
    }
    val primary = state is UpdateState.Available || state is UpdateState.Ready ||
        (state is UpdateState.Failed && state.duringDownload)
    val enabled = state !is UpdateState.Checking
    val tint = if (state is UpdateState.Failed && !state.duringDownload) p.red else null

    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("在线更新", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text)
            Spacer(Modifier.height(2.dp))
            Text(
                status,
                fontSize = 11.sp,
                color = if (state is UpdateState.Failed) p.red else p.muted,
                lineHeight = 15.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        PillButton(
            text = btnText,
            onClick = {
                when (val s = state) {
                    is UpdateState.Available -> UpdateCenter.download(s.release)
                    is UpdateState.Downloading -> UpdateCenter.cancelDownload()
                    is UpdateState.Ready -> UpdateCenter.openDialog()
                    is UpdateState.Failed -> UpdateCenter.retry()
                    else -> UpdateCenter.check(manual = true, notify = onToast)
                }
            },
            primary = primary,
            enabled = enabled,
            tint = tint
        )
    }
}

/** 发现新版本的弹窗：更新日志、下载进度、安装入口。 */
@Composable
fun UpdateDialog() {
    if (!UpdateCenter.dialogVisible) return
    val p = LocalPalette.current
    val context = LocalContext.current
    val state = UpdateCenter.state
    val release: ReleaseInfo = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Ready -> s.release
        is UpdateState.Failed -> s.release ?: return
        else -> return
    }
    var needsPermission by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = {
        if (state !is UpdateState.Downloading) UpdateCenter.dismissDialog(ignore = true)
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(p.card)
                .border(1.dp, p.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(p.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdateAlt, null,
                        tint = p.primary, modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when (state) {
                            is UpdateState.Ready -> "新版本已就绪"
                            is UpdateState.Failed -> "更新未完成"
                            else -> "发现新版本"
                        },
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.text
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "v${release.versionName} · ${formatUpdateSize(release.apkSize)} · 当前 v${BuildConfig.VERSION_NAME}",
                        fontSize = 11.sp, color = p.muted
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            if (release.notes.isNotBlank() && state !is UpdateState.Failed && state !is UpdateState.Ready) {
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(14.dp)).background(p.inset).padding(12.dp)
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(prettyNotes(release.notes), fontSize = 12.sp, color = p.soft, lineHeight = 18.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            when (state) {
                is UpdateState.Downloading -> {
                    val pct = (state.progress * 100).toInt().coerceIn(0, 100)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("正在下载安装包", fontSize = 12.sp, color = p.soft, modifier = Modifier.weight(1f))
                        Text("$pct%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = p.primary,
                        trackColor = p.inset,
                        drawStopIndicator = {}
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${formatUpdateSize(state.downloaded)} / ${formatUpdateSize(state.total)} · 下载完成后将自动校验签名",
                        fontSize = 11.sp, color = p.muted
                    )
                }
                is UpdateState.Ready -> {
                    Text(
                        "安装包已下载并通过签名校验，点击「立即安装」后按系统提示完成覆盖安装。",
                        fontSize = 12.sp, color = p.soft, lineHeight = 18.sp
                    )
                    if (needsPermission) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "已跳转到系统授权页：请打开「允许来自此来源的应用」，返回后再点一次「立即安装」。",
                            fontSize = 11.sp, color = p.amber, lineHeight = 16.sp
                        )
                    }
                }
                is UpdateState.Failed -> {
                    Text(state.message, fontSize = 12.sp, color = p.red, lineHeight = 18.sp)
                }
                else -> {}
            }

            (actionError ?: UpdateCenter.installError)?.let { err ->
                Spacer(Modifier.height(10.dp))
                Text(err, fontSize = 11.sp, color = p.red, lineHeight = 16.sp)
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (state) {
                    is UpdateState.Downloading -> {
                        PillButton(
                            "取消下载", { UpdateCenter.cancelDownload() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is UpdateState.Ready -> {
                        PillButton(
                            "稍后", { UpdateCenter.dismissDialog(ignore = false) },
                            modifier = Modifier.weight(1f)
                        )
                        PillButton(
                            "立即安装",
                            {
                                actionError = null
                                when (UpdateCenter.install()) {
                                    InstallOutcome.LAUNCHED -> needsPermission = false
                                    InstallOutcome.NEEDS_PERMISSION -> needsPermission = true
                                    InstallOutcome.FAILED -> actionError = UpdateCenter.installError ?: "无法打开系统安装器"
                                }
                            },
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is UpdateState.Failed -> {
                        PillButton(
                            "关闭", { UpdateCenter.dismissDialog(ignore = true) },
                            modifier = Modifier.weight(1f)
                        )
                        PillButton(
                            if (state.duringDownload) "重试下载" else "重新检查", { UpdateCenter.retry() },
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        PillButton(
                            "稍后", { UpdateCenter.dismissDialog(ignore = true) },
                            modifier = Modifier.weight(1f)
                        )
                        PillButton(
                            "立即更新", { needsPermission = false; UpdateCenter.download(release) },
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
