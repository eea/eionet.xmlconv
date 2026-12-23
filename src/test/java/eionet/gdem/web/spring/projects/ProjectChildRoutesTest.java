package eionet.gdem.web.spring.projects;

import eionet.gdem.data.projects.Project;
import eionet.gdem.data.projects.ProjectService;
import eionet.gdem.data.schemata.Schema;
import eionet.gdem.data.schemata.SchemaFormatter;
import eionet.gdem.data.schemata.SchemaLanguage;
import eionet.gdem.data.schemata.SchemaService;
import eionet.gdem.data.scripts.Script;
import eionet.gdem.data.scripts.ScriptService;
import eionet.gdem.data.transformations.Transformation;
import eionet.gdem.data.transformations.TransformationService;
import eionet.gdem.services.MessageService;
import eionet.gdem.web.spring.ExceptionHandlerAdvice;
import eionet.acl.AccessController;
import eionet.acl.AclProperties;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import javax.persistence.NoResultException;
import java.io.File;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;

import static eionet.gdem.test.TestConstants.ADMIN_USER;
import static eionet.gdem.test.TestConstants.SESSION_USER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Scripts, schemata and transformations live under a project: /projects/{projectId}/scripts/{id}, and so on. The id in the
 * address is looked up on its own, so these tests make sure an item is only served, changed or linked when it really belongs
 * to the project named in the same address.
 * <p>
 * The services are mocks that behave like the real ones (they hand out the very same objects, and ask for an unknown id they
 * throw NoResultException, like the DAO does), so the tests need no database. Every request is made as a Converters
 * administrator, who may administer every project: the point is that an address mixing one project's id with another
 * project's item must not work, whoever asks.
 */
public class ProjectChildRoutesTest {

    private static final int NO_SUCH_ID = 987654321;

    private ProjectService projectService;
    private SchemaService schemaService;
    private ScriptService scriptService;
    private TransformationService transformationService;
    private MockMvc mockMvc;

    private Project projectA;
    private Project projectB;
    private Schema schemaA;
    private Schema schemaB;
    private Script scriptA;
    private Script scriptB;
    private Transformation transformationA;
    private Transformation transformationB;

    /**
     * The administrator check reads the access lists of the ACL library, a static singleton. The full Spring test context
     * sets it up; here it is set up from the same test files, unless some other test in this JVM already did.
     */
    @BeforeClass
    public static void accessListsOfTheTestUsers() throws Exception {
        if (AccessController.getAclProperties() == null) {
            File acl = new File("target/test-classes/acl").getAbsoluteFile();
            AclProperties properties = new AclProperties();
            properties.setOwnerPermission("c");
            properties.setAuthenticatedAccess("authenticated");
            properties.setAnonymousAccess("anonymous");
            properties.setDefaultdocPermissions("");
            properties.setFileLocalusers("");
            properties.setPersistenceProvider("");
            properties.setInitialAdmin("");
            properties.setFileAclfolder(acl.getPath());
            properties.setFileLocalgroups(new File(acl, "gdem.group").getPath());
            properties.setFilePermissions(new File(acl, "gdem.prms").getPath());
            AccessController.initAccessController(properties);
        }
    }

    @Before
    public void twoProjectsWithOneOfEverything() throws Exception {
        projectA = project(1, "project-A");
        projectB = project(2, "project-B");
        schemaA = schema(11, projectA, "http://a.example/s.xsd");
        schemaB = schema(12, projectB, "http://b.example/s.xsd");
        scriptA = script(21, projectA, "script-A");
        scriptB = script(22, projectB, "script-B");
        transformationA = transformation(31, projectA, "transformation-A");
        transformationB = transformation(32, projectB, "transformation-B");

        projectService = mock(ProjectService.class);
        schemaService = mock(SchemaService.class);
        scriptService = mock(ScriptService.class);
        transformationService = mock(TransformationService.class);

        when(projectService.findById(1)).thenReturn(projectA);
        when(projectService.findById(2)).thenReturn(projectB);
        for (Schema s : Arrays.asList(schemaA, schemaB)) {
            when(schemaService.findById(s.getId())).thenReturn(s);
        }
        when(schemaService.findById(NO_SUCH_ID)).thenThrow(new NoResultException());
        when(schemaService.findByProjectId(1)).thenReturn(Arrays.asList(schemaA));
        when(schemaService.findByProjectId(2)).thenReturn(Arrays.asList(schemaB));
        for (Script s : Arrays.asList(scriptA, scriptB)) {
            when(scriptService.findById(s.getId())).thenReturn(s);
        }
        when(scriptService.findById(NO_SUCH_ID)).thenThrow(new NoResultException());
        for (Transformation t : Arrays.asList(transformationA, transformationB)) {
            when(transformationService.findById(t.getId())).thenReturn(t);
        }
        when(transformationService.findById(NO_SUCH_ID)).thenThrow(new NoResultException());
        when(scriptService.update(any(Script.class))).thenAnswer(i -> i.getArgument(0));
        when(schemaService.update(any(Schema.class))).thenAnswer(i -> i.getArgument(0));
        when(transformationService.update(any(Transformation.class))).thenAnswer(i -> i.getArgument(0));

        MessageService messageService = mock(MessageService.class);
        when(messageService.getMessage(Mockito.anyString())).thenReturn("denied");
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        ScriptsController scripts = new ScriptsController(projectService, schemaService, scriptService, transformationService);
        SchemataController schemata = new SchemataController(projectService, schemaService, scriptService, transformationService);
        TransformationsController transformations =
                new TransformationsController(projectService, schemaService, scriptService, transformationService);
        for (Object controller : new Object[] {scripts, schemata, transformations}) {
            ReflectionTestUtils.setField(controller, "messageService", messageService);
            ReflectionTestUtils.setField(controller, "validator", validator);
        }

        // "linkedSchemata=12" is turned into the Schema with that id, like the real application does
        SchemaFormatter schemaFormatter = new SchemaFormatter();
        ReflectionTestUtils.setField(schemaFormatter, "schemaService", schemaService);
        DefaultFormattingConversionService conversion = new DefaultFormattingConversionService();
        conversion.addFormatter(schemaFormatter);

        mockMvc = MockMvcBuilders.standaloneSetup(scripts, schemata, transformations)
                .setControllerAdvice(new ExceptionHandlerAdvice())
                .setConversionService(conversion)
                // "redirect:..." becomes a real redirect, any other name is only "forwarded" (nothing is rendered)
                .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/", ".html"))
                .build();
    }

    // ------------------------------------------------------------------ another project's item is not served

    @Test
    public void scriptOfAnotherProjectCannotBeShown() throws Exception {
        admin(get("/projects/2/scripts/21")).andExpect(status().isNotFound());
    }

    @Test
    public void schemaOfAnotherProjectCannotBeShown() throws Exception {
        admin(get("/projects/2/schemata/11")).andExpect(status().isNotFound());
    }

    @Test
    public void transformationOfAnotherProjectCannotBeShown() throws Exception {
        admin(get("/projects/2/transformations/31")).andExpect(status().isNotFound());
    }

    @Test
    public void editFormOfAScriptOfAnotherProjectIsNotServed() throws Exception {
        admin(get("/projects/2/scripts/21/edit")).andExpect(status().isNotFound());
    }

    @Test
    public void editFormOfASchemaOfAnotherProjectIsNotServed() throws Exception {
        admin(get("/projects/2/schemata/11/edit")).andExpect(status().isNotFound());
    }

    @Test
    public void editFormOfATransformationOfAnotherProjectIsNotServed() throws Exception {
        admin(get("/projects/2/transformations/31/edit")).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ another project's item is not changed

    @Test
    public void scriptOfAnotherProjectCannotBeChanged() throws Exception {
        admin(post("/projects/2/scripts/21/edit").param("name", "hijacked")).andExpect(status().isNotFound());
        assertEquals("script-A", scriptA.getName());
        verify(scriptService, never()).update(any(Script.class));
    }

    @Test
    public void schemaOfAnotherProjectCannotBeChanged() throws Exception {
        admin(post("/projects/2/schemata/11/edit").param("url", "http://evil.example/x.xsd").param("schemaLanguage", "XSD"))
                .andExpect(status().isNotFound());
        assertEquals("http://a.example/s.xsd", schemaA.getUrl());
        verify(schemaService, never()).update(any(Schema.class));
    }

    @Test
    public void transformationOfAnotherProjectCannotBeChanged() throws Exception {
        admin(post("/projects/2/transformations/31/edit").param("name", "hijacked")).andExpect(status().isNotFound());
        assertEquals("transformation-A", transformationA.getName());
        verify(transformationService, never()).update(any(Transformation.class));
    }

    // ------------------------------------------------------------------ unknown ids are a clean "not found"

    @Test
    public void unknownIdsGiveNotFound() throws Exception {
        admin(get("/projects/1/scripts/" + NO_SUCH_ID)).andExpect(status().isNotFound());
        admin(get("/projects/1/schemata/" + NO_SUCH_ID)).andExpect(status().isNotFound());
        admin(get("/projects/1/transformations/" + NO_SUCH_ID)).andExpect(status().isNotFound());
        admin(get("/projects/1/scripts/" + NO_SUCH_ID + "/edit")).andExpect(status().isNotFound());
        admin(post("/projects/1/scripts/" + NO_SUCH_ID + "/edit").param("name", "x")).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ a script can only link its own project's schemata

    @Test
    public void scriptCannotBeLinkedToASchemaOfAnotherProject() throws Exception {
        admin(post("/projects/1/scripts/21/edit").param("name", "script-A").param("linkedSchemata", "12"))
                .andExpect(status().isNotFound());
        assertTrue("script was linked to another project's schema", scriptA.getLinkedSchemata().isEmpty());
        verify(scriptService, never()).update(any(Script.class));
    }

    @Test
    public void newScriptCannotBeLinkedToASchemaOfAnotherProject() throws Exception {
        admin(post("/projects/1/scripts/add").param("name", "sneaky").param("linkedSchemata", "12"))
                .andExpect(status().isNotFound());
        verify(scriptService, never()).insert(any(Script.class));
    }

    // ------------------------------------------------------------------ normal use keeps working

    @Test
    public void itemsAreServedUnderTheirOwnProject() throws Exception {
        admin(get("/projects/1/scripts/21")).andExpect(status().isOk()).andExpect(view().name("projects/scripts/show"));
        admin(get("/projects/1/schemata/11")).andExpect(status().isOk()).andExpect(view().name("projects/schemata/show"));
        admin(get("/projects/1/transformations/31")).andExpect(status().isOk())
                .andExpect(view().name("projects/transformations/show"));
        admin(get("/projects/1/scripts/21/edit")).andExpect(status().isOk()).andExpect(view().name("projects/scripts/edit"));
        admin(get("/projects/1/schemata/11/edit")).andExpect(status().isOk())
                .andExpect(view().name("projects/schemata/edit"));
        admin(get("/projects/1/transformations/31/edit")).andExpect(status().isOk())
                .andExpect(view().name("projects/transformations/edit"));
    }

    @Test
    public void itemsCanBeChangedUnderTheirOwnProject() throws Exception {
        admin(post("/projects/1/scripts/21/edit").param("name", "script-A2")).andExpect(status().is3xxRedirection());
        assertEquals("script-A2", scriptA.getName());

        admin(post("/projects/1/schemata/11/edit").param("url", "http://a.example/changed.xsd").param("schemaLanguage", "XSD"))
                .andExpect(status().is3xxRedirection());
        assertEquals("http://a.example/changed.xsd", schemaA.getUrl());

        admin(post("/projects/1/transformations/31/edit").param("name", "transformation-A2"))
                .andExpect(status().is3xxRedirection());
        assertEquals("transformation-A2", transformationA.getName());
    }

    @Test
    public void scriptCanBeLinkedToASchemaOfItsOwnProject() throws Exception {
        admin(post("/projects/1/scripts/21/edit").param("name", "script-A").param("linkedSchemata", "11"))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, scriptA.getLinkedSchemata().size());
        assertEquals(Integer.valueOf(11), scriptA.getLinkedSchemata().iterator().next().getId());
    }

    @Test
    public void newScriptCanBeLinkedToASchemaOfItsOwnProject() throws Exception {
        admin(post("/projects/1/scripts/add").param("name", "fine").param("linkedSchemata", "11"))
                .andExpect(status().is3xxRedirection());
        verify(scriptService).insert(any(Script.class));
    }

    // ------------------------------------------------------------------ helpers

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SESSION_USER, ADMIN_USER);
        return mockMvc.perform(request.session(session));
    }

    private static Project project(int id, String name) {
        Project project = new Project();
        project.setId(id);
        project.setName(name);
        return project;
    }

    private static Schema schema(int id, Project project, String url) {
        Schema schema = new Schema();
        schema.setId(id);
        schema.setUrl(url);
        schema.setSchemaLanguage(SchemaLanguage.XSD);
        schema.setProject(project);
        return schema;
    }

    private static Script script(int id, Project project, String name) {
        Script script = new Script();
        script.setId(id);
        script.setName(name);
        script.setProject(project);
        script.setLastModified(LocalDateTime.now());
        script.setLinkedSchemata(new HashSet<Schema>());
        return script;
    }

    private static Transformation transformation(int id, Project project, String name) {
        Transformation transformation = new Transformation();
        transformation.setId(id);
        transformation.setName(name);
        transformation.setProject(project);
        transformation.setLastModified(LocalDateTime.now());
        return transformation;
    }
}
