package eionet.gdem.api.qa.web;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.Assert.assertEquals;

/**
 * The /restapi/rabbitMqCall endpoint puts a message on the workers' queue, so it refuses callers the token filter
 * did not authenticate, even if a request reaches it.
 * <p>
 * The test deliberately does not touch any static state shared with other tests (such as the Spring application
 * context holder or {@code eionet.gdem.Properties}): the refused calls return before either is used.
 */
public class QaControllerRabbitMqCallTest {

    private QaController controller;
    private RabbitTemplate rabbitTemplate;

    @Before
    public void setUp() {
        SecurityContextHolder.clearContext();
        // Created without running the constructor, which looks up beans in the static Spring context holder.
        controller = Mockito.mock(QaController.class, Mockito.CALLS_REAL_METHODS);
        rabbitTemplate = Mockito.mock(RabbitTemplate.class);
        ReflectionTestUtils.setField(controller, "rabbitTemplate", rabbitTemplate);
    }

    @After
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void callerWithoutAuthenticationIsRefusedAndNothingIsQueued() {
        ResponseEntity<String> response = controller.rabbitMqCall("job");
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        Mockito.verifyNoInteractions(rabbitTemplate);
    }

    @Test
    public void anonymousCallerIsRefusedAndNothingIsQueued() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        ResponseEntity<String> response = controller.rabbitMqCall("job");
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        Mockito.verifyNoInteractions(rabbitTemplate);
    }
}
