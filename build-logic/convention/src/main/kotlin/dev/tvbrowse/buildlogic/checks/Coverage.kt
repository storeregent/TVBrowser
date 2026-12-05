package dev.tvbrowse.buildlogic.checks

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Report-level JaCoCo counters. */
class CoverageCounters(val linesCovered: Int, val linesMissed: Int, val branchesCovered: Int, val branchesMissed: Int) {
    val lineRatio: Double get() = ratio(linesCovered, linesMissed)
    val branchRatio: Double get() = ratio(branchesCovered, branchesMissed)

    /** No branches at all counts as fully covered, as in JaCoCo's own rules. */
    private fun ratio(covered: Int, missed: Int): Double =
        if (covered + missed == 0) 1.0 else covered.toDouble() / (covered + missed)
}

/** P-2 / ES-6.2 thresholds for `:core:*`. */
object CoveragePolicy {
    const val MIN_LINE_RATIO = 0.80
    const val MIN_BRANCH_RATIO = 0.70

    /** Human-readable reasons why [counters] fail the gate; empty when the gate passes. */
    fun violations(counters: CoverageCounters): List<String> = buildList {
        if (counters.lineRatio < MIN_LINE_RATIO) {
            add("line coverage ${percent(counters.lineRatio)} < ${percent(MIN_LINE_RATIO)}")
        }
        if (counters.branchRatio < MIN_BRANCH_RATIO) {
            add("branch coverage ${percent(counters.branchRatio)} < ${percent(MIN_BRANCH_RATIO)}")
        }
    }

    fun percent(ratio: Double): String = "%.1f %%".format(java.util.Locale.ROOT, ratio * PERCENT)

    private const val PERCENT = 100
}

/** Reads the report-level counters (direct children of `<report>`) of a JaCoCo XML report. */
object JacocoXml {
    fun countersOf(report: File): CoverageCounters {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isValidating = false
            // JaCoCo reports declare a DOCTYPE, so DOCTYPEs stay allowed; nothing external is ever loaded.
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            isExpandEntityReferences = false
        }
        val root = factory.newDocumentBuilder().parse(report).documentElement
        val counters = root.childNodes.let { nodes -> (0 until nodes.length).map { nodes.item(it) } }
            .filterIsInstance<Element>()
            .filter { it.tagName == "counter" }
            .associateBy { it.getAttribute("type") }
        fun covered(type: String) = counters[type]?.getAttribute("covered")?.toInt() ?: 0
        fun missed(type: String) = counters[type]?.getAttribute("missed")?.toInt() ?: 0
        return CoverageCounters(covered("LINE"), missed("LINE"), covered("BRANCH"), missed("BRANCH"))
    }

    /** JaCoCo writes the whole report on one line that starts with the XML declaration and the DOCTYPE. */
    fun isJacocoReport(file: File): Boolean = file.extension == "xml" &&
        file.useLines { lines -> lines.take(2).any { "<report" in it || "report.dtd" in it } }
}
