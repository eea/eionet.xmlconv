package eionet.gdem.http;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Guards the XML-RPC side of the URL whitelist (ATO3-6086). XML-RPC callers cannot log in, so every method in
 * GDEMServices.xml that takes a URL must be served by an XmlRpc* provider that declares that method itself.
 * A method it only inherits from the regular service would skip the whitelist check.
 */
public class XmlRpcServicesWhitelistTest {

    /** Parameter names in GDEMServices.xml that carry URLs xmlconv will fetch. */
    private static final Set<String> URL_PARAMETERS = Set.of("url", "files");

    private static final Map<String, Class<?>> XML_RPC_TYPES = Map.of(
            "STRING", String.class,
            "STRUCT", Hashtable.class,
            "ARRAY", Vector.class,
            "BASE64", byte[].class);

    @Test
    public void everyXmlRpcMethodThatTakesAUrlIsCheckedByItsProvider() throws Exception {
        List<String> problems = new ArrayList<>();
        int urlMethods = 0;

        NodeList services = parseServiceDefinitions().getElementsByTagName("Service");
        for (int i = 0; i < services.getLength(); i++) {
            Element service = (Element) services.item(i);
            Class<?> provider = Class.forName(service.getAttribute("Provider"), false, getClass().getClassLoader());

            NodeList methods = service.getElementsByTagName("Method");
            for (int j = 0; j < methods.getLength(); j++) {
                Element method = (Element) methods.item(j);
                NodeList parameters = method.getElementsByTagName("Parameter");
                Class<?>[] types = new Class<?>[parameters.getLength()];
                boolean takesUrl = false;
                for (int k = 0; k < parameters.getLength(); k++) {
                    Element parameter = (Element) parameters.item(k);
                    takesUrl |= URL_PARAMETERS.contains(parameter.getAttribute("Name"));
                    types[k] = XML_RPC_TYPES.get(parameter.getAttribute("Type"));
                    assertNotNull("Unknown XML-RPC type " + parameter.getAttribute("Type"), types[k]);
                }
                if (!takesUrl) {
                    continue;
                }
                urlMethods++;

                String name = service.getAttribute("Name") + "." + method.getAttribute("Name");
                if (!provider.getSimpleName().startsWith("XmlRpc")) {
                    problems.add(name + " is served by " + provider.getName() + ", not an XmlRpc* provider");
                    continue;
                }
                try {
                    provider.getDeclaredMethod(method.getAttribute("Name"), types);
                } catch (NoSuchMethodException e) {
                    problems.add(name + " is not declared by " + provider.getSimpleName());
                }
            }
        }

        assertTrue("Expected GDEMServices.xml to have XML-RPC methods that take a URL", urlMethods > 0);
        assertEquals(Collections.emptyList(), problems);
    }

    private Document parseServiceDefinitions() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        try (InputStream in = getClass().getResourceAsStream("/GDEMServices.xml")) {
            assertNotNull("GDEMServices.xml not found on the classpath", in);
            return factory.newDocumentBuilder().parse(in);
        }
    }
}
