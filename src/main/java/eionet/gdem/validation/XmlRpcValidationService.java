package eionet.gdem.validation;

import eionet.gdem.XMLConvException;
import eionet.gdem.http.UrlWhitelist;

/**
 * ValidationService as exposed over XML-RPC ({@code /RpcRouter}, see GDEMServices.xml).
 * XML-RPC callers cannot log in, so the XML and schema URLs they send are checked against the URL whitelist (ATO3-6086).
 * The web UI keeps using {@link JaxpValidationService} and does its own check.
 *
 * <p>Any XML-RPC method that takes a URL must be overridden here, or it is exposed without the check.
 * XmlRpcServicesWhitelistTest fails when one is missing.</p>
 */
public class XmlRpcValidationService extends JaxpValidationService {

    @Override
    public String validate(String xml) throws XMLConvException {
        UrlWhitelist.checkAnonymous(xml);
        return super.validate(xml);
    }

    @Override
    public String validateSchema(String xml, String schema) throws XMLConvException {
        UrlWhitelist.checkAnonymous(xml, schema);
        return super.validateSchema(xml, schema);
    }
}
