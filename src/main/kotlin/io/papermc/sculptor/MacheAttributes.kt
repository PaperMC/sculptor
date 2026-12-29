package io.papermc.sculptor

import org.gradle.api.Named
import org.gradle.api.attributes.Attribute

// These are part of the format of a published mache. paperweight has the same ones for reading it.

/** What a variant of mache has. */
interface MacheOutput : Named {
    companion object {
        val ATTRIBUTE: Attribute<MacheOutput> = Attribute.of("io.papermc.mache.output", MacheOutput::class.java)

        /** The settings, lock and patches. */
        const val ZIP = "zip"

        /** What Minecraft's source needs to compile and run. */
        const val LIBRARIES = "minecraftLibraries"

        const val CODEBOOK = "codebook"
        const val CONSTANTS = "constants"
        const val DECOMPILER = "decompiler"
    }
}

/** Which Minecraft the libraries are for. */
interface MacheSide : Named {
    companion object {
        val ATTRIBUTE: Attribute<MacheSide> = Attribute.of("io.papermc.mache.side", MacheSide::class.java)

        const val SERVER = "server"
        const val CLIENT = "client"
    }
}
