package com.example.data

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipInputStream

data class PreparedDocumentPayload(
    val fileName: String,
    val formatLabel: String,
    val inlineBytes: ByteArray?,
    val inlineMimeType: String?,
    val extractedText: String?
)

object DocumentTextExtractor {

    private const val MAX_EXTRACTED_CHARS = 48_000

    val supportedOpenDocumentMimeTypes: Array<String> = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain",
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
        "application/json",
        "text/*",
        "image/*",
        "video/*"
    )

    fun prepare(bytes: ByteArray, mimeType: String, fileName: String): PreparedDocumentPayload {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val lowerMime = mimeType.lowercase(Locale.US)

        return when {
            lowerMime == "application/pdf" || ext == "pdf" -> PreparedDocumentPayload(
                fileName = fileName,
                formatLabel = "PDF",
                inlineBytes = bytes,
                inlineMimeType = "application/pdf",
                extractedText = null
            )

            lowerMime.contains("wordprocessingml") || ext == "docx" -> {
                val text = extractDocxText(bytes).take(MAX_EXTRACTED_CHARS)
                PreparedDocumentPayload(
                    fileName = fileName,
                    formatLabel = "DOCX",
                    inlineBytes = null,
                    inlineMimeType = null,
                    extractedText = text.ifBlank { "DOCX file '$fileName' contained no readable text paragraphs." }
                )
            }

            lowerMime.contains("spreadsheetml") || ext == "xlsx" -> {
                val text = extractXlsxText(bytes).take(MAX_EXTRACTED_CHARS)
                PreparedDocumentPayload(
                    fileName = fileName,
                    formatLabel = "XLSX",
                    inlineBytes = null,
                    inlineMimeType = null,
                    extractedText = text.ifBlank { "XLSX workbook '$fileName' contained no readable cells." }
                )
            }

            lowerMime.contains("presentationml") || ext == "pptx" -> {
                val text = extractPptxText(bytes).take(MAX_EXTRACTED_CHARS)
                PreparedDocumentPayload(
                    fileName = fileName,
                    formatLabel = "PPTX",
                    inlineBytes = null,
                    inlineMimeType = null,
                    extractedText = text.ifBlank { "PPTX deck '$fileName' contained no readable slide text." }
                )
            }

            lowerMime.startsWith("video/") || lowerMime.startsWith("audio/") -> PreparedDocumentPayload(
                fileName = fileName,
                formatLabel = if (lowerMime.startsWith("video/")) "VIDEO" else "AUDIO",
                inlineBytes = bytes,
                inlineMimeType = mimeType,
                extractedText = null
            )

            else -> {
                val text = bytes.toString(StandardCharsets.UTF_8).take(MAX_EXTRACTED_CHARS)
                PreparedDocumentPayload(
                    fileName = fileName,
                    formatLabel = ext.uppercase(Locale.US).ifBlank { "TEXT" },
                    inlineBytes = null,
                    inlineMimeType = null,
                    extractedText = text
                )
            }
        }
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val sb = StringBuilder()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && (name == "word/document.xml" || name.startsWith("word/header") || name.startsWith("word/footer"))) {
                        val xmlBytes = zis.readBytes()
                        sb.append(parseWordXml(xmlBytes)).append("\n")
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        return sb.toString().trim()
    }

    private fun parseWordXml(xmlBytes: ByteArray): String {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(xmlBytes), StandardCharsets.UTF_8))
        val out = StringBuilder()
        var currentPara = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    if (tag == "p") {
                        currentPara = StringBuilder()
                    } else if (tag == "t") {
                        currentPara.append(parser.nextText())
                    } else if (tag == "tab") {
                        currentPara.append("\t")
                    } else if (tag == "br") {
                        currentPara.append("\n")
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p") {
                        val line = currentPara.toString().trim()
                        if (line.isNotEmpty()) out.appendLine(line)
                    } else if (parser.name == "tc") {
                        if (currentPara.isNotEmpty()) currentPara.append(" | ")
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun extractXlsxText(bytes: ByteArray): String {
        val entries = mutableMapOf<String, ByteArray>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && (entry.name == "xl/sharedStrings.xml" || (entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml")))) {
                        entries[entry.name] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetKeys = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.sortedBy { key ->
            Regex("""sheet(\d+)""").find(key)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 999
        }
        val out = StringBuilder()
        sheetKeys.forEachIndexed { idx, sheetKey ->
            out.appendLine("=== Sheet ${idx + 1} ===")
            val sheetBytes = entries[sheetKey] ?: return@forEachIndexed
            out.appendLine(parseWorksheetXml(sheetBytes, sharedStrings))
        }
        return out.toString().trim()
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(xmlBytes), StandardCharsets.UTF_8))
        val strings = mutableListOf<String>()
        var current = StringBuilder()
        var inSi = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current = StringBuilder()
                    } else if (inSi && parser.name == "t") {
                        current.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        strings.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): String {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(xmlBytes), StandardCharsets.UTF_8))
        val out = StringBuilder()
        var rowCells = mutableListOf<String>()
        var cellType = ""
        var cellValue = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> rowCells = mutableListOf()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            cellValue = ""
                        }
                        "v" -> {
                            val raw = parser.nextText()
                            cellValue = if (cellType == "s") {
                                val idx = raw.toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                            } else {
                                raw
                            }
                        }
                        "t" -> {
                            if (cellType == "inlineStr") {
                                cellValue = parser.nextText()
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "c" -> if (cellValue.isNotBlank()) rowCells.add(cellValue.trim())
                        "row" -> if (rowCells.isNotEmpty()) out.appendLine(rowCells.joinToString(" | "))
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun extractPptxText(bytes: ByteArray): String {
        val slides = mutableListOf<Pair<Int, ByteArray>>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val m = Regex("""ppt/slides/slide(\d+)\.xml""").matchEntire(entry.name)
                    if (!entry.isDirectory && m != null) {
                        val slideNum = m.groupValues[1].toIntOrNull() ?: 999
                        slides.add(slideNum to zis.readBytes())
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        val sorted = slides.sortedBy { it.first }
        val out = StringBuilder()
        sorted.forEach { (num, xmlBytes) ->
            val slideText = parseSlideXml(xmlBytes).trim()
            if (slideText.isNotEmpty()) {
                out.appendLine("--- Slide $num ---")
                out.appendLine(slideText)
            }
        }
        return out.toString().trim()
    }

    private fun parseSlideXml(xmlBytes: ByteArray): String {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(xmlBytes), StandardCharsets.UTF_8))
        val out = StringBuilder()
        var para = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "p" -> para = StringBuilder()
                        "t" -> para.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p") {
                        val line = para.toString().trim()
                        if (line.isNotEmpty()) out.appendLine(line)
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }
}
