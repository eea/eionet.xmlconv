package eionet.gdem.web.filters;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.FilterChain;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Tests for {@link RpcRouterLoggingFilter}.
 */
public class RpcRouterLoggingFilterTest {

    /** Appender that keeps the formatted messages of every event it receives. */
    private static class CapturingAppender extends AbstractAppender {
        private final List<String> messages = new ArrayList<>();

        CapturingAppender() {
            super("rpcRouterLoggingFilterTestAppender", null, null, true, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            messages.add(event.getMessage().getFormattedMessage());
        }
    }

    private RpcRouterLoggingFilter filter;
    private MockHttpServletResponse response;
    private CapturingAppender appender;
    private org.apache.logging.log4j.core.Logger filterLogger;

    @Before
    public void setUp() {
        filter = new RpcRouterLoggingFilter();
        response = new MockHttpServletResponse();

        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        filterLogger = context.getLogger(RpcRouterLoggingFilter.class.getName());
        appender = new CapturingAppender();
        appender.start();
        filterLogger.addAppender(appender);
    }

    @After
    public void tearDown() {
        filterLogger.removeAppender(appender);
        appender.stop();
    }

    @Test
    public void testLogsCallDetails() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/RpcRouter");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "192.168.1.5");
        request.addHeader("User-Agent", "Apache XML-RPC 3.1");

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(1, appender.messages.size());
        assertEquals("XML-RPC call: method=POST, remoteAddr=10.0.0.1, X-Forwarded-For=192.168.1.5, "
                + "userAgent=Apache XML-RPC 3.1, requestURI=/RpcRouter", appender.messages.get(0));
    }

    @Test
    public void testLogsNullForMissingHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/RpcRouter");
        request.setRemoteAddr("10.0.0.2");

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(1, appender.messages.size());
        assertEquals("XML-RPC call: method=POST, remoteAddr=10.0.0.2, X-Forwarded-For=null, "
                + "userAgent=null, requestURI=/RpcRouter", appender.messages.get(0));
    }

    @Test
    public void testDoesNotLogNonHttpRequest() throws Exception {
        filter.doFilter(mock(ServletRequest.class), mock(ServletResponse.class), mock(FilterChain.class));

        assertTrue("Nothing should be logged for a non-HTTP request", appender.messages.isEmpty());
    }

    @Test
    public void testPassesRequestOnWithAllHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/RpcRouter");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "192.168.1.5");
        request.addHeader("User-Agent", "Apache XML-RPC 3.1");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertSame("Request must be passed on unchanged", request, chain.getRequest());
        assertSame("Response must be passed on unchanged", response, chain.getResponse());
    }

    @Test
    public void testPassesRequestOnWhenHeadersAreMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/RpcRouter");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertSame(request, chain.getRequest());
        assertSame(response, chain.getResponse());
    }

    @Test
    public void testPassesOnNonHttpRequest() throws Exception {
        ServletRequest request = mock(ServletRequest.class);
        ServletResponse nonHttpResponse = mock(ServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, nonHttpResponse, chain);

        verify(chain).doFilter(request, nonHttpResponse);
        verifyNoMoreInteractions(chain);
    }

    @Test
    public void testInitAndDestroyDoNotFail() {
        filter.init(Mockito.mock(javax.servlet.FilterConfig.class));
        filter.destroy();
    }
}
