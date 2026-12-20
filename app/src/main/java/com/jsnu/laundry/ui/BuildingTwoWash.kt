package com.jsnu.laundry.ui

import com.jsnu.laundry.data.model.BizStatus
import com.jsnu.laundry.data.model.Device
import com.jsnu.laundry.data.model.DeviceCategory
import com.jsnu.laundry.data.prefs.DEFAULT_SCHOOL
import java.net.URLEncoder

internal object BuildingTwoWash {
    private val label = Regex("2号楼0[1-5]")
    private val uuid = Regex("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")

    // 只读详情可随时查看本机配置。机身编号不等同于列表 ID 或 IMEI。
    fun configuredId(positionId: Long, device: Device, keys: Map<String, String>): String? {
        if (positionId != DEFAULT_SCHOOL.positionId || device.category != DeviceCategory.WASHER) return null
        if (!label.matches(device.name)) return null
        return keys[device.name]?.takeIf { uuid.matches(it) }
    }

    fun entry(positionId: Long, device: Device, keys: Map<String, String> = emptyMap()): String? {
        if (device.bizStatus != BizStatus.IDLE) return null
        return configuredId(positionId, device, keys)?.let { "https://h5.haier-ioc.com/scan?N=$it" }
    }

    fun alipayUri(entry: String) = "alipays://platformapi/startapp?saId=10000007&qrcode=" + URLEncoder.encode(entry, "UTF-8")
}
