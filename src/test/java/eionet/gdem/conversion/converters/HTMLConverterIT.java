package eionet.gdem.conversion.converters;

import eionet.gdem.test.ApplicationTestContext;
import eionet.gdem.test.TestConstants;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

/**
 * @author George Sofianos
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = { ApplicationTestContext.class })
public class HTMLConverterIT {

    private static final String TEXT_OF_ROOT_XSL = "<xsl:stylesheet version=\"2.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">"
            + "<xsl:output method=\"text\"/><xsl:template match=\"/\"><xsl:value-of select=\"/r\"/></xsl:template></xsl:stylesheet>";

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void conversionTest() throws Exception {
        InputStream xml = this.getClass().getClassLoader().getResourceAsStream(TestConstants.SEED_DATASET_QA_XML);
        InputStream xsl = this.getClass().getClassLoader().getResourceAsStream("xsl/dummy.xsl");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HTMLConverter converter = new HTMLConverter();
        converter.convert(xml, xsl, out, ".html");
        assertEquals("Expected output: ", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><dummy>1</dummy>", new String(out.toByteArray()));
        xml.close();
        xsl.close();
        out.close();
    }

    @Test
    public void conversionKeepsDoctypeAndInternalEntities() throws Exception {
        String xml = "<!DOCTYPE r [<!ENTITY inline 'INLINE'>]><r>A&inline;B</r>";
        assertEquals("AINLINEB", convertWithTextOfRoot(xml));
    }

    @Test
    public void conversionDoesNotLoadExternalEntities() throws Exception {
        File entityFile = tempFolder.newFile("entity.txt");
        Files.write(entityFile.toPath(), "ENTITY_FILE_CONTENT".getBytes(StandardCharsets.UTF_8));
        String xml = "<!DOCTYPE r [<!ENTITY ext SYSTEM '" + entityFile.toURI() + "'>]><r>A&ext;B</r>";
        assertEquals("AB", convertWithTextOfRoot(xml));
    }

    private String convertWithTextOfRoot(String xml) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new HTMLConverter().convert(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayInputStream(TEXT_OF_ROOT_XSL.getBytes(StandardCharsets.UTF_8)), out, ".html");
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}