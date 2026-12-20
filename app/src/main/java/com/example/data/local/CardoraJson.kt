package com.example.data.local

import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.CardStyle
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

private class SafeEnumJsonAdapter<T : Enum<T>>(
    enumClass: Class<T>,
    private val defaultValue: T
) : JsonAdapter<T>() {
    private val constants: List<T> = enumClass.enumConstants?.toList() ?: emptyList()

    override fun fromJson(reader: JsonReader): T {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return defaultValue
        }
        val raw = reader.nextString().trim()
        return constants.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: defaultValue
    }

    override fun toJson(writer: JsonWriter, value: T?) {
        writer.value((value ?: defaultValue).name)
    }
}

object CardoraJson {
    val moshi: Moshi = Moshi.Builder()
        .add(AccentPreset::class.java, SafeEnumJsonAdapter(AccentPreset::class.java, AccentPreset.SAPPHIRE))
        .add(CardStyle::class.java, SafeEnumJsonAdapter(CardStyle::class.java, CardStyle.CLASSIC))
        .add(AppThemeMode::class.java, SafeEnumJsonAdapter(AppThemeMode::class.java, AppThemeMode.DARK))
        .addLast(KotlinJsonAdapterFactory())
        .build()

    inline fun <reified T> toJson(value: T): String {
        val adapter = moshi.adapter(T::class.java)
        return adapter.toJson(value)
    }

    inline fun <reified T> fromJson(json: String): T? {
        val adapter = moshi.adapter(T::class.java)
        return adapter.fromJson(json)
    }
}
