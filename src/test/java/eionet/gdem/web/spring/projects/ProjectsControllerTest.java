package eionet.gdem.web.spring.projects;

import eionet.gdem.test.ApplicationTestContext;
import eionet.gdem.test.WebContextConfig;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static eionet.gdem.test.TestConstants.ADMIN_USER;
import static eionet.gdem.test.TestConstants.SESSION_USER;
import static eionet.gdem.test.TestConstants.TEST_USER;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@WebAppConfiguration
@ContextHierarchy({
        @ContextConfiguration(classes = ApplicationTestContext.class),
        @ContextConfiguration(classes = WebContextConfig.class)
})
public class ProjectsControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Before
    public void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    public void listDenied() throws Exception {
        mockMvc.perform(get("/projects"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void listDeniedForNonAdmin() throws Exception {
        mockMvc.perform(get("/projects").sessionAttr(SESSION_USER, TEST_USER))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void deleteDenied() throws Exception {
        mockMvc.perform(get("/projects/1/delete"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void importDenied() throws Exception {
        mockMvc.perform(multipart("/projects/import").file(emptyUpload()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void importDeniedForNonAdmin() throws Exception {
        mockMvc.perform(multipart("/projects/import").file(emptyUpload()).sessionAttr(SESSION_USER, TEST_USER))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void importAllowedForAdmin() throws Exception {
        mockMvc.perform(multipart("/projects/import").file(emptyUpload()).sessionAttr(SESSION_USER, ADMIN_USER))
                .andExpect(view().name("redirect:/projects"));
    }

    @Test
    public void editScriptDenied() throws Exception {
        mockMvc.perform(post("/projects/1/scripts/2/edit").param("name", "changed"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void editSchemaDenied() throws Exception {
        mockMvc.perform(post("/projects/1/schemata/2/edit").param("url", "http://changed.dev"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void editTransformationDenied() throws Exception {
        mockMvc.perform(post("/projects/1/transformations/2/edit").param("name", "changed"))
                .andExpect(status().isUnauthorized());
    }

    private MockMultipartFile emptyUpload() {
        return new MockMultipartFile("file", "project.zip", "application/zip", new byte[0]);
    }
}
