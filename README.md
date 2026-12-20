# 洗衣小站

![洗衣小站 · 校园洗衣机状态看板](docs/media/station-header.svg)

**出门洗衣前，先看一眼 2 号楼有没有空位。** 洗衣小站是为枣庄科技职业学院定制的 Android 应用：打开就是本校洗衣机列表，不必先开定位。2 号楼排在最前，机号按 **01 → 05** 固定排列；即使机器从空闲变成使用中，也不用重新找它。

**开源版 1.0.6** · Android 8.0+ · Kotlin / Jetpack Compose · [MIT 许可证](LICENSE) · [English overview](README_EN.md)

[看界面](#preview) · [日常使用](#usage) · [构建与安装](#build) · [配置支付宝入口](#handoff)

<a name="preview"></a>
## 同一栋楼，两种看法

| 全部：找你要用的那台 | 使用中：看哪些还在洗 |
| :---: | :---: |
| [<img src="docs/media/dashboard.png" width="285" alt="全部列表中，2 号楼 01 到 05 排在其他楼栋之前">](docs/media/dashboard.png) | [<img src="docs/media/running.png" width="285" alt="使用中筛选，只保留正在运行的设备及其预计洗完时间">](docs/media/running.png) |

*点击图片可放大。两张图来自 1.0.6 开源版的 Android 模拟器，未配置设备码。台数、状态和时间仅代表截图当时。*

### 1.0.6 更新：精简设备卡片

| 机器状态 | 卡片上的操作 |
| --- | --- |
| 空闲 | 未配置时只显示状态。仅当本校 2 号楼机号与本地配置匹配时，才显示「去支付宝洗衣」。 |
| 使用中（包括下一轮可约、已被约和不可约） | 可定闹钟、标记已用或取消追踪，不出现洗衣跳转。 |
| 故障、未知，或本次刷新失败只剩上次的空闲记录 | 不显示洗衣跳转，请刷新后再判断。 |

卡片右侧不再显示收藏星标，已有收藏和顶部「收藏」筛选仍保留。通知和桌面小组件也不再提供通用跳转。点机名旁的 **▾** 可查看营业点、设备状态和设备 IMEI 尾号。**「未配置」** 指没有对应的本地设备编号，不代表机器故障或离线。

<a name="usage"></a>
## 从找空位到取衣

| 你想做什么 | 在应用里怎么做 |
| --- | --- |
| **看看现在能不能洗** | 首页默认是「全部」。先看 2 号楼各机的状态；只想找可直接用的机器，就点「空闲」。看状态时留意「更新于」的时间。 |
| **等一台腾出来** | 在首页点「蹲守空位」，允许通知。不用一直盯着列表；蹲守时长和提醒选项可在设置里调整。 |
| **记住自己用的是哪台** | 在对应的运行卡片上点「标记已用」。「使用中」看的是平台报告的所有运行机器，**「已用」只看你自己标记的机器**，不是订单列表。蹲守期间可开启洗完提醒。 |
| **不打开 App 看进度** | 在桌面小组件里添加「洗衣小站卡片」看当前点位的空闲/可约概况，或添加「洗衣中追踪」看已标记机器的倒计时。 |

**不在默认校区？** 打开「设置 → 监控点位 → 添加洗衣房」。可以用一次大致定位查附近，也可以不授予定位，手填校区坐标（**经度在前、纬度在后**）或在「按编号」里输入洗衣房点位编号。这个编号不是机器的设备编号。不确定楼层时先留空；已保存的点位在升级后会保留。

<a name="build"></a>
## 构建与安装

在装有 **JDK 21、Android SDK 36、Build Tools 36.0.0** 的电脑上克隆项目。仓库自带 Gradle Wrapper，不必单独安装 Gradle。第一次构建需要联网下载依赖。

```sh
git clone https://github.com/moyy001/zaozhuang-laundry-station.git
cd zaozhuang-laundry-station
```

| 目标 | Windows · PowerShell | macOS / Linux |
| --- | --- | --- |
| 构建可安装的调试包 | `.\gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` |
| 运行 JVM 与本地模拟接口测试 | `.\gradlew.bat -PlocalUnitOnly=true :app:testReleaseUnitTest` | `./gradlew -PlocalUnitOnly=true :app:testReleaseUnitTest` |

调试包位于 **`app/build/outputs/apk/debug/app-debug.apk`**。也可以用 Android Studio 打开仓库根目录，选择手机或模拟器后点 **Run**。发布版用 `:app:assembleRelease` 构建后自行签名；包名为 `app.laundry.station`。如果手机上已有同包名但签名不同的版本，调试包不能直接覆盖它。

<a name="handoff"></a>
## 支付宝入口：不配置也能查状态

**「可约」是下一轮可预约，不代表这台机器现在空闲。** 洗衣中的通知和桌面追踪卡片也不显示洗衣跳转按钮。

开源版**不附带真实设备码**。默认仍能看状态、筛选和使用提醒，未绑定设备不显示洗衣按钮。本地配置仅用于本校 2 号楼 01–05。开源版根据点位、设备类型和机名读取本地配置，不包含私用版本的设备映射、USB 采集记录或任何支付凭据。机器更换后请重新核对本地配置。

<details>
<summary><strong>维护自己的设备入口：核对、配置、构建</strong></summary>

1. 用支付宝扫**机身码**，到服务方「设备信息」页核对营业点、机名和设备编号。不要按照片顺序绑定，不要填 IMEI；编号对不上就留空。
2. 复制 [配置示例](local-devices.example.properties) 为仓库根目录的 `local-devices.properties`。每行格式为 `机号=设备UUID`，机号保留前导零（`01` 至 `05`）。只填写有权使用、已逐台核实的设备。
3. 在仓库根目录运行下面两条命令，再重新构建 APK：

```sh
python -m pip install "qrcode[pil]"
python tools/configure_devices.py
```

[配置脚本](tools/configure_devices.py) 在本机生成数据和设备二维码。Git 会忽略这些文件，**但用它们构建的 APK 会包含它们**，不要把该包当作无设备数据的公开版分发。点击入口后仍要在支付宝里核对机号、模式和金额。若未进对应设备页，直接扫机身码；洗衣小站不会代下单、扣款或启动机器。

</details>

## 数据、提醒与反馈

- **定位不是必需权限。** 只有主动查找附近洗衣房时才使用大致位置；选择按编号添加无需定位。收藏、标记与偏好保存在本机，状态数据来自海乐生活。列表返回的设备 IMEI 仅保留后四位用于核对，不能用来推算扫码编号。
- **提醒不是预约。** 空位变化以平台最新状态为准，预计洗完时间不是保证。收不到提醒时先检查通知权限、蹲守是否仍在运行，以及系统是否限制了后台活动。
- **反馈问题**时，可在 [Issues](https://github.com/moyy001/zaozhuang-laundry-station/issues) 说明 Android 版本、操作步骤，以及预期和实际看到的结果。请遮挡设备编号、IMEI、二维码和订单信息。

## 二次开发与致谢

从 [设备数据查询](app/src/main/java/com/jsnu/laundry/data/LaundryRepository.kt)、[列表排序与筛选](app/src/main/java/com/jsnu/laundry/viewmodel/LaundryViewModel.kt) 或 [设备卡片](app/src/main/java/com/jsnu/laundry/ui/DeviceCard.kt) 入手，可以分别修改「取哪些数据」「怎样排列」「每台机器显示什么」。

本项目基于 [xm2284/jsnu-laundry-radar](https://github.com/xm2284/jsnu-laundry-radar/tree/4e0b3e603f2b00f60d57cf66511adbf04623b407) 二次开发，沿用 [MIT 许可证](LICENSE)。感谢上游作者。本项目不是校方、海乐生活或支付宝的官方客户端。
