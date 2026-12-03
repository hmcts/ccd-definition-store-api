package uk.gov.hmcts.ccd.definition.store.rest.endpoint;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import io.swagger.annotations.ApiResponse;
import io.swagger.annotations.ApiResponses;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.hmcts.ccd.definition.store.domain.exception.BadRequestException;
import uk.gov.hmcts.ccd.definition.store.domain.exception.NotFoundException;
import uk.gov.hmcts.ccd.definition.store.domain.service.CaseRoleService;
import uk.gov.hmcts.ccd.definition.store.domain.service.JurisdictionService;
import uk.gov.hmcts.ccd.definition.store.domain.service.accessprofiles.RoleToAccessProfileService;
import uk.gov.hmcts.ccd.definition.store.domain.service.casetype.CaseTypeService;
import uk.gov.hmcts.ccd.definition.store.domain.service.casetype.CaseTypeVersionInformation;
import uk.gov.hmcts.ccd.definition.store.repository.model.CaseRole;
import uk.gov.hmcts.ccd.definition.store.repository.model.CaseType;
import uk.gov.hmcts.ccd.definition.store.repository.model.CaseTypeLite;
import uk.gov.hmcts.ccd.definition.store.repository.model.Jurisdiction;
import uk.gov.hmcts.ccd.definition.store.repository.model.RoleAssignment;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@RestController
@Api(value = "/api/data")
@RequestMapping(value = "/api")
public class CaseDefinitionController {

    private static final Logger LOG = LoggerFactory.getLogger(CaseDefinitionController.class);
    private final CaseRoleService caseRoleService;
    private final RoleToAccessProfileService roleToAccessProfilesService;
    private final CaseTypeService caseTypeService;
    private final JurisdictionService jurisdictionService;

    @Autowired
    public CaseDefinitionController(CaseTypeService caseTypeService, JurisdictionService jurisdictionService,
                                    CaseRoleService caseRoleService,
                                    RoleToAccessProfileService roleToAccessProfilesService) {
        this.caseTypeService = caseTypeService;
        this.jurisdictionService = jurisdictionService;
        this.caseRoleService = caseRoleService;
        this.roleToAccessProfilesService = roleToAccessProfilesService;
    }

    @GetMapping(value = "/data/case-type/{id}", produces = {"application/json"})
    @ApiOperation(value = "Fetch a Case Type Schema", notes = "Returns the schema of a single case type.\n",
        response = CaseType.class)
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "A Case Type Schema"),
        @ApiResponse(code = 200, message = "Unexpected error")
    })
    public CaseType dataCaseTypeIdGet(
        @ApiParam(value = "Case Type ID", required = true) @PathVariable("id") String id) {
        return caseTypeService.findByCaseTypeId(id).orElseThrow(() -> new NotFoundException(id));
    }

    @GetMapping(value = "/data/caseworkers/{uid}/jurisdictions/{jid}/case-types/{ctid}",
        produces = {"application/json"})
    @ApiOperation(value = "Fetch a Case Type Schema", notes = "Returns the schema of a single case type.\n",
        response = CaseType.class)
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "A Case Type Schema"),
        @ApiResponse(code = 200, message = "Unexpected error")
    })
    public CaseType dataCaseworkerIdAndJurisdictionIdCaseTypeGet(
        @ApiParam(value = "ID for a Caseworker", required = true) @PathVariable("uid") String caseworkerId,
        @ApiParam(value = "ID for a Jurisdiction", required = true) @PathVariable("jid") String jurisdictionId,
        @ApiParam(value = "ID for Case Type", required = true) @PathVariable("ctid") String caseTypeId) {
        return caseTypeService.findByCaseTypeId(caseTypeId).orElseThrow(() -> new NotFoundException(caseTypeId));
    }

    @GetMapping(value = "/data/caseworkers/{uid}/jurisdictions/{jid}/case-types/{ctid}/roles",
        produces = {"application/json"})
    @ApiOperation(value = "Get Case Roles for a case type",
        notes = "Returns list of case roles of a single case type.\n", response = CaseRole.class)
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "List of Case Roles")
    })
    public List<CaseRole> getCaseRoles(
        @ApiParam(value = "ID for a Caseworker", required = true) @PathVariable("uid") String caseworkerId,
        @ApiParam(value = "ID for a Jurisdiction", required = true) @PathVariable("jid") String jurisdictionId,
        @ApiParam(value = "ID for Case Type", required = true) @PathVariable("ctid") String caseTypeId) {
        return caseRoleService.findByCaseTypeId(caseTypeId);
    }


    @GetMapping(value = "/data/caseworkers/{uid}/jurisdictions/{jid}/case-types/{ctid}/access/profile/roles",
        produces = {"application/json"})
    @ApiOperation(value = "Get Role assignment for a case type",
        notes = "Returns list of case roles of a single case type.\n", response = RoleAssignment.class)
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "List of Role assignments")
    })
    public List<RoleAssignment> getRoleToAccessProfiles(
        @ApiParam(value = "ID for a Caseworker", required = true) @PathVariable("uid") String caseworkerId,
        @ApiParam(value = "ID for a Jurisdiction", required = true) @PathVariable("jid") String jurisdictionId,
        @ApiParam(value = "ID for Case Type", required = true) @PathVariable("ctid") String caseTypeId) {
        return roleToAccessProfilesService.findRoleAssignmentsByCaseTypeId(caseTypeId);
    }

    /**
     * Find by jurisdiction id.
     *
     * @deprecated This endpoint is deprecated due to performance issues and is no longer used by any service from the
     *     data store.
     */
    @Deprecated(forRemoval = true)
    @SuppressWarnings("squid:S1133")
    @GetMapping(value = "/data/jurisdictions/{jurisdiction_id}/case-type",
        produces = {"application/json"})
    @ApiOperation(value = "Get case types",
        notes = "Get the case types as a list with optional jurisdiction filter",
        response = CaseType.class, responseContainer = "List")
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "List of Case Types")
    })
    public List<CaseType> dataJurisdictionsJurisdictionIdCaseTypeGet(
        @ApiParam(value = "ID for a Jurisdiction", required = true)
        @PathVariable("jurisdiction_id") String jurisdictionId) {
        return caseTypeService.findByJurisdictionId(jurisdictionId);
    }

    @GetMapping(value = "/data/jurisdictions", produces = {"application/json"})
    @ApiOperation(value = "Get jurisdiction details", response = Jurisdiction.class, responseContainer = "List")
    @ApiResponses(value = {
        @ApiResponse(code = 200, message = "List of jurisdictions"),
        @ApiResponse(code = 400, message = "Invalid caseTypeOrder")
    })
    public List<Jurisdiction> findJurisdictions(
        @ApiParam(value = "list of jurisdiction references") @RequestParam("ids") Optional<List<String>> idsOptional,
        @Parameter(description = "Filter by CaseTypesOrder (1 to 99 inclusive) and sort matches by case type name",
            schema = @Schema(type = "integer", format = "int32", minimum = "1", maximum = "99"))
        @RequestParam("caseTypeOrder") Optional<String> requestedCaseTypeOrder) {

        Optional<Integer> caseTypeOrder = requestedCaseTypeOrder.map(this::parseCaseTypeOrder);
        LOG.debug("received find jurisdictions request with ids: {} and caseTypeOrder: {}", idsOptional, caseTypeOrder);

        List<Jurisdiction> jurisdictions;
        if (caseTypeOrder.isPresent()) {
            int order = caseTypeOrder.get();
            jurisdictions = idsOptional.map(ids -> jurisdictionService.getAll(ids, order))
                .orElseGet(() -> jurisdictionService.getAllByCaseTypesOrder(order));
        } else {
            jurisdictions = idsOptional.map(jurisdictionService::getAll).orElseGet(jurisdictionService::getAll);
        }
        if (caseTypeOrder.isPresent()) {
            jurisdictions.forEach(jurisdiction -> jurisdiction.setCaseTypes(jurisdiction.getCaseTypes().stream()
                .sorted(Comparator.comparing(CaseTypeLite::getName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList()));
        }
        return jurisdictions;
    }

    private Integer parseCaseTypeOrder(String value) {
        try {
            int order = Integer.parseInt(value.trim());
            if (order >= 1 && order <= 99) {
                return order;
            }
        } catch (NumberFormatException exception) {
            throw new BadRequestException("caseTypeOrder must be between 1 and 99");
        }
        throw new BadRequestException("caseTypeOrder must be between 1 and 99");
    }

    @GetMapping(value = "/data/case-type/{ctid}/version", produces = {"application/json"})
    @ApiOperation(value = "Gets the current version of a Case Type Schema",
        response = CaseTypeVersionInformation.class)
    @ApiResponses(value = {@ApiResponse(code = 200, message = "version information"),
        @ApiResponse(code = 404, message = "Not Found")})
    public CaseTypeVersionInformation dataCaseTypeVersionGet(@ApiParam(value = "Case Type ID",
        required = true) @PathVariable("ctid")
                                                             String id) {
        return caseTypeService.findVersionInfoByCaseTypeId(id).orElseThrow(() -> new NotFoundException(id));
    }
}
