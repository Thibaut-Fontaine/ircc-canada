package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelevanceFilterTest {

    @Test
    fun statementOnInternationalMigrantsDayIsNotRelevant() {
        val summary = "“Here in Canada and around the world, migration shapes lives, families and " +
            "communities in countless ways. For many people, leaving home isn’t a choice they make " +
            "freely, but an imperative arising from conflict, persecution or crisis. For others, " +
            "immigrating to another country offers a chance to reunite with loved ones, pursue new " +
            "opportunities or build a better future."
        assertFalse(RelevanceFilter.isRelevant("Statement on International Migrants Day", summary))
    }

    @Test
    fun penaltiesForUnauthorizedRepresentativesIsNotRelevant() {
        val summary = "The Government of Canada is committed to upholding the integrity of its " +
            "immigration and citizenship systems and protecting applicants from fraud and exploitation. " +
            "To help safeguard applicants from those who would take advantage of them, new penalties " +
            "of up to \$1.5 million are now in force for those who break the law when providing paid " +
            "immigration or citizenship advice or representation."
        assertFalse(
            RelevanceFilter.isRelevant(
                "New penalties for fraudulent and unauthorized immigration and citizenship representatives",
                summary,
            ),
        )
    }

    @Test
    fun buildingStrongerCanadaThroughImmigrationSystemIsRelevant() {
        val summary = "An immigration system that is well-managed, efficient and focused on our " +
            "economic needs is key to building Canada strong. Every year, Canada tables an immigration " +
            "levels plan outlining the targets for temporary and permanent resident admissions for the " +
            "next three years."
        assertTrue(
            RelevanceFilter.isRelevant(
                "Building a stronger Canada through a well-managed, predictable immigration system",
                summary,
            ),
        )
    }

    @Test
    fun changesToExpressEntryForHighWageOccupationsIsRelevant() {
        val summary = "On November 3, 2026, changes to Express Entry willintroduce points for eligible " +
            "Canadian work experience or qualifying job offers in high-wage occupations, and remove " +
            "labour market impact assessment (LMIA) requirements for qualifying job offers used to " +
            "establish program eligibility and obtain Comprehensive Ranking System (CRS) points"
        assertTrue(
            RelevanceFilter.isRelevant("Changes to Express Entry for high-wage occupations", summary),
        )
    }

    @Test
    fun canadaRefocusingExpressEntryIsRelevant() {
        val summary = "October 16, 2026—Kitchener, Ontario—Building a stronger Canada means restoring " +
            "confidence in a well-managed immigration system that meets our economic needs. This includes " +
            "attracting and retaining skilled talent to complement the Canadian workforce and drive " +
            "economic growth."
        assertTrue(
            RelevanceFilter.isRelevant(
                "Canada refocusing Express Entry on top talent that drives economic growth",
                summary,
            ),
        )
    }

    @Test
    fun oneTimeInCanadaWorkersInitiativeIsNotRelevant() {
        val summary = "The In-Canada Workers Initiative will accelerate permanent residence applications " +
            "in our inventories for individuals who are already contributing to Canada’s economy across " +
            "a wide range of in-demand sectors, including in rural areas and communities with labour gaps. " +
            "Immigration, Refugees and Citizenship Canada (IRCC) will continue to process applications " +
            "within existing levels space for workers who have applied for permanent residence but are " +
            "not eligible under this initiative."
        assertFalse(
            RelevanceFilter.isRelevant(
                "Understanding the one-time In-Canada Workers Initiative",
                summary,
            ),
        )
    }

    @Test
    fun directRelevancePhrasesMatch() {
        val phrases = listOf(
            "international experience canada",
            "working holiday",
            "young professionals",
            "work permit",
            "temporary foreign worker",
            "temporary worker",
            "labour market impact assessment",
            "labor market impact assessment",
            "international mobility program",
            "employer compliance",
            "compliant employer",
            "immigration policy",
            "immigration policies",
            "immigration level",
            "immigration system",
            "immigration rules",
            "immigration strategy",
            "express entry",
            "temporary resident",
            "economic immigration",
            "category-based selection",
            "category based selection",
        )

        for (phrase in phrases) {
            assertTrue(
                "expected direct phrase to match: $phrase",
                RelevanceFilter.isRelevant("Update on $phrase", "Details available online."),
            )
            assertTrue(
                "expected direct phrase to match in summary: $phrase",
                RelevanceFilter.isRelevant("Update", "This notice covers $phrase for applicants."),
            )
        }
    }

    @Test
    fun wholeWordTermsMatchButUnrelatedSubstringsDoNot() {
        assertTrue(RelevanceFilter.isRelevant("IEC", ""))
        assertTrue(RelevanceFilter.isRelevant("Changes to IEC eligibility", "Details"))
        assertTrue(RelevanceFilter.isRelevant("Update on the PGWP", "Details"))
        assertTrue(RelevanceFilter.isRelevant("New LMIA rules", "Details"))
        assertTrue(RelevanceFilter.isRelevant("Working Holiday", ""))
        assertTrue(RelevanceFilter.isRelevant("Young Professionals", ""))

        assertFalse(RelevanceFilter.isRelevant("A piece of cake", "Nothing to see"))
        assertFalse(RelevanceFilter.isRelevant("preliminary results", "Nothing to see"))
        assertFalse(RelevanceFilter.isRelevant("almiac update", "Nothing to see"))
        assertFalse(RelevanceFilter.isRelevant("pgwpx update", "Nothing to see"))
        assertFalse(RelevanceFilter.isRelevant("iecx update", "Nothing to see"))
    }

    @Test
    fun genericTermsRequireImmigrationContext() {
        val genericPhrases = listOf(
            "eligibility requirements",
            "eligibility criteria",
            "application procedures",
            "application procedure",
            "application process",
            "application instructions",
        )

        for (phrase in genericPhrases) {
            assertFalse(
                "generic phrase alone must not match: $phrase",
                RelevanceFilter.isRelevant("Update on $phrase", "General information for everyone."),
            )
            assertTrue(
                "generic phrase with IRCC context should match: $phrase",
                RelevanceFilter.isRelevant("Update on $phrase", "IRCC published new details."),
            )
        }

        assertTrue(RelevanceFilter.isRelevant("Application process", "For visa applicants"))
        assertTrue(RelevanceFilter.isRelevant("Eligibility criteria", "Most recent work permit changes"))
        assertTrue(RelevanceFilter.isRelevant("Application instructions", "Refugee claims"))
        assertTrue(RelevanceFilter.isRelevant("Eligibility requirements", "Sponsorship program"))
        assertTrue(RelevanceFilter.isRelevant("Application procedure", "Citizenship applications"))
        assertFalse(RelevanceFilter.isRelevant("Application process", "General hiring process"))
    }

    @Test
    fun matchingIsCaseInsensitive() {
        assertTrue(RelevanceFilter.isRelevant("WORK PERMIT", "DETAILS"))
        assertTrue(RelevanceFilter.isRelevant("Express Entry", ""))
        assertTrue(RelevanceFilter.isRelevant("iec", ""))
        assertTrue(RelevanceFilter.isRelevant("Lmia", ""))
        assertTrue(RelevanceFilter.isRelevant("Eligibility Requirements", "IRCC"))
    }

    @Test
    fun htmlIsNormalizedBeforeMatching() {
        assertTrue(RelevanceFilter.isRelevant("Express&nbsp;Entry", "Details"))
        assertTrue(RelevanceFilter.isRelevant("Update", "<p>New <b>work</b> permit rules</p>"))
        assertTrue(RelevanceFilter.isRelevant("Update", "<p>Eligibility criteria</p> for IRCC"))
    }
}
