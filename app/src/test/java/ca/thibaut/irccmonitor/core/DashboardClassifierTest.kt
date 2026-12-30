package ca.thibaut.irccmonitor.core

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardClassifierTest {

    private val dashboardHtml = """
        <section class="panel panel-default dashboard-panel">
        <div class="panel-heading">
        <h2 class="panel-title display-inline-block">Votre état du profil d'EIC</h2>
        </div>
        <div class="panel-body"><p>Vous êtes un candidat.</p></div>
        </section>
    """.trimIndent()

    @Test
    fun parsesCharsetFromContentType() {
        assertEquals(
            StandardCharsets.ISO_8859_1,
            DashboardClassifier.charsetFor("text/html;charset=ISO-8859-1"),
        )
        assertEquals(
            StandardCharsets.ISO_8859_1,
            DashboardClassifier.charsetFor("text/html; charset=\"iso-8859-1\""),
        )
        assertEquals(
            StandardCharsets.ISO_8859_1,
            DashboardClassifier.charsetFor("text/html; CHARSET='ISO-8859-1'; boundary=x"),
        )
        assertEquals(
            StandardCharsets.UTF_8,
            DashboardClassifier.charsetFor("text/html"),
        )
        assertEquals(
            StandardCharsets.UTF_8,
            DashboardClassifier.charsetFor("text/html; charset=not-a-real-charset"),
        )
        assertEquals(StandardCharsets.UTF_8, DashboardClassifier.charsetFor(null))
    }

    @Test
    fun decodesIso88591BodyInsteadOfUtf8() {
        val text = "Vous êtes un candidat. Décision finale."
        val bytes = text.toByteArray(Charset.forName("ISO-8859-1"))

        assertEquals(
            text,
            DashboardClassifier.decodeBody(bytes, "text/html;charset=ISO-8859-1"),
        )
        assertFalse(
            DashboardClassifier.decodeBody(bytes, "text/html;charset=ISO-8859-1")
                .contains('\uFFFD'),
        )
    }

    @Test
    fun decodesUtf8ByDefault() {
        val text = "Vous êtes un candidat."
        assertEquals(
            text,
            DashboardClassifier.decodeBody(text.toByteArray(StandardCharsets.UTF_8), "text/html"),
        )
    }

    @Test
    fun identifiesLoginRedirectLocations() {
        val loginLocations = listOf(
            "https://clegc-gckey.gc.ca/j/fra/GCKey/",
            "https://sub.fjgc-gccf.gc.ca/affaires",
            "https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html",
            "https://ircc.canada.ca/francais/",
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/login",
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/signin",
            "https://example.invalid/SSO/start",
            "https://example.invalid/SAML2/redirect",
            "https://example.invalid/path/gckey",
            "https://example.invalid/path/gccf",
            "https://example.invalid/path/session",
            "/mycic/login",
            "/mycic/sessionAlive",
        )
        for (location in loginLocations) {
            assertTrue("expected login redirect: $location", DashboardClassifier.isLoginRedirect(location))
        }
    }

    @Test
    fun doesNotTreatNormalIrccLocationsAsLoginRedirects() {
        val nonLoginLocations = listOf(
            null,
            "",
            "   ",
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/start",
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard",
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/documents",
            "/mycic/dashboard",
            "not a url at all",
        )
        for (location in nonLoginLocations) {
            assertFalse("unexpected login redirect: $location", DashboardClassifier.isLoginRedirect(location))
        }
    }

    @Test
    fun detectsLoginHtmlButNotDashboardHtml() {
        val loginPages = listOf(
            "<html><body><form><input type=\"password\" name=\"password\"></form></body></html>",
            "<html><body><input name=password type=text></body></html>",
            "<html><head><title>GCKey - CléGC</title></head><body><p>Sign in</p></body></html>",
            "<html><body><form id=\"gckey_login\" action=\"/login\"><input type=\"text\" name=\"token1\"></form></body></html>",
            "<html><body><p>Votre session a expiré. Veuillez vous reconnecter.</p></body></html>",
            "<html><body><p>Your session has expired. Please sign in again.</p></body></html>",
        )
        for (html in loginPages) {
            assertTrue("expected login HTML: $html", DashboardClassifier.isLoginHtml(html))
        }
        assertFalse(DashboardClassifier.isLoginHtml(dashboardHtml))
        assertFalse(DashboardClassifier.isLoginHtml(""))
    }

    @Test
    fun dashboardWithoutEicBlockAndGckeyPasswordFooterIsNotLoginHtml() {
        val html = """
            <html>
            <head><title>Mon compte IRCC</title></head>
            <body>
            <main><p>Contenu du compte sans le bloc EIC.</p></main>
            <footer>
              <p>Connexion sécurisée avec GCKey ou CléGC. Mot de passe oublié ?</p>
              <a href="https://clegc-gckey.gc.ca">GCKey</a>
            </footer>
            </body>
            </html>
        """.trimIndent()

        assertFalse(DashboardClassifier.isLoginHtml(html))
    }

    @Test
    fun detectsGckeyLoginFormWithPasswordTokenField() {
        val html = """
            <html>
            <body>
            <form action="https://clegc-gckey.gc.ca/j/eng/GCKey/gckey_login" method="post">
              <input type="text" name="token1" />
              <input type="password" name="token2" />
            </form>
            </body>
            </html>
        """.trimIndent()

        assertTrue(DashboardClassifier.isLoginHtml(html))
    }

    @Test
    fun detectsSessionExpiredWording() {
        assertTrue(
            DashboardClassifier.isLoginHtml(
                "<html><body><p>Session expirée</p></body></html>",
            ),
        )
        assertTrue(
            DashboardClassifier.isLoginHtml(
                "<html><body><p>Votre session est expirée, veuillez vous connecter.</p></body></html>",
            ),
        )
    }

    @Test
    fun classifiesExpiredHttpStatus() {
        assertTrue(DashboardClassifier.isExpiredHttp(401, null))
        assertTrue(
            DashboardClassifier.isExpiredHttp(
                302,
                "https://clegc-gckey.gc.ca/j/fra/GCKey/",
            ),
        )
        assertTrue(
            DashboardClassifier.isExpiredHttp(
                303,
                "https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html",
            ),
        )
        assertFalse(
            DashboardClassifier.isExpiredHttp(
                302,
                "https://onlineservices-servicesenligne.cic.gc.ca/mycic/start",
            ),
        )
        assertFalse(DashboardClassifier.isExpiredHttp(200, null))
        assertFalse(DashboardClassifier.isExpiredHttp(403, null))
        assertFalse(DashboardClassifier.isExpiredHttp(500, null))
    }
}
