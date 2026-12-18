import org.jetbrains.changelog.Changelog.OutputType

plugins {
    java
    id("org.jetbrains.changelog")
    id("org.jetbrains.intellij.platform")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.2.5.1")
        bundledPlugin("com.intellij.java")
        bundledPlugin("com.intellij.modules.jcef")
    }
}

intellijPlatform {
    pluginVerification {
        ides {
            current()
        }
    }

    pluginConfiguration {
        changeNotes = provider {
            changelog.renderItem(changelog.get(project.version.toString()), OutputType.HTML)
        }
    }
}

tasks.processResources {
    from("LICENSE") {
        into("META-INF")
    }
}
