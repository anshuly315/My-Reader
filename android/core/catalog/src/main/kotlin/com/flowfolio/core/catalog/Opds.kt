package com.flowfolio.core.catalog

import java.io.StringReader
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/** What one OPDS address holds: books, folders to open, and where its next page and its search are. */
internal data class OpdsFeed(
    val title: String,
    val books: List<CatalogBook>,
    val folders: List<CatalogFolder>,
    val next: String?,
    /** An address with the query's place marked, as `{searchTerms}` or `{?query}`. */
    val searchTemplate: String?,
    /** An OpenSearch description to read the template from, when the feed gives no template itself. */
    val searchDescription: String?
)

/** Reads OPDS catalogs, both the Atom kind (1.x) and the JSON kind (2.0), told apart by their first character. */
internal object Opds {
    fun parse(text: String, url: String, source: String = ""): OpdsFeed {
        val body = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return if (body.startsWith("{")) {
            JsonFeed(url, source).read(json.parseToJsonElement(body).jsonObject)
        } else {
            AtomFeed(url, source).read(xml(body))
        }
    }

    /** The search template in an OpenSearch description, resolved against the description's own address. */
    fun template(text: String, url: String): String? = xml(text.trimStart('\uFEFF')).children("Url")
        .filter { it.getAttribute("type").startsWith(ATOM) }
        .map { it.getAttribute("template") }
        .firstOrNull { it.isNotEmpty() }
        ?.let { resolve(url, it) }

    /** [template] with [query] in it; the optional parts it does not know are left out. */
    fun fill(template: String, query: String): String {
        val q = enc(query.trim())
        return template
            .replace(QUERY) { q }
            .replace(QUERY_PARAMETER) { (if (it.groupValues[1] == "?") "?" else "&") + "${it.groupValues[2]}=$q" }
            .replace(PLACEHOLDER, "")
    }

    /**
     * [href] as a full https address, or null when it is something else (`data:`, `mailto:`). Older feeds still write
     * http for servers that long since moved to https, and the app never uses plain http.
     */
    fun resolve(base: String, href: String): String? {
        // A template's braces are not legal in an address, so they sit out the resolving.
        val cut = href.indexOf('{').let { if (it < 0) href.length else it }
        val head = href.substring(0, cut).trim().replace(" ", "%20")
        val full = if (head.isEmpty()) null else runCatching { URI(base).resolve(head).toString() }.getOrNull()
        return full?.replaceFirst(PLAIN_HTTP, "https://")?.takeIf {
            it.startsWith("https://")
        }?.plus(href.substring(cut))
    }

    fun format(type: String): String? = when {
        type.startsWith("application/epub+zip") -> "EPUB"
        type.startsWith("application/pdf") -> "PDF"
        else -> null
    }

    /** Free downloads only: a catalog marks sales, loans and samples with their own endings. */
    fun isDownload(rel: String): Boolean = rel == ACQUISITION || rel == "$ACQUISITION/open-access"

    /** No feed needs a DOCTYPE, and refusing it keeps a catalog from making the parser fetch or expand entities. */
    private fun xml(text: String): Element {
        require(!text.contains("<!DOCTYPE", ignoreCase = true)) { "This address is not an OPDS catalog." }
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return factory.newDocumentBuilder().parse(InputSource(StringReader(text))).documentElement
    }

    const val ACQUISITION = "http://opds-spec.org/acquisition"
    const val IMAGE = "http://opds-spec.org/image"
    const val ATOM = "application/atom+xml"
    private val PLAIN_HTTP = Regex("^http://")
    private val QUERY = Regex("\\{(searchTerms|query)\\??\\}")
    private val QUERY_PARAMETER = Regex("\\{([?&])(query|searchTerms)[^}]*\\}")
    private val PLACEHOLDER = Regex("\\{[^}]*\\}")
}

private fun Element.children(name: String): List<Element> = buildList {
    var n: Node? = firstChild
    while (n != null) {
        if (n is Element && n.localName == name) add(n)
        n = n.nextSibling
    }
}

private fun Element.text(name: String): String = children(name).firstOrNull()?.textContent?.trim().orEmpty()

/** OPDS 1.x: an Atom feed whose entries are books when they have acquisition links, folders otherwise. */
private class AtomFeed(private val url: String, private val source: String) {
    private class Link(val rel: String, val type: String, val href: String, val title: String)

    fun read(root: Element): OpdsFeed {
        require(root.localName == "feed" || root.localName == "entry") { "This address is not an OPDS catalog." }
        val links = links(root)
        // A book's own address may answer with its entry alone.
        val entries = if (root.localName == "entry") listOf(root) else root.children("entry")
        val search = links.filter { it.rel == "search" }
        return OpdsFeed(
            title = root.text("title"),
            books = entries.mapNotNull(::book),
            folders = entries.mapNotNull(::folder),
            next = links.firstOrNull { it.rel == "next" }?.href,
            searchTemplate = search.firstOrNull { it.type.startsWith(Opds.ATOM) && '{' in it.href }?.href,
            searchDescription = search.firstOrNull { "opensearchdescription" in it.type }?.href
        )
    }

    private fun links(e: Element): List<Link> = e.children("link").mapNotNull { l ->
        val href = Opds.resolve(url, l.getAttribute("href")) ?: return@mapNotNull null
        Link(l.getAttribute("rel"), l.getAttribute("type"), href, l.getAttribute("title"))
    }

    private fun book(entry: Element): CatalogBook? {
        val links = links(entry)
        if (links.none { it.rel.startsWith(Opds.ACQUISITION) }) return null
        val files = links.filter { Opds.isDownload(it.rel) }
            .mapNotNull { l -> Opds.format(l.type)?.let { BookFile(l.href, it) } }
        return CatalogBook(
            source = source,
            id = entry.text("id").ifEmpty { links.first().href },
            title = entry.text("title"),
            authors = entry.children("author").map { it.text("name") }.filter { it.isNotEmpty() },
            languages = entry.children("language").map { it.textContent.trim() }.filter { it.isNotEmpty() },
            // Library shelf codes and media types are categories too, and mean little to a reader.
            subjects = entry.children("category")
                .filter { c -> CODES.none { c.getAttribute("scheme").endsWith(it) } }
                .map { it.getAttribute("label").ifEmpty { it.getAttribute("term") } }
                .filter { it.isNotEmpty() },
            summary = plainText(entry.text("summary").ifEmpty { entry.text("content") }),
            coverUrl = cover(links),
            files = files,
            detailsUrl = links.firstOrNull { files.isEmpty() && "type=entry" in it.type }?.href
        )
    }

    private companion object {
        val CODES = listOf("/LCC", "/DCMIType")
    }

    private fun cover(links: List<Link>): String? =
        (links.firstOrNull { it.rel == Opds.IMAGE } ?: links.firstOrNull { it.rel.startsWith(Opds.IMAGE) })?.href

    private fun folder(entry: Element): CatalogFolder? {
        val links = links(entry)
        val isBook = links.any { it.rel.startsWith(Opds.ACQUISITION) }
        val target = links.firstOrNull { !isBook && it.type.startsWith(Opds.ATOM) } ?: return null
        val detail = plainText(entry.text("content").ifEmpty { entry.text("summary") })
        return CatalogFolder(entry.text("title").ifEmpty { target.title }, target.href, detail)
    }
}

/** OPDS 2.0: the same ideas as JSON, with books under `publications` and folders under `navigation`. */
private class JsonFeed(private val url: String, private val source: String) {
    private class Link(val rels: List<String>, val type: String, val href: String, val title: String)

    fun read(root: JsonObject): OpdsFeed {
        val groups = root.objects("groups")
        val parts = listOf(root) + groups
        require(parts.any { "publications" in it || "navigation" in it } || "links" in root) {
            "This address is not an OPDS catalog."
        }
        val links = root.links("links")
        return OpdsFeed(
            title = root.obj("metadata")?.let { words(it["title"]) }.orEmpty(),
            books = parts.flatMap { it.objects("publications") }.mapNotNull(::book),
            folders = parts.flatMap { it.links("navigation") }.map { CatalogFolder(it.title, it.href) },
            next = links.firstOrNull { "next" in it.rels }?.href,
            searchTemplate = links.firstOrNull { "search" in it.rels && '{' in it.href }?.href,
            searchDescription = null
        )
    }

    private fun book(o: JsonObject): CatalogBook? {
        val meta = o.obj("metadata") ?: return null
        val links = o.links("links")
        val files = links.filter { l -> l.rels.any(Opds::isDownload) }
            .mapNotNull { l -> Opds.format(l.type)?.let { BookFile(l.href, it) } }
        return CatalogBook(
            source = source,
            id = meta.text("identifier").ifEmpty { links.firstOrNull()?.href ?: words(meta["title"]) },
            title = words(meta["title"]),
            authors = names(meta["author"]),
            languages = meta.list("language"),
            subjects = names(meta["subject"]),
            summary = plainText(meta.text("description")),
            coverUrl = o.links("images").firstOrNull()?.href,
            files = files,
            detailsUrl = links.firstOrNull { files.isEmpty() && it.type == "application/opds-publication+json" }?.href
        )
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.objects(key: String): List<JsonObject> =
        (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun JsonObject.links(key: String): List<Link> = objects(key).mapNotNull { l ->
        val href = Opds.resolve(url, l.text("href")) ?: return@mapNotNull null
        Link(l.list("rel"), l.text("type"), href, words(l["title"]))
    }

    /** A text, or a map of the same text in several languages. */
    private fun words(e: JsonElement?): String = when (e) {
        is JsonPrimitive -> e.contentOrNull.orEmpty()
        is JsonObject -> (e["en"] ?: e.values.firstOrNull())?.let(::words).orEmpty()
        else -> ""
    }

    /** People and subjects: a name, an object with a `name`, or a list of either. */
    private fun names(e: JsonElement?): List<String> = when (e) {
        is JsonArray -> e.flatMap(::names)
        is JsonObject -> listOf(words(e["name"]))
        is JsonPrimitive -> listOfNotNull(e.contentOrNull)
        null -> emptyList()
    }.filter { it.isNotEmpty() }
}

/** A catalog the reader added by its address, in either OPDS version. */
class OpdsSource(private val catalog: SavedCatalog, private val http: Http = UrlHttp) : CatalogSource {
    override val id get() = catalog.url
    override val name get() = catalog.name
    override val about get() = catalog.url

    /** Found on the catalog's first page, and good for as long as the catalog is in use. */
    private var template: String? = null

    override fun search(query: String, page: String?): CatalogPage {
        if (page != null || query.isBlank()) return open(page ?: catalog.url)
        val known = template ?: findTemplate(Opds.parse(http.get(catalog.url), catalog.url))
        template = known
        return open(Opds.fill(known ?: error("This catalog has no search."), query))
    }

    override fun details(book: CatalogBook): CatalogBook = book.withDetails(http)

    private fun open(url: String): CatalogPage {
        val feed = Opds.parse(http.get(url), url, id)
        val searchable = template != null || feed.searchTemplate != null || feed.searchDescription != null
        return CatalogPage(feed.books, feed.next, feed.folders, searchable)
    }

    private fun findTemplate(feed: OpdsFeed): String? = feed.searchTemplate
        ?: feed.searchDescription?.let { Opds.template(http.get(it), it) }
}

/** A catalog address the reader keeps. */
data class SavedCatalog(val name: String, val url: String) {
    companion object {
        /** Opens what the reader typed, to be sure it is a catalog, and names it by its own title. */
        fun find(typed: String, http: Http = UrlHttp): SavedCatalog {
            val address = typed.trim()
            val url = Opds.resolve("https://localhost/", if ("://" in address) address else "https://$address")
            require(url != null && '{' !in url) { "This is not a web address." }
            val feed = Opds.parse(http.get(url), url)
            return SavedCatalog(feed.title.ifEmpty { URI(url).host.orEmpty() }, url)
        }

        fun encode(all: List<SavedCatalog>): String = JsonArray(
            all.map { JsonObject(mapOf("name" to JsonPrimitive(it.name), "url" to JsonPrimitive(it.url))) }
        ).toString()

        /** What [encode] wrote; anything unreadable counts as none. */
        fun decode(text: String): List<SavedCatalog> = runCatching {
            (json.parseToJsonElement(text) as JsonArray).map { it.jsonObject }
                .map { SavedCatalog(it.text("name"), it.text("url")) }
                .filter { it.url.startsWith("https://") }
        }.getOrDefault(emptyList())
    }
}
