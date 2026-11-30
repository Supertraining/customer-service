package ar.edu.utn.diplomatura.customerservice.security;

import ar.edu.utn.diplomatura.customerservice.client.ProductClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    private static final String CUSTOMER_BODY = """
            {"name":"Ana","document":"101","email":"ana@example.test","balance":0.10}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtEncoder encoder;

    @MockitoBean
    private ProductClient productClient;

    @Test
    void exposesSwaggerAndDocumentsBearerOnlyForProtectedOperations() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/auth/login'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/customers'].get.security[0].bearerAuth").isEmpty())
                .andExpect(jsonPath("$.paths['/customers/{id}/products'].get.responses['503']").exists());
    }

    @Test
    void issuesABearerTokenForTheAdmin() throws Exception {
        String admin = login("admin", "admin-test-only");
        String user = login("user", "user-test-only");

        mvc.perform(get("/customers").header("Authorization", user))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        var create = mvc.perform(post("/customers").header("Authorization", admin)
                        .contentType("application/json").content(CUSTOMER_BODY))
                .andExpect(status().isCreated()).andReturn();
        Number id = JsonPath.read(create.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/customers").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.intValue()));
        mvc.perform(get("/customers/{id}", id).header("Authorization", user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ana"));
        mvc.perform(get("/customers/{id}/products", id).header("Authorization", user))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(post("/customers").header("Authorization", user)
                        .contentType("application/json").content(CUSTOMER_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(put("/customers/{id}", id).header("Authorization", user)
                        .contentType("application/json").content(CUSTOMER_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(put("/customers/{id}", id).header("Authorization", admin)
                        .contentType("application/json").content(CUSTOMER_BODY.replace("Ana", "Ana actualizada")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ana actualizada"));
        mvc.perform(get("/customers/{id}", id).header("Authorization", user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ana actualizada"));
    }

    @Test
    void rejectsMissingBearerAndInvalidCredentials() throws Exception {
        mvc.perform(get("/customers")).andExpect(status().isUnauthorized());
        for (String username : List.of("admin", "unknown")) {
            mvc.perform(post("/auth/login").contentType("application/json")
                            .content("""
                                    {"username":"%s","password":"wrong-password"}
                                    """.formatted(username)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Credenciales inválidas."));
        }
        mvc.perform(post("/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsExpiredTokensAndTokensWithDifferentSignatures() throws Exception {
        String expired = makeToken(encoder, Instant.now().minusSeconds(120));
        var differentEncoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(new byte[32], "HmacSHA256")).build();
        String wrongSignature = makeToken(differentEncoder, Instant.now().plusSeconds(300));

        for (String token : List.of(expired, wrongSignature)) {
            mvc.perform(get("/customers").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }

    private String login(String username, String password) throws Exception {
        var result = mvc.perform(post("/auth/login").contentType("application/json")
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800)).andReturn();
        return "Bearer " + JsonPath.<String>read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private String makeToken(JwtEncoder signingKey, Instant expiresAt) {
        var claims = JwtClaimsSet.builder()
                .issuer("customer-service")
                .subject("user")
                .issuedAt(expiresAt.minusSeconds(1800))
                .expiresAt(expiresAt)
                .claim("roles", List.of("USER"))
                .build();
        return signingKey.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
