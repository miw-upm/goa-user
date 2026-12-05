package es.upm.api.functionaltests;

import es.upm.api.configurations.OAuth2Properties;
import es.upm.api.resources.dtos.AccessLinkCreationDto;
import es.upm.api.resources.dtos.AccessLinkResponseDto;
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

import java.util.Objects;

import static es.upm.api.data.entities.Role.*;
import static es.upm.api.resources.AccessLinksResource.ACCESS_LINKS;
import static org.assertj.core.api.Assertions.assertThat;

@Log4j2
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
class AccessLinkResourceFT {
    private static final String SEEDED_MOBILE = "600000100";

    private final HttpRequestBuilder httpRequestBuilder;

    @Autowired
    AccessLinkResourceFT(OAuth2Properties oAuth2Properties, TestRestTemplate testRestTemplate) {
        this.httpRequestBuilder = HttpRequestBuilder.create(
                testRestTemplate,
                oAuth2Properties.getApiClientId(),
                oAuth2Properties.getApiClientSecret()
        );
    }

    @Test
    void testCreate() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile(SEEDED_MOBILE).scope("edit-profile").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getUrlId()).isNotBlank();
        assertThat(response.getBody().getToken()).isNotBlank();
    }

    @Test
    void testCreateBadRequestScope() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile(SEEDED_MOBILE).build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void testCreateBadRequestMobile() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .scope("EDIT_PROFILE").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void testCreateNotFoundMobile() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile("123000123").scope("EDIT_PROFILE").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void testCreateUnauthorized() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile(SEEDED_MOBILE).scope("EDIT_PROFILE").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(CUSTOMER).exchange(AccessLinkResponseDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void testFindAll() {
        ResponseEntity<AccessLinkResponseDto[]> response = this.httpRequestBuilder.get(ACCESS_LINKS)
                .role(ADMIN).exchange(AccessLinkResponseDto[].class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .isNotEmpty()
                .allSatisfy(accessLink -> {
                    assertThat(accessLink.getUrlId()).isNotNull();
                });
    }

    @Test
    void testFindByUnknownClient() {
        ResponseEntity<AccessLinkResponseDto[]> response = this.httpRequestBuilder.get(ACCESS_LINKS)
                .param("client", "ClienteInexistente").param("expired", false)
                .role(ADMIN).exchange(AccessLinkResponseDto[].class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
    }

    @Test
    void testDelete() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile(SEEDED_MOBILE).scope("EDIT_PROFILE").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        AccessLinkResponseDto link = Objects.requireNonNull(response.getBody());
        ResponseEntity<Void> response2 = this.httpRequestBuilder
                .delete(ACCESS_LINKS + Validations.ID_WITH_UUID, link.getId()).role(ADMIN).exchange(Void.class);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void testDeleteForbidden() {
        AccessLinkCreationDto accessLinkCreationDto = AccessLinkCreationDto.builder()
                .mobile(SEEDED_MOBILE).scope("EDIT_PROFILE").build();
        ResponseEntity<AccessLinkResponseDto> response = this.httpRequestBuilder.post(ACCESS_LINKS).body(accessLinkCreationDto)
                .role(ADMIN).exchange(AccessLinkResponseDto.class);
        AccessLinkResponseDto link = Objects.requireNonNull(response.getBody());
        ResponseEntity<Void> response2 = this.httpRequestBuilder
                .delete(ACCESS_LINKS + Validations.ID_WITH_UUID, link.getId()).role(MANAGER).exchange(Void.class);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

    }

}
