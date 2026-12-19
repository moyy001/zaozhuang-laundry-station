package com.jsnu.laundry

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.jsnu.laundry.data.model.BizStatus
import com.jsnu.laundry.data.model.Device
import com.jsnu.laundry.data.prefs.LaundryPrefs
import com.jsnu.laundry.data.prefs.PrefsStore
import com.jsnu.laundry.data.prefs.WatchPoint
import com.jsnu.laundry.system.NotifHelper
import com.jsnu.laundry.viewmodel.DeviceFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v1.1.2 回归：通知修复、点位迁移、QQ 协议、已用标签、洗完提醒开关 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class V112LogicTest {

    private fun context() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `默认枣庄科技职业学院全部楼层`() {
        assertEquals(512L, LaundryPrefs().activePoint.positionId)
        assertEquals("", LaundryPrefs().activePoint.floorCode)
    }

    @Test
    fun `洗完提醒总开关默认开启`() {
        assertTrue(LaundryPrefs().finishAlertEnabled)
    }

    @Test
    fun `关注筛选改名为已用且不竖排`() {
        assertEquals("已用", DeviceFilter.TRACKED.label)
    }

    @Test
    fun `通知渠道升级为v2且为高优先级`() {
        val ctx = context()
        NotifHelper.ensureChannels(ctx)
        val nm = ctx.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = nm.getNotificationChannel(NotifHelper.CHANNEL_ALERT)
        assertNotNull(ch)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, ch!!.importance)
        assertEquals("watch_alert_v2", NotifHelper.CHANNEL_ALERT)
    }

    @Test
    fun `关闭提示音时命中通知依然构造（回归通知全丢bug）`() {
        val ctx = context()
        NotifHelper.ensureChannels(ctx)
        val d = Device(id = 99L, name = "1号洗衣机", state = 1) // 空闲
        val muted = NotifHelper.hitNotification(ctx, d, sound = false)
        assertNotNull(muted)
        assertEquals(NotifHelper.CHANNEL_ALERT, muted.channelId)
        val loud = NotifHelper.hitNotification(ctx, d, sound = true)
        assertNotNull(loud)
    }

    @Test
    fun `首轮汇总通知与洗完通知可正常构造`() {
        val ctx = context()
        NotifHelper.ensureChannels(ctx)
        val list = listOf(
            Device(id = 1L, name = "A", state = 1),
            Device(id = 2L, name = "B", state = 2, enableReserve = true, reserveState = 1),
        )
        val summary = NotifHelper.summaryNotification(ctx, list, "二组团4楼", sound = true)
        assertNotNull(summary)
        val finish = NotifHelper.finishNotification(ctx, Device(id = 3L, name = "C", state = 1), sound = false)
        assertNotNull(finish)
        // 汇总文案含空闲/可约数量
        val text = summary.extras.getString("android.text") ?: ""
        assertTrue(text.contains("空闲"))
    }

    @Test
    fun `空闲机器汇总最快为现在`() {
        assertEquals("现在", NotifHelper.fastestText(listOf(Device(id = 1L, state = 1))))
    }
}
