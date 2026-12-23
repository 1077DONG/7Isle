package com.qihaodao.xdnmb.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * X 岛的接口返回值类型很不统一：同一个字段有时是数字、有时是字符串、
 * 有时是 0/1，有时是 "0"/"1"，还有时候干脆是 null。
 * 这里统一做宽松解析，避免因为服务端小改动就整个列表解析失败。
 */
internal fun JsonElement?.flexibleText(): String? = when (this) {
    null, JsonNull -> null
    is JsonPrimitive -> contentOrNull?.trim()
    else -> null
}

internal fun JsonElement?.flexibleLong(): Long? {
    val raw = flexibleText() ?: return null
    if (raw.isEmpty() || raw == "null") return null
    raw.toLongOrNull()?.let { return it }
    return raw.toDoubleOrNull()?.toLong()
}

internal fun JsonElement?.flexibleInt(): Int? = flexibleLong()?.let {
    if (it > Int.MAX_VALUE || it < Int.MIN_VALUE) null else it.toInt()
}

internal fun JsonElement?.flexibleBool(): Boolean? {
    val raw = flexibleText() ?: return null
    return when (raw.lowercase()) {
        "", "0", "false", "null", "n" -> false
        "1", "true", "y" -> true
        else -> null
    }
}

internal abstract class FlexibleSerializer<T>(
    private val name: String,
    private val kind: PrimitiveKind,
    private val nullable: Boolean
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(name, kind)

    private fun decodeElement(decoder: Decoder): JsonElement? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return jsonDecoder.decodeJsonElement()
    }

    final override fun deserialize(decoder: Decoder): T {
        val element = decodeElement(decoder)
        return convert(element) ?: fallback()
    }

    abstract fun convert(element: JsonElement?): T?
    abstract fun fallback(): T
}

internal object FlexibleLongSerializer : FlexibleSerializer<Long>(
    "FlexibleLong", PrimitiveKind.LONG, false
) {
    override fun convert(element: JsonElement?): Long? = element.flexibleLong()
    override fun fallback(): Long = 0L
    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeLong(value)
}

internal object FlexibleNullableLongSerializer : FlexibleSerializer<Long?>(
    "FlexibleNullableLong", PrimitiveKind.LONG, true
) {
    override fun convert(element: JsonElement?): Long? = element.flexibleLong()?.takeIf { it != 0L }
    override fun fallback(): Long? = null
    override fun serialize(encoder: Encoder, value: Long?) {
        if (value == null) encoder.encodeNull() else encoder.encodeLong(value)
    }
}

internal object FlexibleNullableIntSerializer : FlexibleSerializer<Int?>(
    "FlexibleNullableInt", PrimitiveKind.INT, true
) {
    override fun convert(element: JsonElement?): Int? = element.flexibleInt()
    override fun fallback(): Int? = null
    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }
}

internal object FlexibleNullableBooleanSerializer : FlexibleSerializer<Boolean?>(
    "FlexibleNullableBoolean", PrimitiveKind.BOOLEAN, true
) {
    override fun convert(element: JsonElement?): Boolean? = element.flexibleBool()
    override fun fallback(): Boolean? = null
    override fun serialize(encoder: Encoder, value: Boolean?) {
        if (value == null) encoder.encodeNull() else encoder.encodeBoolean(value)
    }
}
