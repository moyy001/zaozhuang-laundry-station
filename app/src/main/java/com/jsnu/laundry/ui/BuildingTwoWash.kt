package com.jsnu.laundry.ui

import com.jsnu.laundry.data.model.Device
import com.jsnu.laundry.data.model.DeviceCategory
import java.net.URLEncoder

internal object BuildingTwoWash {
    fun entry(positionId: Long, device: Device, keys: Map<String,String> = emptyMap()): String? {
        if (positionId != 512L || device.category != DeviceCategory.WASHER || device.state != 1) return null
        if (!device.name.matches(Regex("2号楼0[1-5]"))) return null
        return keys[device.name]?.takeIf { it.matches(Regex("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")) }?.let { "https://h5.haier-ioc.com/scan?N=$it" }
    }
    fun alipayUri(entry: String) = "alipays://platformapi/startapp?saId=10000007&qrcode=" + URLEncoder.encode(entry, "UTF-8")
}
