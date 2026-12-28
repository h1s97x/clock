package com.zenkit.clock.data

interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}
