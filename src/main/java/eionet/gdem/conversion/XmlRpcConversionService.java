package eionet.gdem.conversion;

import eionet.gdem.XMLConvException;
import eionet.gdem.http.UrlWhitelist;

import java.util.Hashtable;

/**
 * ConversionService as exposed over XML-RPC ({@code /RpcRouter}, see GDEMServices.xml).
 * XML-RPC callers cannot log in, so every source URL they send is checked against the URL whitelist (ATO3-6086).
 * The web UI and the other APIs keep using {@link ConversionService} and do their own check.
 *
 * <p>Any XML-RPC method that takes a URL must be overridden here, or it is exposed without the check.
 * XmlRpcServicesWhitelistTest fails when one is missing.</p>
 */
public class XmlRpcConversionService extends ConversionService {

    @Override
    public Hashtable<String, Object> convert(String sourceURL, String convertId, String username, String password) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convert(sourceURL, convertId, username, password);
    }

    @Override
    public Hashtable<String, Object> convert(String sourceURL, String convertId) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convert(sourceURL, convertId);
    }

    @Override
    public Hashtable<String, Object> convertDD_XML(String sourceURL) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convertDD_XML(sourceURL);
    }

    @Override
    public Hashtable<String, Object> convertDD_XMLremoveEmptyElems(String sourceURL) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convertDD_XMLremoveEmptyElems(sourceURL);
    }

    @Override
    public Hashtable<String, Object> convertDD_XML_split(String sourceURL, String sheetParam) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convertDD_XML_split(sourceURL, sheetParam);
    }

    @Override
    public Hashtable<String, Object> convertDD_XML_split_removeEmptyElems(String sourceURL, String sheetParam) throws XMLConvException {
        UrlWhitelist.checkAnonymous(sourceURL);
        return super.convertDD_XML_split_removeEmptyElems(sourceURL, sheetParam);
    }
}
