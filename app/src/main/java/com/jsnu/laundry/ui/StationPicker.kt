package com.jsnu.laundry.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.jsnu.laundry.data.api.NearPositionReq
import com.jsnu.laundry.data.api.PositionDto
import com.jsnu.laundry.data.prefs.BuiltinPoints
import com.jsnu.laundry.data.prefs.WatchPoint
import com.jsnu.laundry.watch.ApiFactory
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.math.round

internal fun coordinates(input: String): NearPositionReq? {
    val values = input.trim().split(Regex("[,，\\s]+"))
    if (values.size != 2) return null
    val x = values[0].toDoubleOrNull() ?: return null
    val y = values[1].toDoubleOrNull() ?: return null
    if (x !in -180.0..180.0 || y !in -90.0..90.0) return null
    return NearPositionReq(x, y)
}

internal fun station(id: String, name: String, floor: String): WatchPoint? {
    val number = id.trim().toLongOrNull()?.takeIf { it > 0 } ?: return null
    val level = floor.trim()
    val title = name.trim().ifBlank { "洗衣房 $number" }
    return WatchPoint(number, level, if (level.isEmpty()) title else "$title · ${level}楼")
}

// Only invoked after an explicit tap and permission check. Never store the coordinates.
@SuppressLint("MissingPermission")
private suspend fun approximateLocation(context: Context): NearPositionReq? = withTimeoutOrNull(12000L) {
    val manager = context.getSystemService(LocationManager::class.java) ?: return@withTimeoutOrNull null
    val provider = listOf(LocationManager.NETWORK_PROVIDER, "fused")
        .firstOrNull { manager.isProviderEnabled(it) } ?: return@withTimeoutOrNull null
    suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) { loc ->
            cont.resume(loc?.let { NearPositionReq(round(it.longitude * 1000) / 1000, round(it.latitude * 1000) / 1000) })
        }
    }
}

@Composable
fun StationPicker(onPick: (WatchPoint) -> Unit, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var locationText by remember { mutableStateOf("") }
    var showCoordinates by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var id by rememberSaveable { mutableStateOf("") }
    var floor by rememberSaveable { mutableStateOf("") }
    var result by remember { mutableStateOf(emptyList<PositionDto>()) }
    var pending by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val perm = Manifest.permission.ACCESS_COARSE_LOCATION

    fun search(explicit: NearPositionReq? = null) {
        if (pending) return
        pending = true
        result = emptyList()
        problem = null
        query = ""
        scope.launch {
            try {
                val req = explicit ?: approximateLocation(context)
                if (req == null) {
                    problem = "暂时无法定位，请打开系统定位或手填校区坐标。"
                    showCoordinates = true
                    return@launch
                }
                val resp = ApiFactory.create(context).nearPosition(req)
                if (resp.code != 0) {
                    problem = "海乐暂未返回洗衣房（${resp.code}），可改用编号添加。"
                    return@launch
                }
                result = resp.data?.items.orEmpty().filter { it.id > 0 }.distinctBy { it.id }
                if (result.isEmpty()) problem = "没有找到附近的洗衣房，可调整坐标或输入编号。"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                problem = "查询未成功，请检查网络和定位，或改用编号添加。"
            } finally {
                pending = false
            }
        }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) search() else {
            showCoordinates = true
            problem = "未开启定位。可手填校区坐标，或选「按编号」添加。"
        }
    }
    val stations = if (mode == 2) remember { BuiltinPoints.ALL.map { PositionDto(it.id, it.name, it.group) } } else result
    val matches = stations.filter { query.isBlank() || (it.name.orEmpty() + it.address.orEmpty() + it.id).contains(query.trim(), true) }
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().imePadding().fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (onBack != null) item {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回设置")
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().background(
                        Brush.horizontalGradient(listOf(Color(0xFF085D55), Color(0xFF087E71))), RoundedCornerShape(24.dp)
                    ).padding(horizontal = 20.dp, vertical = 25.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(Modifier.size(58.dp).background(Color(0xFFB8F7DE), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.LocalLaundryService, null, Modifier.size(36.dp), tint = Color(0xFF07594E))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("洗衣小站", fontSize = 25.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("查空位  ·  等空闲  ·  提醒取衣", color = Color(0xFFDBFFF4), fontSize = 13.sp)
                    }
                }
            }
            item {
                Text(if (onBack == null) "选择常用洗衣房" else "添加洗衣房", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("选好后将自动保存，下次打开直接查看设备。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("搜附近", "按编号").forEachIndexed { i, text ->
                        FilterChip(
                            selected = mode == i, enabled = !pending,
                            onClick = { mode = i; query = ""; problem = null },
                            label = { Text(text, fontSize = 15.sp) },
                            leadingIcon = { Icon(if (i == 0) Icons.Default.Place else Icons.Default.Tag, null, Modifier.size(19.dp)) },
                            modifier = Modifier.height(44.dp)
                        )
                    }
                }
            }
            if (mode == 0) item {
                Surface(Modifier.fillMaxWidth(), color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("在校园里查找", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("点击后仅将本次大致位置发给海乐生活。无需后台定位，也可以手动输入校区坐标。", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Button(
                            enabled = !pending,
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) search()
                                else request.launch(perm)
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            if (pending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.MyLocation, null, Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (pending) "正在查找…" else "查找附近洗衣房", fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(enabled = !pending, onClick = { showCoordinates = !showCoordinates }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(if (showCoordinates) "收起坐标输入" else "手动输入校区坐标")
                        }
                        if (showCoordinates) {
                            OutlinedTextField(
                                value = locationText, onValueChange = { locationText = it; problem = null },
                                label = { Text("经度, 纬度") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(enabled = !pending, onClick = {
                                val req = coordinates(locationText)
                                if (req == null) problem = "请按经度、纬度的顺序填入两个数字。"
                                else search(req)
                            }, modifier = Modifier.fillMaxWidth()) { Text("按坐标查询") }
                        }
                    }
                }
            }
            if (mode == 1) item {
                Text("请输入海乐洗衣房的点位编号，不是单台洗衣机的设备号。", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = id, onValueChange = { id = it.trim(); problem = null }, label = { Text("洗衣房编号 · positionId") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(40) }, label = { Text("自定义名称（选填）") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            if (mode != 0 || result.isNotEmpty()) item {
                OutlinedTextField(
                    value = floor, onValueChange = { floor = it.take(12) }, label = { Text("楼层（留空显示全部）") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            if (problem != null) item { Text(problem.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodyMedium) }
            if (mode == 1) item {
                Button(onClick = {
                    val point = station(id, name, floor)
                    if (point == null) problem = "请输入有效的正整数编号。" else onPick(point)
                }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("保存并查看设备") }
            }
            if (mode != 1 && stations.isNotEmpty()) {
                item {
                    Text(if (mode == 2) "江苏师范大学 · 内置列表" else "附近洗衣房 · ${stations.size} 处", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, label = { Text("筛选楼栋或地址") },
                        leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    if (matches.isEmpty()) Text("没有匹配的楼栋，请换个关键词。")
                }
                items(matches, key = { it.id }) { pos ->
                    Surface(
                        onClick = { station(pos.id.toString(), pos.name.orEmpty(), floor)?.let(onPick) },
                        shape = RoundedCornerShape(16.dp), color = colors.surface, modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pos.name ?: "洗衣房 ${pos.id}", fontWeight = FontWeight.SemiBold)
                                Text(listOfNotNull(pos.address, "编号 ${pos.id}").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Text("选择", color = colors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (mode != 2 && (mode == 1 || result.isEmpty())) item {
                TextButton(onClick = { mode = 2; problem = null; query = "" }, enabled = !pending) { Text("江苏师范大学 · 选用原版楼栋列表") }
            }
            item {
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Text("海乐生活第三方工具，仅查看设备状态。预约、下单及支付请使用海乐生活。", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
