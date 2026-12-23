package eionet.gdem.http;

import eionet.gdem.qa.xmlrpc.XQueryService;
import eionet.gdem.qa.xmlrpc.XmlRpcXQueryService;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Guards against exposing XQueryService.analyze over XML-RPC again. That method accepted XQuery script text from
 * anonymous callers and ran it on a worker, which allowed remote code execution. Scripts can still be submitted by
 * logged-in users through the web interface; they must never be accepted through /RpcRouter.
 */
public class XmlRpcAnalyzeNotExposedTest {

    private static final String FORBIDDEN_METHOD = "analyze";

    @Test
    public void analyzeIsNotDeclaredInServiceDefinitions() throws Exception {
        List<String> found = new ArrayList<>();
        NodeList methods = parseServiceDefinitions().getElementsByTagName("Method");
        for (int i = 0; i < methods.getLength(); i++) {
            Element method = (Element) methods.item(i);
            if (FORBIDDEN_METHOD.equals(method.getAttribute("Name"))) {
                found.add(((Element) method.getParentNode().getParentNode()).getAttribute("Name") + "." + FORBIDDEN_METHOD);
            }
        }
        assertEquals("GDEMServices.xml must not expose a script-accepting method", Collections.emptyList(), found);
    }

    @Test
    public void xmlRpcQueryServiceDoesNotDeclareAnalyze() {
        assertNoMethodNamedAnalyze(XmlRpcXQueryService.class);
    }

    @Test
    public void xmlRpcStaticQueryServiceDoesNotDeclareAnalyze() {
        assertNoMethodNamedAnalyze(XQueryService.class);
    }

    private void assertNoMethodNamedAnalyze(Class<?> type) {
        List<String> found = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            if (FORBIDDEN_METHOD.equals(method.getName())) {
                found.add(method.toString());
            }
        }
        assertTrue(type.getSimpleName() + " must not declare " + FORBIDDEN_METHOD + ": " + found, found.isEmpty());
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
