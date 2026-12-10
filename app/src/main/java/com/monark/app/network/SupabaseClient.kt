package com.monark.app.network

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime

object SupabaseConfig {
    const val SUPABASE_URL = "https://cyitgyzbknykbbpllyvj.supabase.co"
    const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImN5aXRneXpia255a2JicGxseXZqIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTU2NzUzNzksImV4cCI6MjExMTI1MTM3OX0.StnuQgPltFCtBeh84KjPsY5whYMuwzaQYEtBeFzSxKA"

    fun isConfigured(): Boolean =
        SUPABASE_URL.startsWith("https://") &&
            SUPABASE_KEY.isNotBlank() &&
            SUPABASE_URL != "YOUR_SUPABASE_URL" &&
            SUPABASE_KEY != "YOUR_SUPABASE_ANON_KEY"

    val client by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_KEY
        ) {
            install(Auth)
            install(Postgrest)
            install(Realtime)
        }
    }
}
