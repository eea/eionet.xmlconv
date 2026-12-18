package eionet.gdem.web.spring.remoteapi;

import eionet.gdem.http.UrlNotAllowedException;
import eionet.gdem.http.UrlWhitelist;
import eionet.gdem.Constants;
import eionet.gdem.SpringApplicationContext;
import eionet.gdem.XMLConvException;
import eionet.gdem.dcm.remote.HttpMethodResponseWrapper;
import eionet.gdem.services.MessageService;
import eionet.gdem.services.RunScriptAutomaticService;
import eionet.gdem.utils.Utils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URLEncodedUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 *
 *
 */
@Slf4j
@Controller
@RequestMapping("/runQAScript")
public class QAScriptsApiController {

    private MessageService messageService;
    /** Script ID parameter name */
    protected static final String SCRIPT_ID_PARAM_NAME = "script_id";
    /** URL parameter name */
    protected static final String URL_PARAM_NAME = "url";

    @Autowired
    public QAScriptsApiController(MessageService messageService) {
        this.messageService = messageService;
    }

    @RequestMapping
    public ResponseEntity action(HttpServletRequest request, HttpServletResponse response) throws ServletException, XMLConvException, URISyntaxException {
        String scriptId = null;
        String url = null;

        // create custom HttpServletResponseWrapper
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        // get request parameters
        Map params = request.getParameterMap();
        // parse request parameters
        if (params.containsKey(SCRIPT_ID_PARAM_NAME)) {
            scriptId = (String) ((Object[]) params.get(SCRIPT_ID_PARAM_NAME))[0];
        }
        if (Utils.isNullStr(scriptId)) {
            throw new XMLConvException(SCRIPT_ID_PARAM_NAME + " parameter is missing from request.");
        }
        if (params.containsKey(URL_PARAM_NAME)) {
            url = (String) ((Object[]) params.get(URL_PARAM_NAME))[0];
            if (StringUtils.contains(url, Constants.SOURCE_URL_PARAM)) {
                String sourceUrl = new URI(url).getQuery();
                List<NameValuePair> parameters = URLEncodedUtils.parse(sourceUrl, StandardCharsets.UTF_8);
                for (NameValuePair param : parameters) {
                    if (Constants.SOURCE_URL_PARAM.equals(param.getName())) {
                        url = param.getValue();
                    }
                }
            }
        }
        if (Utils.isNullStr(url)) {
            throw new XMLConvException(URL_PARAM_NAME + " parameter is missing from request.");
        }
        UrlWhitelist.checkUnlessAuthenticated(request, url);

        // execute conversion
        getRunScriptAutomaticServiceBean().runQAScript(url, scriptId,methodResponse,true);

        return new ResponseEntity(HttpStatus.OK);
    }

    /**
     * Returns ticket
     * @param req Request
     * @return Ticket
     */
    protected String getTicket(HttpServletRequest req) {
        String ticket = null;
        HttpSession httpSession = req.getSession(false);
        if (httpSession != null) {
            ticket = (String) httpSession.getAttribute(Constants.TICKET_ATT);
        }

        return ticket;
    }

    @ExceptionHandler
    public void handleExceptions(Exception ex, HttpServletRequest request, HttpServletResponse response) throws Exception {
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        Map params = request.getParameterMap();
        methodResponse.flushXMLError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage(), "/runQAScript", params);
    }

    private static RunScriptAutomaticService getRunScriptAutomaticServiceBean() {
        return (RunScriptAutomaticService) SpringApplicationContext.getBean("runScriptAutomaticService");
    }

    /**
     * The URL is not on the whitelist. Answers 403 in the same XML format as other errors.
     */
    @ExceptionHandler(UrlNotAllowedException.class)
    public void handleUrlNotAllowed(UrlNotAllowedException ex, HttpServletRequest request, HttpServletResponse response) throws Exception {
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        methodResponse.flushXMLError(HttpServletResponse.SC_FORBIDDEN, ex.getMessage(), "/runQAScript", request.getParameterMap());
    }
}
