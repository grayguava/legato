package com.grayguava.legato.base.model

/** YouTube Music's one auto playlist: Liked Music. */
public const val LIKED_MUSIC_ID: String = "VLLM"

/** Whether [browseId] is Liked Music, with or without the playlist prefix. */
public fun isLikedMusic(browseId: String?): Boolean = browseId?.removePrefix("VL") == "LM"
