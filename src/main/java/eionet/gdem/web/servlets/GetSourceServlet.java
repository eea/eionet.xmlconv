package eionet.gdem.web.servlets;

import eionet.gdem.Constants;
import eionet.gdem.http.HttpFileManager;
import eionet.gdem.http.UrlNotAllowedException;
import eionet.gdem.http.UrlWhitelist;
import lombok.extern.slf4j.Slf4j;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Fetches the file at {@code source_url} and returns it to the caller. QA scripts read source files that need
 * credentials through this servlet: Converters gives them {@code /s/getsource?ticket=...&source_url=...}
 * instead of the file's own URL.
 *
 * @author George Sofianos
 */
@Slf4j
@WebServlet("/s/getsource")
public class GetSourceServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String ticket = req.getParameter(Constants.TICKET_PARAM);
        String url = req.getParameter(Constants.SOURCE_URL_PARAM);
        try {
            // Callers who are not logged in, QA scripts included, may only fetch from whitelisted hosts (ATO3-6086).
            UrlWhitelist.checkUnlessAuthenticated(req, url);
        } catch (UrlNotAllowedException e) {
            resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
            // The message repeats parts of the caller's URL: plain text only, never sniffed as HTML.
            resp.setContentType("text/plain;charset=UTF-8");
            resp.setHeader("X-Content-Type-Options", "nosniff");
            resp.getWriter().write(e.getMessage());
            return;
        }
        HttpFileManager manager = null;
        try {
            manager = new HttpFileManager();
            manager.getHttpResponse(resp, ticket, url);

        } catch (Exception e) {
            String exception = e.getClass().getSimpleName();
            if ("ClientAbortException".equals(exception)) {
                // do nothing
            } else {
                log.error("Error: " , e);
            }
        } finally {
            manager.closeQuietly();
        }
    }
}
