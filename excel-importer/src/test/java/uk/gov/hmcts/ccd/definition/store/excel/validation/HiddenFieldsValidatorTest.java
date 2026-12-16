package uk.gov.hmcts.ccd.definition.store.excel.validation;

import uk.gov.hmcts.ccd.definition.store.excel.endpoint.exception.MapperException;
import uk.gov.hmcts.ccd.definition.store.excel.parser.model.DefinitionDataItem;
import uk.gov.hmcts.ccd.definition.store.excel.parser.model.DefinitionSheet;
import uk.gov.hmcts.ccd.definition.store.excel.util.mapper.ColumnName;
import uk.gov.hmcts.ccd.definition.store.excel.util.mapper.SheetName;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HiddenFieldsValidatorTest {

    private HiddenFieldsValidator validator = new HiddenFieldsValidator();
    private Map<String, DefinitionSheet> definitionSheets;

    @BeforeEach
    void setup() {
        definitionSheets = new LinkedHashMap<>();
    }

    @Test
    void shouldCollectBulkValidationErrorsInSheetOrder() {
        DefinitionSheet complexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        addDefinitionSheet(SheetName.CASE_FIELD);
        addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);

        DefinitionDataItem first = invalidComplexType("First", "bad-1");
        DefinitionDataItem second = invalidComplexType("Second", "bad-2");
        complexTypes.addDataItem(first);
        complexTypes.addDataItem(second);

        MapperException exception = assertThrows(MapperException.class,
            () -> validator.validateComplexTypesHiddenFields(
                List.of(List.of(first), List.of(second)), definitionSheets));

        assertThat(exception.getMessage(), is(
            "Invalid value 'bad-1' is found in column 'RetainHiddenValue' in the sheet 'ComplexTypes'\n"
                + "Invalid value 'bad-2' is found in column 'RetainHiddenValue' in the sheet 'ComplexTypes'"));
    }

    @Test
    void shouldValidateBulkComplexTypes_whenRetainedFieldsAreConfiguredAndOthersAreNotRetained() {
        final DefinitionSheet complexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        final DefinitionDataItem retained = complexTypeItem("RetainedType", Boolean.TRUE);
        final DefinitionDataItem notRetained = complexTypeItem("PlainType", Boolean.FALSE);
        complexTypes.addDataItem(retained);
        complexTypes.addDataItem(notRetained);
        addCaseFieldUsingType("retainedField", "RetainedType", Boolean.TRUE);

        validator.validateComplexTypesHiddenFields(List.of(List.of(retained), List.of(notRetained)),
            definitionSheets);
    }

    @Test
    void shouldReportOnlyMisconfiguredRetainedComplexTypes_whenValidatingInBulk() {
        final DefinitionSheet complexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        final DefinitionDataItem valid = complexTypeItem("ValidType", Boolean.TRUE);
        final DefinitionDataItem misconfigured = complexTypeItem("MisconfiguredType", Boolean.TRUE);
        final DefinitionDataItem notRetained = complexTypeItem("PlainType", Boolean.FALSE);
        complexTypes.addDataItem(valid);
        complexTypes.addDataItem(misconfigured);
        complexTypes.addDataItem(notRetained);
        addCaseFieldUsingType("validField", "ValidType", Boolean.TRUE);
        addCaseFieldUsingType("misconfiguredField", "MisconfiguredType", Boolean.FALSE);

        MapperException exception = assertThrows(MapperException.class,
            () -> validator.validateComplexTypesHiddenFields(
                List.of(List.of(valid, misconfigured), List.of(notRetained)), definitionSheets));

        assertThat(exception.getMessage(), is("'retainHiddenValue' has been incorrectly configured or is invalid "
            + "for fieldID ['misconfiguredField'] on ['CaseEventToFields']"));
    }

    private DefinitionDataItem complexTypeItem(String id, Boolean retainHiddenValue) {
        DefinitionDataItem item = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        item.addAttribute(ColumnName.ID, id);
        item.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        item.addAttribute(ColumnName.FIELD_TYPE, "Text");
        item.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, retainHiddenValue);
        return item;
    }

    private void addCaseFieldUsingType(String caseFieldId, String fieldType, Boolean eventRetainHiddenValue) {
        DefinitionSheet caseFields = definitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem caseField = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        caseField.addAttribute(ColumnName.ID, caseFieldId);
        caseField.addAttribute(ColumnName.FIELD_TYPE, fieldType);
        caseFields.addDataItem(caseField);

        final DefinitionSheet caseEventToFields = definitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem eventField = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        eventField.addAttribute(ColumnName.CASE_FIELD_ID, caseFieldId);
        eventField.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, eventRetainHiddenValue);
        eventField.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        caseEventToFields.addDataItem(eventField);
    }

    @Test
    void shouldFail_whenNoShowConditionInCaseEventToFields() {
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");

        MapperException exception = assertThrows(MapperException.class,
                () -> validator.parseHiddenFields(definitionDataItem));
        assertThat(exception.getMessage(), is("'retainHiddenValue' can only be configured for a field that uses a "
                + "showCondition. Field ['fieldId'] on ['CaseEventToFields'] does not use a showCondition"));
    }

    @Test
    void shouldValidate_ForCaseEventToFields() {
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");

        assertTrue(validator.parseHiddenFields(definitionDataItem));
    }

    @Test
    void shouldFail_whenInvalidBoolean() {
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, "blah");
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");

        MapperException exception = assertThrows(MapperException.class,
                () -> validator.parseHiddenFields(definitionDataItem));
        assertThat(exception.getMessage(), is(
                "Invalid value 'blah' is found in column 'RetainHiddenValue' in the sheet 'CaseEventToFields'"));
    }

    @Test
    void shouldValidate_ForComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));

    }

    @Test
    void shouldFail_whenRetainHiddenValueIsFalseInCaseEventToFieldsButTrueForComplexTypes() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        MapperException exception = assertThrows(MapperException.class,
                () -> validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
        assertThat(exception.getMessage(), is("'retainHiddenValue' has been incorrectly configured or is invalid "
                + "for fieldID ['fieldId'] on ['CaseEventToFields']"));
    }

    @Test
    void shouldValidate_whenMultipleReferencesOfCaseFieldsInCaseEvents() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, true);
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldValidate_whenMultipleReferencesOfDifferentCaseFieldsInCaseEvents() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem4 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem4.addAttribute(ColumnName.CASE_FIELD_ID, "fieldIdTwo");
        definitionDataItem4.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem4.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem4);

        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, true);
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem5 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem5.addAttribute(ColumnName.ID, "fieldIdTwo");
        definitionDataItem5.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem5);

        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldValidate_whenMultipleReferencesOfDifferentCaseFieldsInCaseEventsForNestedComplex() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldIdNested");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexTypeNested");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        DefinitionDataItem definitionDataItem6 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem6.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem6.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem6.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem6.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem6.addAttribute(ColumnName.FIELD_TYPE, "ComplexTypeNested");
        sheetComplexTypes.addDataItem(definitionDataItem6);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem4 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem4.addAttribute(ColumnName.CASE_FIELD_ID, "fieldIdTwo");
        definitionDataItem4.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem4.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem4);

        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, true);
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem5 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem5.addAttribute(ColumnName.ID, "fieldIdTwo");
        definitionDataItem5.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem5);

        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldValidate_whenMultipleReferencesOfDifferentCaseFieldsInCaseEventsCollection() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem4 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem4.addAttribute(ColumnName.CASE_FIELD_ID, "fieldIdTwo");
        definitionDataItem4.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem4.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem4);

        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldIdTwo");
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, true);
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        DefinitionDataItem definitionDataItem5 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem5.addAttribute(ColumnName.ID, "fieldIdTwo");
        definitionDataItem5.addAttribute(ColumnName.FIELD_TYPE_PARAMETER, "ComplexType");
        definitionDataItem5.addAttribute(ColumnName.FIELD_TYPE, "Collection");
        sheetCF.addDataItem(definitionDataItem5);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldValidate_whenMultipleReferencesOfDifferentCaseFieldsInCaseEvents2() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        DefinitionDataItem definitionDataItem4 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem4.addAttribute(ColumnName.CASE_FIELD_ID, "fieldIdTwo");
        definitionDataItem4.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem4.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem4);

        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, true);
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem5 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem5.addAttribute(ColumnName.ID, "fieldIdTwo");
        definitionDataItem5.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem5);

        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldValidate_whenCaseFieldsInCaseEventHasNoShowConditionOrRetainHiddenValue() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertFalse(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldFail_whenCaseFieldsInCaseEventHasRetainHiddenValueOfNullAtTopLevel() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.FIELD_TYPE, "Text");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        MapperException ex = assertThrows(MapperException.class,
                () -> validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
        assertThat(ex.getMessage(), is("'retainHiddenValue' has been incorrectly configured or is invalid "
                + "for fieldID ['fieldId'] on ['CaseEventToFields']"));
    }

    @Test
    void shouldValidate_whenCaseFieldsInCaseEventHasRetainHiddenValueOfNull() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        sheetCETF.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertFalse(validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
    }

    @Test
    void shouldFail_whenRetainHiddenValueIsNotABooleanForSubFieldsOfComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, "blah");
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        MapperException ex = assertThrows(MapperException.class,
                () -> validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
        assertThat(ex.getMessage(),
                is("Invalid value 'blah' is found in column 'RetainHiddenValue' in the sheet 'ComplexTypes'"));
    }

    @Test
    void shouldValidate_ForCaseEventComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertFalse(validator.parseCaseEventComplexTypesHiddenFields(definitionDataItem, definitionSheets));

    }

    @Test
    void shouldValidateTrue_ForCaseEventComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertTrue(validator.parseCaseEventComplexTypesHiddenFields(definitionDataItem, definitionSheets));

    }

    @Test
    void shouldValidateToNull_ForCaseEventComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertNull(validator.parseCaseEventComplexTypesHiddenFields(definitionDataItem, definitionSheets));

    }

    @Test
    void shouldValidateToFalse_ForCaseEventComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        assertFalse(validator.parseCaseEventComplexTypesHiddenFields(definitionDataItem, definitionSheets));

    }

    @Test
    void shouldFail_whenRetainHiddenValueIsInvalid() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.CASE_EVENT_TO_COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, "blah");
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.FALSE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "x=yes");
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "ComplexTypeFieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        MapperException ex = assertThrows(MapperException.class,
                () -> validator.parseComplexTypesHiddenFields(definitionDataItem, definitionSheets));
        assertThat(ex.getMessage(),
                is("Invalid value 'blah' is found in column "
                        + "'RetainHiddenValue' in the sheet 'EventToComplexTypes'"));
    }

    @Test
    void shouldFail_whenRetainHiddenValueIsNotSetForComplexType() {

        final DefinitionSheet sheetJ = addDefinitionSheet(SheetName.JURISDICTION);
        addDataItem(sheetJ);

        final DefinitionSheet sheetCT = addDefinitionSheet(SheetName.CASE_TYPE);
        addDataItem(sheetCT);

        final DefinitionSheet sheetEventComplexTypes = addDefinitionSheet(SheetName.CASE_EVENT_TO_COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem = new DefinitionDataItem(SheetName.CASE_EVENT_TO_COMPLEX_TYPES.getName());
        definitionDataItem.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem.addAttribute(ColumnName.ID, "ComplexType");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        definitionDataItem.addAttribute(ColumnName.FIELD_SHOW_CONDITION, "abc=123");
        definitionDataItem.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetEventComplexTypes.addDataItem(definitionDataItem);

        final DefinitionSheet sheetComplexTypes = addDefinitionSheet(SheetName.COMPLEX_TYPES);
        DefinitionDataItem definitionDataItem3 = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        definitionDataItem3.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem3.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        definitionDataItem3.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem3.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        definitionDataItem3.addAttribute(ColumnName.FIELD_TYPE, "Text");
        definitionDataItem3.addAttribute(ColumnName.ID, "ComplexType");
        sheetComplexTypes.addDataItem(definitionDataItem3);

        final DefinitionSheet sheetCETF = addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS);
        DefinitionDataItem definitionDataItem1 = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        definitionDataItem1.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        definitionDataItem1.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, Boolean.TRUE);
        definitionDataItem1.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        definitionDataItem1.addAttribute(ColumnName.CASE_EVENT_ID, "eventId");
        sheetCETF.addDataItem(definitionDataItem1);

        final DefinitionSheet sheetCF = addDefinitionSheet(SheetName.CASE_FIELD);
        DefinitionDataItem definitionDataItem2 = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        definitionDataItem2.addAttribute(ColumnName.ID, "fieldId");
        definitionDataItem2.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        sheetCF.addDataItem(definitionDataItem2);

        addDefinitionSheet(SheetName.FIXED_LISTS);

        MapperException ex = assertThrows(MapperException.class,
                () -> validator.parseCaseEventComplexTypesHiddenFields(definitionDataItem, definitionSheets));

        assertThat(ex.getMessage(),
                is("'retainHiddenValue' on CaseEventToComplexTypes can only be configured for a field that "
                        + "uses a showCondition. Field ['ComplexTypeFieldId'] on ['CaseEventToFields'] does not use "
                        + "a showCondition"));

    }

    @Test
    void shouldValidateToNull_whenRetainHiddenValueIsNotSetForComplexType() {
        final DefinitionDataItem complexType = complexTypesRow(null);
        addSheetsWithOneCaseField(complexType, "abc=123");

        assertThat(validator.parseComplexTypesHiddenFields(complexType, definitionSheets)).isNull();
    }

    @Test
    void shouldValidateToFalse_whenRetainHiddenValueIsFalseForComplexTypeWithNoShowConditionInCaseEvent() {
        final DefinitionDataItem complexType = complexTypesRow(Boolean.FALSE);
        addSheetsWithOneCaseField(complexType, null);

        assertThat(validator.parseComplexTypesHiddenFields(complexType, definitionSheets)).isFalse();
    }

    @Test
    void shouldValidateToFalse_whenRetainHiddenValueIsFalseForComplexTypeAndCaseFieldSheetIsMissing() {
        final DefinitionDataItem complexType = complexTypesRow(Boolean.FALSE);
        definitionSheets.put(SheetName.COMPLEX_TYPES.getName(), new DefinitionSheet());

        assertThat(validator.parseComplexTypesHiddenFields(complexType, definitionSheets)).isFalse();
    }

    private DefinitionDataItem complexTypesRow(Boolean retainHiddenValue) {
        DefinitionDataItem item = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        if (retainHiddenValue != null) {
            item.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, retainHiddenValue);
        }
        item.addAttribute(ColumnName.FIELD_SHOW_CONDITION, null);
        item.addAttribute(ColumnName.CASE_FIELD_ID, "ComplexTypeFieldId");
        item.addAttribute(ColumnName.LIST_ELEMENT_CODE, "");
        item.addAttribute(ColumnName.ID, "ComplexType");
        item.addAttribute(ColumnName.FIELD_TYPE, "Text");
        return item;
    }

    private void addSheetsWithOneCaseField(DefinitionDataItem complexType,
                                           String cetfShowCondition) {
        addDefinitionSheet(SheetName.COMPLEX_TYPES).addDataItem(complexType);

        DefinitionDataItem cetf = new DefinitionDataItem(SheetName.CASE_EVENT_TO_FIELDS.getName());
        cetf.addAttribute(ColumnName.CASE_FIELD_ID, "fieldId");
        cetf.addAttribute(ColumnName.FIELD_SHOW_CONDITION, cetfShowCondition);
        cetf.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, null);
        addDefinitionSheet(SheetName.CASE_EVENT_TO_FIELDS).addDataItem(cetf);

        DefinitionDataItem cf = new DefinitionDataItem(SheetName.CASE_FIELD.getName());
        cf.addAttribute(ColumnName.ID, "fieldId");
        cf.addAttribute(ColumnName.FIELD_TYPE, "ComplexType");
        addDefinitionSheet(SheetName.CASE_FIELD).addDataItem(cf);

        addDefinitionSheet(SheetName.FIXED_LISTS);
    }

    private DefinitionSheet definitionSheet(SheetName sheetName) {
        DefinitionSheet sheet = definitionSheets.get(sheetName.getName());
        return sheet != null ? sheet : addDefinitionSheet(sheetName);
    }

    private DefinitionSheet addDefinitionSheet(SheetName sheetName) {
        final DefinitionSheet sheet = new DefinitionSheet();
        sheet.setName(sheetName.toString());
        definitionSheets.put(sheetName.getName(), sheet);
        return sheet;
    }

    private DefinitionDataItem invalidComplexType(String id, String retainHiddenValue) {
        DefinitionDataItem item = new DefinitionDataItem(SheetName.COMPLEX_TYPES.getName());
        item.addAttribute(ColumnName.ID, id);
        item.addAttribute(ColumnName.RETAIN_HIDDEN_VALUE, retainHiddenValue);
        return item;
    }

    private void addDataItem(final DefinitionSheet sheetCT) {
        sheetCT.addDataItem(new DefinitionDataItem("ngitb"));
    }

}
