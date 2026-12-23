package eionet.gdem.security;

import eionet.gdem.security.service.impl.AuthTokenServiceImpl;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * Checks which REST API URLs the token filter protects: without an Authorization header they get 401 and the
 * request never reaches the controller. Other URLs pass through unchanged.
 */
public class AuthenticationTokenFilterTest {

    private AuthenticationTokenFilter filter;

    @Before
    public void setUp() {
        filter = new AuthenticationTokenFilter();
        ReflectionTestUtils.setField(filter, "tokenHeader", "Authorization");
        ReflectionTestUtils.setField(filter, "authenticationTokenSchema", "Bearer");
        // Only the header parsing runs in these tests: a missing header fails before any token is verified.
        ReflectionTestUtils.setField(filter, "authTokenService", new AuthTokenServiceImpl(null, null));
    }

    @Test
    public void rabbitMqCallWithoutTokenIsRejected() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = filter("POST", "/restapi/rabbitMqCall/test", chain);
        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());
        assertNull("request must not reach the controller", chain.getRequest());
    }

    @Test
    public void qaJobsWithoutTokenIsStillRejected() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = filter("GET", "/restapi/asynctasks/qajobs/1", chain);
        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());
        assertNull("request must not reach the controller", chain.getRequest());
    }

    @Test
    public void rabbitMqCallWithPercentEncodedPathIsRejected() throws Exception {
        // Spring MVC decodes the path before routing, so these all reach /rabbitMqCall/{message}.
        for (String uri : new String[] {"/restapi/%72abbitMqCall/test", "/restapi/rabbit%4DqCall/test", "/restapi/%72%61%62%62%69%74%4D%71%43%61%6C%6C/test"}) {
            MockFilterChain chain = new MockFilterChain();
            MockHttpServletResponse response = filter("POST", uri, chain);
            assertEquals(uri, HttpStatus.UNAUTHORIZED.value(), response.getStatus());
            assertNull(uri + " must not reach the controller", chain.getRequest());
        }
    }

    @Test
    public void qaJobsWithPercentEncodedPathIsRejected() throws Exception {
        for (String uri : new String[] {"/restapi/%61synctasks/qajobs/1", "/restapi/asynctasks/qa%6Aobs/1", "/restapi/%64ataflows/nature"}) {
            MockFilterChain chain = new MockFilterChain();
            MockHttpServletResponse response = filter("POST", uri, chain);
            assertEquals(uri, HttpStatus.UNAUTHORIZED.value(), response.getStatus());
            assertNull(uri + " must not reach the controller", chain.getRequest());
        }
    }

    @Test
    public void rabbitMqCallWithPathParametersIsRejected() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = filter("POST", "/restapi/rabbitMqCall;x=1/test", chain);
        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());
        assertNull("request must not reach the controller", chain.getRequest());
    }

    @Test
    public void encodedUrlsThatAreNotProtectedStillPassWithoutToken() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter("GET", "/restapi/%71ascripts", chain);
        assertNotNull("request must reach the controller", chain.getRequest());
    }

    @Test
    public void otherUrlsStillPassWithoutToken() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter("GET", "/restapi/qascripts", chain);
        assertNotNull("request must reach the controller", chain.getRequest());
    }

    private MockHttpServletResponse filter(String method, String uri, MockFilterChain chain) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }
}
