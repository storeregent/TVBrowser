package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoverageTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun readsReportLevelCountersOnly() {
        val report = temp.newFile("jacoco.xml").apply {
            writeText(
                "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\">" +
                    "<report name=\"x\"><package name=\"p\"><counter type=\"LINE\" missed=\"99\" covered=\"0\"/>" +
                    "</package><counter type=\"LINE\" missed=\"2\" covered=\"8\"/>" +
                    "<counter type=\"BRANCH\" missed=\"1\" covered=\"3\"/></report>",
            )
        }
        val counters = JacocoXml.countersOf(report)
        assertEquals(0.8, counters.lineRatio, 1e-9)
        assertEquals(0.75, counters.branchRatio, 1e-9)
        assertTrue(JacocoXml.isJacocoReport(report))
    }

    @Test
    fun gatePassesAtThresholdsAndFailsBelow() {
        assertTrue(CoveragePolicy.violations(CoverageCounters(80, 20, 7, 3)).isEmpty())
        assertEquals(2, CoveragePolicy.violations(CoverageCounters(79, 21, 6, 4)).size)
    }

    @Test
    fun noBranchesCountsAsCovered() {
        assertEquals(1.0, CoverageCounters(1, 0, 0, 0).branchRatio, 0.0)
    }
}
