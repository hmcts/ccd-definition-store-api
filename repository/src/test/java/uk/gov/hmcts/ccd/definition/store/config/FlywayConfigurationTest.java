package uk.gov.hmcts.ccd.definition.store.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayConfigurationTest {

    @ParameterizedTest
    @CsvSource({
        "ccd-definition-store-api-postgres-db-v15-aat.postgres.database.azure.com, true",
        "ccd-definition-store-api-postgres-db-v15-demo.postgres.database.azure.com, true",
        "ccd-definition-store-api-postgres-db-v15-ithc.postgres.database.azure.com, true",
        "ccd-definition-store-api-postgres-db-v15-perftest.postgres.database.azure.com, true",
        "ccd-definition-store-api-postgres-db-v15-prod.postgres.database.azure.com, false",
        "ccd-definition-store-api-postgres-db-v15-preview.postgres.database.azure.com, false",
        "localhost, false"
    })
    void enablesPropertyTribunalMigrationOnlyForTargetDatabaseHosts(String host, String expected) {
        FluentConfiguration configuration = Flyway.configure();

        new FlywayConfiguration().flywayCustomizer(host).customize(configuration);

        assertThat(configuration.getPlaceholders()).containsEntry("renamePropertyTribunal", expected);
    }
}
