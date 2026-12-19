package com.jsnu.laundry.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jsnu.laundry.data.LaundryRepository
import com.jsnu.laundry.data.model.BizStatus
import com.jsnu.laundry.data.model.Device
import com.jsnu.laundry.data.model.WaitCalc
import com.jsnu.laundry.data.prefs.LaundryPrefs
import com.jsnu.laundry.data.prefs.PrefsStore
import com.jsnu.laundry.data.prefs.WatchPoint
import com.jsnu.laundry.data.stat.HourStat
import com.jsnu.laundry.data.stat.UsageStats
import com.jsnu.laundry.system.NotifHelper
import com.jsnu.laundry.watch.ApiFactory
import com.jsnu.laundry.watch.LaundryRepositoryHolder
import com.jsnu.laundry.watch.WatchService
import com.jsnu.laundry.widget.WidgetUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DeviceFilter(val label: String) { ALL("全部"), RUNNING("使用中"), IDLE("空闲"), RESERVABLE("可约"), FAV("收藏"), TRACKED("已用") }

// A building prefix is anchored: 12号楼02 is building 12, not building 2.
private val buildingPrefix = Regex("""^(?:(?:学生)?(?:宿舍|公寓)[楼区]?\s*)?第?\s*([0-9]+|[一二两三四五六七八九十]+)\s*(?:号\s*(?:宿舍楼|公寓楼|楼|栋)|栋|幢|#楼?|(?=[a-zA-Z][_-]|号[a-zA-Z][0-9]))""")
private val parts = Regex("""[0-9]+|[^0-9]+""")

private fun buildingNumber(token: String): Int? {
    token.toIntOrNull()?.let { return it }
    val s = token.replace('两','二')
    val digit = "零一二三四五六七八九"
    fun one(c: String): Int? = c.singleOrNull()?.let { digit.indexOf(it).takeIf { n -> n >= 0 } }
    if ('十' !in s) return one(s)
    val split = s.split('十')
    if (split.size != 2) return null
    val tens = if (split[0].isEmpty()) 1 else one(split[0]) ?: return null
    val ones = if (split[1].isEmpty()) 0 else one(split[1]) ?: return null
    return tens * 10 + ones
}
private fun normalizedName(d: Device) =
    java.text.Normalizer.normalize(d.name, java.text.Normalizer.Form.NFKC).trim().lowercase(java.util.Locale.ROOT)

internal fun isBuildingTwo(device: Device): Boolean =
    device.category == com.jsnu.laundry.data.model.DeviceCategory.WASHER &&
        buildingPrefix.find(normalizedName(device))?.groupValues?.get(1)?.let(::buildingNumber) == 2

// Natural numeric order (2 < 10); do not let status, ETA or server page order reorder machines.
private fun naturalCompare(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size,b.size)) {
        val x=a[i]; val y=b[i]
        val n = if (x[0].isDigit() && y[0].isDigit()) {
            val xx=x.trimStart('0'); val yy=y.trimStart('0')
            val len=xx.length.compareTo(yy.length)
            if (len != 0) len else xx.compareTo(yy)
        } else x.compareTo(y)
        if (n != 0) return n
    }
    return a.size.compareTo(b.size)
}
private data class CampusEntry(val d: Device, val building: Int, val group: Int, val suffix: List<String>)
internal fun campusDisplayOrder(devices: List<Device>): List<Device> = devices.map { d ->
    val name=normalizedName(d)
    val prefix=buildingPrefix.find(name)
    val b=prefix?.groupValues?.get(1)?.let(::buildingNumber) ?: Int.MAX_VALUE
    val tail=if (prefix == null) name else name.substring(prefix.range.last+1).trim()
    CampusEntry(d, b, if (b==2 && d.category==com.jsnu.laundry.data.model.DeviceCategory.WASHER) 0 else 1,
        parts.findAll(tail).map { it.value }.toList())
}.sortedWith(Comparator { a,b ->
    val rank=compareValuesBy(a,b,{ it.group },{ it.building })
    if (rank != 0) rank else {
        val n=naturalCompare(a.suffix,b.suffix)
        if (n!=0) n else a.d.id.compareTo(b.d.id)
    }
}).map { it.d }

data class UiState(
    val devices: List<Device> = emptyList(),
    val loading: Boolean = true,
    val prefsReady: Boolean = false,
    val error: String? = null,
    val lastUpdatedAt: Long = 0L,
    val pref: LaundryPrefs = LaundryPrefs(),
    val activePoint: WatchPoint = WatchPoint(),
    val filterOverride: Pair<Long, DeviceFilter>? = null,
    val watching: Boolean = false,
    val refreshing: Boolean = false,
) {
    val campus: Boolean get() = activePoint.positionId == com.jsnu.laundry.data.prefs.DEFAULT_SCHOOL.positionId
    private val defaultFilter get() = DeviceFilter.ALL
    val filter get() = filterOverride?.takeIf { it.first == activePoint.positionId }?.second ?: defaultFilter

    val filteredDevices: List<Device> get() {
        val visible = when (filter) {
            DeviceFilter.RUNNING -> devices.filter { it.state == 2 }
            DeviceFilter.ALL -> devices
            DeviceFilter.IDLE -> devices.filter { it.bizStatus == BizStatus.IDLE }
            DeviceFilter.RESERVABLE -> devices.filter { it.bizStatus == BizStatus.RESERVABLE }
            DeviceFilter.FAV -> devices.filter { it.id in pref.favouriteIds }
            DeviceFilter.TRACKED -> devices.filter { it.id in pref.trackedIds }
        }
        // Display order only: do not change the watch service's availability ranking.
        return if (campus) campusDisplayOrder(visible) else visible
    }

    val counts: Map<BizStatus, Int> get() = LaundryRepository.counts(devices)
    val fastestText: String get() = NotifHelper.fastestText(devices)
    val totalCount: Int get() = devices.size
}

class LaundryViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = PrefsStore(app)
    private val stats = UsageStats(app)
    private val repository: LaundryRepository by lazy {
        LaundryRepositoryHolder.init(app)
        LaundryRepositoryHolder.repository
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val watchPointsFlow = prefs.prefs
    private val statsFlow = stats.stats

    /** 空闲规律（P2） */
    val usageStats: StateFlow<List<HourStat>> = statsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private var pollJob: Job? = null
    private var busyPoint: WatchPoint? = null

    init {
        // 组合配置 + 快照 + 服务状态；DataStore 流异常时兜底，避免 UI 状态冻结
        combine(
            watchPointsFlow.catch { emit(LaundryPrefs()) },
            repository.snapshot,
        ) { pref, snap ->
            _uiState.value = _uiState.value.copy(
                pref = pref,
                prefsReady = true,
                activePoint = pref.watchPoints.getOrNull(pref.activePointIndex) ?: WatchPoint(),
                devices = snap,
                watching = WatchService.isRunning,
            )
        }.launchIn(viewModelScope)
        viewModelScope.launch {
            uiState.first { it.prefsReady && it.activePoint.positionId > 0 }
            startPolling()
        }
    }

    /** 常规轮询：按配置间隔（默认60s）拉取，永不停止 */
    fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (true) {
                refreshInternal(manual = false)
                val interval = _uiState.value.pref.pollIntervalSec.coerceIn(10, 3600) * 1000
                delay(interval)
            }
        }
    }

    fun manualRefresh() {
        viewModelScope.launch {
            refreshInternal(manual = true)
        }
    }

    private suspend fun refreshInternal(manual: Boolean) {
        val point = _uiState.value.activePoint
        if (point.positionId <= 0 || busyPoint == point) return
        busyPoint = point
        try {
            refreshPoint(point, manual)
        } finally {
            if (busyPoint == point) busyPoint = null
        }
    }

    private suspend fun refreshPoint(point: WatchPoint, manual: Boolean) {
        if (manual) _uiState.value = _uiState.value.copy(refreshing = true)
        _uiState.value = _uiState.value.copy(loading = _uiState.value.devices.isEmpty())
        // 拉取（失败自动重试一次）
        var result = repository.fetch(point)
        if (result.error != null) {
            delay(800)
            if (point != _uiState.value.activePoint) return
            result = repository.fetch(point)
        }
        // 成功但空：补拉一次（接口偶发返回空）
        if (result.error == null && result.devices.isEmpty()) {
            delay(1200)
            if (point != _uiState.value.activePoint) return
            result = repository.fetch(point)
        }
        if (point != _uiState.value.activePoint) return
        // 空/失败时回退到最近一次成功快照（WatchService 拉到过数据，首页也显示）
        val fallback = repository.snapshot.value
        val devices = if (result.devices.isNotEmpty()) result.devices
        else if (fallback.isNotEmpty()) fallback
        else emptyList()
        _uiState.value = _uiState.value.copy(
            loading = false,
            refreshing = false,
            devices = devices,
            error = result.error ?: if (result.devices.isEmpty() && fallback.isNotEmpty()) "本次没有新数据，显示上次结果" else null,
            lastUpdatedAt = repository.lastUpdatedAt,
        )
        if (result.error == null && result.devices.isNotEmpty()) {
            stats.record(result.devices)
            WidgetUpdater.update(getApplication(), result.devices, point)
            WidgetUpdater.updateTracking(getApplication())
        }
    }

    /** 我要洗衣 / 停止蹲守 */
    fun toggleWatch() {
        if (_uiState.value.activePoint.positionId <= 0) return
        val context = getApplication<Application>()
        if (WatchService.isRunning) {
            WatchService.stop(context)
            _uiState.value = _uiState.value.copy(watching = false)
        } else {
            if (!NotifHelper.hasNotifyPermission(context) || !NotifHelper.canPost(context)) {
                _uiState.value = _uiState.value.copy(error = "请先在系统设置中允许通知权限，蹲守提醒才能生效")
                return
            }
            WatchService.start(context)
            _uiState.value = _uiState.value.copy(watching = true)
        }
    }

    fun setFilter(f: DeviceFilter) {
        _uiState.value = _uiState.value.copy(filterOverride = _uiState.value.activePoint.positionId to f)
    }

    /** 收藏：先即时反馈，再异步持久化 */
    fun toggleFavourite(id: Long) {
        val pref = _uiState.value.pref
        val next = if (id in pref.favouriteIds) pref.favourites - id.toString() else pref.favourites + id.toString()
        _uiState.value = _uiState.value.copy(pref = pref.copy(favourites = next))
        viewModelScope.launch { prefs.toggleFavourite(id) }
    }

    fun setActivePoint(index: Int) {
        val pref = _uiState.value.pref
        if (index !in pref.watchPoints.indices || index == pref.activePointIndex) return
        // 乐观更新：立即切换当前点位并刷新，蹲守服务同步重置
        val nextPref = pref.copy(activePointIndex = index)
        repository.clearSnapshot()
        _uiState.value = _uiState.value.copy(
            pref = nextPref,
            activePoint = nextPref.watchPoints[index],
            devices = emptyList(),
            loading = true,
        )
        val context = getApplication<android.app.Application>()
        viewModelScope.launch {
            prefs.setActivePoint(index)
            refreshInternal(manual = true)
            WatchService.resync(context)
        }
    }

    fun addPoint(p: WatchPoint) {
        if (p.positionId <= 0) return
        val pref = _uiState.value.pref
        // 已存在完全相同点位则直接切过去
        val existIndex = pref.watchPoints.indexOfFirst { it.positionId == p.positionId && it.floorCode == p.floorCode }
        if (existIndex >= 0) { setActivePoint(existIndex); return }
        val list = pref.watchPoints + p
        val newIndex = list.lastIndex
        val nextPref = pref.copy(watchPoints = list, activePointIndex = newIndex)
        repository.clearSnapshot()
        _uiState.value = _uiState.value.copy(
            pref = nextPref,
            activePoint = p,
            devices = emptyList(),
            loading = true,
        )
        val context = getApplication<android.app.Application>()
        viewModelScope.launch {
            prefs.setWatchPoints(list, newIndex)
            refreshInternal(manual = true)
            WatchService.resync(context)
        }
    }

    fun removePoint(index: Int) {
        val pref = _uiState.value.pref
        if (index !in pref.watchPoints.indices || pref.watchPoints.size <= 1) return
        val list = pref.watchPoints.toMutableList().apply { removeAt(index) }
        val active = pref.activePointIndex.coerceAtMost(list.lastIndex).let {
            if (index < pref.activePointIndex) pref.activePointIndex - 1 else it
        }.coerceIn(0, list.lastIndex)
        val nextPref = pref.copy(watchPoints = list, activePointIndex = active)
        val changed = pref.activePoint != nextPref.activePoint
        if (changed) repository.clearSnapshot()
        _uiState.value = _uiState.value.copy(pref = nextPref, activePoint = list[active])
        viewModelScope.launch {
            prefs.setWatchPoints(list, active)
            if (changed) {
                refreshInternal(manual = true)
                WatchService.resync(getApplication())
            }
        }
    }

    fun setPollInterval(sec: Long) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(pollIntervalSec = sec))
        viewModelScope.launch { prefs.setPollInterval(sec) }
    }

    fun setWatchTtl(min: Long) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(watchTtlMin = min))
        viewModelScope.launch { prefs.setWatchTtl(min) }
    }

    fun setSound(enabled: Boolean) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(soundEnabled = enabled))
        viewModelScope.launch { prefs.setSoundEnabled(enabled) }
    }

    fun setFinishAlert(enabled: Boolean) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(finishAlertEnabled = enabled))
        viewModelScope.launch { prefs.setFinishAlertEnabled(enabled) }
    }

    fun setThemeMode(mode: Int) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(themeMode = mode))
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setWashHours(start: Int, end: Int) {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(washStartHour = start, washEndHour = end))
        viewModelScope.launch { prefs.setWashHours(start, end) }
    }

    fun toggleTracked(id: Long) {
        val pref = _uiState.value.pref
        val adding = id !in pref.trackedIds
        val next = if (adding) pref.tracked + id.toString() else pref.tracked - id.toString()
        _uiState.value = _uiState.value.copy(pref = pref.copy(tracked = next))
        val context = getApplication<Application>()
        viewModelScope.launch {
            prefs.toggleTracked(id)
            // 标记「洗衣中追踪」卡片
            WidgetUpdater.updateTracking(context)
            if (adding) {
                // 开始「洗衣中追踪」：服务没在跑就静默启动（只追踪这台、不轰炸其它空闲机），在跑就立刻刷新一轮
                if (!WatchService.isRunning && NotifHelper.hasNotifyPermission(context) && NotifHelper.canPost(context)) {
                    WatchService.startTrackingOnly(context)
                    _uiState.value = _uiState.value.copy(watching = true)
                } else {
                    WatchService.kick(context)
                }
            } else {
                // 误触取消：撤掉该机器的「洗衣中」进行中通知，并让服务立刻刷新
                NotifHelper.cancelTrackingNotification(context, id)
                WatchService.kick(context)
            }
        }
    }

    /** 新手引导看完/跳过，只展示一次 */
    fun setOnboardingDone() {
        val pref = _uiState.value.pref
        _uiState.value = _uiState.value.copy(pref = pref.copy(hasSeenOnboarding = true))
        viewModelScope.launch { prefs.setSeenOnboarding(true) }
    }

    fun setHaierPackage(pkg: String) {
        viewModelScope.launch { prefs.setHaierPackage(pkg) }
    }

    fun waitMinutesOf(d: Device): Int? = WaitCalc.waitMinutes(d.finishTime)
}
