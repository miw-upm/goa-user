package es.upm.api.functionaltests;

import es.upm.api.configurations.OAuth2Properties;
import es.upm.api.configurations.SeederForDev;
import es.upm.api.resources.UserResource;
import es.upm.api.resources.dtos.ProvincesResponseDto;
import es.upm.api.resources.dtos.UserDto;
import es.upm.miw.security.Validations;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;
import java.util.List;
import static es.upm.api.data.entities.Role.OPERATOR;
import java.util.concurrent.ThreadLocalRandom;

import static es.upm.api.data.entities.Role.ADMIN;
import static es.upm.api.data.entities.Role.CUSTOMER;
import static org.assertj.core.api.Assertions.assertThat;

@Log4j2
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
class UserResourceFT {
    private static final String MOBILE_PATH = "/{id}";
    private static final UUID SEEDED_USER_ID = SeederForDev.ID_0;
    private static final String SEEDED_USER_MOBILE = "600000100";
    private static final String SEEDED_SCOPE = "edit-profile";
    private static final String SEEDED_URL_ID = SeederForDev.URL_0;
    private static final String SEEDED_USER_TOKEN = SeederForDev.TOKEN_0;

    private final HttpRequestBuilder httpRequestBuilder;

    @Autowired
    UserResourceFT(OAuth2Properties oAuth2Properties, TestRestTemplate testRestTemplate) {
        this.httpRequestBuilder = HttpRequestBuilder.create(
                testRestTemplate,
                oAuth2Properties.getApiClientId(),
                oAuth2Properties.getApiClientSecret()
        );
    }

    @Test
    void testCreate() {
        String mobile = randomMobile();
        UserDto userDto = UserDto.builder()
                .mobile(mobile)
                .firstName("ft-user")
                .role(CUSTOMER)
                .build();

        ResponseEntity<Void> createResponse = this.httpRequestBuilder
                .post(UserResource.USERS)
                .body(userDto)
                .role(ADMIN)
                .exchange(Void.class);

        ResponseEntity<UserDto> readResponse = this.httpRequestBuilder
                .get(UserResource.USERS + MOBILE_PATH, mobile)
                .role(ADMIN)
                .exchange(UserDto.class);

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(readResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(readResponse.getBody()).isNotNull();
        assertThat(readResponse.getBody().getMobile()).isEqualTo(mobile);
    }

    @Test
    void testCreateBadRequest() {
        UserDto userDto = UserDto.builder()
                .mobile("bad-mobile")
                .firstName("ft-user")
                .build();

        ResponseEntity<Void> response = this.httpRequestBuilder
                .post(UserResource.USERS)
                .body(userDto)
                .role(ADMIN)
                .exchange(Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void testCreateConflictMobile() {
        UserDto userDto = UserDto.builder()
                .mobile(SEEDED_USER_MOBILE)
                .firstName("ft-user")
                .role(CUSTOMER)
                .build();

        ResponseEntity<Void> response = this.httpRequestBuilder
                .post(UserResource.USERS)
                .body(userDto)
                .role(ADMIN)
                .exchange(Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void testReadById() {
        ResponseEntity<UserDto> response = this.httpRequestBuilder
                .get(UserResource.USERS + Validations.ID_WITH_UUID, SEEDED_USER_ID)
                .role(ADMIN)
                .exchange(UserDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMobile()).isEqualTo(SEEDED_USER_MOBILE);
    }

    @Test
    void testReadByMobile() {
        ResponseEntity<UserDto> response = this.httpRequestBuilder
                .get(UserResource.USERS + MOBILE_PATH, SEEDED_USER_MOBILE)
                .role(ADMIN)
                .exchange(UserDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMobile()).isEqualTo(SEEDED_USER_MOBILE);
    }

    @Test
    void testReadByMobileUnauthorized() {
        ResponseEntity<UserDto> response = this.httpRequestBuilder
                .get(UserResource.USERS + MOBILE_PATH, SEEDED_USER_MOBILE)
                .role(CUSTOMER)
                .exchange(UserDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void testReadByUrlIdWithToken() {
        ResponseEntity<UserDto> response = this.httpRequestBuilder
                .get(UserResource.USERS + UserResource.SCOPE_ID_ID_ID_TOKEN_ID, SEEDED_SCOPE, SEEDED_URL_ID, SEEDED_USER_TOKEN)
                .exchange(UserDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMobile()).isEqualTo(SEEDED_USER_MOBILE);
    }

    @Test
    void testUpdate() {
        ResponseEntity<UserDto> readResponse = this.httpRequestBuilder
                .get(UserResource.USERS + MOBILE_PATH, SEEDED_USER_MOBILE)
                .role(ADMIN)
                .exchange(UserDto.class);
        UserDto userDto = readResponse.getBody();

        assertThat(userDto).isNotNull();
        String originalFirstName = userDto.getFirstName();
        userDto.setFirstName("ft-updated");

        ResponseEntity<UserDto> updateResponse = this.httpRequestBuilder
                .put(UserResource.USERS + Validations.ID_WITH_UUID, SEEDED_USER_ID)
                .body(userDto)
                .role(ADMIN)
                .exchange(UserDto.class);

        userDto.setFirstName(originalFirstName);
        ResponseEntity<UserDto> restoreResponse = this.httpRequestBuilder
                .put(UserResource.USERS + Validations.ID_WITH_UUID, SEEDED_USER_ID)
                .body(userDto)
                .role(ADMIN)
                .exchange(UserDto.class);

        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResponse.getBody()).isNotNull();
        assertThat(updateResponse.getBody().getFirstName()).isEqualTo("ft-updated");
        assertThat(restoreResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void testUpdateUnauthorized() {
        UserDto userDto = UserDto.builder()
                .mobile(SEEDED_USER_MOBILE)
                .firstName("ft-updated")
                .build();

        ResponseEntity<UserDto> response = this.httpRequestBuilder
                .put(UserResource.USERS + Validations.ID_WITH_UUID, SEEDED_USER_ID)
                .body(userDto)
                .role(CUSTOMER)
                .exchange(UserDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void testFind() {
        ResponseEntity<UserDto[]> response = this.httpRequestBuilder
                .get(UserResource.USERS)
                .role(ADMIN)
                .exchange(UserDto[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .isNotNull()
                .isNotEmpty()
                .anySatisfy(userDto -> assertThat(userDto.getMobile()).isEqualTo(SEEDED_USER_MOBILE));
    }

    @Test
    void testFindByNewCriteria() {
        ResponseEntity<UserDto[]> response = this.httpRequestBuilder
                .get(UserResource.USERS)
                .param("customer", SEEDED_USER_MOBILE)
                .param("active", true)
                .param("billable", true)
                .role(ADMIN)
                .exchange(UserDto[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .isNotNull()
                .isNotEmpty()
                .allSatisfy(userDto -> assertThat(userDto.getMobile()).contains(SEEDED_USER_MOBILE));
    }

    @Test
    void findsActiveCustomersWithCityAndRespectsCallerRoles() {
        var inactive = UserDto.builder().mobile(randomMobile()).firstName("6000001")
                .role(CUSTOMER).active(false).build();
        assertThat(httpRequestBuilder.post(UserResource.USERS).role(ADMIN).body(inactive)
                .exchange(Void.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        var customers = httpRequestBuilder.get(UserResource.USERS).role(ADMIN)
                .param("customer", "6000001").param("role", "CUSTOMER").param("active", true)
                .exchange(UserDto[].class);
        assertThat(customers.getBody()).extracting(UserDto::getMobile)
                .contains(SEEDED_USER_MOBILE).doesNotContain(inactive.getMobile(), "600000112");
        assertThat(customers.getBody()).anySatisfy(user -> {
            assertThat(user.getMobile()).isEqualTo(SEEDED_USER_MOBILE);
            assertThat(user.getCity()).isEqualTo("Madrid");
        });
        var restricted = httpRequestBuilder.get(UserResource.USERS).role(OPERATOR)
                .param("role", "MANAGER").exchange(UserDto[].class);
        assertThat(restricted.getBody()).isEmpty();
    }

    @Test
    void employeeSelectorListsOnlyAssignableActiveStaff() {
        var inactive = UserDto.builder().mobile(randomMobile()).firstName("Inactive").role(OPERATOR).active(false).build();
        assertThat(httpRequestBuilder.post(UserResource.USERS).role(ADMIN).body(inactive)
                .exchange(Void.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        var result = httpRequestBuilder.get(UserResource.USERS + UserResource.EMPLOYEES)
                .role(OPERATOR).exchange(tools.jackson.databind.JsonNode[].class);
        assertThat(result.getBody()).allSatisfy(employee -> {
            assertThat(employee.propertyNames()).contains("id", "mobile", "firstName").isSubsetOf("id", "mobile", "firstName", "familyName");
            assertThat(employee.hasNonNull("id")).isTrue();
        }).extracting(employee -> employee.get("mobile").asString())
                .contains("6", "600000111", "600000112", "600000113")
                .doesNotContain(SEEDED_USER_MOBILE, inactive.getMobile());
    }

    @Test
    void batchReturnsSameUserAsIndividualRead() {
        var individual = httpRequestBuilder.get(UserResource.USERS + MOBILE_PATH, SEEDED_USER_ID)
                .role(OPERATOR).exchange(String.class);
        var batch = httpRequestBuilder.post(UserResource.USERS + UserResource.BATCH)
                .role(OPERATOR).body(List.of(SEEDED_USER_ID, SEEDED_USER_ID)).exchange(String.class);
        assertThat(batch.getStatusCode()).isEqualTo(HttpStatus.OK);
        var json = new tools.jackson.databind.ObjectMapper();
        assertThat(json.readTree(batch.getBody())).isEqualTo(json.readTree("[" + individual.getBody() + "]"));
    }

    @Test
    void testFindProvinces() {
        ResponseEntity<ProvincesResponseDto> response = this.httpRequestBuilder
                .get(UserResource.USERS + UserResource.PROVINCES)
                .exchange(ProvincesResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProvinces())
                .isNotNull()
                .isNotEmpty()
                .contains("MADRID");
    }

    private String randomMobile() {
        return String.valueOf(ThreadLocalRandom.current().nextInt(100000000, 999999999));
    }
}
