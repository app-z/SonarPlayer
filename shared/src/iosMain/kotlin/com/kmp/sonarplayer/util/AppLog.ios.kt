package com.kmp.sonarplayer.util

actual object AppLog {
    actual fun d(tag: String, message: String) { println("[$tag] $message") }
    actual fun w(tag: String, message: String) { println("[WARN][$tag] $message") }
}
