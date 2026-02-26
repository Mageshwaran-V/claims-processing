package com.claims.service;

import com.claims.model.ApprovalStatus;
import com.claims.model.ClaimRecord;
import com.claims.model.ValidationStatus;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests for MAIN-PARA — exercises the full PERFORM sequence.
 *
 * COBOL:
 *   MAIN-PARA.
 *       PERFORM INITIALIZE-CLAIM
 *       PERFORM VALIDATE-CLAIM
 *       IF VALID-CLAIM
 *           PERFORM CALCULATE-PAYABLE
 *           PERFORM DETERMINE-STATUS
 *       ELSE
 *           MOVE 'D' TO WS-APPROVAL-STATUS
 *       END-IF
 *       PERFORM DISPLAY-RESULTS
 *       STOP RUN.
 */
public class MainParaTest {

    private ClaimProcessorService service;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
    }

    // ── Full APPROVED flow ────────────────────────────────────────

    @Test
    public void mainPara_approvesValidClaimWithinCoverageLimit() {
        ClaimRecord ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
    }

    @Test
    public void mainPara_computesCorrectPayableOnApproval() {
        ClaimRecord ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        // net = 5000, payable = 5000 - 500 = 4500
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("4500.00")));
        assertThat(ws.getNetAmount(),     comparesEqualTo(new BigDecimal("5000.00")));
    }

    @Test
    public void mainPara_validationStatusIsValidOnApproval() {
        ClaimRecord ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getValidationStatus(), is(ValidationStatus.VALID));
    }

    // ── DENIED: claim exceeds coverage limit ──────────────────────

    @Test
    public void mainPara_deniesWhenClaimAmountExceedsCoverageLimit() {
        ClaimRecord ws = new ClaimRecord(10000002L, "POL-002",
                new BigDecimal("15000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    @Test
    public void mainPara_netAmountCappedAtLimitWhenClaimExceeds() {
        ClaimRecord ws = new ClaimRecord(10000002L, "POL-002",
                new BigDecimal("15000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getNetAmount(), comparesEqualTo(new BigDecimal("10000.00")));
    }

    // ── DENIED: deductible wipes out payable ──────────────────────

    @Test
    public void mainPara_deniesWhenDeductibleExceedsClaim() {
        ClaimRecord ws = new ClaimRecord(10000003L, "POL-003",
                new BigDecimal("300.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    @Test
    public void mainPara_payableIsNegativeWhenDeductibleExceedsClaim() {
        ClaimRecord ws = new ClaimRecord(10000003L, "POL-003",
                new BigDecimal("300.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getPayableAmount().compareTo(BigDecimal.ZERO), lessThan(0));
    }

    // ── DENIED by VALIDATE-CLAIM (skips CALCULATE + DETERMINE) ───

    @Test
    public void mainPara_deniesImmediatelyWhenValidationFails_zeroClaimAmount() {
        ClaimRecord ws = new ClaimRecord(10000006L, "POL-006",
                BigDecimal.ZERO,
                new BigDecimal("200.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
        assertThat(ws.getValidationStatus(), is(ValidationStatus.INVALID));
    }

    @Test
    public void mainPara_setsErrorMessageWhenValidationFails() {
        ClaimRecord ws = new ClaimRecord(10000006L, "POL-006",
                BigDecimal.ZERO,
                new BigDecimal("200.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getErrorMessage(), not(isEmptyString()));
    }

    @Test
    public void mainPara_payableRemainsZeroWhenValidationFails() {
        // CALCULATE-PAYABLE must NOT run if VALIDATE-CLAIM fails
        ClaimRecord ws = new ClaimRecord(10000006L, "POL-006",
                BigDecimal.ZERO,
                new BigDecimal("200.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getPayableAmount().compareTo(BigDecimal.ZERO), is(0));
        assertThat(ws.getNetAmount().compareTo(BigDecimal.ZERO), is(0));
    }

    @Test
    public void mainPara_deniesWhenDeductibleEqualsLimit() {
        ClaimRecord ws = new ClaimRecord(10000005L, "POL-005",
                new BigDecimal("8000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("5000.00")); // deductible == coverageLimit
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
        assertThat(ws.isInvalidClaim(), is(true));
    }

    // ── Boundary: exactly at coverage limit ───────────────────────

    @Test
    public void mainPara_approvesClaimExactlyAtCoverageLimit() {
        ClaimRecord ws = new ClaimRecord(10000004L, "POL-004",
                new BigDecimal("10000.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("9000.00")));
    }

    // ── INITIALIZE resets output fields before each run ──────────

    @Test
    public void mainPara_initializeResetsOutputFieldsBeforeEachRun() {
        // Run an invalid claim first to dirty output fields
        ClaimRecord dirty = new ClaimRecord(99999999L, "POL-DIRT",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        service.mainPara(dirty);

        // Now run a valid claim; previous dirty state must not bleed in
        ClaimRecord ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        service.mainPara(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("4500.00")));
    }

    // ── 88-level helper methods remain consistent after mainPara ──

    @Test
    public void mainPara_isApprovedHelperTrueAfterApproval() {
        ClaimRecord ws = new ClaimRecord(1L, "POL-OK",
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                new BigDecimal("5000.00"));
        service.mainPara(ws);
        assertThat(ws.isApproved(), is(true));
        assertThat(ws.isDenied(),   is(false));
        assertThat(ws.isPending(),  is(false));
    }

    @Test
    public void mainPara_isDeniedHelperTrueAfterDenial() {
        ClaimRecord ws = new ClaimRecord(2L, "POL-NO",
                new BigDecimal("9999999.00"),
                new BigDecimal("100.00"),
                new BigDecimal("100.00")); // deductible = limit → INVALID
        service.mainPara(ws);
        assertThat(ws.isDenied(),   is(true));
        assertThat(ws.isApproved(), is(false));
    }
}
