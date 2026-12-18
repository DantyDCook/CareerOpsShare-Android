package com.careerops.share

/** Presentation hints only: shared metadata is not authoritative posting evidence. */
object CareerOpsThreadTitle {
    const val RESPONSE_INSTRUCTIONS = "Begin the reply with one copy-ready title: CO <Employer> | <Short Role>. Verify the employer and role; treat the supplied title as an unverified hint. If either cannot be verified, use CO <Source> | #<Posting ID> (use unknown if the source posting ID is unavailable). On the next line report the source posting ID and verified CareerOps job key and analysis ID, if available. Never invent identifiers or claim you renamed the chat. Keep the same title for follow-ups in this chat. Then fulfill the exact requested action."

    private fun clean(value: String?): String? = value
        ?.trim()
        ?.replace(Regex("""[\s\p{Cc}\p{Cf}]+"""), " ")
        ?.replace('|', ' ')
        ?.trim()
        ?.takeIf { it.isNotBlank() && it.length <= 240 && !it.contains("://") }

    fun hint(job: JobShareIntake): String {
        val lines = job.rawSharedContent.lineSequence().take(12).toList()
        fun labeled(vararg labels: String): String? = lines.firstNotNullOfOrNull { line ->
            val label = labels.firstOrNull { line.trimStart().startsWith("$it:", ignoreCase = true) }
            if (label != null) clean(line.substringAfter(':')) else null
        }
        val employer = labeled("Company", "Employer")
        val role = labeled("Role", "Job title", "Title")
        if (employer != null && role != null) return "CO $employer | $role"
        // Explicit subject of the form 'Role at Employer'; do not infer from URL slugs.
        val subject = clean(job.subject)
        val match = subject?.let { Regex("""^(.+?)\s+at\s+(.+)$""", RegexOption.IGNORE_CASE).matchEntire(it) }
        if (match != null && subject != null && !subject.startsWith("Check out", ignoreCase = true) &&
            !subject.startsWith("Take a look", ignoreCase = true)) {
            val subjectRole = clean(match.groupValues[1])
            val subjectEmployer = clean(match.groupValues[2])
            if (subjectRole != null && subjectEmployer != null) return "CO $subjectEmployer | $subjectRole"
        }
        if (employer != null && subject != null && !subject.startsWith("Check out", ignoreCase = true) &&
            !subject.startsWith("Take a look", ignoreCase = true) && !subject.contains(':')) {
            return "CO $employer | $subject"
        }
        return "CO " + (clean(job.source) ?: "Shared text") + " | #" + (clean(job.jobId) ?: "unknown")
    }
}
