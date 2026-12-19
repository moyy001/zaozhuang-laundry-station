package com.jsnu.laundry.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap

@Composable
internal fun BuildingTwoWashDialog(name: String, entry: String) {
    var show by remember(entry) { mutableStateOf(false) }
    var failed by remember(entry) { mutableStateOf(false) }
    val context = LocalContext.current
    TextButton(onClick = { failed = false; show = true }) { Text("去支付宝洗衣") }
    if (!show) return
    val image = remember(entry, context.assets) {
        try {
            context.assets.open("local-wash/${entry.substringAfterLast('=')}.png").use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        } catch (_: java.io.IOException) { null }
    }
    AlertDialog(onDismissRequest = { show = false }, title = { Text("枣庄科技职业学院 · $name") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (image != null) Image(image, "$name 设备二维码", Modifier.size(172.dp))
                Spacer(Modifier.height(8.dp))
                if (failed) Text("未能打开支付宝。", color = MaterialTheme.colorScheme.error)
                Text("在支付宝里核对机号、模式和金额后再付款。若没到设备页，请扫机身码；也可截图识别上方设备码（如有）。")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BuildingTwoWash.alipayUri(entry)))
                    .setPackage("com.eg.android.AlipayGphone")
                try { context.startActivity(intent) }
                catch (_: ActivityNotFoundException) { failed = true }
                catch (_: SecurityException) { failed = true }
            }) { Text("打开支付宝") }
        },
        dismissButton = { TextButton(onClick = { show = false }) { Text("返回") } }
    )
}
