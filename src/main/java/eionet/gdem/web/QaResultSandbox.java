package eionet.gdem.web;

import javax.servlet.http.HttpServletResponse;

/**
 * A QA result is built by a QA script from delivered data, so Converters does not control what is in it.
 * This class marks a response that carries a QA result: the browser still shows the page, but keeps it apart from
 * the Converters site.
 */
public final class QaResultSandbox {

    /**
     * The value has no "allow-same-origin", so the page gets an origin of its own. A script in it cannot read
     * Converters pages or act with the Converters session of the user who opened it.
     * Scripts, new windows and downloads stay allowed, so that a result page works as before.
     */
    static final String POLICY = "sandbox allow-scripts allow-popups allow-popups-to-escape-sandbox allow-downloads";

    private QaResultSandbox() {
    }

    /**
     * Adds the header to the response. Call it before the result is written.
     *
     * @param response the response that carries the QA result
     */
    public static void apply(HttpServletResponse response) {
        response.setHeader("Content-Security-Policy", POLICY);
    }
}
