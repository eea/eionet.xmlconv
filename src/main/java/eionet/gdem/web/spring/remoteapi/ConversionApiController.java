package eionet.gdem.web.spring.remoteapi;

import eionet.gdem.http.UrlNotAllowedException;
import eionet.gdem.http.UrlWhitelist;
import eionet.gdem.Constants;
import eionet.gdem.XMLConvException;
import eionet.gdem.conversion.ConversionService;
import eionet.gdem.conversion.ConversionServiceIF;
import eionet.gdem.dcm.remote.HttpMethodResponseWrapper;
import eionet.gdem.services.MessageService;
import eionet.gdem.utils.Utils;
import lombok.extern.slf4j.Slf4j;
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
import java.util.Map;

/**
 *
 *
 */
@Slf4j
@Controller
@RequestMapping
public class ConversionApiController {

    private MessageService messageService;

    protected static final String CONVERT_ID_PARAM_NAME = "convert_id";
    protected static final String URL_PARAM_NAME = "url";

    @Autowired
    public ConversionApiController(MessageService messageService) {
        this.messageService = messageService;
    }

    @RequestMapping("/convert")
    public ResponseEntity action(HttpServletRequest request, HttpServletResponse response) throws ServletException, XMLConvException {
        String convertId = null;
        String url = null;

        // create custom HttpServletResponseWrapper
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        // get request parameters
        Map params = request.getParameterMap();
        // parse request parameters
        if (params.containsKey(CONVERT_ID_PARAM_NAME)) {
            convertId = (String) ((Object[]) params.get(CONVERT_ID_PARAM_NAME))[0];
        }
        if (Utils.isNullStr(convertId)) {
            throw new XMLConvException(CONVERT_ID_PARAM_NAME + " parameter is missing from request.");
        }
        if (params.containsKey(URL_PARAM_NAME)) {
            url = (String) ((Object[]) params.get(URL_PARAM_NAME))[0];
        }
        if (Utils.isNullStr(url)) {
            throw new XMLConvException(URL_PARAM_NAME + " parameter is missing from request.");
        }
        UrlWhitelist.checkUnlessAuthenticated(request, url);

        // call ConversionService
        ConversionServiceIF cs = new ConversionService();
        // set up the servlet outputstream form converter
        cs.setHttpResponse(methodResponse);
        cs.setTicket(getTicket(request));
        // execute conversion
        cs.convert(url, convertId);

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

    @ExceptionHandler({XMLConvException.class, ServletException.class})
    public void handleExceptions(Exception ex, HttpServletRequest request, HttpServletResponse response) throws Exception {
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        Map params = request.getParameterMap();

        methodResponse.flushXMLError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage(), "/convert", params);
        /*return new ResponseEntity(HttpStatus.INTERNAL_SERVER_ERROR);*/
    }

    /**
     * The URL is not on the whitelist. Answers 403 in the same XML format as other errors.
     */
    @ExceptionHandler(UrlNotAllowedException.class)
    public void handleUrlNotAllowed(UrlNotAllowedException ex, HttpServletRequest request, HttpServletResponse response) throws Exception {
        HttpMethodResponseWrapper methodResponse = new HttpMethodResponseWrapper(response);
        methodResponse.flushXMLError(HttpServletResponse.SC_FORBIDDEN, ex.getMessage(), "/convert", request.getParameterMap());
    }
}
