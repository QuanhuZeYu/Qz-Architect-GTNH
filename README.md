# Qz-Architect-GTNH

GTNH 2.9.0 的蓝图内容适配。主扩展适配 GregTech、Ender IO、MalisisDoors、EtFuturum 和 Railcraft；Botania 保留开发运行依赖身份。自有代码采用 [MIT](LICENSE)，第三方派生实现保留[原作者通知](src/main/resources/META-INF/licenses/MalisisDoors-MIT.txt)。

游戏安装需要 Qz-Architect-Minecraft 主 Mod，本仓 Mod 身份为 `qz_architect_gtnh`。纯语义独立装配，目标 Mod 缺席仍能解释已有蓝图；捕获、材料、安装与外观按当前宿主能力返回结果和缺口。蓝图记录身份、PNG 格式及保存数据保持原有合同。

## Ender IO 2.10.51

将同一频道的发送端和接收端一起框入选区。工作台「建造 → 内部连接 → 投影频道设置」默认关闭，开启后才按投影实例为能源、物品、流体和轨道重建频道。保留收发方向和公私域，不复用原地址。选区外还有端点、缺少配对或无法确认归属的连接不随图迁移。私有频道只支持本人，施工时需要实例所有者在线。

| 内容 | 支持范围 |
| --- | --- |
| 导管束 | 按管件计料。同格支持物品、流体、能源、红石及已启用的 ME、OC、气体管位。保留档位、手动断开、端口模式、进出颜色、红石控制、物品优先级与轮询等配置。伪装板、物品过滤升级、附带额外标签的流体过滤和覆盖非空管束需另行处理。 |
| 机器 | 合金炉、SAG 磨粉机、储罐、缓冲器、农场、发电机和方尖碑等 22 种机型。机身保持直立，正面和农场锁定区保留水平旋镜；六面 I/O 跟随完整变换，Y 镜像交换上下端口。自动合成器仅支持空配方，缓冲器限未涂装的普通型号。 |
| 收发器 | 保留堆叠缓冲、红石控制和内置过滤条件；过滤模板限无附加标签的命名物品。预览为静态外观。 |

机器与收发器按配置冷启动，库存、升级件、存量能源与流体、在制任务和在途矿车不会从源机带到目标。覆盖前先清空并停机。

## 可选建筑扩展

`qz_architect_building` 与 `qz_architect_gtnh` 是两个独立的 Forge 模组。客户端和服务端都安装同版的 `qz_architect`，再按需安装任一扩展或同时安装。使用 `build/libs` 里的正式 Mod 包，不把 `dev`、`sources` 或单独的语义包放进游戏。建筑扩展不附带原建材模组。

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

`build` 同时生成建筑扩展；`buildingJar` 构建重映射后的正式包，`buildingSemanticsJar` 仅生成可与独立核心配合的纯语义包。缺少原模组时仍可解释蓝图，外观、材料和施工分别报告缺失能力。

## 独立构建

使用 JDK25 与本仓 Gradle Wrapper，生产制品保留 Java8 bytecode。先向同一 Maven URI 发布核心和 Minecraft 的 `development-java8` 接口，再按[属性](gradle.properties)所选版本消费：

自身版本由统一 Git helper 派生，`versionInfo` 显示实际值；精确数字 tag 使用 tag 名，后续提交带距离与哈希，dirty 附内容指纹，无数字 tag 使用 `0.0.0-dev-g<sha>`。自身 `architectGtnhVersion` 和环境版本覆盖已废除；`architectCoreVersion`、`architectHostVersion` 保留为上游依赖版本。正式发布先执行 `verifyReleaseVersion -PreleaseTag=<tag>`，要求 clean、精确 annotated 数字 tag。

```text
./gradlew build -ParchitectRepository=<Maven URI> -ParchitectCoreVersion=<核心版本> -ParchitectHostVersion=<宿主版本>
./gradlew publishWorkspace -ParchitectRepository=<Maven URI> -ParchitectPublicationRepository=<发布 Maven URI>
```

仓库优先使用 `-ParchitectRepository=<Maven URI>` 或 `ARCHITECT_REPOSITORY`；工作站默认依次发现根 `build/architect-maven`、`.local/maven`、`build/maven`。独立检出或外部 CI 须提供包含所选核心与宿主接口的仓库，版本保持独立声明。

`src/semantics` 只依赖 `asia.quanhuzeyu.architect:core`，通过 `ContentSemanticsProvider` 贡献规则；`semanticsJar` 产出独立的 `gtnh-semantics`，供没有游戏的 Java8 宿主显式配合核心消费。`src/main` 通过 Minecraft 的宿主／客户端扩展接口贡献捕获、安装和外观能力，编译依赖核心与 `minecraft-host:<宿主版本>:development-java8`。正式 Mod 包含本仓语义输出，核心由 Minecraft 主 Mod 提供。

构建与发布声明见[构建](build.gradle.kts)和[依赖](dependencies.gradle)，协作规则见[入口](AGENTS.md)。游戏组合行为与性能在目标实例单独验收。

## GregTech 内容合同

先覆盖 GTNH 2.9.0 所选 GregTech 5.09.54.265 的内容，再沿同一职责扩展其他 GTNH 内容。基线源码为 GT5-Unofficial tag `5.09.54.265`（`bb00f3f1023e20d3cce84cf09abb442d22a3a5a5`）。普通方块、方块实体与实体分别按实际注册入口盘点；共享 GT MetaTileEntity 表的实例按通用承载和自身能力评价。GT++、TecTech 等独立 Mod 自有注册内容归各自后续专题。

- Qz-Architect 继续定义自足语义与施工合同。Qz-Architect-Minecraft 维护通用宿主能力。所有 GT 身份、数值映射、版本探测及原生调用归本仓。自有代码 MIT，JDK25 编译 Java8；保留既有 UILib 消费版本。
- 纯语义模块在缺少 GT／Minecraft 时仍解释内容、变体、方向、关系、配置与资源。原始 NBT 作为来源保真信息，明确的正式状态决定变换、比较、材料和施工。已有 `gregtech:basic_machine` 记录继续解释。
- 捕获在宿主线程取得有界事实快照，后续解释复用既有注册表和流式流水线。GT 加载完成后发布构造名、物品形态与宿主编码映射；快照按既有 revision 失效。
- 旋转和镜像同时处理方向、侧面配置、连接与结构关系，显示、材料和施工消费同一份目标解释。能源、流体、物品和消耗品分别按资源职责处理；配置电路等幽灵槽与实际库存区分。
- 生存施工通过既有材料、权限、现场判断和安装回执消费资源并核对结果；创造复原按正式目标状态执行。身份未知、外来扩展字段或尚未实现的原生状态在所属职责报告具体缺口，保留可解释内容。
- 外观通过 AppearanceMesh 与现有自有 backend 输出，使用当前资源图集、颜色及状态；资源重载使缓存失效。缺模型显示既有占位并报告能力缺口，覆盖统计分别记录语义、捕获、变换、材料、施工和外观。

### 内容族

普通族包含机壳、材料／宝石储存块、石材／混凝土、玻璃、矿石、长距离管线及特殊形状；变体使用来源声明的命名材料、部件或状态，宿主 metadata 只归编码。FrameBox 的普通框架与 MTE 位分开。

机器与管线按 MetaTileEntity 命名原型映射，区分普通机器、控制器／舱室、线缆、流体管、物品管与框架。通用朝向、连接、染色、盖板、库存及模式分别投影；子类配置按声明接入，原型存在本身不等于配置完整。

GT 高级无线红石、传统无线红石和 TecTech 末影流体盖板只记录蓝图内的收发关系。按原生网络、公私域和地址分组；同组任一端在选区外，或无法证明完整收发，就只保留盖板与门控、反相等设置。普通与创造来源均不携带原频道。

工作台「建造 → 内部连接 → 投影频道设置」默认关闭。开启后按实例分配新地址，不接入来源网络。传统无线的数字地址有限，现存设备占用或无法查明时跳过该项并提示换用新实例。

实体按注册与生命周期处理。已点燃火药桶保留姿态、运动和引信语义并进入现有实体能力链；Drone 的瞬态生命周期明确归适配职责。渲染用块实体沿实际状态定义解释其显示资料与所属关系。

### 机族能力组合

目标是让机族只提供所属事实、资格与原生动作，共同层维护版本闭包、动作协调及失败归属。纯语义、宿主与客户端保持现有依赖方向；复用 ContentRegistry、provider/replaces、revision、Core 多材料 Action／Outcome、宿主 INSTALL 和自有网格。

同格资源动作先比较完整目标与现场，按所属资源步骤合并材料，一次交由 Core 预扣；执行在同一服务器动作内重核 expected、权限、全部只读准备与材料，依序调用正常原生操作，最终核完整正式语义。所属原生接口能够实现的零材料状态步骤仍参与执行；不能建立该状态的原生接口在报价前明确拒绝。明确证明未写入且未改变的拒绝返回 UNCHANGED；Uncertain 或首写后无法确认完整结果返回 UNKNOWN，保留整份预扣，不引入自动重试、回滚、补偿账本或恢复日志。

固定发布事实包含原型身份、ABI、额定容量和物理布局；每个新用途根据固定 Profile、流体及盖板输入形成所属能力视图，旧用途保留原引用。绑定失败保留可恢复的发布输入；新注册只影响新用途。共同入口依据能力归属工作，组合阶段检查必需能力缺席与重复 owner。内建原始型号完整性约束独立保留，所选 Binding 提供用途操作资格，provider/replaces 不移除原有必需字段。发电机声明容量方法归属及持液规则；固定用途的能源资格共同表达身份、形状、目标和运行时约束，能源中心只消费接口。

命名查找只消费同用途固定注册事实；输出过滤不以真实Tank存在为前提。相同发布中的物品命名表共享不可变事实，执行仍验证原生身份漂移。旧来源迁移在配置缺席时先返回所属诊断路径，不提前执行未准入扩展回调。单次能源观察可复用形状、模式与叶保存结果；工具操作及首写前后分别取得新观察，不跨调用缓存现场。

布局声明包含 backing 槽数、实物／显示／保留槽归属和单件约束；原生载体身份、来源显示资料的保留或拒绝、运行时物品准入仍归机族。来源解释与现场写入资格分离。

客户端策略在客户端生命周期装载，使用当前固定业务能力和资源版本，明确处理专用优先、通用 fallback 与重复认领。公共 ABI 机制只读取已证明的标准 cube 数据，不调用原生绘制回调。共同图集版本和选项、上下文、内容版本分别持有依赖；缓存按真实依赖失效。

### 验收入口

跨档无线用例：对同一座一发两收测台，分别截取一发一收和全部三端。前者两块盖板都在但不联动，后者开启投影后两灯响应；关闭后输入不再改变输出。另核对同名公私域、不同拥有者、单向端点、反相与数字重号。

按普通方块、机器／管线、专用块实体／实体逐族核对真实链路。离线装配检查缺模组语义，制品检查 Java8、依赖方向与许可；代码变更完成完整 build、独立审查和方法级 Sonar 度量。实机通过 SDK 核对单／联合资源增量、零材料步骤、初装开关、新机与原位、异常分类、库存来源策略、旧／新用途版本、资源重载与自有外观，结论对应当前制品。验证结束恢复玩家资料、关闭探针、正常退出并清理本轮临时目录。

跨仓职责与数据合同见 [Qz-Architect](../Qz-Architect/README.md)，宿主使用与扩展入口见 [Qz-Architect-Minecraft](../Qz-Architect-Minecraft/README.md)。
