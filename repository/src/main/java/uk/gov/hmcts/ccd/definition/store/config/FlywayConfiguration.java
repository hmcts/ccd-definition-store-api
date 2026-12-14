package uk.gov.hmcts.ccd.definition.store.config;

import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfiguration {

    private static final Set<String> PROPERTY_TRIBUNAL_MIGRATION_HOSTS = Set.of(
        "ccd-definition-store-api-postgres-db-v15-aat.postgres.database.azure.com",
        "ccd-definition-store-api-postgres-db-v15-demo.postgres.database.azure.com",
        "ccd-definition-store-api-postgres-db-v15-ithc.postgres.database.azure.com",
        "ccd-definition-store-api-postgres-db-v15-perftest.postgres.database.azure.com"
    );

    @Bean
    public FlywayConfigurationCustomizer flywayCustomizer(
        @Value("${DEFINITION_STORE_DB_HOST:localhost}") String dbHost
    ) {
        return configuration -> configuration.configuration(
            Map.of(
                "flyway.postgresql.transactional.lock", "false",
                "flyway.placeholders.renamePropertyTribunal",
                Boolean.toString(PROPERTY_TRIBUNAL_MIGRATION_HOSTS.contains(dbHost))
            )
        );
    }

}
