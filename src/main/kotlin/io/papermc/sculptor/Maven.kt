package io.papermc.sculptor

import java.net.HttpURLConnection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import javax.xml.parsers.DocumentBuilderFactory

const val PUBLISHING_REPOSITORY = "https://artifactory.papermc.io/artifactory/releases/"

/** Downloads text, or returns null if it's not there. */
fun HttpClient.text(url: String): String? {
    val request = HttpRequest.newBuilder(URI.create(url)).header("Cache-Control", "no-cache, max-age=0").build()
    val response = send(request, HttpResponse.BodyHandlers.ofString())
    return when (response.statusCode()) {
        in 200..299 -> response.body()
        HttpURLConnection.HTTP_NOT_FOUND -> null
        else -> throw Exception("Failed to download file: $url")
    }
}

/** The highest build number of a published mache for a Minecraft version, or null if there is none. */
fun HttpClient.latestBuild(repository: String, minecraft: String): Int? {
    val metadata = text("${repository.removeSuffix("/")}/io/papermc/mache/maven-metadata.xml") ?: return null
    val versions = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(metadata.byteInputStream())
        .getElementsByTagName("version")
    return (0 until versions.length).asSequence()
        .map { versions.item(it).textContent.trim() }
        .filter { it.substringBefore("+build.", "") == minecraft }
        .mapNotNull { it.substringAfter("+build.").toIntOrNull() }
        .maxOrNull()
}
