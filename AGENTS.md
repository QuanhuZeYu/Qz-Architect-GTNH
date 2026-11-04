# Qz-Architect-GTNH 协作入口

中文沟通、注释与提交；继承工作站约束，沿当前分支开发并保护既有内容。

本仓负责 GTNH 蓝图内容适配：纯语义位于 `src/semantics`，仅消费 Qz-Architect 核心；Minecraft 捕获、材料、安装、外观和第三方版本探测位于 `src/main`，单向消费核心与 Minecraft 宿主的明确版本 Maven 开发接口。原版及通用宿主归上游；全部内容能力复用既有 ContentRegistry、ContentSemantics、捕获、安装回执与自有外观网格接口。

- 目标 Mod 缺席仍可装载纯语义；宿主能力缺口沿各职责返回。第三方 ABI 探测保持本仓边界，客户端类仅在客户端扩展生命周期加载。
- 保持既有蓝图身份、字段、PNG 与存档布局，保留 provider/replaces、revision 和不可变业务快照。
- 自有代码统一 MIT，保留 MalisisDoors 等第三方原作者与许可通知。正式 GTNH Mod 嵌入本仓语义输出，核心由 Minecraft 主 Mod 提供，避免重复打包。
- 构建使用 JDK25，生产目标 Java8，GTNH／依赖版本以本仓 Gradle 属性及实时 Git 为准；有 Git 历史时默认 GTNH GitVersion，显式覆盖只作用于当前构建。
- 生产代码变更完成完整 build 与独立审查后及时本地提交。编写测试、游戏启动、部署、push、tag 和 release 需明确授权；实机结论与构建分别记录。

长期设计写近实现；独立说明仅维护跨模块合同与消费入口。临时计划和日志放忽略的 `.superpowers/`，完成任务后清理；正式构建制品与验证证据留在 `build/`。
