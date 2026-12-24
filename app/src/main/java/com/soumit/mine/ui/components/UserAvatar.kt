package com.soumit.mine.ui.components

/**
 * Returns up to two uppercase initials derived from [displayName], falling back
 * to the first character of [email], or `"U"` when neither is available.
 */
fun userInitials(displayName: String?, email: String? = null): String {
    val fromName = displayName
        ?.trim()
        ?.split("\\s+".toRegex())
        ?.asSequence()
        ?.filter { it.isNotEmpty() }
        ?.take(2)
        ?.joinToString("") { it.first().uppercaseChar().toString() }
        ?.takeIf { it.isNotEmpty() }

    return fromName
        ?: email?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
        ?: "U"
}
