package eionet.gdem.web.spring.projects;

import eionet.acl.SignOnException;
import eionet.gdem.Constants;
import eionet.gdem.data.projects.Project;
import eionet.gdem.data.schemata.Schema;
import eionet.gdem.services.MessageService;
import eionet.gdem.utils.SecurityUtil;
import org.springframework.security.access.AccessDeniedException;

import javax.persistence.NoResultException;
import javax.servlet.http.HttpSession;
import java.util.Collection;
import java.util.function.Function;
import java.util.function.Supplier;

final class ProjectsAccess {

    private ProjectsAccess() {
    }

    static void checkAdmin(HttpSession httpSession, MessageService messageService) throws SignOnException {
        String user = (String) httpSession.getAttribute("user");
        if (user == null || !SecurityUtil.hasPerm(user, "/" + Constants.ACL_ADMIN_PATH, "u")) {
            throw new AccessDeniedException(messageService.getMessage("label.authorization.projects"));
        }
    }

    /**
     * Loads a script, schema or transformation for the address /projects/{projectId}/.../{id}. The id alone identifies the item,
     * so without this check any item could be read or changed through any project id.
     *
     * @param projectId project id from the address
     * @param lookup    finds the item by the id from the address (may throw NoResultException when there is none)
     * @param projectOf gives the project the item belongs to
     * @return the item, only if it belongs to the project in the address
     * @throws ResourceNotInProjectException if the item does not exist or belongs to another project
     */
    static <T> T inProject(Integer projectId, Supplier<T> lookup, Function<T, Project> projectOf) {
        T item;
        try {
            item = lookup.get();
        } catch (NoResultException e) {
            throw new ResourceNotInProjectException();
        }
        if (item == null || projectId == null) {
            throw new ResourceNotInProjectException();
        }
        Project owner = projectOf.apply(item);
        if (owner == null || !projectId.equals(owner.getId())) {
            throw new ResourceNotInProjectException();
        }
        return item;
    }

    /**
     * A script may only be linked to schemata of its own project.
     *
     * @param projectId project id from the address
     * @param schemata  the schemata selected in the form (may be null or empty)
     * @throws ResourceNotInProjectException if any of them belongs to another project
     */
    static void requireSchemataOfProject(Integer projectId, Collection<Schema> schemata) {
        if (schemata == null) {
            return;
        }
        for (Schema schema : schemata) {
            if (schema == null || schema.getProject() == null || !projectId.equals(schema.getProject().getId())) {
                throw new ResourceNotInProjectException();
            }
        }
    }
}
