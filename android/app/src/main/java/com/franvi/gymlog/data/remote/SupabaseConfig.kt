package com.franvi.gymlog.data.remote

import com.franvi.gymlog.BuildConfig

object SupabaseConfig {
    val rawUrl: String get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = rawUrl.startsWith("https://") &&
            !rawUrl.contains("YOUR_PROJECT_ID", ignoreCase = true) &&
            anonKey.isNotBlank() &&
            !anonKey.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)

    val baseUrl: String
        get() = if (isConfigured) "$rawUrl/" else "https://example.invalid/"
}

