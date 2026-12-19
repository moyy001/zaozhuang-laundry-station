package com.jsnu.laundry

import org.junit.Assert.*
import org.junit.Test
import java.net.URI
import java.net.URLDecoder
import com.jsnu.laundry.ui.BuildingTwoWash
import com.jsnu.laundry.data.model.*

class BuildingTwoWashTest {
    @Test fun allPhotoUrlsRoundTripIntoAlipay() {
        val expected = (1..5).map { "https://h5.haier-ioc.com/scan?N=00000000-0000-4000-8000-00000000000$it" }
        val keys = expected.mapIndexed { i, url -> "2号楼0"+(i+1) to url.substringAfterLast('=') }.toMap()
        expected.forEachIndexed { index, url ->
            val device = Device(name="2号楼0"+(index+1),state=1)
            assertEquals(url,BuildingTwoWash.entry(512L,device,keys))
            val scheme=URI(BuildingTwoWash.alipayUri(url))
            assertEquals("alipays",scheme.scheme)
            assertEquals("platformapi",scheme.host)
            assertEquals("/startapp",scheme.path)
            assertTrue(scheme.rawQuery.startsWith("saId=10000007&qrcode="))
            assertEquals(url,URLDecoder.decode(scheme.rawQuery.substringAfter("&qrcode="),"UTF-8"))
        }
    }
    @Test fun onlyExactIdleCampusWasher() {
        val d=Device(name="2号楼05",state=1)
        val keys=mapOf(d.name to "00000000-0000-4000-8000-000000000001")
        assertNull(BuildingTwoWash.entry(512L,d))
        assertNull(BuildingTwoWash.entry(512L,d,mapOf(d.name to "not-a-uuid")))
        for (state in listOf(-1,0,2,3)) assertNull(BuildingTwoWash.entry(512L,d.copy(state=state),keys))
        for (n in listOf("2号楼06","12号楼05","2号楼050","2号楼5","1号楼05")) assertNull(BuildingTwoWash.entry(512L,d.copy(name=n),keys))
        assertNull(BuildingTwoWash.entry(513L,d,keys))
        assertNull(BuildingTwoWash.entry(512L,d.copy(category=DeviceCategory.DRYER),keys))
    }
}
