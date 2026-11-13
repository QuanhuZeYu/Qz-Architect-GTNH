plugins {
    id("com.github.ElytraServers.elytra-conventions") version("v1.1.2")
    id("com.gtnewhorizons.gtnhconvention")
}
group = "asia.quanhuzeyu.architect"
findProperty("architectGtnhVersion")?.toString()?.let { version = it }
extra["modVersion"] = version.toString()
val semantics by sourceSets.creating
val architectCoreVersion = providers.gradleProperty("architectCoreVersion").get()
val architectHostVersion = providers.gradleProperty("architectHostVersion").get()
dependencies {
    add(semantics.implementationConfigurationName, "asia.quanhuzeyu.architect:core:$architectCoreVersion") { isTransitive = false }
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
tasks.named("build") { dependsOn(semanticsJar) }
publishing {
    publications.create<MavenPublication>("semantics") {
        artifactId = "gtnh-semantics"
        artifact(semanticsJar)
        pom.licenses { license { name.set("MIT License"); url.set("https://opensource.org/license/mit/") } }
    }
    repositories.maven {
        name = "ArchitectWorkspace"
        url = uri(providers.gradleProperty("architectPublicationRepository").orElse(layout.buildDirectory.dir("maven").map { it.asFile.toURI().toString() }).get())
    }
}
tasks.register("publishWorkspace") { dependsOn("publishSemanticsPublicationToArchitectWorkspaceRepository") }
