package eionet.gdem.validation;

import com.sun.net.httpserver.HttpServer;
import eionet.gdem.Properties;
import eionet.gdem.test.ApplicationTestContext;
import eionet.gdem.test.DbHelper;
import eionet.gdem.test.TestConstants;
import eionet.gdem.test.WebContextConfig;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * VG-016: callers who are not logged in must not be able to make xmlconv fetch private addresses.
 *
 * <p>The URL whitelist already checks the URLs typed in the form. These tests cover the URLs xmlconv finds
 * while validating: the schema an XML file points to, and the files a schema includes or imports.</p>
 *
 * <p>A local HTTP server plays both roles. It is reached as {@code localhost} (on the whitelist) and as
 * {@code 127.0.0.1} (not on the whitelist, same server). The test asserts on the paths the server saw, so a
 * request that reached the "private" host cannot go unnoticed.</p>
 */
@RunWith(SpringJUnit4ClassRunner.class)
@WebAppConfiguration
@ContextHierarchy({
        @ContextConfiguration(classes = ApplicationTestContext.class),
        @ContextConfiguration(classes = WebContextConfig.class)
})
public class ValidationNestedUrlWhitelistTest {

    private static final String XSD_NS = "http://www.w3.org/2001/XMLSchema";
    private static final String XSI_NS = "http://www.w3.org/2001/XMLSchema-instance";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DataSource dataSource;

    private MockMvc mockMvc;
    private HttpServer server;
    private final Queue<String> requestedPaths = new ConcurrentLinkedQueue<>();
    private final Map<String, String> documents = new ConcurrentHashMap<>();
    private String savedWhitelist;
    private int port;

    @Before
    public void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        DbHelper.setUpDatabase(dataSource, TestConstants.SEED_DATASET_UPLXML_XML);

        savedWhitelist = Properties.urlWhitelist;
        Properties.urlWhitelist = "localhost";

        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requestedPaths.add(path);
            String body = documents.get(path);
            byte[] bytes = (body == null ? "" : body).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/xml");
            exchange.sendResponseHeaders(body == null ? 404 : 200, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        port = server.getAddress().getPort();

        // a valid schema, and a document that is valid against it
        documents.put("/valid.xsd", schema("<xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/internal.xsd", schema("<xs:element name=\"secret\" type=\"xs:string\"/>"));
        documents.put("/part.xsd", schema("<xs:element name=\"part\" type=\"xs:string\"/>"));
    }

    @After
    public void tearDown() {
        Properties.urlWhitelist = savedWhitelist;
        if (server != null) {
            server.stop(0);
        }
    }

    // ---- URLs typed in the form: already refused (regression guard) ----

    @Test
    public void typedXmlUrlOnPrivateHostIsRefusedAndNeverFetched() throws Exception {
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        submitAnonymously(privateHost("/doc.xml"), "");

        assertNeverRequested("/doc.xml");
    }

    @Test
    public void typedSchemaUrlOnPrivateHostIsRefusedAndNeverFetched() throws Exception {
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        submitAnonymously(local("/doc.xml"), privateHost("/internal.xsd"));

        assertNeverRequested("/internal.xsd");
    }

    // ---- URLs found while validating: not checked today ----

    @Test
    public void schemaLocationInTheXmlPointingToPrivateHostIsNeverFetched() throws Exception {
        documents.put("/doc.xml", xmlPointingTo(privateHost("/internal.xsd")));

        submitAnonymously(local("/doc.xml"), "");

        assertNeverRequested("/internal.xsd");
    }

    @Test
    public void refusedNestedUrlIsShownAsForbiddenLikeATypedUrl() throws Exception {
        documents.put("/doc.xml", xmlPointingTo(privateHost("/internal.xsd")));

        mockMvc.perform(post("/validation").param("xmlUrl", local("/doc.xml")).param("schemaUrl", ""))
                .andExpect(status().isForbidden());
    }

    @Test
    public void schemaIncludingAFileOnAPrivateHostNeverFetchesIt() throws Exception {
        documents.put("/including.xsd", schema("<xs:include schemaLocation=\"" + privateHost("/internal.xsd") + "\"/>"
                + "<xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        submitAnonymously(local("/doc.xml"), local("/including.xsd"));

        assertNeverRequested("/internal.xsd");
    }

    @Test
    public void schemaImportingAFileOnAPrivateHostNeverFetchesIt() throws Exception {
        documents.put("/importing.xsd", schema("<xs:import namespace=\"urn:other\" schemaLocation=\""
                + privateHost("/internal.xsd") + "\"/><xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        submitAnonymously(local("/doc.xml"), local("/importing.xsd"));

        assertNeverRequested("/internal.xsd");
    }

    @Test
    public void xmlRpcValidationAlsoRefusesNestedPrivateUrls() throws Exception {
        documents.put("/including.xsd", schema("<xs:include schemaLocation=\"" + privateHost("/internal.xsd") + "\"/>"
                + "<xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        try {
            new XmlRpcValidationService().validateSchema(local("/doc.xml"), local("/including.xsd"));
        } catch (Exception expected) {
            // refusing is fine; what matters is what the server saw
        }

        assertNeverRequested("/internal.xsd");
    }

    // ---- things that must keep working ----

    @Test
    public void anonymousSchemaIncludingAWhitelistedFileStillWorks() throws Exception {
        documents.put("/including.xsd", schema("<xs:include schemaLocation=\"" + local("/part.xsd") + "\"/>"
                + "<xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        submitAnonymously(local("/doc.xml"), local("/including.xsd"));

        assertTrue("the whitelisted include should still be fetched", requestedPaths.contains("/part.xsd"));
    }

    @Test
    public void loggedInUserIsNotRestrictedByTheWhitelist() throws Exception {
        documents.put("/including.xsd", schema("<xs:include schemaLocation=\"" + privateHost("/internal.xsd") + "\"/>"
                + "<xs:element name=\"root\" type=\"xs:string\"/>"));
        documents.put("/doc.xml", xmlPointingTo(local("/valid.xsd")));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("user", "some-logged-in-user");
        try {
            mockMvc.perform(post("/validation").session(session)
                    .param("xmlUrl", local("/doc.xml"))
                    .param("schemaUrl", local("/including.xsd")));
        } catch (Exception ignored) {
            // the validation result does not matter here
        }

        assertTrue("a logged-in user keeps today's behaviour", requestedPaths.contains("/internal.xsd"));
    }

    // ---- helpers ----

    private void submitAnonymously(String xmlUrl, String schemaUrl) {
        try {
            mockMvc.perform(post("/validation").param("xmlUrl", xmlUrl).param("schemaUrl", schemaUrl));
        } catch (Exception expected) {
            // a refused request surfaces as an exception; what matters is what the server saw
        }
    }

    private void assertNeverRequested(String path) {
        assertFalse("xmlconv fetched " + path + " from the private host; requests seen: " + requestedPaths,
                requestedPaths.contains(path));
    }

    private String local(String path) {
        return "http://localhost:" + port + path;
    }

    private String privateHost(String path) {
        return "http://127.0.0.1:" + port + path;
    }

    private static String schema(String body) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<xs:schema xmlns:xs=\"" + XSD_NS + "\">" + body + "</xs:schema>";
    }

    private static String xmlPointingTo(String schemaUrl) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<root xmlns:xsi=\"" + XSI_NS
                + "\" xsi:noNamespaceSchemaLocation=\"" + schemaUrl + "\">text</root>";
    }
}
