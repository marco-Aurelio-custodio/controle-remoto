package com.example.comexempletvremote.data

import android.content.Context

interface TvPreferences {
    fun getIp(): String
    fun saveIp(ip: String)
    fun getToken(): String?
    fun saveToken(token: String)
}

class SharedPreferencesTvPreferences(context: Context) : TvPreferences {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getIp(): String = prefs.getString(KEY_IP, "").orEmpty()

    override fun saveIp(ip: String) {
        prefs.edit().putString(KEY_IP, ip).apply()
    }

    override fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    override fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    private companion object {
        const val PREFS_NAME = "tv"
        const val KEY_IP = "ip"
        const val KEY_TOKEN = "token"
    }
}
