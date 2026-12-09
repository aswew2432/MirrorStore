package com.mirrorstore.data

import com.mirrorstore.domain.model.CatalogEntryDto
import com.mirrorstore.domain.model.CatalogFile
import com.mirrorstore.web.StoreLinks
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
private const val MAX_CATALOG_BYTES = 1024 * 1024
private const val MAX_ENTRIES = 500

class CatalogProblem(val kind: Kind) : IllegalArgumentException(kind.name) {
    enum class Kind { NAME, PACKAGE, LINK, FORMAT, DUPLICATE, LIMIT, REMOTE_LINK }
}

internal class CatalogCodec(private val json: Json) {
    fun validate(dto: CatalogEntryDto): CatalogEntryDto {
        val name = dto.name.trim()
        val pkg = dto.packageName.trim()
        val link = dto.apkmirrorUrl.trim()
        if (name.isEmpty() || name.length > 100) throw CatalogProblem(CatalogProblem.Kind.NAME)
        if (pkg.length > 240 || !packagePattern.matches(pkg)) throw CatalogProblem(CatalogProblem.Kind.PACKAGE)
        if (link.length > 2048 || !StoreLinks.isCatalogLink(link)) throw CatalogProblem(CatalogProblem.Kind.LINK)
        if (dto.notes.length > 4000 || dto.category.length > 40) throw CatalogProblem(CatalogProblem.Kind.LIMIT)
        return dto.copy(name = name, packageName = pkg, apkmirrorUrl = link, category = dto.category.trim().ifEmpty { "Apps" })
    }

    fun decode(input: InputStream): List<CatalogEntryDto> {
        val bytes = input.readUpToLimit()
        val file = try { json.decodeFromString<CatalogFile>(bytes.toString(Charsets.UTF_8)) }
        catch (_: IllegalArgumentException) { throw CatalogProblem(CatalogProblem.Kind.FORMAT) }
        if (file.version != 1) throw CatalogProblem(CatalogProblem.Kind.FORMAT)
        requireCount(file.entries)
        val rows = file.entries.map(::validate)
        if (rows.distinctBy { it.packageName }.size != rows.size) throw CatalogProblem(CatalogProblem.Kind.DUPLICATE)
        return rows
    }

    fun encode(entries: List<CatalogEntryDto>): ByteArray {
        requireCount(entries)
        return json.encodeToString(CatalogFile(entries = entries)).toByteArray(Charsets.UTF_8).also {
            if (it.size > MAX_CATALOG_BYTES) throw CatalogProblem(CatalogProblem.Kind.LIMIT)
        }
    }

    private fun requireCount(entries: List<CatalogEntryDto>) {
        if (entries.size > MAX_ENTRIES) throw CatalogProblem(CatalogProblem.Kind.LIMIT)
    }

    private fun InputStream.readUpToLimit(): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = read(buffer)
            if (count == -1) return out.toByteArray()
            if (count > MAX_CATALOG_BYTES - out.size()) throw CatalogProblem(CatalogProblem.Kind.LIMIT)
            out.write(buffer, 0, count)
        }
    }
}
