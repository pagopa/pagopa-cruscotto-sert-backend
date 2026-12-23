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

    public static final String SUB_API = "/sub/api/**";
    public static final String MANAGEMENT_JHIOPENAPIGROUPS = "/management/jhiopenapigroups/**";
    public static final String MANAGEMENT_JHIMETRICS = "/management/jhimetrics/**";
    public static final String MANAGEMENT_CACHES = "/management/caches/**";
    public static final String MANAGEMENT_THREADDUMP = "/management/threaddump/**";
    public static final String MANAGEMENT_LOGFILE = "/management/logfile/**";
    public static final String MANAGEMENT_LOGGERS = "/management/loggers/**";
    public static final String MANAGEMENT_CONFIGPROPS = "/management/configprops/**";
    public static final String MANAGEMENT_ENV = "/management/env/**";
    public static final String VERSION = "1.0.0";
    public static final String CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_JWT_TOKEN_CRUSCOTTO = "Cruscotto Sert pagoPA backend service API - JWT Token Cruscotto";
    public static final String API_CRUSCOTTO_SERT_CON_AUTENTICAZIONE_BEARER_JWT = "API Cruscotto Sert con autenticazione Bearer JWT";
    public static final String CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_SUBSCRIPTION_KEY_NAME = "Cruscotto Sert pagoPA backend service API (Subscription Key)";
    public static final String CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_SUBSCRIPTION_KEY_TITLE = "Cruscotto Sert pagoPA backend service API - Subscription Key";
    public static final String API_CRUSCOTTO_SERT_CON_SUBSCRIPTION_KEY = "API Cruscotto Sert con Subscription Key";
    public static final String CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API = "Cruscotto Sert pagoPA backend service API";
    public static final String API_CRUSCOTTO_SERT = "API Cruscotto Sert";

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
            .displayName(CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API)
            .group("sertSearch")
            .pathsToMatch(
                "/management/**",
                "/api/**"
            )
            .pathsToExclude(
                MANAGEMENT_ENV,
                MANAGEMENT_CONFIGPROPS,
                MANAGEMENT_LOGGERS,
                MANAGEMENT_LOGFILE,
                MANAGEMENT_THREADDUMP,
                MANAGEMENT_CACHES,
                MANAGEMENT_JHIMETRICS,
                MANAGEMENT_JHIOPENAPIGROUPS,
                SUB_API
            )
            .addOpenApiCustomizer(openApi ->
                openApi.info(new Info()
                    .title(CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API)
                    .version(VERSION)
                    .description(API_CRUSCOTTO_SERT)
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
                MANAGEMENT_ENV,
                MANAGEMENT_CONFIGPROPS,
                MANAGEMENT_LOGGERS,
                MANAGEMENT_LOGFILE,
                MANAGEMENT_THREADDUMP,
                MANAGEMENT_CACHES,
                MANAGEMENT_JHIMETRICS,
                MANAGEMENT_JHIOPENAPIGROUPS,
                SUB_API
            )
            .addOpenApiCustomizer(openApi -> {
                openApi.info(new Info()
                    .title(CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_JWT_TOKEN_CRUSCOTTO)
                    .version(VERSION)
                    .description(API_CRUSCOTTO_SERT_CON_AUTENTICAZIONE_BEARER_JWT)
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
            .displayName(CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_SUBSCRIPTION_KEY_NAME)
            .group("subKeySertSearchApi")
            .packagesToScan(
                "com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey"
            )
            .pathsToMatch(SUB_API)
            .addOpenApiMethodFilter(method ->
                method.getDeclaringClass() == SertSearchSubKeyResource.class ||
                method.getDeclaringClass() == FdrSearchAdminSubKeyResource.class
            )
            .addOpenApiCustomizer(openApi ->
                openApi.info(new Info()
                    .title(CRUSCOTTO_SERT_PAGO_PA_BACKEND_SERVICE_API_SUBSCRIPTION_KEY_TITLE)
                    .version(VERSION)
                    .description(API_CRUSCOTTO_SERT_CON_SUBSCRIPTION_KEY)
                )
            )
            .build();
    }
}
