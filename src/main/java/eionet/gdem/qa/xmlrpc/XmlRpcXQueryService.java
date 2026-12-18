package eionet.gdem.qa.xmlrpc;

import eionet.gdem.XMLConvException;
import eionet.gdem.http.UrlWhitelist;

import java.util.Collection;
import java.util.Hashtable;
import java.util.Objects;
import java.util.Vector;

/**
 * XQueryService as exposed over XML-RPC ({@code /RpcRouter}, see GDEMServices.xml).
 * XML-RPC callers cannot log in, so every source URL they send is checked against the URL whitelist (ATO3-6086).
 *
 * <p>This delegates to {@link XQueryService} instead of extending it: XQueryService is a Spring bean whose
 * constructor sets the static services its static methods use, so a subclass constructor would overwrite them.</p>
 *
 * <p>Return types use wildcards because XQueryService returns raw collections whose element types it does not
 * declare. Any XML-RPC method that takes a URL must check it here; XmlRpcServicesWhitelistTest fails when one
 * is missing.</p>
 */
public class XmlRpcXQueryService {

    /**
     * Must stay public. The XML-RPC router creates the provider with {@code Class.newInstance()} before calling
     * a method, even a static one, and fails the call with a ServiceException when the constructor is not accessible.
     */
    @SuppressWarnings("java:S1118")
    public XmlRpcXQueryService() {
        // Nothing to set up: all methods are static.
    }

    public static Vector<?> listQueries(String schema) throws XMLConvException {
        return XQueryService.listQueries(schema);
    }

    public static Vector<?> listQAScripts(String schema) throws XMLConvException {
        return XQueryService.listQAScripts(schema);
    }

    /**
     * @param files XML-RPC struct mapping each schema to a list of file URLs
     */
    public static Vector<?> analyzeXMLFiles(Hashtable<?, ?> files) throws XMLConvException {
        if (files == null) {
            throw new XMLConvException("files parameter is missing from request.");
        }
        UrlWhitelist.checkAnonymous(fileUrls(files));
        return XQueryService.analyzeXMLFiles(files);
    }

    public static String analyze(String sourceURL, String xqScript, String scriptType) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return XQueryService.analyze(sourceURL, xqScript, scriptType);
    }

    public static Hashtable<?, ?> getResult(String jobId) throws XMLConvException {
        return XQueryService.getResult(jobId);
    }

    public static Vector<?> runQAScript(String sourceUrl, String scriptId) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceUrl);
        return XQueryService.runQAScript(sourceUrl, scriptId);
    }

    /** Flattens the schema-to-files struct into the file URLs. Values that are not lists are left to XQueryService. */
    private static String[] fileUrls(Hashtable<?, ?> files) {
        return files.values().stream()
                .filter(Collection.class::isInstance)
                .flatMap(fileList -> ((Collection<?>) fileList).stream())
                .map(file -> Objects.toString(file, null))
                .toArray(String[]::new);
    }
}
