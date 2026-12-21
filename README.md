# Qz Architect · GTNH 与建筑扩展

为建筑师增加工业设备、管线、建材和装饰支持。工业与建筑扩展可以单独安装，也可以一起使用。

GTNH 2.6.0 至 2.9.3 的正式版和 [Qz-GTNH 列出的预览版](https://github.com/QuanhuZeYu/Qz-GTNH/blob/main/compatibility.json) 共用一套扩展。目标版本缺少对应部件或无法还原配置时，施工会跳过该项并保留对应材料。

[下载扩展](#安装) · [主模组安装说明](https://github.com/QuanhuZeYu/Qz-Architect-Minecraft#安装) · [0.1.0-beta3 更新说明](.changelogs/0.1.0-beta3.md) · [工业设备](#工业设备) · [建筑装饰](#建筑装饰)

## 安装

先按[建筑师 0.1.0-beta4 的安装说明](https://github.com/QuanhuZeYu/Qz-Architect-Minecraft/releases/tag/0.1.0-beta4)装好主模组和前置，再按蓝图内容选择扩展。关闭游戏和专服，将所选 JAR 放入 `mods`，替换同一扩展的旧版。

| 需要处理的内容 | 放入 `mods` 的扩展 |
| --- | --- |
| GregTech 机器与管线、Ender IO、Railcraft、MalisisDoors、Et Futurum 等 | [qz_architect_gtnh-0.1.0-beta3.jar](https://github.com/QuanhuZeYu/Qz-Architect-GTNH/releases/download/0.1.0-beta3/qz_architect_gtnh-0.1.0-beta3.jar) |
| ArchitectureCraft、Carpenter’s Blocks、Catwalks、LittleTiles、装饰方块与灯具等 | [qz_architect_building-0.1.0-beta3.jar](https://github.com/QuanhuZeYu/Qz-Architect-GTNH/releases/download/0.1.0-beta3/qz_architect_building-0.1.0-beta3.jar) |

客户端与专服安装同一组扩展。扩展不附带原内容模组；缺少原模组时仍可以读取蓝图，但不一定能还原材料、外观或施工动作。`dev`、`sources` 和独立语义包只供开发使用。

## 工业设备

### GregTech

| 起始版本 | 可还原的内容 |
| --- | --- |
| GTNH 2.6.0 | 花岗岩等普通建材、部分机壳和材料储存块 |
| GTNH 2.9.0-beta-1 | 独立矿石方块 |
| GTNH 2.9.0-beta-3 | 部分机器、控制器、舱室、框架和管线 |

旋转或镜像时，方向、连接、染色和盖板随结构变换。具体机器可恢复的配置以工作台提示为准。

**ME 输出总线和输出仓**在 GTNH 2.9.0-beta-3 和 2.9.0-RC-1 上的刷新间隔固定为 40 tick，RC-2 起可按蓝图还原。向固定间隔的版本迁移时，若蓝图设置了其他间隔，施工会跳过该设备。基础容量与对应标准设备不符时也会跳过，保留材料。

**建议保持流体和储能初装关闭。** 补入的流体和电量不能取回。有余额时无法移除实例，关闭选项也不会清除余额。

### 跨存档保留内部连接

1. 捕获时把同一频道的发送端、接收端全部框进去。越界或配对不完整的连接不迁移。
2. 放置投影，在「建造 → 内部连接」开启「投影频道设置」。此选项默认关闭。
3. 施工时为这个实例分配新地址，不接入原来的网络。多个投影可以各自运行。

适用于受支持的 GT 高级无线红石、传统无线红石、TecTech 末影流体盖板和 Ender IO 收发器。GTNH 2.9.0-beta-3 至 2.9.0-RC-2 的 TecTech 末影流体盖板按整台设备保存频道，不支持迁移。传统无线地址有限，不能安全分配时会跳过并提示。

### Ender IO

能源、物品、流体和轨道频道会保留收发方向和公私域。私有频道只支持本人，施工时需要实例所有者在线。新版流体管带回旧整合包时，缺少相应档位的管束保留原始资料。

| 内容 | 支持范围 |
| --- | --- |
| 导管束 | 按管件计料。同格支持物品、流体、能源、红石及已启用的 ME、OC、气体管位。保留档位、手动断开、端口模式、进出颜色、红石控制、物品优先级与轮询等配置。伪装板、物品过滤升级、附带额外标签的流体过滤和覆盖非空管束需另行处理。 |
| 机器 | 合金炉、SAG 磨粉机、储罐、缓冲器、农场、发电机和方尖碑等 22 种机型。机身保持直立，正面和农场锁定区保留水平旋镜；六面 I/O 跟随完整变换，Y 镜像交换上下端口。自动合成器仅支持空配方，缓冲器限未涂装的普通型号。 |
| 收发器 | 保留堆叠缓冲、红石控制和内置过滤条件；过滤模板限无附加标签的命名物品。预览为静态外观。 |

机器与收发器按配置冷启动，库存、升级件、存量能源与流体、在制任务和在途矿车不会从源机带到目标。覆盖前先清空并停机。

## 建筑装饰

| 内容 | 支持范围 |
| --- | --- |
| Chisel、Ztones | 装饰花色、连纹玻璃和灯板。无方向整格成品支持投影辅助放置。ChiselTones 沿用 Ztones 成品。 |
| ArchitectureCraft 1.12.19 | 105 种可放置形状均有预览。76 种读取当前资源包的模型，29 种按接缝、窗框或坡度生成。无法精确镜像时保留安装面和横向，不替换左右手成品。 |
| Carpenter’s Blocks、Catwalks | 普通块、坡、楼梯与贴面，走道、笼梯、支柱、灯带和警示胶带。 |
| ForgeMultipart、ForgeMicroblock | 面、空心面、角、边、柱，按格从空位开始装配。未知混合部件整格保留。 |
| LittleTiles | 普通和彩色长方体按原生分件成品计料。固定结构限相邻两格、每格一个箱体、双向引用匹配且无掉落栈。支持变换预览、生存整组扣料和创造复原，安装需要两个空位。切角和嵌套实体保留来源。 |
| BiblioCraft、BiblioWoods | 空载书架、展示架、药水架和独立座椅。受锁或带库存的家具不按空家具重建。 |
| Binnie、Natura、Biomes O’ Plenty、TConstruct、OpenBlocks | 拼花、陶瓷、彩色玻璃、木板、装饰砖与普通电梯。 |
| ProjectRed、Extra Utilities、Ender IO、FloodLights | 选定灯具的灯体和安装面；不复制能源、燃料或电网连接。家具和部分灯具使用近似外观。 |

ArchitectureCraft 的镜像受成品和安装姿态限制。左右手屋檐、檐口及部分柱饰和栏杆共 15 种形状在镜像时保留占位。带横移的转角若需要纵移，也会提示姿态缺口。

<details>
<summary>开发者：独立构建与语义包</summary>

使用 JDK 25，生产目标为 Java 8。先将建筑师核心和 Minecraft 宿主的 `development-java8` 开发接口发布到同一 Maven 仓库。默认上游版本见 [gradle.properties](gradle.properties)。

```text
./gradlew build -ParchitectRepository=<Maven URI> -ParchitectCoreVersion=<核心版本> -ParchitectHostVersion=<宿主版本>
./gradlew publishWorkspace -ParchitectRepository=<Maven URI> -ParchitectPublicationRepository=<发布 Maven URI>
```

`build` 会生成两套可装进游戏的模组。`semanticsJar` 和 `buildingSemanticsJar` 只提供不依赖游戏的内容解释，供独立 Java 程序使用。

</details>

[构建脚本](build.gradle.kts) · [维护索引](Agent.Readme.md) · [MIT](LICENSE) · [MalisisDoors 原作者通知](src/main/resources/META-INF/licenses/MalisisDoors-MIT.txt)
