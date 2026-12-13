import java.time.LocalDate
import java.time.format.DateTimeFormatter

plugins {
    `java-library`
    `maven-publish`
}

description = "World generation for Minestom"
group = "rocks.minestom"

val minestomVersion = "2026.12.08a-26.4"
val mcVersion = "26.4"
val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd"))
val releaseSuffix = providers.gradleProperty("releaseSuffix").orElse("").get()
require(releaseSuffix.matches(Regex("[a-z]*"))) { "Release suffix must contain only lowercase letters" }
version = "$date$releaseSuffix-$mcVersion"

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

java {
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])

            pom {
                name = project.name
                description = project.description
                url = "https://github.com/vibenilla/worldgen"

                licenses {
                    license {
                        name = "Apache-2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }

                developers {
                    developer {
                        name = "mudkip"
                        id = "mudkjp"
                        email = "mudkip@mudkip.dev"
                        url = "https://mudkip.dev"
                    }
                }

                scm {
                    url = "https://github.com/vibenilla/worldgen"
                    connection = "scm:git:git://github.com/vibenilla/worldgen.git"
                    developerConnection = "scm:git:ssh://git@github.com/vibenilla/worldgen.git"
                }
            }
        }
    }

    repositories {
        maven {
            name = "skylite"
            url = uri("https://maven.skylite.gg/releases")
            credentials(PasswordCredentials::class)
            authentication {
                create<BasicAuthentication>("basic")
            }
        }
    }
}

repositories {
    exclusiveContent {
        forRepository {
            ivy("https://piston-data.mojang.com/v1/objects/") {
                patternLayout { artifact("[revision]/[artifact].[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("com.mojang", "client") }
    }

    mavenCentral()

    maven("https://central.sonatype.com/repository/maven-snapshots/") {
        content {
            includeModule("net.minestom", "minestom")
            includeModule("net.minestom", "testing")
        }
    }
}

val minecraftClient by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    minecraftClient("com.mojang:client:4c2bf9e253762186ec9d85a4583ace96caa2a82e@jar")
    compileOnly("net.minestom:minestom:$minestomVersion")
    compileOnly("org.slf4j:slf4j-api:2.0.17")
    compileOnly("org.jspecify:jspecify:1.0.0")

    testImplementation("net.minestom:minestom:$minestomVersion")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.slf4j:slf4j-api:2.0.17")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.slf4j:slf4j-simple:2.0.17")
}

val testData by tasks.registering(Sync::class) {
    from(minecraftClient.elements.map { files -> zipTree(files.single()) })
    include("data/minecraft/worldgen/**", "data/minecraft/tags/**", "data/minecraft/structure/**")
    into(layout.buildDirectory.dir("test-data"))
}

tasks.test {
    useJUnitPlatform()
    inputs.files(testData)
    workingDir(layout.buildDirectory.dir("test-data"))
    maxHeapSize = "2g"
}
