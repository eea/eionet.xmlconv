package eionet.gdem.http;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Tests for {@link UrlWhitelist} (ATO3-6086). Redirects are simulated, so no network access is needed.
 */
public class UrlWhitelistTest {

    /** Simulated servers: URL to the Location it redirects to. URLs that are not in the map do not redirect. */
    private final Map<String, String> redirects = new HashMap<>();

    private UrlWhitelist whitelist(String domains) {
        return new UrlWhitelist(domains, redirects::get);
    }

    private UrlNotAllowedException rejected(UrlWhitelist whitelist, String... urls) {
        try {
            whitelist.check(urls);
        } catch (UrlNotAllowedException e) {
            return e;
        }
        fail("Expected " + String.join(", ", urls) + " to be rejected");
        return null;
    }

    @Test
    public void emptyListTurnsTheCheckOff() throws Exception {
        for (String domains : new String[] {null, "", " , "}) {
            UrlWhitelist whitelist = whitelist(domains);
            assertFalse(whitelist.isEnabled());
            whitelist.check("http://example.com/file.xml", "file:///etc/passwd");
            assertTrue(whitelist.isAllowed("ftp://example.com/"));
        }
    }

    @Test
    public void allowsTheDomainAndItsSubdomains() throws Exception {
        UrlWhitelist whitelist = whitelist(".europa.eu");
        whitelist.check(
                "https://europa.eu/file.xml",
                "https://cdr.eionet.europa.eu/gr/eu/envxyz/file.xml",
                "http://CDR.Eionet.Europa.EU/file.xml",
                "https://cdr.eionet.europa.eu./file.xml",
                "https://cdr.eionet.europa.eu:8443/file with space.xml");
    }

    @Test
    public void leadingDotIsOptionalAndSeveralDomainsAreAllowed() throws Exception {
        UrlWhitelist whitelist = whitelist(" europa.eu , .example.org ");
        whitelist.check("https://dd.eionet.europa.eu/schema.xsd", "https://example.org/a.xml", "https://www.example.org/a.xml");
        rejected(whitelist, "https://example.com/a.xml");
    }

    @Test
    public void rejectsHostsThatOnlyLookLikeAllowedOnes() {
        UrlWhitelist whitelist = whitelist(".europa.eu");
        String[] urls = {
                "https://evileuropa.eu/file.xml",
                "https://europa.eu.evil.com/file.xml",
                "https://europa.eu@evil.com/file.xml",
                "https://evil.com/europa.eu/file.xml",
                "https://evil.com/?host=.europa.eu",
                "https://evil.com#.europa.eu",
                "https://127.0.0.1/file.xml",
                "http://[::1]/file.xml",
                "http://localhost:8080/file.xml",
        };
        for (String url : urls) {
            assertFalse(url, whitelist.isAllowed(url));
            rejected(whitelist, url);
        }
    }

    @Test
    public void allowsOnlyHttpAndHttps() {
        UrlWhitelist whitelist = whitelist(".europa.eu");
        String[] urls = {
                "file:///etc/passwd",
                "/etc/passwd",
                "ftp://cdr.eionet.europa.eu/file.xml",
                "jar:https://cdr.eionet.europa.eu/a.zip!/file.xml",
                "cdr.eionet.europa.eu/file.xml",
        };
        for (String url : urls) {
            UrlNotAllowedException e = rejected(whitelist, url);
            Assert.assertNotNull(e);
            assertEquals("Only http and https URLs can be fetched.", e.getMessage());
        }
    }

    @Test
    public void rejectsInvalidUrls() {
        UrlNotAllowedException e = rejected(whitelist(".europa.eu"), "http://cdr.eionet.europa.eu/<script>");
        Assert.assertNotNull(e);
        assertThat(e.getMessage(), containsString("is not a valid URL"));
    }

    @Test
    public void ignoresBlankUrls() throws Exception {
        whitelist(".europa.eu").check(null, "", "  ", "https://cdr.eionet.europa.eu/file.xml");
    }

    @Test
    public void checksEveryUrl() {
        rejected(whitelist(".europa.eu"), "https://cdr.eionet.europa.eu/file.xml", "https://evil.com/schema.xsd");
    }

    @Test
    public void messagesMatchTheAgreedText() {
        UrlNotAllowedException e = rejected(whitelist(".europa.eu"), "https://example.com/file.xml");
        assertEquals("Files from example.com cannot be fetched. Allowed domains: .europa.eu.", e.getMessage());
        assertEquals("Files from example.com cannot be fetched without logging in. Allowed domains: .europa.eu."
                + " Log in with your Eionet account to use any URL.", e.getUiMessage());
    }

    @Test
    public void listsAllAllowedDomainsInTheMessage() {
        UrlNotAllowedException e = rejected(whitelist(".europa.eu,example.org"), "https://example.com/file.xml");
        Assert.assertNotNull(e);
        assertThat(e.getMessage(), containsString("Allowed domains: .europa.eu, .example.org."));
    }

    @Test
    public void followsRedirectsWithinAllowedDomains() throws Exception {
        redirects.put("http://cdr.eionet.europa.eu/file.xml", "https://cdr.eionet.europa.eu/file.xml");
        redirects.put("https://cdr.eionet.europa.eu/file.xml", "/files/file.xml");
        whitelist(".europa.eu").check("http://cdr.eionet.europa.eu/file.xml");
    }

    @Test
    public void rejectsARedirectToAHostThatIsNotAllowed() {
        redirects.put("https://cdr.eionet.europa.eu/file.xml", "https://cdr.eionet.europa.eu/moved.xml");
        redirects.put("https://cdr.eionet.europa.eu/moved.xml", "http://evil.com/file.xml");

        UrlNotAllowedException e = rejected(whitelist(".europa.eu"), "https://cdr.eionet.europa.eu/file.xml");
        Assert.assertNotNull(e);
        assertEquals("https://cdr.eionet.europa.eu/file.xml redirects to evil.com."
                + " Files from evil.com cannot be fetched. Allowed domains: .europa.eu.", e.getMessage());
        assertThat(e.getUiMessage(), containsString("Log in with your Eionet account to use any URL."));
    }

    @Test
    public void rejectsARedirectToAnotherScheme() {
        redirects.put("https://cdr.eionet.europa.eu/file.xml", "file:///etc/passwd");
        rejected(whitelist(".europa.eu"), "https://cdr.eionet.europa.eu/file.xml");
    }

    @Test
    public void rejectsRedirectLoops() {
        redirects.put("https://cdr.eionet.europa.eu/a", "https://cdr.eionet.europa.eu/b");
        redirects.put("https://cdr.eionet.europa.eu/b", "https://cdr.eionet.europa.eu/a");
        UrlNotAllowedException e = rejected(whitelist(".europa.eu"), "https://cdr.eionet.europa.eu/a");
        Assert.assertNotNull(e);
        assertThat(e.getMessage(), containsString("redirects too many times"));
    }

    @Test
    public void allowsUpToTheMaximumNumberOfRedirects() throws Exception {
        for (int i = 0; i < UrlWhitelist.MAX_REDIRECTS; i++) {
            redirects.put("https://cdr.eionet.europa.eu/" + i, "https://cdr.eionet.europa.eu/" + (i + 1));
        }
        whitelist(".europa.eu").check("https://cdr.eionet.europa.eu/0");
    }

    @Test
    public void rejectsTheUrlWhenTheRedirectCheckFails() {
        UrlWhitelist whitelist = new UrlWhitelist(".europa.eu", url -> {
            throw new IOException("Connection refused");
        });
        UrlNotAllowedException e = rejected(whitelist, "https://cdr.eionet.europa.eu/file.xml");
        Assert.assertNotNull(e);
        assertThat(e.getMessage(), containsString("Could not check where https://cdr.eionet.europa.eu/file.xml redirects to"));
        assertThat(e.getMessage(), not(containsString("Log in")));
    }

    @Test
    public void doesNotContactHostsThatAreNotAllowed() {
        UrlWhitelist whitelist = new UrlWhitelist(".europa.eu", url -> {
            throw new AssertionError("Should not request " + url);
        });
        rejected(whitelist, "https://evil.com/file.xml");
    }
}
