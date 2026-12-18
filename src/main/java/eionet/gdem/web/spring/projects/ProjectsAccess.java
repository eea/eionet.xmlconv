package eionet.gdem.web.spring.projects;

import eionet.acl.SignOnException;
import eionet.gdem.Constants;
import eionet.gdem.services.MessageService;
import eionet.gdem.utils.SecurityUtil;
import org.springframework.security.access.AccessDeniedException;

import javax.servlet.http.HttpSession;

final class ProjectsAccess {

    private ProjectsAccess() {
    }

    static void checkAdmin(HttpSession httpSession, MessageService messageService) throws SignOnException {
        String user = (String) httpSession.getAttribute("user");
        if (user == null || !SecurityUtil.hasPerm(user, "/" + Constants.ACL_ADMIN_PATH, "u")) {
            throw new AccessDeniedException(messageService.getMessage("label.authorization.projects"));
        }
    }
}
