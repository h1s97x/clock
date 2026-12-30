package com.zenkit.clock.data

interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)

    /** Writes several keys at once; stores with a batch API override this to keep the update atomic. */
    fun putAll(values: Map<String, String>) {
        values.forEach { (key, value) -> putString(key, value) }
    }
}
