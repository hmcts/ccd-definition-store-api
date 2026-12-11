package uk.gov.hmcts.ccd.definition.store.excel.parser;


import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;
import uk.gov.hmcts.ccd.definition.store.excel.endpoint.exception.MapperException;
import uk.gov.hmcts.ccd.definition.store.excel.parser.model.DefinitionSheet;
import uk.gov.hmcts.ccd.definition.store.excel.service.ImportServiceImplTest;
import uk.gov.hmcts.ccd.definition.store.excel.validation.SpreadsheetValidator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static uk.gov.hmcts.ccd.definition.store.excel.util.mapper.ColumnName.CASE_TYPES_ORDER;
import static uk.gov.hmcts.ccd.definition.store.excel.util.mapper.ColumnName.ID;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class SpreadsheetParserTest {

    private SpreadsheetParser spreadsheetParser;

    @Mock
    private SpreadsheetValidator spreadsheetValidator;

    @BeforeEach
    void setup() {
        spreadsheetParser = new SpreadsheetParser(spreadsheetValidator);
    }

    @Test
    void shouldParse() throws Exception {
        final InputStream inputStream = getClass().getClassLoader().getResourceAsStream(ImportServiceImplTest.BAD_FILE);

        final Map<String, DefinitionSheet> map = spreadsheetParser.parse(inputStream);
        assertThat(map).hasSize(18);

        assertThat(map.keySet()).containsExactlyInAnyOrder("SearchInputFields", "UserProfile", "CaseField",
            "ComplexTypes", "WorkBasketResultFields", "CaseTypeTab",
            "FixedLists", "CaseEvent", "Jurisdiction",
            "SearchResultFields", "AuthorisationCaseField", "CaseType", "State",
            "AuthorisationCaseType", "AuthorisationComplexType",
            "AuthorisationCaseEvent", "CaseEventFieldRestriction", "Banner"
        );

        final List<String> importWarnings = spreadsheetParser.getImportWarnings();
        assertThat(importWarnings).hasSize(2);

        assertThat(importWarnings).containsExactlyInAnyOrder(
            "CaseField sheet contains DefaultHidden column that will be deprecated. "
                + "Please remove from future Definition imports.",
            "ComplexTypes sheet contains DefaultHidden column that will be deprecated. "
                + "Please remove from future Definition imports."
        );
    }

    @ParameterizedTest
    @CsvSource({
        "CaseType,Name,FORMULA", "CaseType,Name,ERROR",
        "CaseField,Name,FORMULA", "CaseField,Name,ERROR",
        "CaseField,CaseTypesOrder,FORMULA", "CaseField,CaseTypesOrder,ERROR"
    })
    void shouldSkipBlankRowsOutsideCaseTypesOrder(String sheetName, String heading, CellType type) throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading(sheetName, heading)) {
            XSSFCell cell = workbook.getSheetAt(0).createRow(3).createCell(0);
            if (type == CellType.FORMULA) {
                cell.setCellFormula("\"\"");
                workbook.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
                assertThat(cell.getRawValue()).isEmpty();
            } else {
                cell.setCellErrorValue(FormulaError.VALUE.getCode());
                cell.getCTCell().unsetV();
                assertThat(cell.getRawValue()).isNull();
            }

            Map<String, DefinitionSheet> result = parseWorkbook(workbook);

            assertThat(result.get(sheetName).getDataItems()).isEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(value = CellType.class, names = {"FORMULA", "ERROR"})
    void shouldRejectUncachedCaseTypesOrderCells(CellType type) throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", "CaseTypesOrder")) {
            XSSFCell cell = workbook.getSheetAt(0).createRow(3).createCell(0);
            if (type == CellType.FORMULA) {
                cell.setCellFormula("1+1");
            } else {
                cell.setCellErrorValue(FormulaError.VALUE.getCode());
            }
            if (cell.getCTCell().isSetV()) {
                cell.getCTCell().unsetV();
            }
            assertThat(cell.getRawValue()).isNull();

            assertThatThrownBy(() -> parseWorkbook(workbook))
                .isInstanceOf(MapperException.class)
                .hasMessageContainingAll(type.name(), "CaseType", "CaseTypesOrder", "row 4");
        }
    }

    @Test
    void shouldRetainInlineTextRowWithoutRawValue() throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", "ID")) {
            XSSFCell cell = workbook.getSheetAt(0).createRow(3).createCell(0);
            cell.getCTCell().setT(STCellType.INLINE_STR);
            cell.getCTCell().addNewIs().setT("InlineCaseType");
            assertThat(cell.getRawValue()).isNull();

            Map<String, DefinitionSheet> result = parseWorkbook(workbook);

            assertThat(result.get("CaseType").getDataItems()).singleElement().satisfies(item ->
                assertThat(item.getString(ID)).isEqualTo("InlineCaseType"));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "FORMULA,ID,CaseTypesOrder,0", "ERROR,ID,CaseTypesOrder,0",
        "FORMULA,id,caseTypesOrder,0", "ERROR,id,caseTypesOrder,0",
        "FORMULA,ID,CaseTypesOrder,1", "ERROR,ID,CaseTypesOrder,1",
        "FORMULA,id,caseTypesOrder,1", "ERROR,id,caseTypesOrder,1"
    })
    void shouldIdentifyCaseTypeInInvalidOrderError(CellType type, String idHeading, String orderHeading,
                                                  int orderColumn) throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", orderHeading)) {
            int idColumn = 1 - orderColumn;
            var sheet = workbook.getSheetAt(0);
            sheet.getRow(2).createCell(idColumn).setCellValue(idHeading);
            sheet.getRow(2).createCell(orderColumn).setCellValue(orderHeading);
            var row = sheet.createRow(3);
            row.createCell(idColumn).setCellValue("OrderCaseType");
            XSSFCell cell = row.createCell(orderColumn);
            if (type == CellType.FORMULA) {
                cell.setCellFormula("63");
                workbook.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
            } else {
                cell.setCellErrorValue(FormulaError.VALUE.getCode());
            }

            assertThatThrownBy(() -> parseWorkbook(workbook))
                .isInstanceOf(MapperException.class)
                .hasMessageContainingAll(type.name(), "sheet 'CaseType'", "column 'CaseTypesOrder'", "row 4",
                    "case type 'OrderCaseType'", "whole number from 1 to 99");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "63", "99", "1.00000000000000001", "98.99999999999999999",
        "99.00000000000000001"})
    void shouldPreserveExactNumericOrderForValidation(String rawValue) throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", "CaseTypesOrder")) {
            var sheet = workbook.getSheetAt(0);
            sheet.getRow(2).createCell(1).setCellValue("ID");
            var row = sheet.createRow(3);
            XSSFCell cell = row.createCell(0);
            cell.setCellValue(1);
            cell.getCTCell().setV(rawValue);
            var style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat("0"));
            cell.setCellStyle(style);
            row.createCell(1).setCellValue("OrderCaseType");

            Map<String, DefinitionSheet> result = parseWorkbook(workbook);

            assertThat(result.get("CaseType").getDataItems()).singleElement().satisfies(item -> {
                assertThat(item.getId()).isEqualTo("OrderCaseType");
                assertThat(item.getString(CASE_TYPES_ORDER)).isEqualTo(rawValue);
            });
        }
    }

    @Test
    void shouldSkipEmptyInlineTextRow() throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", "ID")) {
            XSSFCell cell = workbook.getSheetAt(0).createRow(3).createCell(0);
            cell.getCTCell().setT(STCellType.INLINE_STR);
            cell.getCTCell().addNewIs().setT("");
            assertThat(cell.getRawValue()).isNull();

            assertThat(parseWorkbook(workbook).get("CaseType").getDataItems()).isEmpty();
        }
    }

    @Test
    void shouldIgnoreUncachedFormulaBeyondHeadings() throws Exception {
        try (XSSFWorkbook workbook = workbookWithHeading("CaseType", "CaseTypesOrder")) {
            XSSFCell cell = workbook.getSheetAt(0).createRow(3).createCell(2);
            cell.setCellFormula("63");
            assertThat(cell.getRawValue()).isNull();

            assertThat(parseWorkbook(workbook).get("CaseType").getDataItems()).isEmpty();
        }
    }

    private XSSFWorkbook workbookWithHeading(String sheetName, String heading) {
        XSSFWorkbook workbook = new XSSFWorkbook();
        var sheet = workbook.createSheet(sheetName);
        sheet.createRow(0).createCell(0).setCellValue(sheetName);
        sheet.createRow(2).createCell(0).setCellValue(heading);
        return workbook;
    }

    private Map<String, DefinitionSheet> parseWorkbook(XSSFWorkbook workbook) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        workbook.write(output);
        return spreadsheetParser.parse(new ByteArrayInputStream(output.toByteArray()));
    }

    /**
     * Helps test coverage.
     */
    @Test
    void shouldFail_whenInvalidInputStream() throws Exception {
        assertThrows(NullPointerException.class, () -> {
            final InputStream inputStream = null;
            spreadsheetParser.parse(inputStream);
        });
    }
}
