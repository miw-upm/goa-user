package es.upm.api.configurations;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParametersByPathRequest;
import software.amazon.awssdk.services.ssm.model.GetParametersByPathResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;
import software.amazon.awssdk.services.ssm.model.ParameterType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ParameterStoreIT {
    private static final Map<String, String> PARAMETERS = Map.of(
            "spring.mongodb.uri", "MONGODB_USER_URI",
            "app.admin.mobile", "APP_ADMIN_MOBILE",
            "app.admin.password", "APP_ADMIN_PASSWORD",
            "app.oauth2.api-client-id", "OAUTH2_API_CLIENT_ID",
            "app.oauth2.api-client-secret", "OAUTH2_API_CLIENT_SECRET",
            "app.oauth2.jwt.key-store-base64", "JWT_KEYSTORE_BASE64",
            "app.oauth2.jwt.key-store-password", "JWT_KEYSTORE_PASSWORD",
            "app.oauth2.jwt.key-password", "JWT_PRIVATE_KEY_PASSWORD",
            "app.crypto.salt", "ENCRYPTION_SALT",
            "app.crypto.password", "ENCRYPTION_PASSWORD");

    @EnableConfigurationProperties(OAuth2Properties.class)
    static class TestConfig {
    }

    @ParameterizedTest
    @ValueSource(strings = {"staging", "main"})
    void loadsSecretsFromSelectedEnvironment(String environment) {
        String path = "/goa/" + environment + "/";
        SsmClient ssm = mock(SsmClient.class);
        when(ssm.getParametersByPath(any(GetParametersByPathRequest.class))).thenAnswer(invocation -> {
            GetParametersByPathRequest request = invocation.getArgument(0);
            assertThat(request.path()).isEqualTo(path);
            assertThat(request.withDecryption()).isTrue();
            return GetParametersByPathResponse.builder().parameters(PARAMETERS.values().stream()
                    .map(name -> Parameter.builder().name(path + name).type(ParameterType.SECURE_STRING)
                            .value("test-" + name).build())
                    .toList()).build();
        });
        SpringApplication app = new SpringApplication(TestConfig.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.addBootstrapRegistryInitializer(registry -> registry.register(SsmClient.class, context -> ssm));
        try (var context = app.run("--spring.profiles.active=prod", "--GOA_ENV=" + environment,
                "--BASE_URL=https://example.invalid")) {
            PARAMETERS.forEach((property, name) ->
                    assertThat(context.getEnvironment().getRequiredProperty(property)).isEqualTo("test-" + name));
            assertThat(context.getBean(OAuth2Properties.class).getJwt().getKeyPassword())
                    .isEqualTo("test-JWT_PRIVATE_KEY_PASSWORD");
        }
    }
}
