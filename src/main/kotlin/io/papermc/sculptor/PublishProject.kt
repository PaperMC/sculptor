package io.papermc.sculptor

import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.repositories.PasswordCredentials
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.component.AdhocComponentWithVariants
import org.gradle.api.component.SoftwareComponentFactory
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.tasks.GenerateMavenPom
import org.gradle.api.tasks.bundling.Zip
import org.gradle.kotlin.dsl.*

/**
 * Publishes one version of mache: its settings and patches, and in Gradle's metadata the libraries and tools that go
 * with it. Without the Java plugin, so there's nothing else for others to pick by accident.
 */
abstract class PublishProject : Plugin<Project> {
    @get:Inject
    abstract val components: SoftwareComponentFactory

    override fun apply(target: Project) {
        target.apply(plugin = "maven-publish")
        // With the project's name, what others depend on. An included build replaces it by this.
        target.group = "io.papermc"

        val folder = target.layout.projectDirectory.dir("..")
        val mache = target.providers.macheBuild(folder).get()
        val macheVersion = target.providers.of(MacheVersion::class) {
            parameters.minecraft = mache.minecraft
            parameters.ci = target.providers.environmentVariable("CI").map { it == "true" }.orElse(false)
        }

        val zip = target.tasks.register<Zip>("createMacheArtifact") {
            group = "mache"
            description = "Create the mache artifact for publishing."

            // What papercut read from the settings, so it's the same for everyone.
            from(folder.file("papercut/local/mache.json"))
            from(folder) { include("papercut.lock", "${mache.patches}/**") }

            archiveBaseName = "mache"
            archiveVersion = macheVersion
            destinationDirectory = target.layout.buildDirectory.dir("distributions")
        }

        target.tasks.register("printVersion") {
            inputs.property("ver", macheVersion)
            doFirst { println(inputs.properties["ver"]) }
        }

        val component = components.adhoc("mache")
        target.components.add(component)
        target.variant(component, "macheZip", MacheOutput.ZIP) { outgoing.artifact(zip) }
        for ((side, libraries) in listOf(MacheSide.SERVER to mache.libraries.server, MacheSide.CLIENT to mache.libraries.client)) {
            val extra = mache.dependencies
            target.libraries(component, side, "Compile", Usage.JAVA_API, mache.java, libraries, extra.compileOnly + extra.implementation)
            target.libraries(component, side, "Runtime", Usage.JAVA_RUNTIME, mache.java, libraries, extra.implementation + extra.runtimeOnly)
        }
        target.tool(component, MacheOutput.CODEBOOK, mache.codebook)
        target.tool(component, MacheOutput.CONSTANTS, mache.constants)
        target.tool(component, MacheOutput.DECOMPILER, mache.decompiler)

        target.configure<PublishingExtension> {
            publications.register<MavenPublication>("mache") {
                groupId = "io.papermc"
                artifactId = "mache"
                version = macheVersion.get()
                from(component)
            }
            repositories.maven(PUBLISHING_REPOSITORY) {
                name = "PaperMC"
                credentials(PasswordCredentials::class)
            }
        }

        target.tasks.withType<GenerateMavenPom>().configureEach {
            doLast {
                val pom = (this as GenerateMavenPom).destination
                val text = pom.readText()
                // Remove dependencies from pom, mache is designed for gradle module metadata consumers
                pom.writeText(text.substringBefore("<dependencies>") + text.substringAfter("</dependencies>"))
            }
        }
    }

    private fun Project.libraries(
        component: AdhocComponentWithVariants,
        side: String,
        usageName: String,
        usage: String,
        java: Int,
        minecraft: List<String>,
        extra: List<String>,
    ) {
        // Mojang lists every library, so nothing comes along with them.
        val declared = declare("$side${usageName}Declared", minecraft.map { it to false } + extra.map { it to true })
        variant(component, "$side${usageName}Libraries", MacheOutput.LIBRARIES) {
            extendsFrom(declared)
            attributes {
                attribute(MacheSide.ATTRIBUTE, objects.named(side))
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(usage))
                attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, java)
            }
        }
    }

    /** Declares dependencies, each with whether its own dependencies come along. */
    private fun Project.declare(name: String, dependencies: List<Pair<String, Boolean>>): Configuration =
        configurations.dependencyScope(name) {
            for ((notation, transitive) in dependencies) {
                val dependency = dependencyFactory.create(notation) as ExternalModuleDependency
                dependency.isTransitive = transitive
                this.dependencies.add(dependency)
            }
        }.get()

    private fun Project.tool(component: AdhocComponentWithVariants, output: String, notation: String) {
        val declared = declare("${output}Declared", listOf(notation to false))
        variant(component, output, output) { extendsFrom(declared) }
    }

    private fun Project.variant(component: AdhocComponentWithVariants, name: String, output: String, configure: Action<Configuration>) {
        val variant = configurations.consumable(name) {
            attributes.attribute(MacheOutput.ATTRIBUTE, objects.named(output))
            configure.execute(this)
        }
        component.addVariantsFromConfiguration(variant.get()) {}
    }
}
