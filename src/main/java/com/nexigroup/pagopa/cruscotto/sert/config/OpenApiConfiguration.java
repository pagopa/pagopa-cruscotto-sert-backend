package com.nexigroup.pagopa.cruscotto.sert.config;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.servers.ServerVariable;
import io.swagger.v3.oas.models.servers.ServerVariables;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.FdrSearchAdminSubKeyResource;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.SertSearchSubKeyResource;

import java.util.Arrays;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenApiCustomizer pagopaServerOpenApiCustomizer() {
        return openApi -> {
            Server server = new Server();
            server.setUrl("https://{host}");
            server.setDescription("Ambienti PagoPA (oltre a localhost)");

            ServerVariable hostVariable = new ServerVariable();
            hostVariable.setDefault("api.dev.platform.pagopa.it");
            hostVariable.setEnum(Arrays.asList(
                "api.dev.platform.pagopa.it",
                "api.uat.platform.pagopa.it",
                "api.platform.pagopa.it"
            ));

            ServerVariables variables = new ServerVariables();
            variables.addServerVariable("host", hostVariable);

            server.setVariables(variables);

            openApi.addServersItem(server);
        };
    }


    @Bean
    public GroupedOpenApi sertApi() {
        return GroupedOpenApi.builder()
            .displayName("Cruscotto Sert pagoPA backend service API")
            .group("sertSearch")
            .pathsToMatch(
                "/management/**",
                "/api/**"
            )
            .pathsToExclude(
                "/management/env/**",
                "/management/configprops/**",
                "/management/loggers/**",
                "/management/logfile/**",
                "/management/threaddump/**",
                "/management/caches/**",
                "/management/jhimetrics/**",
                "/management/jhiopenapigroups/**",
                "/sub/api/**"
            )
            .addOpenApiCustomizer(openApi ->
                openApi.info(new Info()
                    .title("Cruscotto Sert pagoPA backend service API")
                    .version("1.0.0")
                    .description("API Cruscotto Sert")
                )
            )
            .build();
    }

    @Bean
    public GroupedOpenApi cruscottoJwtApi() {
        return GroupedOpenApi.builder()
            .displayName("Cruscotto Sert pagoPA backend service API (JWT Token Cruscotto)")
            .group("cruscottoJwt")
            .pathsToMatch(
                "/management/**",
                "/api/**"
            )
            .pathsToExclude(
                "/management/env/**",
                "/management/configprops/**",
                "/management/loggers/**",
                "/management/logfile/**",
                "/management/threaddump/**",
                "/management/caches/**",
                "/management/jhimetrics/**",
                "/management/jhiopenapigroups/**",
                "/sub/api/**"
            )
            .addOpenApiCustomizer(openApi -> {
                openApi.info(new Info()
                    .title("Cruscotto Sert pagoPA backend service API - JWT Token Cruscotto")
                    .version("1.0.0")
                    .description("API Cruscotto Sert con autenticazione Bearer JWT")
                );
                openApi.addServersItem(new Server()
                    .url("https://api.dev.platform.pagopa.it/smo/cruscotto-sert/v1/")
                    .description("Endpoint Cruscotto Sert"));
                if (openApi.getComponents() == null) {
                    openApi.components(new Components());
                }
                openApi.getComponents().addSecuritySchemes("Bearer Authentication", new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT"));
                openApi.addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"));
            })
            .build();
    }


    @Bean
    public GroupedOpenApi subKeySertApi() {
        return GroupedOpenApi.builder()
            .displayName("Cruscotto Sert pagoPA backend service API (Subscription Key)")
            .group("subKeySertSearchApi")
            .packagesToScan(
                "com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey"
            )
            .pathsToMatch("/sub/api/**")
            .addOpenApiMethodFilter(method ->
                method.getDeclaringClass() == SertSearchSubKeyResource.class ||
                method.getDeclaringClass() == FdrSearchAdminSubKeyResource.class
            )
            .addOpenApiCustomizer(openApi ->
                openApi.info(new Info()
                    .title("Cruscotto Sert pagoPA backend service API - Subscription Key")
                    .version("1.0.0")
                    .description("API Cruscotto Sert con Subscription Key")
                )
            )
            .build();
    }
}
