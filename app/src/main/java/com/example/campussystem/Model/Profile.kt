package com.example.campussystem.Model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Profile(
    val id: String,
    @SerialName("full_name")
    val fullName: String = "",
    @SerialName("avatar_path")
    val avatarPath: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
    @Transient
    val email: String = ""
)

@Serializable
data class ProfileChanges(
    @SerialName("full_name")
    val fullName: String
)

@Serializable
data class ProfileAvatarChange(
    @SerialName("avatar_path")
    val avatarPath: String
)