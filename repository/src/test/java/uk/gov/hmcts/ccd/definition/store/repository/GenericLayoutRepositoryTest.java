package uk.gov.hmcts.ccd.definition.store.repository;

import uk.gov.hmcts.ccd.definition.store.repository.entity.AccessProfileEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.CaseFieldEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.CaseTypeEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.FieldTypeEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.GenericLayoutEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.JurisdictionEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.SearchCasesResultFieldEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.SearchInputCaseFieldEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.SearchResultCaseFieldEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.SortOrder;
import uk.gov.hmcts.ccd.definition.store.repository.entity.WorkBasketCaseFieldEntity;
import uk.gov.hmcts.ccd.definition.store.repository.entity.WorkBasketInputCaseFieldEntity;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.core.AllOf.allOf;
import static org.hamcrest.core.Is.is;
import static org.hamcrest.core.IsEqual.equalTo;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = {
    SanityCheckApplication.class,
    TestConfiguration.class
})
@TestPropertySource(locations = "classpath:test.properties")
@Transactional
class GenericLayoutRepositoryTest {

    private static final String CASE_ID = "CaseId";

    @Autowired
    private CaseTypeRepository caseTypeRepository;

    @Autowired
    private GenericLayoutRepository genericLayoutRepository;

    @Autowired
    private TestHelper helper;

    @Autowired
    private EntityManager entityManager;

    private CaseTypeEntity caseTypeV1;
    private CaseTypeEntity caseTypeV2;
    private CaseTypeEntity caseTypeV3;

    private VersionedDefinitionRepositoryDecorator<CaseTypeEntity, Integer> versionedCaseTypeRepository;

    @BeforeEach
    void setup() {
        versionedCaseTypeRepository = new VersionedDefinitionRepositoryDecorator<>(caseTypeRepository);
        caseTypeV1 = versionedCaseTypeRepository.save(caseTypeEntity());
        caseTypeV2 = versionedCaseTypeRepository.save(caseTypeEntity());
        caseTypeV3 = versionedCaseTypeRepository.save(caseTypeEntity());
    }

    @Test
    void shouldReturnWorkbasketLayoutsForLatestCaseType_whenWorkbasketLayoutsExistForThreeCaseVersions() {

        genericLayoutRepository.save(createWorkBasketCaseField(
            caseTypeV1, getCaseField(caseTypeV1, "cf1"), "label dg", 4));
        genericLayoutRepository.save(createWorkBasketCaseField(
            caseTypeV2, getCaseField(caseTypeV2, "cf1"), "label dg", 4));
        genericLayoutRepository.save(createWorkBasketCaseField(
            caseTypeV3, getCaseField(caseTypeV3, "cf1"), "label dg", 4));

        final List<WorkBasketCaseFieldEntity> fetched = genericLayoutRepository
            .findWorkbasketByCaseTypeReference(caseTypeV3.getReference());

        assertThat(fetched, hasSize(1));

        WorkBasketCaseFieldEntity fetchedField = fetched.get(0);
        assertThat(fetchedField, allOf(
            hasProperty("label", equalTo("label dg")),
            hasProperty("order", equalTo(4))
        ));

        assertThat(fetchedField.getCaseField(), hasProperty("reference", is("cf1")));
        assertThat(fetchedField.getCaseType(), is(caseTypeV3));
    }

    private WorkBasketCaseFieldEntity createWorkBasketCaseField(final CaseTypeEntity caseType,
                                                                final CaseFieldEntity caseFieldEntity,
                                                                final String label,
                                                                final int order) {
        final WorkBasketCaseFieldEntity f = new WorkBasketCaseFieldEntity();
        f.setCaseType(caseType);
        f.setCaseField(caseFieldEntity);
        f.setLabel(label);
        f.setOrder(order);
        f.setAccessProfile(createAccessProfile());
        return f;
    }

    @SuppressWarnings("checkstyle:LineLength")
    @Test
    void shouldReturnSearchCasesResultLayoutsForLatestCaseType_whenSearchCasesResultLayoutsExistForThreeCaseVersions() {

        genericLayoutRepository.save(createSearchCasesResultField(
            caseTypeV1, getCaseField(caseTypeV1, "cf1"), "label dg", 4));
        genericLayoutRepository.save(createSearchCasesResultField(
            caseTypeV2, getCaseField(caseTypeV2, "cf1"), "label dg", 4));
        genericLayoutRepository.save(createSearchCasesResultField(
            caseTypeV3, getCaseField(caseTypeV3, "cf1"), "label dg", 4));

        final List<SearchCasesResultFieldEntity> fetched = genericLayoutRepository
            .findSearchCasesResultsByCaseTypeReference(caseTypeV3.getReference());

        assertThat(fetched, hasSize(1));

        SearchCasesResultFieldEntity fetchedField = fetched.get(0);
        assertThat(fetchedField, allOf(
            hasProperty("label", equalTo("label dg")),
            hasProperty("order", equalTo(4))
        ));

        assertThat(fetchedField.getCaseField(), hasProperty("reference", is("cf1")));
        assertThat(fetchedField.getCaseType(), is(caseTypeV3));
    }

    private SearchCasesResultFieldEntity createSearchCasesResultField(final CaseTypeEntity caseType,
                                                                      final CaseFieldEntity caseFieldEntity,
                                                                      final String label,
                                                                      final int order) {
        final SearchCasesResultFieldEntity f = new SearchCasesResultFieldEntity();
        f.setCaseType(caseType);
        f.setCaseField(caseFieldEntity);
        f.setLabel(label);
        f.setOrder(order);
        f.setAccessProfile(createAccessProfile());
        return f;
    }

    private AccessProfileEntity createAccessProfile() {
        final AccessProfileEntity accessProfile = new AccessProfileEntity();
        accessProfile.setReference("access_profile");
        accessProfile.setName("access_profile");
        accessProfile.setDescription("access_profile");
        accessProfile.setSecurityClassification(SecurityClassification.PUBLIC);
        return accessProfile;
    }

    @Test
    void shouldSearchInputLayoutsForLatestCaseType_whenSearchInputLayoutsExistForThreeCaseVersions() {

        genericLayoutRepository.save(createSearchInputCaseField(
            caseTypeV1, getCaseField(caseTypeV1, "cf2"), "qwerty", 6));
        genericLayoutRepository.save(createSearchInputCaseField(
            caseTypeV2, getCaseField(caseTypeV2, "cf2"), "qwerty", 6));
        genericLayoutRepository.save(createSearchInputCaseField(
            caseTypeV3, getCaseField(caseTypeV3, "cf2"), "qwerty", 6));

        final List<SearchInputCaseFieldEntity> fetched = genericLayoutRepository
            .findSearchInputsByCaseTypeReference(caseTypeV3.getReference());

        assertThat(fetched, hasSize(1));

        SearchInputCaseFieldEntity fetchedField = fetched.get(0);
        assertThat(fetchedField, allOf(
            hasProperty("label", equalTo("qwerty")),
            hasProperty("order", equalTo(6))
        ));


        assertThat(fetchedField.getCaseField(), hasProperty("reference", is("cf2")));
    }

    private SearchInputCaseFieldEntity createSearchInputCaseField(final CaseTypeEntity caseType,
                                                                  final CaseFieldEntity caseFieldEntity,
                                                                  final String label,
                                                                  final int order) {
        final SearchInputCaseFieldEntity f = new SearchInputCaseFieldEntity();
        f.setCaseType(caseType);
        f.setCaseField(caseFieldEntity);
        f.setLabel(label);
        f.setOrder(order);
        f.setAccessProfile(createAccessProfile());
        return f;
    }

    @Test
    void shouldSearchResultLayoutsForLatestCaseType_whenSearchResultLayoutsExistForThreeCaseVersions() {

        genericLayoutRepository.save(createSearchResultCaseField(
            caseTypeV1, getCaseField(caseTypeV1, "cf3"), "v vhjf vh", 12));
        genericLayoutRepository.save(createSearchResultCaseField(
            caseTypeV2, getCaseField(caseTypeV2, "cf3"), "v vhjf vh", 12));
        genericLayoutRepository.save(createSearchResultCaseField(
            caseTypeV3, getCaseField(caseTypeV3, "cf3"), "v vhjf vh", 12));

        final List<SearchResultCaseFieldEntity> fetched = genericLayoutRepository
            .findSearchResultsByCaseTypeReference(caseTypeV3.getReference());

        assertThat(fetched, hasSize(1));

        SearchResultCaseFieldEntity fetchedField = fetched.get(0);
        assertThat(fetchedField, allOf(
            hasProperty("label", equalTo("v vhjf vh")),
            hasProperty("order", equalTo(12))
        ));


        assertThat(fetchedField.getCaseField(), hasProperty("reference", is("cf3")));
    }

    private SearchResultCaseFieldEntity createSearchResultCaseField(final CaseTypeEntity caseType,
                                                                    final CaseFieldEntity caseFieldEntity,
                                                                    final String label,
                                                                    final int order) {
        final SearchResultCaseFieldEntity f = new SearchResultCaseFieldEntity();
        f.setCaseType(caseType);
        f.setCaseField(caseFieldEntity);
        f.setLabel(label);
        f.setOrder(order);
        f.setAccessProfile(createAccessProfile());
        return f;
    }

    @Test
    void insertAllShouldPersistInputLayoutsWithAllColumns() {
        final AccessProfileEntity accessProfile = helper.createAccessProfile(
            "input_profile", "input_profile", SecurityClassification.PUBLIC);
        final LocalDate liveFrom = LocalDate.of(2026, 1, 2);
        final LocalDate liveTo = LocalDate.of(2027, 3, 4);

        final SearchInputCaseFieldEntity searchInput = new SearchInputCaseFieldEntity();
        populate(searchInput, getCaseField(caseTypeV3, "cf1"), "search input", 1);
        searchInput.setLiveFrom(liveFrom);
        searchInput.setLiveTo(liveTo);
        searchInput.setAccessProfile(accessProfile);
        searchInput.setCaseFieldElementPath("nested.path");
        searchInput.setShowCondition("cf2=\"yes\"");
        searchInput.setDisplayContextParameter("#DATETIMEDISPLAY(dd-MM-yyyy)");

        final WorkBasketInputCaseFieldEntity workbasketInput = new WorkBasketInputCaseFieldEntity();
        populate(workbasketInput, getCaseField(caseTypeV3, "cf2"), "workbasket input", 2);

        genericLayoutRepository.insertAll(List.of(searchInput));
        genericLayoutRepository.insertAll(List.of(workbasketInput));
        entityManager.clear();

        final List<SearchInputCaseFieldEntity> searchInputs = genericLayoutRepository
            .findSearchInputsByCaseTypeReference(CASE_ID);
        assertThat(searchInputs, hasSize(1));
        final SearchInputCaseFieldEntity fetchedSearchInput = searchInputs.get(0);
        assertThat(fetchedSearchInput, allOf(
            hasProperty("label", equalTo("search input")),
            hasProperty("order", equalTo(1)),
            hasProperty("liveFrom", equalTo(liveFrom)),
            hasProperty("liveTo", equalTo(liveTo)),
            hasProperty("caseFieldElementPath", equalTo("nested.path")),
            hasProperty("showCondition", equalTo("cf2=\"yes\"")),
            hasProperty("displayContextParameter", equalTo("#DATETIMEDISPLAY(dd-MM-yyyy)"))
        ));
        assertThat(fetchedSearchInput.getCaseField(), hasProperty("reference", is("cf1")));
        assertThat(fetchedSearchInput.getAccessProfile(), hasProperty("reference", is("input_profile")));

        final List<WorkBasketInputCaseFieldEntity> workbasketInputs = genericLayoutRepository
            .findWorkbasketInputByCaseTypeReference(CASE_ID);
        assertThat(workbasketInputs, hasSize(1));
        final WorkBasketInputCaseFieldEntity fetchedWorkbasketInput = workbasketInputs.get(0);
        assertThat(fetchedWorkbasketInput, allOf(
            hasProperty("label", equalTo("workbasket input")),
            hasProperty("order", equalTo(2)),
            hasProperty("liveFrom", nullValue()),
            hasProperty("liveTo", nullValue()),
            hasProperty("accessProfile", nullValue()),
            hasProperty("showCondition", nullValue())
        ));
        assertThat(fetchedWorkbasketInput.getCaseField(), hasProperty("reference", is("cf2")));
    }

    @Test
    void insertAllShouldPersistResultLayoutsWithSortOrders() {
        final SearchResultCaseFieldEntity searchResult = new SearchResultCaseFieldEntity();
        populate(searchResult, getCaseField(caseTypeV3, "cf1"), "search result", 1);
        searchResult.setSortOrder(new SortOrder(2, "DESC"));

        final WorkBasketCaseFieldEntity workbasketResult = new WorkBasketCaseFieldEntity();
        populate(workbasketResult, getCaseField(caseTypeV3, "cf2"), "workbasket result", 2);

        final SearchCasesResultFieldEntity searchCasesResult = new SearchCasesResultFieldEntity();
        populate(searchCasesResult, getCaseField(caseTypeV3, "cf3"), "search cases result", 3);
        searchCasesResult.setSortOrder(new SortOrder(null, "ASC"));
        searchCasesResult.setUseCase("ORGCASES");

        genericLayoutRepository.insertAll(List.of(searchResult));
        genericLayoutRepository.insertAll(List.of(workbasketResult));
        genericLayoutRepository.insertAll(List.of(searchCasesResult));
        entityManager.clear();

        final List<SearchResultCaseFieldEntity> searchResults = genericLayoutRepository
            .findSearchResultsByCaseTypeReference(CASE_ID);
        assertThat(searchResults, hasSize(1));
        assertThat(searchResults.get(0), hasProperty("label", equalTo("search result")));
        assertThat(searchResults.get(0).getSortOrder(), allOf(
            hasProperty("priority", equalTo(2)),
            hasProperty("direction", equalTo("DESC"))
        ));

        final List<WorkBasketCaseFieldEntity> workbasketResults = genericLayoutRepository
            .findWorkbasketByCaseTypeReference(CASE_ID);
        assertThat(workbasketResults, hasSize(1));
        assertThat(workbasketResults.get(0), hasProperty("label", equalTo("workbasket result")));
        assertThat(workbasketResults.get(0).getSortOrder(), nullValue());

        final List<SearchCasesResultFieldEntity> searchCasesResults = genericLayoutRepository
            .findSearchCasesResultsByCaseTypeReference(CASE_ID, "ORGCASES");
        assertThat(searchCasesResults, hasSize(1));
        assertThat(searchCasesResults.get(0), allOf(
            hasProperty("label", equalTo("search cases result")),
            hasProperty("order", equalTo(3)),
            hasProperty("useCase", equalTo("ORGCASES"))
        ));
        assertThat(searchCasesResults.get(0).getSortOrder(), allOf(
            hasProperty("priority", nullValue()),
            hasProperty("direction", equalTo("ASC"))
        ));
    }

    @Test
    void insertAllShouldDoNothingForNoLayouts() {
        genericLayoutRepository.insertAll(List.of());

        assertThat(genericLayoutRepository.findSearchInputsByCaseTypeReference(CASE_ID), empty());
    }

    private void populate(final GenericLayoutEntity layout,
                          final CaseFieldEntity caseField,
                          final String label,
                          final int order) {
        layout.setCaseType(caseTypeV3);
        layout.setCaseField(caseField);
        layout.setLabel(label);
        layout.setOrder(order);
    }

    private CaseFieldEntity getCaseField(final CaseTypeEntity caseType, final String reference) {
        return caseType.getCaseFields()
            .stream()
            .filter(f -> StringUtils.equals(reference, f.getReference()))
            .findFirst()
            .orElseThrow(IllegalArgumentException::new);
    }

    private CaseTypeEntity caseTypeEntity() {
        final JurisdictionEntity jurisdiction = helper.createJurisdiction();
        final FieldTypeEntity fieldType = helper.createType(jurisdiction);

        CaseTypeEntity caseTypeEntity = new CaseTypeEntity();
        caseTypeEntity.setReference(CASE_ID);
        caseTypeEntity.setName("ename");
        caseTypeEntity.setJurisdiction(jurisdiction);
        caseTypeEntity.setSecurityClassification(SecurityClassification.PUBLIC);

        caseTypeEntity.addCaseField(helper.buildCaseField("cf1", fieldType, "label cf1", true));
        caseTypeEntity.addCaseField(helper.buildCaseField("cf2", fieldType, "label cf2", false));
        caseTypeEntity.addCaseField(helper.buildCaseField("cf3", fieldType, "label cf3", false));

        return caseTypeEntity;
    }
}
