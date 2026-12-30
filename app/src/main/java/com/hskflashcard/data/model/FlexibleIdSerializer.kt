package com.hskflashcard.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * Serializes and deserializes IDs as [String] while accepting either JSON strings
 * (e.g. "l2_v1") or integer numbers (e.g. 101) when decoding.
 */
object FlexibleIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleId", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull || element !is JsonPrimitive) {
            throw SerializationException("Expected string or integer ID, got: $element")
        }
        val isValid = element.isString || element.content.toLongOrNull() != null
        if (!isValid) {
            throw SerializationException("Expected string or integer ID, got primitive: $element")
        }
        return element.content
    }
}
