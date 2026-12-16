package uk.gov.hmcts.ccd.definition.store.excel.parser.model;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import uk.gov.hmcts.ccd.definition.store.excel.endpoint.exception.MapperException;
import uk.gov.hmcts.ccd.definition.store.excel.util.mapper.ColumnName;
import uk.gov.hmcts.ccd.definition.store.excel.util.mapper.SheetName;
import uk.gov.hmcts.ccd.definition.store.repository.DisplayContext;
import uk.gov.hmcts.ccd.definition.store.repository.SecurityClassification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.apache.commons.lang3.StringUtils.isBlank;

public class DefinitionDataItem {

    private static final int COLUMN_COUNT = ColumnName.values().length;
    private static final Map<String, ColumnName> COLUMN_NAMES = columnNames();

    private final String sheetName;
    private final SheetName sheet;
    private final List<Object> attributes;
    private final byte[] attributeIndexes;

    private static final String NO_COLUMN = "Couldn't find the column %s in the sheet %s";
    private static final String INVALID_VALUE_COLUMN = "Invalid value '%s' is found in column '%s' in the sheet '%s'";
    private static final String
        INVALID_OR_BLANK_COLUMN =
        "There's a missing value in the column '%s' or invalid value in the sheet '%s'";

    public DefinitionDataItem(String sheetName) {
        this.sheetName = sheetName;
        this.sheet = SheetName.forName(sheetName);
        attributes = new ArrayList<>();
        attributeIndexes = new byte[COLUMN_COUNT];
    }

    public void addAttribute(ColumnName columnName, Object value) {
        int ordinal = columnName.ordinal();
        if (attributeIndexes[ordinal] == 0) {
            attributes.add(value);
            attributeIndexes[ordinal] = (byte) attributes.size();
        }
    }

    public void addAttribute(String key, Object value) {
        ColumnName columnName = COLUMN_NAMES.get(key.toLowerCase(Locale.ENGLISH));
        if (columnName != null) {
            addAttribute(columnName, value);
        }
    }

    public Object findAttribute(ColumnName columnName) {
        final String name = columnName.toString();
        int attributeIndex = Byte.toUnsignedInt(attributeIndexes[columnName.ordinal()]);
        final Object result = attributeIndex == 0 ? null : attributes.get(attributeIndex - 1);

        if (ColumnName.isRequired(sheet, columnName)) {
            if (result == null) {
                throw new MapperException(String.format(NO_COLUMN, name, sheetName));
            }
            if (isBlank(result.toString())) {
                throw new MapperException(String.format(INVALID_OR_BLANK_COLUMN, name, sheetName));
            }
        }
        return result;
    }

    private static Map<String, ColumnName> columnNames() {
        Map<String, ColumnName> columnNames = new HashMap<>();
        for (ColumnName columnName : ColumnName.values()) {
            columnNames.put(columnName.toString().toLowerCase(Locale.ENGLISH), columnName);
            for (String alias : columnName.getAliases()) {
                columnNames.put(alias.toLowerCase(Locale.ENGLISH), columnName);
            }
        }
        return columnNames;
    }

    public String getString(ColumnName columnName) {
        final Object attribute = findAttribute(columnName);
        if (attribute == null) {
            return null;
        } else {
            return StringUtils.trim(attribute.toString());
        }
    }

    public Integer getInteger(ColumnName columnName) {
        final String attribute = getString(columnName);
        if (attribute == null) {
            return null;
        } else {
            if (NumberUtils.isCreatable(attribute)) {
                return NumberUtils.createDouble(attribute).intValue();
            } else {
                throw new MapperException(String.format(INVALID_VALUE_COLUMN, attribute, columnName, sheetName));
            }
        }
    }

    public BigDecimal getBigDecimal(ColumnName columnName) {
        final String attribute = getString(columnName);
        if (attribute == null) {
            return null;
        } else {
            if (NumberUtils.isCreatable(attribute)) {
                return BigDecimal.valueOf(NumberUtils.createDouble(attribute));
            } else {
                throw new MapperException(String.format(INVALID_VALUE_COLUMN, attribute, columnName, sheetName));
            }
        }
    }

    public Date getDate(ColumnName columnName) {
        final Object attribute = findAttribute(columnName);
        if (attribute == null) {
            return null;
        } else {
            if (attribute instanceof Date) {
                return (Date) attribute;
            } else {
                throw new MapperException(String.format(INVALID_VALUE_COLUMN, attribute, columnName, sheetName));
            }
        }
    }

    public LocalDate getLocalDate(ColumnName columnName) {
        final Date date = getDate(columnName);

        if (null == date) {
            return null;
        }

        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public Boolean getBoolean(ColumnName columnName) {
        final Object attribute = findAttribute(columnName);
        if (attribute == null) {
            return null;
        } else {
            switch (attribute.toString().toLowerCase(Locale.ENGLISH)) {
                case "yes":
                case "y":
                case "t":
                case "true":
                    return true;
                case "no":
                case "n":
                case "false":
                case "f":
                    return false;
                default:
                    throw new MapperException(String.format(INVALID_VALUE_COLUMN, attribute, columnName, sheetName));
            }
        }
    }

    public boolean getBooleanOrDefault(ColumnName columnName, boolean defaultValue) {
        return Optional.ofNullable(getBoolean(columnName)).orElse(defaultValue);
    }

    public SecurityClassificationColumn getSecurityClassification() {
        final String securityClassificationString = getString(ColumnName.SECURITY_CLASSIFICATION);
        final SecurityClassification securityClassification;
        try {
            securityClassification =
                securityClassificationString != null
                    ? SecurityClassification.valueOf(securityClassificationString.toUpperCase()) :
                    null;
            return new SecurityClassificationColumn(securityClassificationString, securityClassification);
        } catch (IllegalArgumentException e) {
            // SecurityClassification field on returned object will be null
            return new SecurityClassificationColumn(securityClassificationString, null);
        }
    }

    public DisplayContextColumn getDisplayContext() {
        final String displayContextString = getString(ColumnName.DISPLAY_CONTEXT);
        final DisplayContext displayContext;
        try {
            displayContext =
                displayContextString != null ? DisplayContext.valueOf(displayContextString.toUpperCase()) : null;
            return new DisplayContextColumn(displayContextString, displayContext);
        } catch (IllegalArgumentException e) {
            return new DisplayContextColumn(displayContextString, null);
        }
    }

    public String getId() {
        return getString(ColumnName.ID);
    }

    public String getCaseTypeId() {
        return getString(ColumnName.CASE_TYPE_ID);
    }

    public String getSheetName() {
        return sheetName;
    }

    public String getDisplayContextParameter() {
        return getString(ColumnName.DISPLAY_CONTEXT_PARAMETER);
    }

    public String getUseCase() {
        return getString(ColumnName.USE_CASE);
    }

    public Boolean getRetainHiddenValue() {
        return getBoolean(ColumnName.RETAIN_HIDDEN_VALUE);
    }

    public Boolean getDefaultFocus() {
        return getBoolean(ColumnName.DEFAULT_FOCUS);
    }

    public String getFieldShowCondition() {
        return getString(ColumnName.FIELD_SHOW_CONDITION);
    }

    public String getCaseEventId() {
        return getString(ColumnName.CASE_EVENT_ID);
    }

    public String getCaseFieldId() {
        return getString(ColumnName.CASE_FIELD_ID) != null ? getString(ColumnName.CASE_FIELD_ID) :
            new StringBuilder()
                .append(getString(ColumnName.ID))
                .append(".")
                .append(getString(ColumnName.LIST_ELEMENT_CODE))
                .toString();
    }

}
