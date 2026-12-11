package com.exam.wayground.utils

import android.content.Context
import com.exam.wayground.data.model.UserDTO

object SessionManager {
    private const val PREFS = "wayground_user_session"
    private const val KEY_ID = "user_id"
    private const val KEY_USERNAME = "username"
    private const val KEY_FULLNAME = "full_name"
    private const val KEY_ROLE = "role"

    fun saveUser(context: Context, user: UserDTO) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ID, user.id)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_FULLNAME, user.fullName)
            .putString(KEY_ROLE, user.role)
            .apply()
    }

    fun getUser(context: Context): UserDTO? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getInt(KEY_ID, -1)
        if (id <= 0) return null
        return UserDTO(
            id = id,
            username = prefs.getString(KEY_USERNAME, "") ?: "",
            fullName = prefs.getString(KEY_FULLNAME, "") ?: "",
            role = prefs.getString(KEY_ROLE, "STUDENT") ?: "STUDENT"
        )
    }

    fun logout(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
