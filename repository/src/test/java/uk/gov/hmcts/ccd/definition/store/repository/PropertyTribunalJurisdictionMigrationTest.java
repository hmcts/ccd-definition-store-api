package uk.gov.hmcts.ccd.definition.store.repository;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import uk.gov.hmcts.ccd.definition.store.config.FlywayConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

class PropertyTribunalJurisdictionMigrationTest {

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");
    private static final String DB_HOST = "ccd-definition-store-api-postgres-db-v15-%s.postgres.database.azure.com";
    private static final String CIVIL_NAME = "Civil Possession";
    private static final String CIVIL_DESCRIPTION = "Civil Possession Jurisdiction";
    private static final String TRIBUNAL_NAME = "Property Tribunal";
    private static final String TRIBUNAL_DESCRIPTION = "Property Tribunal Jurisdiction";

    @BeforeAll
    static void startDatabase() {
        POSTGRES.start();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    @ParameterizedTest
    @CsvSource({"aat, true", "prod, false"})
    void renamesOnlyTheLatestAndUiLinkedPropertyTribunalVersionsInTheRequestedEnvironments(
        String environment, boolean shouldRename
    ) {
        String host = DB_HOST.formatted(environment);
        JdbcTemplate jdbc = prepareDatabase(host);
        insertJurisdiction(jdbc, "PT", 1, CIVIL_NAME, CIVIL_DESCRIPTION);
        insertJurisdiction(jdbc, "PT", 2, CIVIL_NAME, CIVIL_DESCRIPTION);
        insertJurisdiction(jdbc, "PT", 3, CIVIL_NAME, CIVIL_DESCRIPTION);
        insertJurisdiction(jdbc, "PCS", 1, CIVIL_NAME, CIVIL_DESCRIPTION);
        linkUiConfig(jdbc, 2);

        migrate(host);

        String expectedName = shouldRename ? TRIBUNAL_NAME : CIVIL_NAME;
        String expectedDescription = shouldRename ? TRIBUNAL_DESCRIPTION : CIVIL_DESCRIPTION;
        assertJurisdiction(jdbc, "PT", 3, expectedName, expectedDescription);
        assertJurisdiction(jdbc, "PT", 2, expectedName, expectedDescription);
        assertThat(jdbc.queryForObject("""
            SELECT jurisdiction.name FROM public.jurisdiction_ui_config AS ui_config
            JOIN public.jurisdiction ON jurisdiction.id = ui_config.jurisdiction_id
            WHERE jurisdiction.reference = 'PT' AND jurisdiction.version = 2
            """, String.class)).isEqualTo(expectedName);
        assertJurisdiction(jdbc, "PT", 1, CIVIL_NAME, CIVIL_DESCRIPTION);
        assertJurisdiction(jdbc, "PCS", 1, CIVIL_NAME, CIVIL_DESCRIPTION);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM public.jurisdiction", Integer.class)).isEqualTo(4);
    }

    @Test
    void fillsMissingDescriptionsForCurrentAndUiLinkedPropertyTribunalVersions() {
        String host = DB_HOST.formatted("aat");
        JdbcTemplate jdbc = prepareDatabase(host);
        insertJurisdiction(jdbc, "PT", 1, CIVIL_NAME, null);
        insertJurisdiction(jdbc, "PT", 2, CIVIL_NAME, null);
        linkUiConfig(jdbc, 1);

        migrate(host);

        assertJurisdiction(jdbc, "PT", 1, TRIBUNAL_NAME, TRIBUNAL_DESCRIPTION);
        assertJurisdiction(jdbc, "PT", 2, TRIBUNAL_NAME, TRIBUNAL_DESCRIPTION);
    }

    @ParameterizedTest
    @CsvSource({
        "Civil Possession, Property Tribunal Jurisdiction, Property Tribunal, Property Tribunal Jurisdiction",
        "Property Tribunal, Civil Possession Jurisdiction, Property Tribunal, Property Tribunal Jurisdiction",
        "Property Tribunal, , Property Tribunal, Property Tribunal Jurisdiction",
        "Property Tribunal, Property Tribunal Jurisdiction, Property Tribunal, Property Tribunal Jurisdiction",
        "Custom name, Civil Possession Jurisdiction, Custom name, Property Tribunal Jurisdiction",
        "Civil Possession, Custom description, Property Tribunal, Custom description",
        "Custom name, , Custom name, Property Tribunal Jurisdiction",
        "Custom name, Custom description, Custom name, Custom description"
    })
    void correctsEachLabelIndependentlyAndPreservesCustomValues(
        String name, String description, String expectedName, String expectedDescription
    ) {
        String host = DB_HOST.formatted("aat");
        JdbcTemplate jdbc = prepareDatabase(host);
        insertJurisdiction(jdbc, "PT", 1, name, description);
        insertJurisdiction(jdbc, "PT", 2, name, description);
        linkUiConfig(jdbc, 1);

        migrate(host);

        assertJurisdiction(jdbc, "PT", 2, expectedName, expectedDescription);
        assertJurisdiction(jdbc, "PT", 1, expectedName, expectedDescription);
    }

    private JdbcTemplate prepareDatabase(String host) {
        Flyway beforeRename = configuration(host).cleanDisabled(false).target("20261026.8419.2").load();
        beforeRename.clean();
        beforeRename.migrate();
        return new JdbcTemplate(beforeRename.getConfiguration().getDataSource());
    }

    private void migrate(String host) {
        configuration(host).target("20261214.8822.2").load().migrate();
        configuration(host).load().migrate();
    }

    private FluentConfiguration configuration(String host) {
        FluentConfiguration configuration = Flyway.configure().dataSource(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        );
        new FlywayConfiguration().flywayCustomizer(host).customize(configuration);
        return configuration;
    }

    private void insertJurisdiction(JdbcTemplate jdbc, String reference, int version, String name, String description) {
        jdbc.update("""
            INSERT INTO public.jurisdiction (reference, version, name, description, created_at)
            VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
            """, reference, version, name, description);
    }

    private void linkUiConfig(JdbcTemplate jdbc, int version) {
        jdbc.update("""
            INSERT INTO public.jurisdiction_ui_config (shuttered, jurisdiction_id)
            SELECT false, id FROM public.jurisdiction WHERE reference = 'PT' AND version = ?
            """, version);
    }

    private void assertJurisdiction(JdbcTemplate jdbc, String reference, int version, String name, String description) {
        assertThat(jdbc.queryForMap("""
            SELECT name, description FROM public.jurisdiction WHERE reference = ? AND version = ?
            """, reference, version))
            .containsEntry("name", name)
            .containsEntry("description", description);
    }
}
