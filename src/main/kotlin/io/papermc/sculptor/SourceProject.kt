package io.papermc.sculptor

import io.papermc.papercut.gradle.PapercutProjectPlugin
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.plugins.JavaPlugin
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.maven
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.project
import org.gradle.kotlin.dsl.withType

/** Compiles the source papercut makes for one version of mache. */
class SourceProject : Plugin<Project> {
    override fun apply(target: Project) {
        val mache = target.providers.macheBuild(target.layout.projectDirectory).get()
        target.apply(plugin = "java")
        target.apply<PapercutProjectPlugin>()
        target.tasks.withType<JavaCompile>().configureEach { options.release.set(mache.java) }

        val sources = target.layout.projectDirectory.dir("src/main/java").asFile
        // Without any sources, Gradle skips compileJava and everything in it.
        val checkSources = target.tasks.register("checkSources") {
            doLast {
                if (!sources.exists()) throw GradleException("There are no Minecraft sources yet. Run `./papercutw apply` first")
            }
        }
        target.tasks.named(JavaPlugin.COMPILE_JAVA_TASK_NAME) { dependsOn(checkSources) }

        for (url in mache.repositories) {
            if (url == "mavenLocal") target.repositories.mavenLocal() else target.repositories.maven(url)
        }
        target.repositories.maven("https://libraries.minecraft.net/") { name = "Minecraft" }

        // The same libraries, picked the same way, as for anyone who uses the published mache.
        val libraries = target.dependencies.project("${target.path}:mache") as ProjectDependency
        libraries.attributes {
            attribute(MacheOutput.ATTRIBUTE, target.objects.named(MacheOutput.LIBRARIES))
            attribute(MacheSide.ATTRIBUTE, target.objects.named(mache.side))
        }
        target.dependencies.add("implementation", libraries)
    }
}
