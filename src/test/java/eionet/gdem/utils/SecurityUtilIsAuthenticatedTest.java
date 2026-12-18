package eionet.gdem.utils;

import org.junit.After;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link SecurityUtil#isAuthenticated}, which decides who skips the URL whitelist (ATO3-6086).
 * Kept apart from SecurityUtilTest because it needs no Spring context.
 */
public class SecurityUtilIsAuthenticatedTest {

    @After
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void anonymousRequestIsNotAuthenticated() {
        assertFalse(SecurityUtil.isAuthenticated(new MockHttpServletRequest()));
    }

    @Test
    public void sessionWithoutUserIsNotAuthenticated() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new MockHttpSession());
        assertFalse(SecurityUtil.isAuthenticated(request));
    }

    @Test
    public void loggedInSessionUserIsAuthenticated() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("user", "someuser");
        request.setSession(session);
        assertTrue(SecurityUtil.isAuthenticated(request));
    }

    @Test
    public void verifiedJwtUserIsAuthenticated() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("apiuser", null, AuthorityUtils.createAuthorityList("ROLE_USER")));
        assertTrue(SecurityUtil.isAuthenticated(new MockHttpServletRequest()));
    }

    @Test
    public void springAnonymousTokenIsNotAuthenticated() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertFalse(SecurityUtil.isAuthenticated(new MockHttpServletRequest()));
    }

    @Test
    public void unverifiedTokenIsNotAuthenticated() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("apiuser", null));
        assertFalse(SecurityUtil.isAuthenticated(new MockHttpServletRequest()));
    }
}
