package com.exam.wayground.utils

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object ServerConfigManager {
    private const val PREFS = "wayground_server_prefs"
    private const val KEY_BASE_URL = "base_url"
    private const val DEFAULT_URL = "http://10.0.2.2:8080/"

    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val withPort = if (withScheme.substringAfter("://").contains(":")) {
            withScheme
        } else {
            "${withScheme.trimEnd('/')}:8080"
        }
        val finalUrl = if (withPort.endsWith("/")) withPort else "$withPort/"
        return finalUrl.toHttpUrlOrNull()?.toString()
    }

    fun getBaseUrl(context: Context): String {
        val saved = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_BASE_URL, DEFAULT_URL)
        return normalizeUrl(saved ?: DEFAULT_URL) ?: DEFAULT_URL
    }

    fun saveBaseUrl(context: Context, rawUrl: String): String? {
        val normalized = normalizeUrl(rawUrl) ?: return null
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASE_URL, normalized)
            .apply()
        return normalized
    }
}
