package eionet.gdem.web.spring.projects;

/**
 * Thrown when a script, schema or transformation is asked for under a project it does not belong to, or does not exist.
 * Both cases look the same to the caller (404), so the address cannot be used to find out which ids exist in other projects.
 */
public class ResourceNotInProjectException extends RuntimeException {

    public ResourceNotInProjectException() {
        super("Not found");
    }
}
