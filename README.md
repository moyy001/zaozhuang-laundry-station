# 洗衣小站 · Android · 开源版 1.0.3

海乐生活第三方只读客户端，基于 [xm2284/jsnu-laundry-radar](https://github.com/xm2284/jsnu-laundry-radar/tree/4e0b3e603f2b00f60d57cf66511adbf04623b407) 修改。保留原 MIT 许可证及应用内许可入口。与校方、海乐生活没有隶属或合作关系。请遵守平台使用规则。本应用不创建订单、不收款、不启动洗衣机。

## 安装与使用

1. 从源码构建并安装 APK（Android 8.0 及以上，包名 app.laundry.station，与原版独立）。新安装直接显示枣庄科技职业学院（海乐点位 512，全部楼层），无需定位。覆盖升级保留已有有效点位及当前选择；没有有效点位时才用学校默认值。
2. 如需更换点位，在「设置 → 监控点位 → 添加洗衣房」内点「查找附近洗衣房」，可只授予这一次大致位置。选择目标楼栋；首次建议楼层留空，避免漏掉未标注楼层的机器。
3. 不想授权或搜索不到时，选「手动输入校区坐标」，按经度、纬度填写；已知海乐洗衣房点位编号时，选「按编号」，填写 positionId（不是设备号或订单号）、自定义名称和可选楼层。也保留江苏师大原版楼栋列表作为手动选项。
4. 选好后自动保存。首页点「切换点位」切换已存洗衣房；在「设置 → 监控点位 → 添加洗衣房」新增或替换。使用提醒功能请允许通知，系统省电限制可能延迟提醒。
5. 枣庄科技职业学院默认只查洗衣机类别 00，逐页读取设备；首页默认「全部」：先显示2号楼，楼内按机号自然升序；其余按楼号、机号自然升序。状态变化不会重排；点「使用中」可只看平台报告正在运行（state=2）的洗衣机，仍保持此顺序。「已用」是个人追踪，不表示平台的运行状态。查询失败请先检查网络、海乐生活中是否可见该点位和楼层筛选条件。校区是否可用取决于平台实际返回，不能通过本地测试保证。洗衣前以海乐生活为准。

## 支付宝入口（默认关闭）

公开源码不含学校机器的真实设备编号、IMEI、二维码、原始照片或签名密钥。未配置时可以查看设备状态，空闲卡沿用「去海乐」。切勿根据照片顺序、现场摆放或机身手写数字推断机号；逐台扫码，在服务方的「设备信息」页核对营业点、机名和设备编号。只配置有权使用且已经核对的设备，编号有冲突时不要支付。

1. 复制 `local-devices.example.properties` 为项目根目录下的 `local-devices.properties`，每行填写一台已核实的 `01=设备UUID`（支持 01–05）。不要填 IMEI。
2. 安装 Python 依赖 `python -m pip install "qrcode[pil]"`，运行 `python tools/configure_devices.py`，然后构建 APK。真实配置和生成的二维码资源已在 .gitignore 中排除；自建的 APK 会包含这些资源，请勿当作无设备数据的公开包分发。
3. 只有枣庄科技职业学院（点位 512）2 号楼已配置且空闲的洗衣机才显示「去支付宝洗衣」。确认机号后再打开支付宝。如果没有进入设备页，请使用支付宝扫机身码。是否下单和付款由用户在官方页面决定。

## 隐私和功能

主动查找附近时才申请前台大致位置；仅向海乐发送当次大致位置或手填坐标，不在本地存储搜索坐标。手动按编号不需要定位。选点后按编号和楼层查询设备；收藏、使用偏好和统计保存在本机。移除原版华为 AGC、友盟统计和第三方推送，不需要平台账号、手机号、密钥或登录令牌。保留本地空闲提醒、取衣追踪和两个桌面组件。

## 开发

使用 JDK 21、Android SDK 36（Build Tools 36.0.0）、Gradle 8.14.3。初次同步需要访问 Google Maven、Maven Central 和 Gradle 分发站点。Android Studio 打开包含 settings.gradle.kts 的目录。Windows：

    gradlew.bat :app:assembleDebug
    gradlew.bat -PlocalUnitOnly=true :app:testReleaseUnitTest
    gradlew.bat :app:assembleRelease

Linux/macOS 用 ./gradlew 替代 gradlew.bat。默认包含 src/robolectric 下的扩展 UI 测试；localUnitOnly 仅使用 src/test 下的纯 JVM 和本机回环模拟接口测试。源码不包含签名私钥。发布版本需要自行签名，覆盖安装须使用同一私钥并提高 versionCode。

核心修改：
- app/build.gradle.kts：独立 applicationId；原 Kotlin namespace 不变。
- data/prefs/PrefsStore.kt：watchPoints 默认使用枣庄科技职业学院；WatchPoint.positionId = 0 只表示未选择，不能发起设备查询。
- MainActivity.kt、ui/StationPicker.kt：学校首页、自选点位、可选粗略定位、坐标查询、编号与楼层校验。
- data/LaundryRepository.kt、viewmodel/LaundryViewModel.kt：未选点不请求、切换快照失效、网络错误提示和缓存回退。
- 设置 → 关于：使用指南与 MIT 许可。LICENSE 与应用内 assets/LICENSE 均保留原文。

本地验证覆盖打包签名、模拟器离线交互和模拟接口，不代表真实校区在线服务或后台提醒已经过真机测试。
