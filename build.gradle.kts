import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.21"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "com.alirezaiyan"
version = providers.gradleProperty("pluginVersion").get()

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        // -PlocalIde=/Applications/IntelliJ IDEA.app builds against an installed IDE instead of downloading one.
        val localIde = providers.gradleProperty("localIde")
        if (localIde.isPresent) {
            local(localIde)
        } else {
            create(IntelliJPlatformType.IntellijIdeaCommunity, providers.gradleProperty("platformVersion"))
        }
    }
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
        // Only use standard library API that the oldest supported IDE (2024.3) ships.
        apiVersion = KotlinVersion.KOTLIN_2_0
    }
}

intellijPlatform {
    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
    pluginVerification {
        // Oldest supported and newest release only: recommended() pulls ~7 IDEs and fills the CI runner's disk.
        ides {
            create(IntelliJPlatformType.IntellijIdeaCommunity, providers.gradleProperty("platformVersion"))
            create(IntelliJPlatformType.IntellijIdea, "2026.3.1")
        }
    }
}

// Run the resolver against a real schema folder, e.g.
//   ./gradlew resolverCheck --args="path/to/graphql/service SomeQuery.graphql"
//   ./gradlew usagesCheck --args="path/to/graphql/service Query.someField SomeType"
mapOf(
    "resolverCheck" to "ResolverCheck",
    "usagesCheck" to "UsagesCheck",
).forEach { (taskName, mainClassName) ->
    tasks.register<JavaExec>(taskName) {
        group = "verification"
        description = "Runs $mainClassName against a GraphQL folder given with --args."
        classpath = sourceSets.test.get().runtimeClasspath
        mainClass = "com.alirezaiyan.graphqlnavigator.$mainClassName"
    }
}
