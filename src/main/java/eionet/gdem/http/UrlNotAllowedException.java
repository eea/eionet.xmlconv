package eionet.gdem.http;

import eionet.gdem.XMLConvException;
import lombok.Getter;

/**
 * Thrown when a caller who is not logged in asks xmlconv to fetch a URL that is not on the URL whitelist.
 *
 * {@link #getMessage()} is meant for API and XML-RPC callers, who cannot log in.
 * {@link #getUiMessage()} adds a hint to log in, for the web UI.
 */
@Getter
public class UrlNotAllowedException extends XMLConvException {

    private static final String LOGIN_HINT = " Log in with your Eionet account to use any URL.";

    /**
     * -- GETTER --
     *
     * @return the message to show in the web UI, which tells the user they can log in to use any URL
     */
    private final String uiMessage;

    private UrlNotAllowedException(String message, String uiMessage) {
        super(message);
        this.uiMessage = uiMessage;
    }

    static UrlNotAllowedException hostNotAllowed(String host, String allowedDomains) {
        return new UrlNotAllowedException(
                "Files from " + host + " cannot be fetched. Allowed domains: " + allowedDomains + ".",
                "Files from " + host + " cannot be fetched without logging in. Allowed domains: " + allowedDomains + "."
                        + LOGIN_HINT);
    }

    static UrlNotAllowedException redirectNotAllowed(String url, String host, String allowedDomains) {
        UrlNotAllowedException cause = hostNotAllowed(host, allowedDomains);
        String prefix = url + " redirects to " + host + ". ";
        return new UrlNotAllowedException(prefix + cause.getMessage(), prefix + cause.getUiMessage());
    }

    static UrlNotAllowedException schemeNotAllowed() {
        return new UrlNotAllowedException(
                "Only http and https URLs can be fetched.",
                "Only http and https URLs can be fetched without logging in." + LOGIN_HINT);
    }

    static UrlNotAllowedException invalidUrl(String url) {
        String message = url + " is not a valid URL.";
        return new UrlNotAllowedException(message, message);
    }

    static UrlNotAllowedException redirectCheckFailed(String url) {
        String message = "Could not check where " + url + " redirects to, so it cannot be fetched.";
        return new UrlNotAllowedException(message, message + LOGIN_HINT);
    }

    static UrlNotAllowedException tooManyRedirects(String url) {
        String message = url + " redirects too many times.";
        return new UrlNotAllowedException(message, message);
    }

}
