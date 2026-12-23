package eionet.gdem.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import java.io.UnsupportedEncodingException;

import eionet.gdem.security.errors.JWTException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import eionet.propertyplaceholderresolver.ConfigurationPropertyResolver;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Token verifier class.
 * @author Vasilis Skiadas<vs@eworx.gr>
 */
@Component
public class TokenVerifier implements InitializingBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(TokenVerifier.class);

    @Value("${jwt.secret}")
    private String secret;
      
    @Value("${jwt.audience}")
    private String audience;
      
    @Value("${jwt.issuer}")
    private String issuer;

    /** The secret that used to be shipped in the repository. It is public, so tokens signed with it are refused. */
    static final String PUBLIC_DEFAULT_SECRET = "top-secret";

    /**
     * Reads jwt.allow.default.secret. It is looked up here and not injected with @Value, because the application's
     * property resolver has no ${name:default} syntax and a setting missing from an environment file must not stop
     * the application from starting: missing means false.
     */
    @Autowired
    private ConfigurationPropertyResolver configurationPropertyResolver;

    /** Local development and test builds only: accept {@link #PUBLIC_DEFAULT_SECRET}. Never set in the default build. */
    private boolean allowDefaultSecret;

    @Override
    public void afterPropertiesSet() {
        allowDefaultSecret = false;
        try {
            String optIn = "jwt.allow.default.secret";
            if (configurationPropertyResolver != null && configurationPropertyResolver.isDefined(optIn)) {
                allowDefaultSecret = "true".equalsIgnoreCase(String.valueOf(configurationPropertyResolver.resolveValue(optIn)).trim());
            }
        } catch (Exception e) {
            LOGGER.warn("Could not read jwt.allow.default.secret, treating it as false: {}", e.getMessage());
        }
        String problem = secretProblem();
        if (problem != null) {
            LOGGER.error("JWT authentication is switched off: {} Set jwt.secret (for example -Djwt.secret=...) to a private value.", problem);
        } else if (allowDefaultSecret && PUBLIC_DEFAULT_SECRET.equals(secret)) {
            LOGGER.warn("jwt.secret is the public default and jwt.allow.default.secret is true. Use this for local development only.");
        }
    }

    /**
     * @return why the configured secret cannot be used, or null when it can
     */
    private String secretProblem() {
        if (secret == null || secret.trim().isEmpty()) {
            return "jwt.secret is empty.";
        }
        if (PUBLIC_DEFAULT_SECRET.equals(secret) && !allowDefaultSecret) {
            return "jwt.secret is the public default value.";
        }
        return null;
    }

    /**
     *
     * @param authToken - Authentication token
     * @return
     * @throws UnsupportedEncodingException - Unsupported Encoding
     */
    public String verify(String authToken) throws JWTException {
        String username = null;
        String problem = secretProblem();
        if (problem != null) {
            LOGGER.error("Token refused: {}", problem);
            throw new JWTException("Error during token verification");
        }
        try {
            Algorithm algorithm = Algorithm.HMAC256(secret);
            JWTVerifier verifier = JWT.require(algorithm)
                    .withIssuer(issuer)
                    .acceptLeeway(1)
                    .build();

            DecodedJWT jwt = verifier.verify(authToken);
            username = jwt.getSubject();
        } catch (UnsupportedEncodingException | JWTVerificationException ex) {
            LOGGER.error("Authentication error: ", ex);
            throw new JWTException("Error during token verification");
        }

        return username;
    }

}
