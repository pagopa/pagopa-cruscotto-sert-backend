package com.nexigroup.pagopa.cruscotto.sert.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.FdrSearchAdminSubKeyResource;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.SertSearchSubKeyResource;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.data.domain.Pageable;

class OpenApiConfigurationTest {

    private final OpenApiConfiguration configuration = new OpenApiConfiguration();

    @Test
    void addsPagoPaHostVariableAndSupportedEnvironments() {
        OpenAPI openApi = new OpenAPI();
        OpenApiCustomizer customizer = configuration.pagopaServerOpenApiCustomizer();

        customizer.customise(openApi);

        assertThat(openApi.getServers()).hasSize(1);
        assertThat(openApi.getServers().get(0).getUrl()).isEqualTo("https://{host}");
        assertThat(openApi.getServers().get(0).getVariables().get("host").getDefault())
            .isEqualTo("api.dev.platform.pagopa.it");
        assertThat(openApi.getServers().get(0).getVariables().get("host").getEnum())
            .containsExactly("api.dev.platform.pagopa.it", "api.uat.platform.pagopa.it", "api.platform.pagopa.it");
    }

    @Test
    void createsGroupedApiDefinitions() throws NoSuchMethodException {
        GroupedOpenApi sertApi = configuration.sertApi();
        GroupedOpenApi subKeyApi = configuration.subKeySertApi();
        GroupedOpenApi cruscottoJwtApi = configuration.cruscottoJwtApi();

        assertThat(sertApi.getGroup()).isEqualTo("sertSearch");
        assertThat(subKeyApi.getGroup()).isEqualTo("subKeySertSearchApi");
        assertThat(cruscottoJwtApi.getGroup()).isEqualTo("cruscottoJwt");
        assertThat(cruscottoJwtApi.getPathsToMatch()).containsExactlyElementsOf(sertApi.getPathsToMatch());
        assertThat(cruscottoJwtApi.getPathsToExclude()).containsExactlyElementsOf(sertApi.getPathsToExclude());
        assertThat(subKeyApi.getPackagesToScan())
            .containsExactly("com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey");
        assertThat(subKeyApi.getPathsToMatch()).containsExactly("/sub/api/**");
        assertThat(subKeyApi.getOpenApiMethodFilters())
            .allSatisfy(filter -> {
                try {
                    assertThat(filter.isMethodToInclude(SertSearchSubKeyResource.class.getDeclaredMethod(
                        "getPosition",
                        String.class,
                        String.class,
                        boolean.class,
                        boolean.class,
                        LocalDate.class,
                        LocalDate.class,
                        Pageable.class
                    ))).isTrue();
                    assertThat(filter.isMethodToInclude(FdrSearchAdminSubKeyResource.class.getDeclaredMethod(
                        "searchFlows",
                        String.class,
                        String.class,
                        String.class,
                        String.class,
                        LocalDate.class,
                        LocalDate.class,
                        Pageable.class
                    ))).isTrue();
                    assertThat(filter.isMethodToInclude(FdrSearchAdminSubKeyResource.class.getDeclaredMethod(
                        "listFlowRevisions",
                        String.class
                    ))).isTrue();
                } catch (NoSuchMethodException exception) {
                    throw new AssertionError(exception);
                }
            });

        OpenAPI sertOpenApi = new OpenAPI();
        sertApi.getOpenApiCustomizers().forEach(customizer -> customizer.customise(sertOpenApi));
        assertThat(sertOpenApi.getInfo().getTitle()).isEqualTo("Cruscotto Sert pagoPA backend service API");

        OpenAPI subKeyOpenApi = new OpenAPI();
        subKeyApi.getOpenApiCustomizers().forEach(customizer -> customizer.customise(subKeyOpenApi));
        assertThat(subKeyOpenApi.getInfo().getTitle())
            .isEqualTo("Cruscotto Sert pagoPA backend service API - Subscription Key");

        OpenAPI cruscottoJwtOpenApi = new OpenAPI();
        cruscottoJwtApi.getOpenApiCustomizers().forEach(customizer -> customizer.customise(cruscottoJwtOpenApi));
        assertThat(cruscottoJwtOpenApi.getInfo().getTitle())
            .isEqualTo("Cruscotto Sert pagoPA backend service API - JWT Token Cruscotto");
        assertThat(cruscottoJwtOpenApi.getServers())
            .anySatisfy(server -> assertThat(server.getUrl())
                .isEqualTo("https://api.dev.platform.pagopa.it/smo/cruscotto-sert/v1/"));
        SecurityScheme bearerScheme = cruscottoJwtOpenApi.getComponents().getSecuritySchemes().get("Bearer Authentication");
        assertThat(bearerScheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(bearerScheme.getScheme()).isEqualTo("bearer");
        assertThat(bearerScheme.getBearerFormat()).isEqualTo("JWT");
        assertThat(cruscottoJwtOpenApi.getSecurity())
            .anySatisfy(requirement -> assertThat(requirement).containsKey("Bearer Authentication"));
    }
}
