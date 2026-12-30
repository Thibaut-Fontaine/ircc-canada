package ca.thibaut.irccmonitor.core

import java.io.StringReader
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/**
 * Atom feed parser using the JDK/Android DOM implementation.
 * Pure JVM code (no Android framework classes) so it can be unit tested.
 */
object AtomFeedParser {

    private const val DISALLOW_DOCTYPE_FEATURE = "http://apache.org/xml/features/disallow-doctype-decl"
    private const val EXTERNAL_GENERAL_ENTITIES_FEATURE =
        "http://xml.org/sax/features/external-general-entities"
    private const val EXTERNAL_PARAMETER_ENTITIES_FEATURE =
        "http://xml.org/sax/features/external-parameter-entities"
    private const val LOAD_EXTERNAL_DTD_FEATURE =
        "http://apache.org/xml/features/nonvalidating/load-external-dtd"
    private const val SECURE_PROCESSING_FEATURE = "http://javax.xml.XMLConstants/feature/secure-processing"
    private const val ACCESS_EXTERNAL_DTD_PROPERTY = "http://javax.xml.XMLConstants/property/accessExternalDTD"
    private const val ACCESS_EXTERNAL_SCHEMA_PROPERTY =
        "http://javax.xml.XMLConstants/property/accessExternalSchema"

    fun parse(xml: String): List<FeedEntry> {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) {
            throw FeedParseException("DOCTYPE declarations are not allowed")
        }

        val document = try {
            val factory = createSecureFactory()
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (e: FeedParseException) {
            throw e
        } catch (e: Exception) {
            throw FeedParseException("Malformed feed XML", e)
        }

        val root = document.documentElement ?: throw FeedParseException("Missing feed root")
        if (localName(root) != "feed") {
            throw FeedParseException("Unexpected feed root element")
        }

        val entries = ArrayList<FeedEntry>()
        for (child in root.childElements()) {
            if (localName(child) != "entry") continue
            parseEntry(child)?.let(entries::add)
        }
        return entries
    }

    private fun createSecureFactory(): DocumentBuilderFactory {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isValidating = false
        try {
            factory.isExpandEntityReferences = false
        } catch (_: Exception) {
            // Feature not supported by this parser implementation.
        }
        try {
            factory.isXIncludeAware = false
        } catch (_: Exception) {
            // Feature not supported by this parser implementation.
        }
        trySetFeature(factory, SECURE_PROCESSING_FEATURE, true)
        trySetFeature(factory, DISALLOW_DOCTYPE_FEATURE, true)
        trySetFeature(factory, EXTERNAL_GENERAL_ENTITIES_FEATURE, false)
        trySetFeature(factory, EXTERNAL_PARAMETER_ENTITIES_FEATURE, false)
        trySetFeature(factory, LOAD_EXTERNAL_DTD_FEATURE, false)
        trySetAttribute(factory, ACCESS_EXTERNAL_DTD_PROPERTY, "")
        trySetAttribute(factory, ACCESS_EXTERNAL_SCHEMA_PROPERTY, "")
        return factory
    }

    private fun trySetFeature(factory: DocumentBuilderFactory, name: String, value: Boolean) {
        try {
            factory.setFeature(name, value)
        } catch (_: Exception) {
            // Feature not supported by this parser implementation.
        }
    }

    private fun trySetAttribute(factory: DocumentBuilderFactory, name: String, value: String) {
        try {
            factory.setAttribute(name, value)
        } catch (_: Exception) {
            // Property not supported by this parser implementation.
        }
    }

    private fun parseEntry(entry: Element): FeedEntry? {
        val title = TextNormalizer.normalize(childText(entry, "title"))
        if (title.isBlank()) return null

        val link = findLinkHref(entry)
        val id = childText(entry, "id").trim()
        val entryKey = link.ifBlank { id }
        if (entryKey.isBlank()) return null

        val summary = TextNormalizer.normalize(childText(entry, "summary"))
        val publishedAt = parseTimestamp(childText(entry, "updated"))
            ?: parseTimestamp(childText(entry, "published"))
            ?: 0L

        return FeedEntry(
            entryKey = entryKey,
            title = title,
            url = link,
            summary = summary,
            publishedAt = publishedAt,
        )
    }

    private fun findLinkHref(entry: Element): String {
        var fallback: String? = null
        for (child in entry.childElements()) {
            if (localName(child) != "link") continue
            val href = child.getAttribute("href").trim()
            if (href.isEmpty()) continue
            val rel = child.getAttribute("rel").trim()
            if (rel.isEmpty() || rel.equals("alternate", ignoreCase = true)) return href
            if (fallback == null) fallback = href
        }
        return fallback ?: ""
    }

    private fun childText(parent: Element, name: String): String {
        for (child in parent.childElements()) {
            if (localName(child) == name) {
                return child.textContent ?: ""
            }
        }
        return ""
    }

    private fun parseTimestamp(text: String): Long? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        return try {
            OffsetDateTime.parse(raw).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun localName(element: Element): String {
        val local = element.localName
        if (!local.isNullOrEmpty()) return local
        return element.nodeName.substringAfter(':')
    }

    private fun Element.childElements(): List<Element> {
        val count = childNodes.length
        if (count == 0) return emptyList()
        val result = ArrayList<Element>(count)
        for (index in 0 until count) {
            val node: Node = childNodes.item(index)
            if (node.nodeType == Node.ELEMENT_NODE) {
                result.add(node as Element)
            }
        }
        return result
    }
}
