package com.example.sportstv

/** Read HTML attributes without depending on their order, case or quote style. */
internal object Markup {
    private val tags = Regex("""(?is)<([a-z][a-z0-9:-]*)\b((?:[^>"']|"[^"]*"|'[^']*')*)>""")
    private val attributes = Regex("""([^\s=/>]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+)))?""")

    data class Tag(val name: String, val attrs: Map<String, String>) {
        fun hasClass(name: String) = attrs["class"]?.split(Regex("""\s+"""))?.contains(name) == true
    }

    fun elements(html: String): Sequence<Tag> = tags.findAll(html).map { tag ->
        val attrs = attributes.findAll(tag.groupValues[2]).associate { attr ->
            val value = attr.groupValues.drop(2).firstOrNull { it.isNotEmpty() }.orEmpty()
            attr.groupValues[1].lowercase() to value.replace("&amp;", "&", ignoreCase = true)
                .replace("&#38;", "&").replace("&#x26;", "&", ignoreCase = true)
        }
        Tag(tag.groupValues[1].lowercase(), attrs)
    }
}
