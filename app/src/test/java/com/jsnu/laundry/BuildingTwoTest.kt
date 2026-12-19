package com.jsnu.laundry

import com.jsnu.laundry.data.*
import com.jsnu.laundry.data.api.*
import com.jsnu.laundry.data.model.*
import com.jsnu.laundry.data.prefs.*
import com.jsnu.laundry.viewmodel.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BuildingTwoTest {
    val school = DEFAULT_SCHOOL
    private fun d(id: Long, name: String, state: Int, can: Boolean = false) =
        Device(id = id, name = name, state = state, enableReserve = can, reserveState = if (can) 1 else 0)

    @Test fun defaultAllAndRunningFilterKeepBuildingAndSerialOrder() {
        val list = listOf(d(1,"12号楼01",2),d(2,"2号楼04",1),d(3,"2号楼05",2),d(4,"2号楼01",2,true),d(5,"8号楼2F",2),d(6,"2号楼故障机",3))
        val state = UiState(activePoint = school, devices = list, pref = LaundryPrefs(tracked = setOf("2")))
        assertEquals(DeviceFilter.ALL, state.filter)
        assertEquals(listOf(4L,2L,3L,6L,5L,1L), state.filteredDevices.map { it.id })
        val all = state.copy(filterOverride = 512L to DeviceFilter.ALL)
        assertEquals(listOf(4L,3L,5L,1L), all.copy(filterOverride=512L to DeviceFilter.RUNNING).filteredDevices.map { it.id })
        assertEquals(listOf(2L), state.copy(filterOverride = 512L to DeviceFilter.TRACKED).filteredDevices.map { it.id })
        assertEquals(DeviceFilter.ALL, all.copy(activePoint = WatchPoint(517)).filter)
    }

    @Test fun numericOrderDoesNotChangeWithStatusOrServerOrder() {
        val list = listOf(d(9,"11号楼01",1),d(6,"2号楼10",1),d(5,"２号楼2",2),d(2,"1号楼03",1),
            d(1,"2号楼01",3),d(7,"9号楼10",1),d(8,"10b-1F1",2),d(10,"楼栋未知",1))
        val expected = listOf(1L,5L,6L,2L,7L,8L,9L,10L)
        assertEquals(expected, campusDisplayOrder(list).map { it.id })
        assertEquals(expected, campusDisplayOrder(list.reversed().map { it.copy(state=2) }).map { it.id })
    }

    @Test fun buildingNumberIsNotFloorOrMachineNumber() {
        listOf("2号楼05","二号楼03","学生公寓 02 栋 05","２号楼01","第2栋02").forEach { assertTrue(it, isBuildingTwo(d(1,it,2))) }
        listOf("12号楼02","22号楼01","1号楼2层","楼栋未知","二十二号楼").forEach { assertFalse(it, isBuildingTwo(d(1,it,2))) }
        assertFalse(isBuildingTwo(d(1,"2号楼烘干机",2).copy(category=DeviceCategory.DRYER)))
        val a=UiState(activePoint=school,devices=listOf(d(1,"2号楼02",1),d(2,"12号楼01",3)))
        assertTrue(a.copy(filterOverride = 512L to DeviceFilter.RUNNING).filteredDevices.isEmpty())
        assertEquals(2,a.copy(filterOverride=512L to DeviceFilter.ALL).filteredDevices.size)
    }

    @Test fun schoolCollectsBothWasherPagesAndDeduplicates(){
        val requests = mutableListOf<DeviceDetailReq>()
        val api = object: HaierApi {
            override suspend fun nearPosition(body: NearPositionReq): HaierResp<PositionData> = error("unused")
            override suspend fun deviceDetailPage(body: DeviceDetailReq): HaierResp<DeviceListData> {
                requests += body
                val page = if(body.page==1) listOf(DeviceDto(id=7,name="12号楼01",state=2),DeviceDto(id=8,state=1))
                else listOf(DeviceDto(id=7,name="12号楼01",state=2),DeviceDto(id=9,name="2号楼05",state=2))
                return HaierResp(0,data=DeviceListData(items=page,total=4))
            }
        }
        val repo = LaundryRepository(api)
        val r=runBlocking { repo.fetch(WatchPoint(512L,"","自存校园"),2) }
        assertNull(r.error); assertEquals(3,r.devices.size)
        assertEquals(listOf(1,2),requests.map{ it.page });assertTrue(requests.all { it.categoryCode=="00" && it.floorCode==null })
        assertEquals("2号楼05",UiState(activePoint=school,devices=r.devices).filteredDevices.first().name)
    }

    @Test fun failedLaterPageDoesNotPublishPartialSnapshot(){
        val api=object:HaierApi {
            override suspend fun nearPosition(body:NearPositionReq): HaierResp<PositionData> = error("unused")
            override suspend fun deviceDetailPage(body: DeviceDetailReq): HaierResp<DeviceListData> =
                if(body.page==1) HaierResp(0,data=DeviceListData(listOf(DeviceDto(id=10,state=2)),2L)) else HaierResp(1,"error")
        }
        val repo=LaundryRepository(api)
        val r=runBlocking{ repo.fetch(school,1) }
        assertNotNull(r.error);assertTrue(repo.snapshot.value.isEmpty());assertEquals(0L,repo.lastUpdatedAt)
    }
}
