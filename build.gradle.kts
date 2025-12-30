plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.0"
    id("org.jetbrains.intellij.platform") version "2.5.0"
}

group = "com.zto"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
    // 添加阿里云镜像（可选，如果网络有问题可以尝试）
    maven {
        url = uri("https://maven.aliyun.com/repository/public")
    }
    // 必须添加JetBrains官方仓库来下载IDEA依赖
    intellijPlatform {
        defaultRepositories()
    }
}

// Configure Gradle IntelliJ Plugin
// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
dependencies {
    implementation("org.mybatis.generator:mybatis-generator-core:1.4.2")
    implementation("com.h2database:h2:2.2.224")
    implementation("tk.mybatis:mapper:4.2.3")
    // mapper-generator 在 mapper 4.x 版本中可能已经合并或有独立坐标，
    // 通常使用 tk.mybatis:mapper 即可，或者 tk.mybatis:mapper-generator
    // 经过确认，tk.mybatis:mapper 包含了核心功能，但 generator 是独立的模块或需要单独引用
    // 查看 maven 仓库，tk.mybatis:mapper-generator 是存在的
    implementation("tk.mybatis:mapper-generator:1.1.5")

    intellijPlatform {
        // 如果2023.1版本找不到，可以尝试：
        // 1. "2023.2" - 2023.2版本
        // 2. "2024.1" - 2024.1版本  
        // 3. "LATEST-EAP-SNAPSHOT" - 最新EAP快照版本
        create("IC", "2023.1")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)

        // Add necessary plugin dependencies for compilation here
        bundledPlugin("com.intellij.java")
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "231"      // 最低支持 2023.2
            untilBuild = "999.*"    // 支持所有未来版本
        }

        changeNotes = """
      Initial version
    """.trimIndent()
    }
}

tasks {


    buildPlugin {
        // 可选：设置输出文件名
        archiveFileName.set("titans-tk-mybatis-generator-${version}.zip")
    }

    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "17"
        targetCompatibility = "17"
    }
    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        kotlinOptions.jvmTarget = "17"
    }
}
