package com.upchiapas.fittrack.features.contact.domain

import javax.inject.Inject

const val CONTACT_ADDRESS = "253418@it2id.upchiapas.edu.mx"

data class ContactDraft(val subject: String = "", val message: String = "") {
    fun normalized() = ContactDraft(subject.trim(::contactWhitespace), message.trim(::contactWhitespace))
    fun valid() = validContactText(subject, 120) && validContactText(message, 2000)
}

private fun contactWhitespace(char: Char) = char.isWhitespace() || char == '\u0085'
fun contactLength(value: String) = value.codePointCount(0, value.length)
fun validContactText(value: String, max: Int): Boolean {
    val normalized = value.trim(::contactWhitespace)
    return contactLength(normalized) in 1..max &&
        normalized.codePoints().noneMatch { it == 0 || it in 0xD800..0xDFFF }
}

internal data class ContactSession(val ownerId: String, val generation: Long)

internal sealed interface ContactResult {
    data object Received : ContactResult
    data object Invalid : ContactResult
    data object Expired : ContactResult
    data object Forbidden : ContactResult
    data object Unavailable : ContactResult
    data object Offline : ContactResult
    data object Uncertain : ContactResult
    data class Limited(val waitSeconds: Long) : ContactResult
}

internal interface ContactRepository {
    suspend fun send(draft: ContactDraft, session: ContactSession): ContactResult
}

internal class SendContactMessageUseCase @Inject constructor(private val repository: ContactRepository) {
    suspend operator fun invoke(draft: ContactDraft, session: ContactSession): ContactResult =
        if (draft.valid()) repository.send(draft.normalized(), session) else ContactResult.Invalid
}
