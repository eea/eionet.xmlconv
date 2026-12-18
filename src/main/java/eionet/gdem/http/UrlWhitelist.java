package eionet.gdem.http;

import eionet.gdem.Properties;
import eionet.gdem.utils.SecurityUtil;
import lombok.extern.slf4j.Slf4j;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Limits the URLs that callers who are not logged in can make xmlconv fetch (ATO3-6086).
 *
 * <p>The whitelist is a comma-separated list of domains, set with the {@code url.whitelist} property or the
 * {@value #ENV_VARIABLE} environment variable. An entry such as {@code .europa.eu} (the leading dot is optional)
 * matches {@code europa.eu} and all of its subdomains. An empty list turns the check off.</p>
 *
 * <p>Only the URL the caller gives is checked, not URLs fetched while processing it (schemas, XSLT
 * {@code document()}, XQuery {@code doc()} and so on). Redirects are followed and every hop is checked.</p>
 */
@Slf4j
public final class UrlWhitelist {

    /** Environment variable that, when set, overrides the {@code url.whitelist} property. */
    public static final String ENV_VARIABLE = "XMLCONV_URL_WHITELIST";

    static final int MAX_REDIRECTS = 10;
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    /** Returns the {@code Location} a URL redirects to, or null when it does not redirect. */
    interface RedirectResolver {
        String getRedirectLocation(String url) throws IOException;
    }

    private final List<String> domains;
    private final RedirectResolver redirectResolver;

    public UrlWhitelist(String commaSeparatedDomains) {
        this(commaSeparatedDomains, UrlWhitelist::fetchRedirectLocation);
    }

    UrlWhitelist(String commaSeparatedDomains, RedirectResolver redirectResolver) {
        this.domains = parseDomains(commaSeparatedDomains);
        this.redirectResolver = redirectResolver;
    }

    /**
     * @return the whitelist configured for this installation
     */
    public static UrlWhitelist fromConfig() {
        return new UrlWhitelist(Properties.urlWhitelist);
    }

    /**
     * Checks the URLs against the configured whitelist, unless the request comes from a logged-in user
     * (a web session or a verified JWT). Blank URLs are ignored.
     *
     * @param request the current request
     * @param urls the URLs the caller asked xmlconv to fetch
     * @throws UrlNotAllowedException if a URL, or a URL it redirects to, is not allowed
     */
    public static void checkUnlessAuthenticated(HttpServletRequest request, String... urls) throws UrlNotAllowedException {
        if (SecurityUtil.isAuthenticated(request)) {
            return;
        }
        fromConfig().check(urls);
    }

    /**
     * Checks the URLs against the configured whitelist, for callers that cannot log in (XML-RPC).
     * Blank URLs are ignored.
     *
     * @param urls the URLs the caller asked xmlconv to fetch
     * @throws UrlNotAllowedException if a URL, or a URL it redirects to, is not allowed
     */
    public static void checkAnonymous(String... urls) throws UrlNotAllowedException {
        fromConfig().check(urls);
    }

    /**
     * @return false when the whitelist is empty, which turns the check off
     */
    public boolean isEnabled() {
        return !domains.isEmpty();
    }

    /**
     * Checks each URL and every URL it redirects to. Blank URLs are ignored.
     *
     * @param urls the URLs to check
     * @throws UrlNotAllowedException if a URL, or a URL it redirects to, is not allowed
     */
    public void check(String... urls) throws UrlNotAllowedException {
        if (!isEnabled() || urls == null) {
            return;
        }
        for (String url : urls) {
            if (url != null && !url.trim().isEmpty()) {
                checkUrl(url.trim());
            }
        }
    }

    /**
     * @param url the URL to check
     * @return true if the URL is http or https and its host is on the whitelist. Redirects are not followed.
     */
    public boolean isAllowed(String url) {
        if (!isEnabled()) {
            return true;
        }
        try {
            URI uri = parse(url);
            return isHttp(uri) && isAllowedHost(uri.getHost());
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private void checkUrl(String url) throws UrlNotAllowedException {
        URI current;
        try {
            current = parse(url);
        } catch (URISyntaxException e) {
            throw UrlNotAllowedException.invalidUrl(url);
        }
        checkHost(current, url, false);

        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            String location;
            try {
                location = redirectResolver.getRedirectLocation(current.toString());
            } catch (IOException | RuntimeException e) {
                log.warn("Could not check where {} redirects to: {}", current, e);
                throw UrlNotAllowedException.redirectCheckFailed(url);
            }
            if (location == null) {
                return;
            }
            try {
                current = current.resolve(parse(location));
            } catch (URISyntaxException | IllegalArgumentException e) {
                throw UrlNotAllowedException.invalidUrl(location);
            }
            checkHost(current, url, true);
        }
        throw UrlNotAllowedException.tooManyRedirects(url);
    }

    private void checkHost(URI uri, String originalUrl, boolean isRedirect) throws UrlNotAllowedException {
        if (!isHttp(uri)) {
            throw UrlNotAllowedException.schemeNotAllowed();
        }
        if (!isAllowedHost(uri.getHost())) {
            String host = uri.getHost() == null ? uri.toString() : uri.getHost();
            throw isRedirect
                    ? UrlNotAllowedException.redirectNotAllowed(originalUrl, host, allowedDomainsText())
                    : UrlNotAllowedException.hostNotAllowed(host, allowedDomainsText());
        }
    }

    private boolean isAllowedHost(String host) {
        if (host == null) {
            return false;
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        for (String domain : domains) {
            if (normalized.equals(domain) || normalized.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    private String allowedDomainsText() {
        List<String> shown = new ArrayList<>();
        for (String domain : domains) {
            shown.add("." + domain);
        }
        return String.join(", ", shown);
    }

    private static boolean isHttp(URI uri) {
        String scheme = uri.getScheme();
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    /** Parses a URL the same way {@link CustomURI} does, so the host we check is the host that gets fetched. */
    private static URI parse(String url) throws URISyntaxException {
        return new URI(url.trim().replace(" ", "%20"));
    }

    private static List<String> parseDomains(String commaSeparatedDomains) {
        if (commaSeparatedDomains == null) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String entry : commaSeparatedDomains.split(",")) {
            String domain = entry.trim().toLowerCase(Locale.ROOT);
            while (domain.startsWith(".")) {
                domain = domain.substring(1);
            }
            if (domain.endsWith(".")) {
                domain = domain.substring(0, domain.length() - 1);
            }
            if (!domain.isEmpty()) {
                result.add(domain);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Asks the server where the URL redirects to, without following the redirect and without sending credentials.
     * Uses HEAD, and falls back to GET when the server does not support HEAD. The response body is not read.
     */
    static String fetchRedirectLocation(String url) throws IOException {
        HttpURLConnection head = openWithoutRedirects(url, "HEAD");
        try {
            int status = head.getResponseCode();
            if (status != HttpURLConnection.HTTP_BAD_METHOD && status != HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                return redirectLocation(head, status);
            }
        } finally {
            head.disconnect();
        }
        HttpURLConnection get = openWithoutRedirects(url, "GET");
        try {
            return redirectLocation(get, get.getResponseCode());
        } finally {
            get.disconnect();
        }
    }

    private static HttpURLConnection openWithoutRedirects(String url, String method) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        return connection;
    }

    private static String redirectLocation(HttpURLConnection connection, int status) {
        return switch (status) {
            case HttpURLConnection.HTTP_MOVED_PERM, HttpURLConnection.HTTP_MOVED_TEMP, HttpURLConnection.HTTP_SEE_OTHER,
                 307, 308 -> connection.getHeaderField("Location");
            default -> null;
        };
    }
}
