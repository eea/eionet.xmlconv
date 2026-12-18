/*
 * The contents of this file are subject to the Mozilla Public
 * License Version 1.1 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of
 * the License at http://www.mozilla.org/MPL/
 *
 * Software distributed under the License is distributed on an "AS
 * IS" basis, WITHOUT WARRANTY OF ANY KIND, either express or
 * implied. See the License for the specific language governing
 * rights and limitations under the License.
 *
 * The Original Code is XMLCONV - Conversion and QA Service
 *
 * The Initial Owner of the Original Code is European Environment
 * Agency. Portions created by TripleDev or Zero Technologies are Copyright
 * (C) European Environment Agency.  All Rights Reserved.
 *
 * Contributor(s):
 *        Enriko Käsper
 */

package eionet.gdem.qa.functions;

import com.sun.net.httpserver.HttpServer;
import eionet.gdem.http.UrlWhitelist;
import eionet.gdem.test.ApplicationTestContext;
import eionet.gdem.utils.json.Json;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.Assert.*;

/**
 * Test Json to XML conversion methods.
 * 
 * @author Enriko Käsper
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = { ApplicationTestContext.class })
public class JsonTest {

    private HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();

    @After
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void redirectToAnAllowedHostIsFollowed() throws IOException {
        String base = startServer();
        String xml = Json.jsonRequest2xmlString(base + "/to-same-host", new UrlWhitelist("127.0.0.1"));
        assertTrue(xml, xml.contains("followed"));
    }

    @Test
    public void redirectToAHostThatIsNotAllowedIsRefused() throws IOException {
        String base = startServer();
        String xml = Json.jsonRequest2xmlString(base + "/to-other-host", new UrlWhitelist("127.0.0.1"));
        assertFalse(xml, xml.contains("followed"));
        assertTrue(xml, xml.contains("<code>500</code>"));
        assertEquals(List.of("127.0.0.1 /to-other-host"), requests);
    }

    @Test
    public void redirectIsFollowedWithoutAWhitelist() throws IOException {
        String base = startServer();
        String xml = Json.jsonRequest2xmlString(base + "/to-other-host", null);
        assertTrue(xml, xml.contains("followed"));
    }

    private String startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(exchange.getRequestHeaders().getFirst("Host").replace(":" + port, "") + " " + path);
            if (path.equals("/data")) {
                byte[] body = "{\"result\":\"followed\"}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } else {
                String host = path.equals("/to-same-host") ? "127.0.0.1" : "localhost";
                exchange.getResponseHeaders().add("Location", "http://" + host + ":" + port + "/data");
                exchange.sendResponseHeaders(302, -1);
            }
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + port;
    }

    @Test
    public void testJsonString2xml() {
        String resultXmlSubstr = "<element>json</element><element>is</element><element>easy</element>";
        String xml = Json.jsonString2xml("['json','is','easy']");
        assertTrue(xml.contains(resultXmlSubstr));
    }

    @Test
    public void testJsonString2xmlInvalid() {
        String resultXmlSubstr = "<code>400</code>";
        String xml = Json.jsonString2xml("this is not a json string");
        assertNotNull(xml);
        assertTrue(xml.contains(resultXmlSubstr));
    }

    @Test
    public void testJson2xmlError() {
        String resultXmlSubstr = "<root><error><code>500</code><details/><message>Error Executing Task.</message></error></root>";
        String json = "{ \"error\" : {\"code\" : 500, \"message\" : \"Error Executing Task.\", \"details\" : [] }}";
        String xml = Json.jsonString2xml(json);
        assertNotNull(xml);
        assertTrue(xml.contains(resultXmlSubstr));
    }

    @Test
    public void testJson2xmlResult() {
        String resultXmlSubstr =
            "<results><element><dataType>GPString</dataType><paramName>outputPointXML</paramName><value>&lt;fields&gt;&lt;field id=\"FR_985461\" code=\"IT\" status=\"FR\" x=\"3811754.01892\" y=\"2884556.77332\"/&gt;&lt;/fields&gt;</value></element></results>";
        String json =
            "{ \"results\" : [ { \"paramName\" : \"outputPointXML\", \"dataType\" : \"GPString\", \"value\" : \"<fields><field id="
            + "\\\"FR_985461\\\" code=\\\"IT\\\" status=\\\"FR\\\" x=\\\"3811754.01892\\\" y=\\\"2884556.77332\\\"\\/><\\/fields>\" }], \"messages\" : [    ]}";
        String xml = Json.jsonString2xml(json);
        assertNotNull(xml);
        assertTrue(xml.contains(resultXmlSubstr));
    }

}
