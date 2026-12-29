package io.papermc.sculptor

import io.papermc.papercut.gradle.Papercut
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.kotlin.dsl.of
import org.gradle.process.ExecOperations

val json = Json { ignoreUnknownKeys = true }

/** What papercut knows about a version of mache. Some of it, like Minecraft's libraries, isn't in `papercut.json`. */
@Serializable
data class MacheBuild(
    /** The hash of the `papercut.json` this was made from. */
    val config: String,
    /** The version of papercut that made it. */
    val papercut: String,
    val minecraft: String,
    val codebook: String,
    val constants: String,
    val decompiler: String,
    /** Minecraft's own libraries. */
    val libraries: Libraries,
    /** Libraries mache adds to those. */
    val dependencies: Dependencies,
    val repositories: List<String>,
    val patches: String,
    val java: Int,
    /** `server` or `client`. */
    val side: String,
) {
    @Serializable
    data class Dependencies(val compileOnly: List<String>, val implementation: List<String>, val runtimeOnly: List<String>)

    @Serializable
    data class Libraries(val server: List<String>, val client: List<String>)
}

/** Reads what papercut wrote for the version in [folder], and asks papercut when that's missing or out of date. */
fun ProviderFactory.macheBuild(folder: Directory): Provider<MacheBuild> =
    of(MacheBuildSource::class) { parameters.folder.set(folder) }.map { json.decodeFromString<MacheBuild>(it) }

abstract class MacheBuildSource : ValueSource<String, MacheBuildSource.Parameters> {
    interface Parameters : ValueSourceParameters {
        val folder: DirectoryProperty
    }

    @get:Inject
    abstract val exec: ExecOperations

    override fun obtain(): String = readMacheBuild(exec, parameters.folder.get().asFile)
}

fun readMacheBuild(exec: ExecOperations, folder: File): String {
    val config = folder.resolve("papercut.json")
    val written = folder.resolve("papercut/local/gradle.json")
    val papercut = Papercut.wrapper(folder.toPath())
    val version = ByteArrayOutputStream().also { output ->
        exec.exec {
            workingDir(folder)
            commandLine(papercut, "--version")
            standardOutput = output
        }
    }.toString().trim()
    current(config, version, written)?.let { return it }

    exec.exec {
        workingDir(folder)
        commandLine(papercut, "gradle")
        // Tasks such as printVersion are read by scripts.
        standardOutput = System.err
    }
    return current(config, version, written) ?: error("papercut didn't write $written")
}

private fun current(config: File, papercut: String, written: File): String? {
    if (!written.exists()) {
        return null
    }
    val text = written.readText()
    // Another version of papercut can have written something else.
    val build = runCatching { json.decodeFromString<MacheBuild>(text) }.getOrNull() ?: return null
    val hash = sha256(config.readBytes())
    return text.takeIf { build.config == hash && build.papercut == papercut }
}

fun sha256(bytes: ByteArray): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
