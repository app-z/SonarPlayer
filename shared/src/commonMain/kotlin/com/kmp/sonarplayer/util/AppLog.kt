package com.kmp.sonarplayer.util

/** Minimal multiplatform logger. Android -> `android.util.Log`; iOS -> `println`. */
expect object AppLog {
    fun d(tag: String, message: String)
    fun w(tag: String, message: String)
}
