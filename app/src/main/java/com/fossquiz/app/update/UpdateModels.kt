package com.fossquiz.app.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LatestJson(
    val versionName: String,
    val versionCode: Int,
    val tag: String = "",
    val apkAssetName: String,
    val repository: String = "",
)

@Serializable
data class GithubRelease(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    val assets: List<GithubAsset> = emptyList(),
)

@Serializable
data class GithubAsset(
    val id: Long,
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("url") val apiUrl: String = "",
    val size: Long = 0,
)

data class AvailableUpdate(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkAsset: GithubAsset,
    val latestJson: LatestJson?,
)
