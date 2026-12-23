package eionet.gdem.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import eionet.gdem.security.errors.JWTException;
import eionet.propertyplaceholderresolver.ConfigurationPropertyResolver;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * VG-006: the build must not ship a public JWT signing key that works.
 *
 * <p>The repository used to ship {@code jwt.secret=top-secret} in {@code default.properties}, which is the
 * configuration of the default build. Anyone who read it could sign a token for any API user. A blank or
 * default secret now makes {@link TokenVerifier} refuse every token. Local development and the Jenkins build
 * keep working by opting in with {@code jwt.allow.default.secret=true}, which the default build does not set.</p>
 */
public class TokenVerifierSecretTest {

    private static final String DEFAULT_SECRET = "top-secret";
    private static final String STRONG_SECRET = "k3Jx9vQ2mZpL8wRtY5nB7cHdF4gAeU6sXoVi1TqPzMyN0";
    private static final String ISSUER = "issuer";
    private static final String USER = "api-user";

    // ---- the verifier ----

    @Test
    public void tokenSignedWithTheDefaultSecretIsRejected() throws Exception {
        TokenVerifier verifier = verifier(DEFAULT_SECRET);

        assertRejected(verifier, tokenSignedWith(DEFAULT_SECRET));
    }

    @Test
    public void blankSecretRejectsEveryToken() throws Exception {
        assertRejected(verifier(""), tokenSignedWith(DEFAULT_SECRET));
        assertRejected(verifier(null), tokenSignedWith(DEFAULT_SECRET));
        assertRejected(verifier("   "), tokenSignedWith(DEFAULT_SECRET));
    }

    @Test
    public void realSecretStillAcceptsItsOwnTokens() throws Exception {
        TokenVerifier verifier = verifier(STRONG_SECRET);

        assertEquals(USER, verifier.verify(tokenSignedWith(STRONG_SECRET)));
    }

    @Test
    public void realSecretRejectsATokenSignedWithTheDefault() throws Exception {
        TokenVerifier verifier = verifier(STRONG_SECRET);

        assertRejected(verifier, tokenSignedWith(DEFAULT_SECRET));
    }

    @Test
    public void localDevelopmentCanOptInToTheDefaultSecret() throws Exception {
        TokenVerifier verifier = verifier(DEFAULT_SECRET);
        ReflectionTestUtils.setField(verifier, "allowDefaultSecret", true);

        assertEquals(USER, verifier.verify(tokenSignedWith(DEFAULT_SECRET)));
    }

    @Test
    public void optInDoesNotAllowABlankSecret() throws Exception {
        TokenVerifier verifier = verifier("");
        ReflectionTestUtils.setField(verifier, "allowDefaultSecret", true);

        assertRejected(verifier, tokenSignedWith(DEFAULT_SECRET));
    }

    // ---- reading the opt-in from the configuration ----
    // The application's property resolver does not support ${name:default}, and a setting that is missing from
    // an environment file must not stop the application from starting. It means "not opted in".

    @Test
    public void missingOptInSettingMeansNotOptedIn() throws Exception {
        TokenVerifier verifier = verifier(DEFAULT_SECRET);
        ReflectionTestUtils.setField(verifier, "configurationPropertyResolver", resolverWith(null));

        verifier.afterPropertiesSet();

        assertRejected(verifier, tokenSignedWith(DEFAULT_SECRET));
    }

    @Test
    public void optInSettingInTheConfigurationIsRead() throws Exception {
        TokenVerifier verifier = verifier(DEFAULT_SECRET);
        ReflectionTestUtils.setField(verifier, "configurationPropertyResolver", resolverWith("true"));

        verifier.afterPropertiesSet();

        assertEquals(USER, verifier.verify(tokenSignedWith(DEFAULT_SECRET)));
    }

    @Test
    public void optInSettingSetToFalseIsRead() throws Exception {
        TokenVerifier verifier = verifier(DEFAULT_SECRET);
        ReflectionTestUtils.setField(verifier, "configurationPropertyResolver", resolverWith("false"));

        verifier.afterPropertiesSet();

        assertRejected(verifier, tokenSignedWith(DEFAULT_SECRET));
    }

    // ---- the shipped configuration ----

    @Test
    public void defaultBuildShipsNoUsableSecret() throws IOException {
        Properties defaults = load("default.properties");

        String secret = defaults.getProperty("jwt.secret");
        assertTrue("default.properties must not ship a JWT secret, but has '" + secret + "'",
                secret == null || secret.trim().isEmpty());
        assertTrue("the default build must not opt in to the default secret",
                !"true".equalsIgnoreCase(defaults.getProperty("jwt.allow.default.secret")));
    }

    @Test
    public void developmentConfigsThatKeepTheDefaultSecretOptInExplicitly() throws IOException {
        for (String file : new String[] {"docker-local.properties", "jenkins.properties"}) {
            Properties config = load(file);
            if (DEFAULT_SECRET.equals(config.getProperty("jwt.secret"))) {
                assertEquals(file + " keeps the default JWT secret, so it must opt in explicitly", "true",
                        config.getProperty("jwt.allow.default.secret"));
            }
        }
    }

    // ---- helpers ----

    /** A resolver that knows jwt.allow.default.secret only when a value is given. */
    private static ConfigurationPropertyResolver resolverWith(final String optInValue) {
        return new ConfigurationPropertyResolver() {
            @Override
            public boolean isDefined(String key) {
                return optInValue != null && "jwt.allow.default.secret".equals(key);
            }

            @Override
            public String resolveValue(String key) {
                return isDefined(key) ? optInValue : null;
            }
        };
    }

    private static TokenVerifier verifier(String secret) {
        TokenVerifier verifier = new TokenVerifier();
        ReflectionTestUtils.setField(verifier, "secret", secret);
        ReflectionTestUtils.setField(verifier, "issuer", ISSUER);
        ReflectionTestUtils.setField(verifier, "audience", "eea");
        return verifier;
    }

    private static String tokenSignedWith(String secret) throws Exception {
        return JWT.create().withIssuer(ISSUER).withSubject(USER).withAudience("eea")
                .sign(Algorithm.HMAC256(secret));
    }

    private static void assertRejected(TokenVerifier verifier, String token) {
        try {
            String user = verifier.verify(token);
            fail("the token was accepted for user " + user);
        } catch (JWTException expected) {
            // refusing is the point
        }
    }

    private static Properties load(String fileName) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = new FileInputStream(new File(fileName))) {
            properties.load(in);
        }
        return properties;
    }
}
