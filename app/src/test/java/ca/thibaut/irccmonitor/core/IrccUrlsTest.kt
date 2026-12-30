package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrccUrlsTest {

    @Test
    fun fixedEndpointsUseHttpsOnExpectedHosts() {
        assertEquals(
            "https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard",
            IrccUrls.DASHBOARD_URL,
        )
        assertEquals(
            "https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html",
            IrccUrls.ACCOUNT_START_URL,
        )
    }

    @Test
    fun recognisesDashboardUrlOnExpectedHttpsHostAndPath() {
        assertTrue(IrccUrls.isDashboardUrl(IrccUrls.DASHBOARD_URL))
        assertTrue(IrccUrls.isDashboardUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard?x=1"))
        assertTrue(IrccUrls.isDashboardUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard/"))
        assertFalse(IrccUrls.isDashboardUrl("http://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard"))
        assertFalse(IrccUrls.isDashboardUrl("https://evil.example/mycic/dashboard"))
        assertFalse(IrccUrls.isDashboardUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/start"))
        assertFalse(IrccUrls.isDashboardUrl("https://onlineservices-servicesenligne.cic.gc.ca/other"))
        assertFalse(IrccUrls.isDashboardUrl(null))
    }

    @Test
    fun recognisesPostLoginLandingUrls() {
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/start"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/start/"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/home"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/home/"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/"))
        assertTrue(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/start?lang=fr"))
    }

    @Test
    fun rejectsNonLandingUrlsForPostLoginHelper() {
        assertFalse(IrccUrls.isPostLoginLandingUrl(IrccUrls.DASHBOARD_URL))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard/"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/termsAndConditions"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/gccf"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/gccf/"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/saml"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/login"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/signin"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/error"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/expired"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/logout"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/exit"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/startle"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/homepage"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://evil.example/mycic/start"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("http://onlineservices-servicesenligne.cic.gc.ca/mycic/start"))
        assertFalse(IrccUrls.isPostLoginLandingUrl("https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard/../start"))
        assertFalse(IrccUrls.isPostLoginLandingUrl(null))
        assertFalse(IrccUrls.isPostLoginLandingUrl(""))
        assertFalse(IrccUrls.isPostLoginLandingUrl("   "))
    }

    @Test
    fun webViewOnlyAllowsHttpsAndAboutBlank() {
        assertTrue(IrccUrls.isAllowedWebViewUrl(IrccUrls.ACCOUNT_START_URL))
        assertTrue(IrccUrls.isAllowedWebViewUrl("https://clegc-gckey.gc.ca/j/fra/GCKey/"))
        assertTrue(IrccUrls.isAllowedWebViewUrl("https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html"))
        assertTrue(IrccUrls.isAllowedWebViewUrl("about:blank"))

        assertFalse(IrccUrls.isAllowedWebViewUrl("http://www.canada.ca/"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("javascript:alert(1)"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("file:///etc/passwd"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("content://example/x"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("intent://example"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("data:text/html,hi"))
        assertFalse(IrccUrls.isAllowedWebViewUrl("https://"))
        assertFalse(IrccUrls.isAllowedWebViewUrl(""))
        assertFalse(IrccUrls.isAllowedWebViewUrl(null))
    }
}
