import com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar

plugins {
    id("com.github.ElytraServers.elytra-conventions") version("v1.1.2")
    id("com.gtnewhorizons.gtnhconvention")
}
group = "asia.quanhuzeyu.architect"
apply(from = "gradle/git-version.gradle")
val semantics by sourceSets.creating
val buildingSemantics by sourceSets.creating
val building by sourceSets.creating {
    // 使用同一套 Forge 与宿主开发接口，不引入原 GTNH 模组的输出。
    compileClasspath = sourceSets.getByName("main").compileClasspath + buildingSemantics.output
}
val architectCoreVersion = project.property("architectCoreVersion").toString()
val architectHostVersion = project.property("architectHostVersion").toString()
dependencies {
    add(semantics.implementationConfigurationName, "asia.quanhuzeyu.architect:core:$architectCoreVersion") { isTransitive = false }
    add(buildingSemantics.implementationConfigurationName, "asia.quanhuzeyu.architect:core:$architectCoreVersion") { isTransitive = false }
    testImplementation("junit:junit:4.13.2")
    testImplementation("asia.quanhuzeyu.architect:core:$architectCoreVersion") { isTransitive = false }
    testImplementation("asia.quanhuzeyu.architect:minecraft-host:$architectHostVersion:development-java8") { isTransitive = false }
    add("devOnlyNonPublishable", "asia.quanhuzeyu.architect:core:$architectCoreVersion") { isTransitive = false }
    add("devOnlyNonPublishable", "asia.quanhuzeyu.architect:minecraft-host:$architectHostVersion:development-java8") { isTransitive = false }
}
sourceSets.main.get().compileClasspath += semantics.output
sourceSets.main.get().runtimeClasspath += semantics.output
sourceSets.test.get().compileClasspath += semantics.output
sourceSets.test.get().runtimeClasspath += semantics.output
tasks.named<JavaCompile>(semantics.compileJavaTaskName) { options.release.set(8) }
val semanticsJar = tasks.register<Jar>("semanticsJar") {
    archiveBaseName.set("gtnh-semantics")
    from(semantics.output)
    from("LICENSE")
}
tasks.named<Jar>("jar") { from(semantics.output) }

val buildingId = "qz_architect_building"
listOf(buildingSemantics, building).forEach { source ->
    tasks.named<JavaCompile>(source.compileJavaTaskName) {
        options.release.set(8)
    }
}
tasks.named<JavaCompile>(building.compileJavaTaskName) {
    // Forge 编译类路径包含 Jabel，编译插件及其依赖沿用主源码的独立处理器路径。
    options.annotationProcessorPath = tasks.named<JavaCompile>("compileJava").get().options.annotationProcessorPath
    options.compilerArgs.add("-proc:none")
}
tasks.named<ProcessResources>(building.processResourcesTaskName) {
    val properties = mapOf("modVersion" to project.version.toString(), "modId" to buildingId)
    inputs.properties(properties)
    filesMatching(listOf("mcmod.info", "version.properties")) { expand(properties) }
}
val buildingSemanticsJar by tasks.registering(Jar::class) {
    archiveBaseName.set("building-semantics")
    from(buildingSemantics.output)
    from("LICENSE")
}
val buildingDevJar by tasks.registering(Zip::class) {
    archiveBaseName.set(buildingId)
    archiveVersion.set(project.version.toString())
    archiveClassifier.set("dev")
    archiveExtension.set("jar")
    destinationDirectory.set(layout.buildDirectory.dir("building"))
    from(building.output, buildingSemantics.output)
    from("LICENSE")
}
// 与正式宿主相同的 SRG 映射，独立重映射建筑模组，避免把两个服务清单合并。
val buildingJar by tasks.registering(ReobfuscatedJar::class) {
    val production = tasks.named<ReobfuscatedJar>("reobfJar")
    inputJar.set(buildingDevJar.flatMap { it.archiveFile })
    archiveBaseName.set(buildingId)
    archiveVersion.set(project.version.toString())
    archiveClassifier.set("")
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
    mcVersion.set(production.flatMap { it.mcVersion })
    srg.set(production.flatMap { it.srg })
    fieldCsv.set(production.flatMap { it.fieldCsv })
    methodCsv.set(production.flatMap { it.methodCsv })
    exceptorCfg.set(production.flatMap { it.exceptorCfg })
    recompMcJar.set(production.flatMap { it.recompMcJar })
    referenceClasspath.from(building.compileClasspath)
    extraSrgEntries.set(emptyList<String>())
}
tasks.named("build") { dependsOn(semanticsJar, buildingSemanticsJar, buildingJar) }
publishing {
    publications.create<MavenPublication>("semantics") {
        artifactId = "gtnh-semantics"
        artifact(semanticsJar)
        pom.licenses { license { name.set("MIT License"); url.set("https://opensource.org/license/mit/") } }
    }
    repositories.maven {
        name = "ArchitectWorkspace"
        url = uri(findProperty("architectPublicationRepository")?.toString()
            ?: layout.buildDirectory.dir("maven").get().asFile.toURI().toString())
    }
}
tasks.register("publishWorkspace") { dependsOn("publishSemanticsPublicationToArchitectWorkspaceRepository") }
