package com.example.nammakelasa

data class Worker(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val skills: List<String> = emptyList(),
    val rate: String = "",
    val available: Boolean = false,
    val profileImageUrl: String = "",
    val workGalleryUrls: List<String> = emptyList(),
    val location: String = ""
)
