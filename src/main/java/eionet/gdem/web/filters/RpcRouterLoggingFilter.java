package eionet.gdem.web.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * Logs every incoming XML-RPC request to the RpcRouter endpoint (caller address, forwarded
 * address, user agent, HTTP method and URI) and then passes the request on unchanged.
 */
public class RpcRouterLoggingFilter implements Filter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RpcRouterLoggingFilter.class);

    @Override
    public void init(FilterConfig filterConfig) {
        // no-op
    }

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        if (request instanceof HttpServletRequest httpRequest) {
            String method = httpRequest.getMethod();
            String remoteAddr = httpRequest.getRemoteAddr();
            String xForwardedFor = httpRequest.getHeader("X-Forwarded-For");
            String userAgent = httpRequest.getHeader("User-Agent");
            String requestURI = httpRequest.getRequestURI();

            LOGGER.info("XML-RPC call: method={}, remoteAddr={}, X-Forwarded-For={}, userAgent={}, requestURI={}",
                    method,
                    remoteAddr,
                    xForwardedFor,
                    userAgent,
                    requestURI);
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // no-op
    }
}
