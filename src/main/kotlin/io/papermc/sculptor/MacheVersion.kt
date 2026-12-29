package io.papermc.sculptor

import java.net.http.HttpClient
import org.gradle.api.provider.Property
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters

/** The version to publish as: the next build number on CI, and a snapshot everywhere else. */
abstract class MacheVersion : ValueSource<String, MacheVersion.Parameters> {
    interface Parameters : ValueSourceParameters {
        val minecraft: Property<String>
        val ci: Property<Boolean>
    }

    override fun obtain(): String {
        val minecraft = parameters.minecraft.get()
        if (!parameters.ci.get()) {
            return "$minecraft+build.local-SNAPSHOT"
        }
        val latest = HttpClient.newHttpClient().latestBuild(PUBLISHING_REPOSITORY, minecraft) ?: 0
        return "$minecraft+build.${latest + 1}"
    }
}
