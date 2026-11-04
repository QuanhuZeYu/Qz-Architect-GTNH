# Qz-Architect-GTNH

GTNH 2.9.0 的蓝图内容适配。当前从原 Architect 迁入 GregTech、MalisisDoors、EtFuturum 和 Railcraft 的已有规则；Botania 保留开发运行依赖身份。自有代码采用 [MIT](LICENSE)，第三方派生实现保留[原作者通知](src/main/resources/META-INF/licenses/MalisisDoors-MIT.txt)。

游戏安装需要 Qz-Architect-Minecraft 主 Mod，本仓 Mod 身份为 `qz_architect_gtnh`。纯语义独立装配，目标 Mod 缺席仍能解释已有蓝图；捕获、材料、安装与外观按当前宿主能力返回结果和缺口。蓝图记录身份、PNG 格式及保存数据保持原有合同。

## 独立构建

使用 JDK25 与本仓 Gradle Wrapper，生产制品保留 Java8 bytecode。先向同一 Maven URI 发布核心和 Minecraft 的 `development-java8` 接口，再按[属性](gradle.properties)所选版本消费：

```text
./gradlew build -ParchitectRepository=<Maven URI> -ParchitectCoreVersion=<核心版本> -ParchitectHostVersion=<宿主版本>
./gradlew publishWorkspace -ParchitectRepository=<Maven URI> -ParchitectPublicationRepository=<发布 Maven URI>
```

`src/semantics` 只依赖 `asia.quanhuzeyu.architect:core`，通过 `ContentSemanticsProvider` 贡献规则；`semanticsJar` 产出独立的 `gtnh-semantics`，供没有游戏的 Java8 宿主显式配合核心消费。`src/main` 通过 Minecraft 的宿主／客户端扩展接口贡献捕获、安装和外观能力，编译依赖核心与 `minecraft-host:<宿主版本>:development-java8`。正式 Mod 包含本仓语义输出，核心由 Minecraft 主 Mod 提供。

构建与发布声明见[构建](build.gradle.kts)和[依赖](dependencies.gradle)，协作规则见[入口](AGENTS.md)。游戏组合行为与性能在目标实例单独验收。
