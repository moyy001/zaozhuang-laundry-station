package com.jsnu.laundry.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jsnu.laundry.data.model.Device
import com.jsnu.laundry.data.prefs.DEFAULT_SCHOOL
import com.jsnu.laundry.data.prefs.WatchPoint

/** 只读详情。平台列表里的数字 ID 不是扫码编号，不用它拼接洗衣地址。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceInfoSheet(
    device: Device,
    point: WatchPoint,
    configuredId: String?,
    fresh: Boolean,
    onDismiss: () -> Unit,
) {
    val station = if (point.positionId == DEFAULT_SCHOOL.positionId) DEFAULT_SCHOOL.name else point.name
    val state = if (device.state == 2) "使用中" else device.bizStatus.label
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("设备信息", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(device.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(station + " · " + state + if (fresh) "" else "（上次更新）")
            HorizontalDivider()
            Text("设备编号", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (configuredId == null) {
                Text("未配置", style = MaterialTheme.typography.titleMedium)
                Text("这台机器未配置专属入口。设备编号请以海乐生活的设备信息页为准。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SelectionContainer { Text(configuredId, style = MaterialTheme.typography.bodyLarge) }
            }
            device.imeiTail?.let {
                Text("设备 IMEI 尾号  " + it, style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
        }
    }
}
