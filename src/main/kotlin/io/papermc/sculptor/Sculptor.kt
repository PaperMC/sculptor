package io.papermc.sculptor

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.kotlin.dsl.apply

/**
 * Sets up mache's whole build. Every folder in `versions` with a `papercut.json` gets a project that compiles its source,
 * and one inside it, `mache`, that publishes it.
 */
class Sculptor : Plugin<Settings> {
    override fun apply(settings: Settings) {
        val folders = settings.rootDir.resolve("versions").listFiles().orEmpty().sorted()
        for (folder in folders) {
            if (!folder.resolve("papercut.json").exists()) {
                continue
            }
            val path = ":versions:${projectName(folder.name)}"
            settings.include(path, "$path:mache")
            settings.project(path).projectDir = folder
            settings.project("$path:mache").projectDir = folder.resolve("publish").also { it.mkdirs() }
        }

        settings.gradle.lifecycle.beforeProject {
            when {
                path.count { it == ':' } == 2 && path.startsWith(":versions:") -> apply<SourceProject>()
                path.startsWith(":versions:") && name == "mache" -> apply<PublishProject>()
            }
        }
    }
}

private fun projectName(version: String): String {
    val name = version.replace('.', '_')
    return if (version.first().isLetter()) name else "v$name"
}
