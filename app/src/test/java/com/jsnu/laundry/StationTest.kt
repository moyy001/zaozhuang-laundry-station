package com.jsnu.laundry

import com.jsnu.laundry.data.LaundryRepository
import com.jsnu.laundry.data.api.*
import com.jsnu.laundry.data.prefs.*
import com.jsnu.laundry.ui.coordinates
import com.jsnu.laundry.ui.station
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class StationTest {
    @Test fun coordinateValidation() {
        assertEquals(NearPositionReq(120.5, 31.2), coordinates(" 120.5， 31.2 "))
        listOf("nan,30", "181,12", "30,100", "1", "1,2,3", "NaN,1", "1,Infinity").forEach { assertNull(coordinates(it)) }
    }
    @Test fun pointValidation() {
        listOf("0", "-5", "12.5", "abc", "", "999999999999999999999999").forEach { assertNull(station(it,"","")) }
        assertEquals(WatchPoint(517, "3", "东楼 · 3楼"), station("517", " 东楼 ", " 3 "))
        assertEquals("洗衣房 517", station("517", "", "")?.name)
    }
    @Test fun invalidPointDoesNotRequestDevices() {
        var calls = 0
        val api = object : HaierApi {
            override suspend fun nearPosition(body: NearPositionReq): HaierResp<PositionData> = error("unexpected")
            override suspend fun deviceDetailPage(body: DeviceDetailReq): HaierResp<DeviceListData> {
                calls++
                return HaierResp(0)
            }
        }
        val result = runBlocking { LaundryRepository(api).fetch(WatchPoint()) }
        assertNotNull(result.error)
        assertEquals(0, calls)
    }
    @Test fun schoolWhenNoSavedPoint() {
        val school = WatchPoint(positionId = 512L, name = "枣庄科技职业学院")
        assertEquals(listOf(school), savedOrDefaultPoints(emptyList()))
        assertEquals(listOf(school), savedOrDefaultPoints(listOf(WatchPoint())))
        assertEquals(school, LaundryPrefs().activePoint)
        assertEquals("", school.floorCode)
        assertNull(school.categoryCode)
    }
    @Test fun keepExistingSelectionAndFloorOnUpgrade() {
        val saved = listOf(WatchPoint(43795, "2", "教学楼"), WatchPoint(517, "3", "东楼"))
        val result = savedOrDefaultPoints(saved)
        assertEquals(saved, result)
        assertEquals(saved[1], LaundryPrefs(watchPoints = result, activePointIndex = 1).activePoint)
    }
    @Test fun offlineDoesNotReportZeroAvailable() {
        val api = object : HaierApi {
            override suspend fun nearPosition(body: NearPositionReq): HaierResp<PositionData> = error("unexpected")
            override suspend fun deviceDetailPage(body: DeviceDetailReq): HaierResp<DeviceListData> {
                throw java.net.UnknownHostException("unreachable.example")
            }
        }
        val repo = LaundryRepository(api)
        val result = runBlocking { repo.fetch(WatchPoint(517)) }
        assertEquals("暂时无法连接海乐生活，请检查网络后重试。", result.error)
        assertEquals(0L, repo.lastUpdatedAt)
    }
    @Test fun nearbyThenSelectedFloor() {
        MockWebServer().use { server ->
            server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
            server.enqueue(MockResponse().setBody("""{"code":0,"data":{"items":[{"id":517,"name":"东楼","address":"一区"}]}}"""))
            server.enqueue(MockResponse().setBody("""{"code":0,"data":{"items":[{"id":7,"name":"7号","state":1},{"id":7,"state":1},{"id":8,"state":3}]}}"""))
            val api = Retrofit.Builder().baseUrl("http://127.0.0.1:${server.port}/")
                .addConverterFactory(Json { encodeDefaults = true; explicitNulls = false }.asConverterFactory("application/json".toMediaType()))
                .build().create(HaierApi::class.java)
            runBlocking {
                val room = api.nearPosition(coordinates("120.5,31.2")!!).data!!.items.single()
                val req = server.takeRequest()
                assertEquals("/position/nearPosition", req.path)
                assertTrue(req.body.readUtf8().contains("120.5"))
                val result = LaundryRepository(api).fetch(station(room.id.toString(), room.name!!, "3")!!)
                assertEquals(listOf(7L,8L), result.devices.map { it.id })
                val deviceReq = server.takeRequest()
                assertEquals("/position/deviceDetailPage", deviceReq.path)
                val body = Json.decodeFromString<DeviceDetailReq>(deviceReq.body.readUtf8())
                assertEquals(517L, body.positionId)
                assertEquals("3", body.floorCode)
            }
        }
    }
}
