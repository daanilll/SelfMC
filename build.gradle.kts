plugins {
    id("java")
    id("application")
}

group = "com.github.daanilll"
version = "11.0_BETA"

java.toolchain {
    languageVersion = JavaLanguageVersion.of(17)
}

application {
    mainClass = "selfmc.Main"
}

tasks {
    withType<Wrapper> {
        gradleVersion = "9.3.0"
        distributionType = Wrapper.DistributionType.BIN
    }

    jar {
        archiveFileName.set(project.name + ".jar")
        manifest {
            attributes["Main-Class"] = application.mainClass.get()
            attributes["Implementation-Title"] = project.name
            attributes["Implementation-Version"] = project.version
        }
    }
}