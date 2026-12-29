package com.careerops.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareParserTest {

    @Test
    fun linkedinShareExtractsJobIdAndCanonicalUrl() {
        val intake = ShareParser.parse(
            "AI Engineer",
            "https://www.linkedin.com/jobs/view/4453238792/?trackingId=abc&utm_source=test"
        )

        assertEquals("LinkedIn", intake.source)
        assertEquals("linkedin", intake.sourceId)
        assertEquals("4453238792", intake.jobId)
        assertEquals("https://www.linkedin.com/jobs/view/4453238792/", intake.canonicalUrl)
    }

    @Test
    fun linkedinSlugStillExtractsTrailingNumericId() {
        val intake = ShareParser.parse(
            null,
            "https://www.linkedin.com/jobs/view/ai-engineer-at-example-4458683736/"
        )

        assertEquals("4458683736", intake.jobId)
        assertEquals("https://www.linkedin.com/jobs/view/4458683736/", intake.canonicalUrl)
    }

    @Test
    fun indeedShareExtractsJkAndDropsShareNoise() {
        val intake = ShareParser.parse(
            null,
            "https://www.indeed.com/viewjob?jk=9adc659af49e63a8&from=appshareandroid&utm_source=copy"
        )

        assertEquals("Indeed", intake.source)
        assertEquals("9adc659af49e63a8", intake.jobId)
        assertEquals("https://www.indeed.com/viewjob?jk=9adc659af49e63a8", intake.canonicalUrl)
    }

    @Test
    fun genericUrlDropsCommonTrackingButKeepsRealQuery() {
        val intake = ShareParser.parse(
            null,
            "https://jobs.example.org/role/42?department=data&utm_source=share&gclid=abc"
        )

        assertEquals("https://jobs.example.org/role/42?department=data", intake.canonicalUrl)
    }

    @Test
    fun trailingPunctuationIsRemoved() {
        val intake = ShareParser.parse(
            null,
            "Apply: https://www.indeed.com/viewjob?jk=abc123)."
        )

        assertEquals("abc123", intake.jobId)
        assertEquals("https://www.indeed.com/viewjob?jk=abc123", intake.canonicalUrl)
    }

    @Test
    fun plainTextShareRemainsValid() {
        val intake = ShareParser.parse(null, "Data analyst role copied from an email")

        assertEquals("Shared text", intake.source)
        assertEquals("shared_text", intake.sourceId)
        assertNull(intake.jobId)
        assertNull(intake.canonicalUrl)
        assertTrue(intake.rawSharedContent.contains("Data analyst role"))
    }

    @Test
    fun lookalikeDomainIsNotLinkedIn() {
        val intake = ShareParser.parse(null, "https://notlinkedin.com/jobs/123")

        assertEquals("notlinkedin.com", intake.source)
        assertEquals("notlinkedin.com", intake.sourceId)
    }

    @Test
    fun manualUrlInputBuildsStructuredCareerOpsRequest() {
        val intake = ShareParser.parse(
            null,
            "https://www.linkedin.com/jobs/view/4457534369/?trackingId=manual"
        )
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE_BUILD_STORE,
            job = intake
        )

        val rendered = CareerOpsRequestRenderer.toText(request)

        assertEquals("LinkedIn", intake.source)
        assertEquals("4457534369", intake.jobId)
        assertEquals("https://www.linkedin.com/jobs/view/4457534369/", intake.canonicalUrl)
        assertTrue(rendered.contains("schema_version: 1.0"))
        assertTrue(rendered.contains("action: ANALYZE_BUILD_STORE"))
    }

    @Test
    fun requestRendererPreservesCompatibilityPromptAndAction() {
        val intake = ShareParser.parse(null, "https://www.linkedin.com/jobs/view/4453238792/")
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE_BUILD_STORE,
            job = intake
        )

        val rendered = CareerOpsRequestRenderer.toText(request)

        assertTrue(rendered.contains("\n\nAnalyze this job using CareerOps:\n\nCAREEROPS_REQUEST"))
        assertTrue(rendered.contains("action: ANALYZE_BUILD_STORE"))
        assertTrue(rendered.contains("job_id: 4453238792"))
    }

    @Test
    fun fullApplicationTextExplicitlyRequiresResumeAndCoverLetter() {
        val intake = ShareParser.parse(null, "https://www.linkedin.com/jobs/view/4477082512/")
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE_BUILD_STORE_COVER_LETTER,
            job = intake
        )

        val rendered = CareerOpsRequestRenderer.toText(request)

        assertTrue(rendered.contains("\n\nAnalyze this job using CareerOps:\n\nCAREEROPS_REQUEST"))
        assertTrue(rendered.contains("action: ANALYZE_BUILD_STORE_COVER_LETTER"))
        assertTrue(rendered.contains("job_id: 4477082512"))
        assertTrue(rendered.contains("ATS-readable resume and render BOTH DOCX and PDF"))
        assertTrue(rendered.contains("cover letter and render BOTH DOCX and PDF"))
        assertTrue(rendered.contains("Mark the package PARTIAL"))
        assertTrue(rendered.contains("without separate explicit authorization"))
    }

    @Test
    fun buildAndStoreRequiresResumeButNotCoverLetter() {
        val intake = ShareParser.parse(null, "https://www.linkedin.com/jobs/view/4477082512/")
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE_BUILD_STORE,
            job = intake
        )

        val rendered = CareerOpsRequestRenderer.toText(request)

        assertTrue(rendered.contains("ATS-readable resume and render BOTH DOCX and PDF"))
        assertFalse(rendered.contains("matching, evidence-grounded cover letter"))
        assertTrue(rendered.contains("Mark the package PARTIAL"))
    }

    @Test
    fun fullApplicationJsonIncludesExplicitBuildRequirements() {
        val intake = ShareParser.parse(null, "https://www.linkedin.com/jobs/view/4477082512/")
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE_BUILD_STORE_COVER_LETTER,
            job = intake
        )

        val rendered = CareerOpsRequestRenderer.toJson(request)

        assertTrue(rendered.contains("\"schema_version\": \"1.0\""))
        assertTrue(rendered.contains("\"action\": \"ANALYZE_BUILD_STORE_COVER_LETTER\""))
        assertTrue(rendered.contains("\"execution_instructions\": \""))
        assertTrue(rendered.contains("ATS-readable resume and render BOTH DOCX and PDF"))
        assertTrue(rendered.contains("cover letter and render BOTH DOCX and PDF"))
        assertTrue(rendered.contains("\"job\": {"))
    }

    @Test
    fun analyzeOnlyRequestsNoBuildArtifacts() {
        val intake = ShareParser.parse(null, "https://www.linkedin.com/jobs/view/4477082512/")
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE,
            job = intake
        )

        assertFalse(CareerOpsRequestRenderer.toText(request).contains("Execution requirements:"))
        assertFalse(CareerOpsRequestRenderer.toJson(request).contains("execution_instructions"))
    }

    @Test
    fun jsonRendererProducesStructuredContract() {
        val intake = ShareParser.parse(
            "Role \"A\"",
            "https://www.indeed.com/viewjob?jk=abc123"
        )
        val request = CareerOpsRequest(
            action = CareerOpsAction.ANALYZE,
            job = intake
        )

        val json = CareerOpsRequestRenderer.toJson(request)

        assertTrue(json.contains("\"schema_version\": \"1.0\""))
        assertTrue(json.contains("\"action\": \"ANALYZE\""))
        assertTrue(json.contains("\"job_id\": \"abc123\""))
        assertTrue(json.contains("Role \\\"A\\\""))
        assertFalse(json.contains("\"destination\""))
    }
    @Test
    fun threadTitleHintsAndResponseRulesApplyToAllActions() {
        val labeled = ShareParser.parse(null, "Company: Example\nJob title: Data Analyst\nhttps://www.linkedin.com/jobs/view/4453238792/")
        val subject = ShareParser.parse("Data Engineer at Acme", "https://www.linkedin.com/jobs/view/4453238792/")
        val generic = ShareParser.parse("Check out this job at Acme:", "https://www.linkedin.com/jobs/view/4453238792/")
        for (action in CareerOpsAction.entries) {
            val request = CareerOpsRequest(action = action, job = labeled)
            val text = CareerOpsRequestRenderer.toText(request)
            val json = CareerOpsRequestRenderer.toJson(request)
            assertTrue(text.startsWith("CO Example | Data Analyst\n"))
            assertTrue(text.contains("Response requirements:"))
            assertTrue(text.contains("Never invent identifiers"))
            assertTrue(json.contains("\"title_hint\": \"CO Example | Data Analyst\""))
            assertTrue(json.contains("\"response_instructions\""))
        }
        assertEquals("CO Acme | Data Engineer", CareerOpsThreadTitle.hint(subject))
        assertEquals("CO LinkedIn | #4453238792", CareerOpsThreadTitle.hint(generic))
        assertEquals("CO Shared text | #unknown", CareerOpsThreadTitle.hint(ShareParser.parse(null, "Unstructured content")))
    }
}
