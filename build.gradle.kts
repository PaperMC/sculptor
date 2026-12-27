plugins {
    `config-kotlin`
    `config-publish`
    kotlin("plugin.serialization") version embeddedKotlinVersion
}

dependencies {
    shadow(libs.papercut)
    shade(libs.serialize.json)
}

gradlePlugin {
    plugins.register("sculptor") {
        id = "io.papermc.sculptor"
        displayName = "sculptor"
        description = "Builds and publishes mache"
        tags = listOf("paper", "minecraft")
        implementationClass = "io.papermc.sculptor.Sculptor"
    }
}

tasks.register("printVersion") {
    val version = version.toString()
    doFirst {
        println(version)
    }
}
