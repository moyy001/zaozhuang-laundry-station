package com.jsnu.laundry.watch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jsnu.laundry.MainActivity
import com.jsnu.laundry.system.AlarmHelper
import com.jsnu.laundry.system.NotifHelper

/** 通知操作：定闹钟，或点击正文回到洗衣小站。 */
class WatchActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotifHelper.ACTION_ALARM -> {
                val name = intent.getStringExtra(NotifHelper.EXTRA_DEVICE_NAME) ?: "机器"
                val finish = intent.getStringExtra(NotifHelper.EXTRA_FINISH_TIME)
                if (finish.isNullOrBlank()) {
                    val wait = intent.getIntExtra(NotifHelper.EXTRA_WAIT_MIN, 0)
                    AlarmHelper.createTimer(context, wait, "$name · 洗衣小站")
                } else {
                    AlarmHelper.createAlarm(context, finish, "$name · 洗完提醒")
                }
            }
            NotifHelper.ACTION_OPEN_APP -> {
                runCatching {
                    context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}
