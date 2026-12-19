# J2ME Loader DDS

面向安伯尼克 RG DDS 的 Java ME 模拟器。上屏运行 JAR 游戏，下屏模拟功能机键盘。触摸和实体手柄可以一起使用，无需额外的映射软件。

## RG DDS 实机截图

上屏运行按键测试 MIDlet。数字 5 松开时显示的 53 是对应的 Java 键码。

![上屏按键测试](docs/dds/top.png)

| 夜蓝 | 宣纸 | 松绿 |
| --- | --- | --- |
| ![夜蓝](docs/dds/night.png) | ![宣纸](docs/dds/paper.png) | ![松绿](docs/dds/pine.png) |

## 开始游戏

1. 在上屏打开 J2ME DDS，通过「＋」导入自己的 JAR 文件。
2. 首次启动时按游戏原生分辨率设置虚拟屏幕。常见竖屏游戏可先试 240 × 320。
3. 进入游戏画布后，上屏居中等比显示。两侧自动填入装饰边框，游戏画面越宽，边框越窄。
4. 下屏上半部是左右软键、方向盘、确定、菜单和清除，下半部是 1–9、星号、0 和井号。点「主题」在夜蓝、宣纸和松绿间切换，选择会自动保存。

## 实体手柄

长按游戏，选择「设置」→「输入设备」→「按键映射」。点选要绑定的手机键，再按下掌机按钮或拨动摇杆。返回后重新启动游戏。映射按游戏保存，下屏键位不随之改变。

建议先把十字键绑定到方向，A 绑定确定（F），L1 和 R1 分别绑定左右软键。只认数字的游戏可改用 2、4、6、8 移动，5 确认。

## 显示与兼容性

- 目标设备为 RG DDS，上屏 1200 × 720，下屏 960 × 720。请从上屏启动，并保持下屏开启、横向显示。
- 启动时找不到匹配的副屏会沿用单屏配置。恢复副屏后重新启动游戏即可。
- 双屏模式单独使用居中等比缩放和下屏键盘。原版虚拟键盘的布局、颜色设置只作用于单屏模式。
- 下屏游戏键面向 MIDP Canvas。安装、配置、系统对话框和普通表单请在上屏操作。

## 构建

使用 JDK 21 或兼容版本，安装 Android SDK 37、Build Tools 36.0.0 和 NDK 29.0.14206865。Windows 下将源码放在不含空格的路径，避免 ndk-build 解析路径失败。

```sh
git clone --recurse-submodules https://github.com/bestoko/J2ME-Loader-DDS.git
cd J2ME-Loader-DDS
./gradlew :app:assembleOpenDebug
```

Windows 可使用 `gradlew.bat`。APK 位于 `app/build/outputs/apk/open/debug/`。DDS 使用独立应用 ID，存档和配置与原版分开。

## 致谢

感谢 [nikita36078/J2ME-Loader](https://github.com/nikita36078/J2ME-Loader) 及上游贡献者提供模拟器核心、游戏管理和按键映射功能。代码沿用 [Apache License 2.0](LICENSE)。

上屏边框使用 RG DDS 本机 RetroArch 的 `overlays/varcade/default.png`，运行时截取左侧面板并镜像适配。素材权利归原作者，公开分发前请确认授权。
