package com.jsnu.laundry.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.jsnu.laundry.data.stat.HourStat
import com.jsnu.laundry.system.OppoHelper
import com.jsnu.laundry.system.NotifHelper
import com.jsnu.laundry.viewmodel.LaundryViewModel
import com.jsnu.laundry.widget.WidgetPinHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(viewModel: LaundryViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val stats by viewModel.usageStats.collectAsStateWithLifecycle()
    val appContext = LocalContext.current
    var adding by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler {
        when {
            guide -> guide = false
            adding -> adding = false
            else -> onBack()
        }
    }
    if (guide) {
        OnboardingScreen { guide = false }
        return
    }
    if (adding) {
        StationPicker(onPick = { viewModel.addPoint(it); onBack() }, onBack = { adding = false })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("监控点位") {
                state.pref.watchPoints.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (p.floorCode.isBlank()) "编号 ${p.positionId} · 全部楼层"
                                else "编号 ${p.positionId} · ${p.floorCode} 楼",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (i == state.pref.activePointIndex) {
                            Text("当前", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                        } else {
                            TextButton(onClick = { viewModel.setActivePoint(i) }) { Text("设为当前") }
                        }
                        if (state.pref.watchPoints.size > 1) {
                            TextButton(onClick = { viewModel.removePoint(i) }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("添加洗衣房")
                }
            }
            SectionCard("主题") {
                ThemeSelector(mode = state.pref.themeMode, onChange = viewModel::setThemeMode)
            }
            UsageStatsCard(stats, state.pref.washStartHour, state.pref.washEndHour)
            SectionCard("通知权限") {
                OutlinedButton(onClick = { openAppNotifSettings(appContext) }) { Text("管理系统通知") }
            }
            DesktopWidgetSection()
            SectionCard("蹲守与提醒") {
                ChoiceRow("轮询间隔", listOf(10L to "10秒", 30L to "30秒", 60L to "60秒", 120L to "2分", 300L to "5分"), state.pref.pollIntervalSec) {
                    viewModel.setPollInterval(it)
                }
                ChoiceRow("蹲守自动停止", listOf(15L to "15分", 30L to "30分", 60L to "60分", 120L to "2小时"), state.pref.watchTtlMin) {
                    viewModel.setWatchTtl(it)
                }
                SwitchRow(
                    title = "洗完提醒",
                    subtitle = "点机器卡片上的铃铛标记「已用」，洗完自动通知取衣/晾晒（蹲守期间生效）",
                    checked = state.pref.finishAlertEnabled,
                    onChange = { viewModel.setFinishAlert(it) },
                )
                SwitchRow(
                    title = "提示音",
                    subtitle = "关闭后仍有通知，只震动/静默提醒",
                    checked = state.pref.soundEnabled,
                    onChange = { viewModel.setSound(it) },
                )
            }
            SectionCard("常洗衣时间段") {
                Text(
                    "告诉 App 你一般几点洗衣服，空闲规律会在你的时段内推荐最佳时段。点击时间用系统时钟选择器调整。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimePickButton("开始", state.pref.washStartHour) { h ->
                        viewModel.setWashHours(h, state.pref.washEndHour.coerceAtLeast(h + 1))
                    }
                    Text("~", style = MaterialTheme.typography.bodyMedium)
                    TimePickButton("结束", state.pref.washEndHour) { h ->
                        viewModel.setWashHours(state.pref.washStartHour.coerceAtMost(h - 1), h)
                    }
                }
            }
            SectionCard("保活引导（OPPO/国产ROM）") {
                Text(
                    "蹲守依赖后台服务。在 OPPO 上请务必开启：自启动 + 允许后台运行 + 电池不优化 + 通知权限，否则服务会被省电策略杀掉。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val oppo = OppoHelper.isOppo
                if (oppo) {
                    Text(
                        "检测到 ${android.os.Build.MANUFACTURER} 设备，已提供专属入口。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { OppoHelper.openAutoStart(appContext) }) { Text("自启动") }
                    OutlinedButton(onClick = { OppoHelper.openBackgroundManagement(appContext) }) { Text("后台运行") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { OppoHelper.openBatteryOptimize(appContext) }) {
                        Text(if (OppoHelper.isIgnoringBatteryOptimizations(appContext)) "电池已不优化 ✓" else "电池不优化")
                    }
                    OutlinedButton(onClick = { openAppNotifSettings(appContext) }) { Text("通知权限") }
                }
            }
            SectionCard("关于") {
                Text("洗衣小站 v${com.jsnu.laundry.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "海乐生活第三方只读工具。设备查询会发送所选洗衣房编号及楼层；仅在主动搜索附近时向海乐发送大致位置或输入的坐标。不接入云端账户、统计或第三方推送。\n\n基于 xm2284/jsnu-laundry-radar 修改，遵循 MIT 许可。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { guide = true }) { Text("使用指南") }
                var license by remember { mutableStateOf(false) }
                TextButton(onClick = { license = true }) { Text("查看开源许可") }
                if (license) {
                    AlertDialog(
                        onDismissRequest = { license = false },
                        title = { Text("MIT License") },
                        text = { Text(remember { appContext.assets.open("LICENSE").bufferedReader().use { it.readText() } }, Modifier.verticalScroll(rememberScrollState())) },
                        confirmButton = { TextButton(onClick = { license = false }) { Text("关闭") } },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ThemeSelector(mode: Int, onChange: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (m, label) ->
            FilterChip(
                selected = mode == m,
                onClick = { onChange(m) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/** 离散档位选择（轮询间隔 / 蹲守时长） */
@Composable
private fun ChoiceRow(label: String, options: List<Pair<Long, String>>, current: Long, onSelect: (Long) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        // 横向可滚动、单行不换行：选项再多（如轮询 5 档）也不会把最后一个挤成竖排
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (value, text) ->
                FilterChip(
                    selected = current == value,
                    onClick = { onSelect(value) },
                    label = { Text(text, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** 系统闹钟式时间选择器（24 小时制，只取整点） */
@Composable
private fun TimePickButton(label: String, hour: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    OutlinedButton(onClick = {
        android.app.TimePickerDialog(ctx, { _, h, _ -> onPick(h) }, hour, 0, true).show()
    }) { Text("$label ${"%02d".format(hour)}:00") }
}

/** 空闲规律（强化）：实时统计 + 当前时段 + 洗衣时段内最佳 */
@Composable
internal fun UsageStatsCard(stats: List<HourStat>, washStart: Int = 20, washEnd: Int = 23) {
    val perHour = IntArray(24)
    val perHourCount = IntArray(24)
    stats.forEach { s ->
        runCatching {
            val h = s.dateHour.takeLast(2).toInt()
            if (h in 0..23) {
                perHour[h] += (s.freeRate * 100).toInt()
                perHourCount[h]++
            }
        }
    }
    val avg = IntArray(24) { if (perHourCount[it] > 0) perHour[it] / perHourCount[it] else -1 }
    val nowHour = SimpleDateFormat("HH", Locale.getDefault()).format(Date()).toIntOrNull() ?: -1
    val nowRate = if (nowHour in 0..23 && avg[nowHour] >= 0) avg[nowHour] else -1

    // 最佳时段：优先洗衣时段内空闲率最高的；时段外整体最优作备选
    val inWash = (washStart until washEnd).filter { avg[it] >= 0 }
    val bestHour = inWash.maxByOrNull { avg[it] } ?: (0..23).maxByOrNull { avg[it] } ?: -1
    val bestIsWash = bestHour in (washStart until washEnd)

    SectionCard("空闲规律 · 建议几点来洗") {
        if (stats.isEmpty()) {
            Text(
                "数据积累中：使用几天后这里会显示各时段空闲概率，帮你避开高峰期（洗鞋机不参与统计）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val primaryColor = MaterialTheme.colorScheme.primary
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatBox("当前时段", if (nowRate >= 0) "$nowRate%" else "—", if (nowRate >= 40) primaryColor else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                SmallStatBox("数据天数", "${stats.map { it.dateHour.take(8) }.distinct().size} 天", MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(100.dp)) {
                val barW = size.width / 24
                avg.forEachIndexed { h, v ->
                    val ratio = if (v < 0) 0f else v / 100f
                    val barH = size.height * ratio.coerceIn(0.06f, 1f)
                    val inWashRange = h in (washStart until washEnd)
                    val color = when {
                        h == bestHour -> primaryColor
                        inWashRange -> primaryColor.copy(alpha = 0.7f)
                        else -> primaryColor.copy(alpha = 0.3f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(h * barW + barW * 0.2f, size.height - barH),
                        size = Size(barW * 0.6f, barH),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
                // 洗衣时段底纹
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.06f),
                    topLeft = Offset(washStart * barW, 0f),
                    size = Size((washEnd - washStart) * barW, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            Text(
                if (bestHour >= 0) {
                    if (bestIsWash) "你的洗衣时段（${washStart}:00-${washEnd}:00）最佳：$bestHour 点（空闲率最高）"
                    else "整体最佳：$bestHour 点；洗衣时段内数据较少，可多用几天"
                } else "暂无明显规律，继续积累数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SmallStatBox(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

/** 桌面卡片入口：一键添加（统计/追踪）/ 开权限 / 手动教程，添加后校验是否真正成功 */
@Composable
private fun DesktopWidgetSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    fun toast(msg: String) = android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
    fun openAppDetail() = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { toast("请手动到 设置→应用管理→洗衣小站→权限 开启「创建桌面快捷方式」") }

    /** 发起添加并在 3 秒后校验是否真正成功（ColorOS 可能静默不弹框） */
    fun pinAndCheck(providerClass: Class<out android.appwidget.AppWidgetProvider>, label: String) {
        if (!WidgetPinHelper.canPin(context)) {
            toast("系统不支持一键添加，请用手动教程")
            showGuide = true
            return
        }
        val before = WidgetPinHelper.pinnedCount(context, providerClass)
        val ok = WidgetPinHelper.requestPin(context, providerClass)
        if (ok) {
            toast("已发起添加「$label」，请在系统弹窗点「添加」")
            showMenu = false
            // 3 秒后检查：如果数量没增加，说明系统可能没弹框（ColorOS 限制），引导手动添加
            scope.launch {
                delay(3000)
                val after = WidgetPinHelper.pinnedCount(context, providerClass)
                if (after <= before) {
                    android.widget.Toast.makeText(context, "系统未弹出添加框（ColorOS 限制），请用手动教程添加", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        } else {
            toast("发起失败，请开权限或用手动教程")
        }
    }

    SectionCard("桌面卡片") {
        Text(
            "桌面有两个卡片可选：「洗衣小站卡片」看空闲/可约统计，「洗衣中追踪」看倒计时。ColorOS 上一键添加可能不弹框，推荐手动添加。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { showMenu = true }, modifier = Modifier.fillMaxWidth()) {
            Text("添加桌面卡片")
        }
    }

    if (showMenu) {
        AlertDialog(
            onDismissRequest = { showMenu = false },
            confirmButton = { TextButton(onClick = { showMenu = false }) { Text("关闭") } },
            title = { Text("添加桌面卡片") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "有两个卡片可选，可同时放桌面。OPPO/ColorOS 若一键添加没反应，是系统限制，请直接用手动教程。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = { pinAndCheck(com.jsnu.laundry.widget.LaundryAppWidgetProvider::class.java, "洗衣小站卡片") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("① 一键添加「统计卡片」") }
                    OutlinedButton(
                        onClick = { pinAndCheck(com.jsnu.laundry.widget.TrackingAppWidgetProvider::class.java, "洗衣中追踪") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("② 一键添加「追踪卡片」") }
                    OutlinedButton(onClick = { openAppDetail() }, modifier = Modifier.fillMaxWidth()) {
                        Text("③ 开启「创建桌面快捷方式」权限")
                    }
                    OutlinedButton(
                        onClick = { showGuide = true; showMenu = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("④ 手动添加教程（推荐）") }
                }
            },
        )
    }

    if (showGuide) {
        AlertDialog(
            onDismissRequest = { showGuide = false },
            confirmButton = {
                TextButton(onClick = {
                    showGuide = false
                    openAppDetail()
                }) { Text("去开权限") }
            },
            dismissButton = { TextButton(onClick = { showGuide = false }) { Text("知道了") } },
            title = { Text("手动添加桌面卡片") },
            text = {
                Text(
                    "OPPO/ColorOS 手动添加步骤：\n" +
                        "1. 回到手机桌面，双指捏合（或长按空白处）进入桌面编辑；\n" +
                        "2. 点击底部工具栏的「插件」（部分版本叫「卡片」/「窗口小部件」）；\n" +
                        "3. 在列表里找到「洗衣小站」，展开后有两个卡片：\n" +
                        "   • 洗衣小站卡片（统计空闲/可约/故障）\n" +
                        "   • 洗衣中追踪（标记已用后显示倒计时）\n" +
                        "4. 长按卡片拖到桌面即可，两个可以同时放。\n\n" +
                        "若列表里没有或拖不进去：点「去开权限」，在应用信息→权限里把「创建桌面快捷方式」设为允许后重试。"
                )
            },
        )
    }
}

/** 通知权限：跳到本应用通知设置页 */
private fun openAppNotifSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        OppoHelper.openAppSettings(context)
    }
}
