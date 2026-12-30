package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EicStatusParserTest {

    private val exactDashboardBlock = """
        <section class="panel panel-default dashboard-panel">
        <div class="panel-heading">
        <h2 class="panel-title display-inline-block">Votre état du profil d'EIC</h2>
        <section class="visible-inline" role="complementary">
        <a href="#" class="wb-lbx wb-lbx-inited wb-init" id="helpStatus-icon">
        <span class="fa fa-lg fa-question-circle"></span><span class="wb-inv"> Aide</span>
        </a>
        <script nonce="">{const idIconBtn=document.getElementById('helpStatus-icon');if(idIconBtn){idIconBtn.addEventListener('click',(event)=>{event.preventDefault();helpModal('helpStatus');});}}</script>
        <div id="helpStatus" class="mfp-hide modal-dialog modal-content overlay-def">
        <header class="modal-header"><h2 class="modal-title">Aide</h2></header>
        <div class="modal-body">
        <p>L'état de la demande vous permettra de savoir&nbsp;:</p><ul>	<li>si nous avons reçu votre demande;</li>	<li>si nous traitons votre demande;</li>	<li>si nous avons retiré ou annulé votre demande;</li>	<li>si nous avons pris une décision finale.</li></ul>
        </div>
        </div>
        </section>
        </div>
        <div class="panel-body"><p></p><p>Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande. </p></div>
        </section>
    """.trimIndent()

    @Test
    fun parsesExactVerifiedDashboardBlock() {
        assertEquals(
            "Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande.",
            EicStatusParser.parse(exactDashboardBlock),
        )
    }

    @Test
    fun parsesInvitationStatusText() {
        val html = """
            <section class="panel panel-default dashboard-panel">
            <div class="panel-heading">
            <h2 class="panel-title display-inline-block">Votre état du profil d'EIC</h2>
            </div>
            <div class="panel-body"><p>Vous avez reçu une invitation à présenter une demande. Consultez votre compte pour la suite.</p></div>
            </section>
        """.trimIndent()

        assertEquals(
            "Vous avez reçu une invitation à présenter une demande. Consultez votre compte pour la suite.",
            EicStatusParser.parse(html),
        )
    }

    @Test
    fun supportsEnglishHeadingFallback() {
        val html = """
            <section class="panel">
            <h2 class="panel-title">Your IEC profile status</h2>
            <div class="panel-body"><p>You are a candidate. You will receive a message if you are invited to apply.</p></div>
            </section>
        """.trimIndent()

        assertEquals(
            "You are a candidate. You will receive a message if you are invited to apply.",
            EicStatusParser.parse(html),
        )
    }

    @Test
    fun returnsNullWhenHeadingOrPanelBodyIsMissing() {
        assertNull(EicStatusParser.parse("<html><body><p>No block here</p></body></html>"))
        assertNull(
            EicStatusParser.parse(
                "<section><h2>Votre état du profil d'EIC</h2></section>",
            ),
        )
        assertNull(
            EicStatusParser.parse(
                "<section><h2>Votre état du profil d'EIC</h2>" +
                    "<div class=\"panel-body\">   <p></p> </div></section>",
            ),
        )
    }

    @Test
    fun ignoresOtherPanelsBeforeAndAfterTheEicPanel() {
        val html = """
            <section class="panel">
              <h2 class="panel-title">Autre section</h2>
              <div class="panel-body"><p>Texte d'une autre section avant.</p></div>
            </section>
            <section class="panel panel-default dashboard-panel">
              <div class="panel-heading">
                <h2 class="panel-title display-inline-block">Votre état du profil d'EIC</h2>
              </div>
              <div class="panel-body"><p>Vous êtes un candidat.</p></div>
            </section>
            <section class="panel">
              <h2 class="panel-title">Section suivante</h2>
              <div class="panel-body"><p>Texte d'une autre section après.</p></div>
            </section>
        """.trimIndent()

        assertEquals("Vous êtes un candidat.", EicStatusParser.parse(html))
    }

    @Test
    fun handlesCurlyApostropheNbspEntitiesAndScriptWhitespaceInHeading() {
        val curly = """
            <section class="panel">
              <h2 class="panel-title">Votre&nbsp;état du profil d’EIC</h2>
              <div class="panel-body"><p>En traitement.</p></div>
            </section>
        """.trimIndent()
        assertEquals("En traitement.", EicStatusParser.parse(curly))

        val entity = """
            <section class="panel">
              <h2 class="panel-title">Votre &eacute;tat du profil d&#39;EIC</h2>
              <div class="panel-body"><p>D&eacute;cision finale.</p></div>
            </section>
        """.trimIndent()
        assertEquals("Décision finale.", EicStatusParser.parse(entity))
    }

    @Test
    fun handlesExtraClassesAndNestedDivsInsidePanelBody() {
        val html = """
            <section class="panel">
              <h2 class="panel-title">Votre état du profil d'EIC</h2>
              <div class="mt-2 panel-body extra"><div class="inner"><p>Statut&nbsp;mis &agrave; jour.</p></div></div>
              <div class="panel-body"><p>Ne pas lire ceci.</p></div>
            </section>
        """.trimIndent()

        assertEquals("Statut mis à jour.", EicStatusParser.parse(html))
    }

    @Test
    fun doesNotReadAnotherPanelBodyWhenEicPanelHasNoBody() {
        val html = """
            <section class="panel">
              <h2 class="panel-title">Votre état du profil d'EIC</h2>
            </section>
            <section class="panel">
              <h2 class="panel-title">Autre section</h2>
              <div class="panel-body"><p>Mauvais texte.</p></div>
            </section>
        """.trimIndent()

        assertNull(EicStatusParser.parse(html))
    }

    @Test
    fun ignoresCommentContainingSectionCloseBeforePanelBody() {
        val html = """
            <section class="panel">
              <div class="panel-heading">
                <h2 class="panel-title">Votre état du profil d'EIC</h2>
              </div>
              <!-- </section> -->
              <div class="panel-body"><p>Vous êtes un candidat.</p></div>
            </section>
        """.trimIndent()

        assertEquals("Vous êtes un candidat.", EicStatusParser.parse(html))
    }

    @Test
    fun ignoresScriptContainingDivCloseInsidePanelBody() {
        val html = """
            <section class="panel">
              <div class="panel-heading">
                <h2 class="panel-title">Votre état du profil d'EIC</h2>
              </div>
              <div class="panel-body"><p>Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande.</p><script>var x = "</div>";</script></div>
            </section>
        """.trimIndent()

        assertEquals(
            "Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande.",
            EicStatusParser.parse(html),
        )
    }

    @Test
    fun candidateTextIsNeverAnInvitation() {
        val frenchCandidate = "Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande."
        val englishCandidate = "You are a candidate. You will receive a message if you are invited to apply."
        assertFalse(EicStatusParser.isInvitation(frenchCandidate))
        assertFalse(EicStatusParser.isInvitation(englishCandidate))
        assertFalse(EicStatusParser.isInvitation("Vous êtes un candidat."))
        assertFalse(EicStatusParser.isInvitation("En traitement"))
        assertFalse(EicStatusParser.isInvitation(""))
    }

    @Test
    fun nonCandidateInvitationWordingIsDetected() {
        assertTrue(EicStatusParser.isInvitation("Vous avez reçu une invitation à présenter une demande."))
        assertTrue(EicStatusParser.isInvitation("Vous êtes invité à présenter une demande."))
        assertTrue(EicStatusParser.isInvitation("Vous êtes invitée à présenter une demande."))
        assertTrue(EicStatusParser.isInvitation("You have been invited to apply."))
        assertTrue(EicStatusParser.isInvitation("Invitation to apply for permanent residence"))
        assertTrue(
            EicStatusParser.isInvitation(
                "Vous avez re&ccedil;u une invitation&nbsp;&agrave; pr&eacute;senter une demande.",
            ),
        )
    }
}
