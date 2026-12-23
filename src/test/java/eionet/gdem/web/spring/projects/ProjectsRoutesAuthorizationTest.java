package eionet.gdem.web.spring.projects;

import eionet.gdem.test.ApplicationTestContext;
import eionet.gdem.test.WebContextConfig;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static eionet.gdem.test.TestConstants.SESSION_USER;
import static eionet.gdem.test.TestConstants.TEST_USER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Safety net for the Projects area: every route that Spring MVC maps under /projects must refuse anonymous
 * callers and logged-in users without Converters admin rights.
 *
 * The routes are discovered from the live handler mapping instead of being listed by hand, so a handler added
 * later without ProjectsAccess.checkAdmin makes this test fail.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@WebAppConfiguration
@ContextHierarchy({
        @ContextConfiguration(classes = ApplicationTestContext.class),
        @ContextConfiguration(classes = WebContextConfig.class)
})
public class ProjectsRoutesAuthorizationTest {

    /** Lower bound so the test cannot pass vacuously if route discovery silently finds nothing. */
    private static final int MIN_EXPECTED_ROUTES = 25;

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Before
    public void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    public void everyProjectsRouteRefusesAnonymousCallers() throws Exception {
        List<String> failures = new ArrayList<>();
        for (String route : discoverProjectsRoutes()) {
            int status = call(route, null);
            if (status != 401) {
                failures.add(route + " -> " + status);
            }
        }
        assertTrue("Routes reachable anonymously: " + failures, failures.isEmpty());
    }

    @Test
    public void everyProjectsRouteRefusesUsersWithoutAdminRights() throws Exception {
        List<String> failures = new ArrayList<>();
        for (String route : discoverProjectsRoutes()) {
            int status = call(route, TEST_USER);
            if (status != 401) {
                failures.add(route + " -> " + status);
            }
        }
        assertTrue("Routes open to non-admin users: " + failures, failures.isEmpty());
    }

    @Test
    public void routeDiscoveryFindsTheWholeProjectsArea() {
        Set<String> routes = discoverProjectsRoutes();
        assertTrue("Only found " + routes.size() + " routes: " + routes, routes.size() >= MIN_EXPECTED_ROUTES);
        assertTrue(routes.contains("GET /projects/1/delete"));
        assertTrue(routes.contains("POST /projects/import"));
        assertTrue(routes.contains("POST /projects/1/scripts/1/edit"));
    }

    private int call(String route, String sessionUser) throws Exception {
        String[] parts = route.split(" ", 2);
        MockHttpServletRequestBuilder request =
                MockMvcRequestBuilders.request(HttpMethod.valueOf(parts[0]), parts[1]).accept("*/*", "application/zip");
        if (sessionUser != null) {
            request.sessionAttr(SESSION_USER, sessionUser);
        }
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    /** Returns "METHOD /path" with every {variable} replaced by a number, for each mapping under /projects. */
    private Set<String> discoverProjectsRoutes() {
        Set<String> routes = new LinkedHashSet<>();
        Map<String, RequestMappingHandlerMapping> mappings =
                BeanFactoryUtils.beansOfTypeIncludingAncestors(webApplicationContext, RequestMappingHandlerMapping.class);
        Map<RequestMappingInfo, Object> handlerMethods = new java.util.LinkedHashMap<>();
        for (RequestMappingHandlerMapping mapping : mappings.values()) {
            handlerMethods.putAll(mapping.getHandlerMethods());
        }
        for (Map.Entry<RequestMappingInfo, Object> entry : handlerMethods.entrySet()) {
            RequestMappingInfo info = entry.getKey();
            for (String pattern : info.getPatternValues()) {
                if (!pattern.equals("/projects") && !pattern.startsWith("/projects/")) {
                    continue;
                }
                Set<org.springframework.web.bind.annotation.RequestMethod> methods = info.getMethodsCondition().getMethods();
                List<String> verbs = new ArrayList<>();
                if (methods.isEmpty()) {
                    verbs.add("GET");
                }
                for (org.springframework.web.bind.annotation.RequestMethod m : methods) {
                    verbs.add(m.name());
                }
                for (String verb : verbs) {
                    routes.add(verb + " " + pattern.replaceAll("\\{[^}]+\\}", "1"));
                }
            }
        }
        return Collections.unmodifiableSet(routes);
    }
}
