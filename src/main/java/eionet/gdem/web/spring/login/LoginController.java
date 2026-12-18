package eionet.gdem.web.spring.login;

import eionet.acl.AppUser;
import eionet.acl.SignOnException;
import eionet.gdem.Constants;
import eionet.gdem.XMLConvException;
import eionet.gdem.services.MessageService;
import eionet.gdem.utils.SecurityUtil;
import eionet.gdem.utils.Utils;
import eionet.gdem.web.spring.SpringMessages;
import eionet.gdem.web.spring.scripts.QAScriptListLoader;
import eionet.gdem.web.spring.stylesheet.StylesheetListLoader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 *
 */
@Slf4j
@Controller
@RequestMapping("/login")
public class LoginController {

    public static final String AFTER_LOGIN_ATTR_NAME = "afterLogin";
    /** Tiles definition of the local login page (WEB-INF/view/old/Login.jsp). */
    private static final String LOCAL_LOGIN_VIEW = "/Login";
    private static final String REDIRECT_TO_LOCAL_LOGIN = "redirect:/login/local";
    private MessageService messageService;

    public LoginController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public String getForm(Model model, HttpSession session) {

        return "";
    }

    @GetMapping("/afterLogin")
    public String afterLogin(Model model, HttpServletRequest httpServletRequest) {
        AppUser aclUser = SecurityUtil.getUser(httpServletRequest, Constants.USER_ATT);

        // remove session data, that contains permission related attributes
        QAScriptListLoader.loadPermissions(httpServletRequest);
        StylesheetListLoader.loadPermissions(httpServletRequest);

        String afterLogin = (String) httpServletRequest.getSession().getAttribute(AFTER_LOGIN_ATTR_NAME);

        if (afterLogin != null && !afterLogin.toLowerCase().contains("/tiles/layout.jsp") && !afterLogin.contains("/error") && !afterLogin.contains("/getJobDetails")) {
            return "redirect:" + afterLogin;
        }

        return "redirect:/";
    }

    @GetMapping("/logout")
    public String logout(Model model, HttpServletRequest httpServletRequest) throws XMLConvException {
        /*httpServletRequest.setCharacterEncoding("UTF-8");*/
        AppUser user = SecurityUtil.getUser(httpServletRequest, Constants.USER_ATT);
        QAScriptListLoader.clearPermissions(httpServletRequest);
        httpServletRequest.getSession().invalidate();

        String logoutURL = SecurityUtil.getLogoutURL(httpServletRequest);
        if (logoutURL != null) {
            return "redirect:" + logoutURL;
        }
        return "redirect:/";
    }

    @GetMapping("/local")
    public String local(Model model) {
        model.addAttribute("form", new LoginForm());
        return LOCAL_LOGIN_VIEW;
    }

    @PostMapping("/local")
    public String localSubmit(@ModelAttribute("form") LoginForm form, RedirectAttributes redirectAttributes, HttpSession httpSession) {

        SpringMessages errors = new SpringMessages();

        String username = form.getUsername();
        String password = form.getPassword();

        if (Utils.isNullStr(username) || Utils.isNullStr(password)) {
            return REDIRECT_TO_LOCAL_LOGIN;
        }

        try {
            AppUser aclUser = new AppUser();
            aclUser.authenticate(username, password);

            httpSession.setAttribute(Constants.USER_ATT, aclUser);
            httpSession.setAttribute(Constants.TICKET_ATT, Utils.getEncodedAuthentication(username, password));
            httpSession.setAttribute("user", username);
            log.debug("Success login");
            return "redirect:/";
        } catch (SignOnException | IOException e) {
            log.error("Cannot login", e);
            errors.add(messageService.getMessage("label.login.error.invalid"));
        }

        // Back to the login form, which shows the error
        redirectAttributes.addFlashAttribute(SpringMessages.ERROR_MESSAGES, errors);
        return REDIRECT_TO_LOCAL_LOGIN;
    }

}
