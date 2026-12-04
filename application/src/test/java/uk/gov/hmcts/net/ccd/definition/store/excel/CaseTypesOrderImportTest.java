package uk.gov.hmcts.net.ccd.definition.store.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import uk.gov.hmcts.ccd.definition.store.excel.endpoint.ImportController;
import uk.gov.hmcts.ccd.definition.store.repository.AccessProfileRepository;
import uk.gov.hmcts.ccd.definition.store.repository.SecurityClassification;
import uk.gov.hmcts.ccd.definition.store.repository.entity.AccessProfileEntity;
import uk.gov.hmcts.net.ccd.definition.store.BaseTest;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

@TestPropertySource(properties = {"ccd.authorised.services=ccd_data"})
@Transactional
class CaseTypesOrderImportTest extends BaseTest {

    private static final String SAMPLE = "/CCD_TestDefinition_CaseTypesOrder.xlsx";
    private static final String CASE_TYPE = "TestAddressBookCase";
    private static final String SECOND_CASE_TYPE = "TestComplexAddressBookCase";

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private AccessProfileRepository accessProfileRepository;

    private final List<UUID> importJobIds = new ArrayList<>();

    @AfterEach
    void cleanImportJobs() {
        // Import jobs commit independently of the test transaction and must be deleted independently too.
        TransactionTemplate cleanup = new TransactionTemplate(transactionManager);
        cleanup.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        cleanup.executeWithoutResult(status -> importJobIds.forEach(
            id -> jdbcTemplate.update("DELETE FROM import_jobs WHERE id = ?", id)));
    }

    @Test
    void shouldImportSampleWithPopulatedAndMissingCaseTypesOrders() throws Exception {
        assertSuccessfulImport(readWorkbook(SAMPLE));

        assertThat(persistedOrder(CASE_TYPE)).isEqualTo(42);
        assertThat(persistedOrder(SECOND_CASE_TYPE)).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 42, 99})
    void shouldPersistNumericCaseTypesOrder(int order) throws Exception {
        assertSuccessfulImport(workbookWithOrder(order));

        assertThat(persistedOrder(CASE_TYPE)).isEqualTo(order);
        assertThat(persistedOrder(SECOND_CASE_TYPE)).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void shouldImportAllBlankCaseTypesOrders(String order) throws Exception {
        assertSuccessfulImport(workbookWithOrder(order));

        assertThat(persistedOrder(CASE_TYPE)).isNull();
        assertThat(persistedOrder(SECOND_CASE_TYPE)).isNull();
    }

    @Test
    void shouldImportLegacyWorkbookWithoutCaseTypesOrderColumn() throws Exception {
        assertSuccessfulImport(readWorkbook(EXCEL_FILE_CCD_DEFINITION));

        assertThat(persistedOrder(CASE_TYPE)).isNull();
        assertThat(persistedOrder(SECOND_CASE_TYPE)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"text", "-1", "0", "100", "1.5", "2147483648"})
    void shouldRejectInvalidOrderWithoutCreatingCaseTypeVersion(String order) throws Exception {
        assertInvalidOrderDoesNotCreateVersion(order);
    }

    @ParameterizedTest
    @ValueSource(doubles = {1.5, 1.0000000000000002, 98.99999999999999, 99.00000000000001})
    void shouldRejectNumericFractionEvenWhenCellFormatRoundsToWholeNumber(double order) throws Exception {
        assertInvalidOrderDoesNotCreateVersion(order);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.00000000000000001", "98.99999999999999999", "99.00000000000000001"})
    void shouldRejectStoredFractionsWithoutLosingPrecision(String order) throws Exception {
        assertSuccessfulImport(readWorkbook(SAMPLE));
        final List<Map<String, Object>> before = persistedCaseTypes();
        byte[] bytes;
        try (InputStream input = new ClassPathResource(SAMPLE, getClass()).getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(input);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            workbook.getSheet("CaseType").getRow(3).getCell(9).getCTCell().setV(order);
            workbook.write(output);
            bytes = output.toByteArray();
        }

        MockHttpServletResponse response = importWorkbook(bytes);

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("CaseTypesOrder", CASE_TYPE, order);
        assertThat(persistedCaseTypes()).isEqualTo(before);
    }

    @ParameterizedTest
    @CsvSource({"FORMULA,ID", "FORMULA,id", "ERROR,ID", "ERROR,id"})
    void shouldRejectInvalidFirstCellAndIdentifyCaseType(CellType type, String idHeading) throws Exception {
        assertSuccessfulImport(readWorkbook(SAMPLE));
        List<Map<String, Object>> before = persistedCaseTypes();

        MockHttpServletResponse response = importWorkbook(workbookWithInvalidFirstOrderCell(type, idHeading));

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("CaseType", "CaseTypesOrder", "row 4", CASE_TYPE,
            type.name());
        assertThat(persistedCaseTypes()).isEqualTo(before);
    }

    @ParameterizedTest
    @EnumSource(value = CellType.class, names = {"FORMULA", "ERROR"})
    void shouldRejectUnsupportedCellWithoutChangingPreviousVersion(CellType type) throws Exception {
        assertSuccessfulImport(readWorkbook(SAMPLE));
        List<Map<String, Object>> before = persistedCaseTypes();

        MockHttpServletResponse response = importWorkbook(workbookWithOrder(type));

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("CaseType", "CaseTypesOrder", "row 4", CASE_TYPE,
            type.name());
        assertThat(persistedCaseTypes()).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldImportSharedArtifactAndFilterByConfiguredOrder(boolean filtered) throws Exception {
        String resource = "/uk/gov/hmcts/ccd/test_definitions/excel/BEFTA_Master_Definition.xlsx";
        var resourceUrl = getClass().getResource(resource);
        assertThat(resourceUrl).isNotNull();
        assertThat(resourceUrl.toExternalForm()).contains("ccd-test-definitions");
        assertThat(resourceUrl.getProtocol()).isEqualTo("jar");
        String roles = "/uk/gov/hmcts/ccd/test_definitions/ccd-roles.json";
        for (var role : mapper.readTree(readWorkbook(roles))) {
            AccessProfileEntity profile = new AccessProfileEntity();
            profile.setReference(role.get("role").asText());
            profile.setName(role.get("role").asText());
            profile.setSecurityClassification(SecurityClassification.valueOf(
                role.get("security_classification").asText()));
            accessProfileRepository.save(profile);
        }
        assertSuccessfulImport(readWorkbook(resource));
        var request = get("/api/data/jurisdictions").param("caseTypeOrder", "63")
            .header(AUTHORIZATION, "Bearer testUser");
        if (filtered) {
            request.param("ids", "BEFTA_MASTER");
        }

        var response = mockMvc.perform(request).andReturn().getResponse();

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        var jurisdictions = mapper.readTree(response.getContentAsString());
        var master = java.util.stream.StreamSupport.stream(jurisdictions.spliterator(), false)
            .filter(item -> "BEFTA_MASTER".equals(item.get("id").asText())).findFirst().orElseThrow();
        assertThat(master.get("case_types")).extracting(item ->
            tuple(item.get("id").asText(), item.get("name").asText(), item.get("caseTypesOrder").intValue()))
            .containsExactly(tuple("FT_MasterCaseType", "FT-All Field Data Types", 63),
                tuple("FT_ComplexCollectionComplex", "FT-Complex in Coll in Complex", 63));
    }

    @Test
    void shouldImportGeneratedWorkbookWithMissingOrderAndReorderedKeys() throws Exception {
        byte[] bytes;
        try (InputStream input = new ClassPathResource(SAMPLE, getClass()).getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(input);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var rows = new uk.gov.hmcts.befta.dse.ccd.definition.converter.SheetReader()
                .transformToJson(workbook.getSheet("CaseType"));
            assertThat(rows).hasSize(2);
            ((com.fasterxml.jackson.databind.node.ObjectNode) rows.get(0)).remove("CaseTypesOrder");
            var second = mapper.createObjectNode();
            second.set("Name", rows.get(1).get("Name"));
            second.setAll((com.fasterxml.jackson.databind.node.ObjectNode) rows.get(1));
            second.put("CaseTypesOrder", 63);
            rows.set(1, second);
            workbook.removeSheetAt(workbook.getSheetIndex("CaseType"));
            new uk.gov.hmcts.befta.dse.ccd.definition.converter.SheetWriter()
                .addSheetToXlxs(workbook, "CaseType", rows);
            workbook.write(output);
            bytes = output.toByteArray();
        }

        assertSuccessfulImport(bytes);

        assertThat(persistedOrder(CASE_TYPE)).isNull();
        assertThat(persistedOrder(SECOND_CASE_TYPE)).isEqualTo(63);
    }

    private void assertInvalidOrderDoesNotCreateVersion(Object order) throws Exception {
        assertSuccessfulImport(readWorkbook(SAMPLE));
        List<Map<String, Object>> before = persistedCaseTypes();

        MockHttpServletResponse response = importWorkbook(workbookWithOrder(order));

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains(
            "CaseType", "CaseTypesOrder", CASE_TYPE, order.toString());
        assertThat(persistedCaseTypes()).isEqualTo(before);
    }

    private Integer persistedOrder(String reference) {
        return jdbcTemplate.queryForObject(
            "SELECT case_types_order FROM case_type WHERE reference = ? ORDER BY version DESC LIMIT 1",
            Integer.class, reference);
    }

    private List<Map<String, Object>> persistedCaseTypes() {
        return jdbcTemplate.queryForList("SELECT reference, version, case_types_order FROM case_type ORDER BY id");
    }

    private void assertSuccessfulImport(byte[] workbook) throws Exception {
        stubFor(put(urlEqualTo("/dictionary")).willReturn(ok()));
        MockHttpServletResponse response = importWorkbook(workbook);
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    }

    private MockHttpServletResponse importWorkbook(byte[] workbook) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", workbook);
        MockHttpServletResponse response = mockMvc.perform(multipart(IMPORT_URL).file(file)
            .header(AUTHORIZATION, "Bearer testUser"))
            .andReturn().getResponse();
        String jobId = response.getHeader(ImportController.IMPORT_JOB_ID_HEADER);
        if (jobId != null) {
            importJobIds.add(UUID.fromString(jobId));
        }
        return response;
    }

    private byte[] readWorkbook(String resource) throws Exception {
        try (InputStream input = new ClassPathResource(resource, getClass()).getInputStream()) {
            return input.readAllBytes();
        }
    }

    private byte[] workbookWithInvalidFirstOrderCell(CellType type, String idHeading) throws Exception {
        try (InputStream input = new ClassPathResource(SAMPLE, getClass()).getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(input);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.getSheet("CaseType");
            sheet.getRow(2).getCell(0).setCellValue("CaseTypesOrder");
            sheet.getRow(2).getCell(2).setCellValue(idHeading);
            sheet.getRow(2).getCell(9).setCellValue("LiveFrom");
            for (int i = 3; i <= sheet.getLastRowNum(); i++) {
                var row = sheet.getRow(i);
                if (row != null && row.getCell(0) != null && row.getCell(0).getCellType() == CellType.NUMERIC) {
                    double date = row.getCell(0).getNumericCellValue();
                    CellStyle dateStyle = row.getCell(0).getCellStyle();
                    var dateCell = row.getCell(9, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
                    dateCell.setCellValue(date);
                    dateCell.setCellStyle(dateStyle);
                    row.getCell(0).setBlank();
                }
            }
            var cell = sheet.getRow(3).getCell(0);
            if (type == CellType.FORMULA) {
                cell.setCellFormula("63");
                assertThat(cell.getRawValue()).as("Formula must have no cached result").isNull();
            } else {
                cell.setCellErrorValue(FormulaError.DIV0.getCode());
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private byte[] workbookWithOrder(Object value) throws Exception {
        try (InputStream input = new ClassPathResource(SAMPLE, getClass()).getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(input);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Row row = workbook.getSheet("CaseType").getRow(3);
            Cell cell = row.getCell(9);
            if (value == null) {
                row.removeCell(cell);
            } else if (value == CellType.FORMULA) {
                cell.setCellFormula("63");
                workbook.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
            } else if (value == CellType.ERROR) {
                cell.setCellErrorValue(FormulaError.DIV0.getCode());
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
                CellStyle style = workbook.createCellStyle();
                style.setDataFormat(workbook.createDataFormat().getFormat("0"));
                cell.setCellStyle(style);
            } else {
                cell.setCellValue(value.toString());
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }
}
