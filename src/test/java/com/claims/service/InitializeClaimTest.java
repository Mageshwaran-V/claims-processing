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
 * Tests for INITIALIZE-CLAIM paragraph.
 *
 * COBOL:
 *   INITIALIZE-CLAIM.
 *       MOVE 'P'    TO WS-APPROVAL-STATUS
 *       MOVE ZEROS  TO WS-NET-AMOUNT
 *       MOVE ZEROS  TO WS-PAYABLE-AMOUNT
 *       MOVE 'V'    TO WS-VALIDATION-STATUS
 *       MOVE SPACES TO WS-ERROR-MESSAGE.
 */
public class InitializeClaimTest {

    private ClaimProcessorService service;
    private ClaimRecord ws;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
        // Pre-populate all input fields so we can verify they are NOT wiped
        ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        // Dirty the output fields before calling initialize
        ws.setApprovalStatus(ApprovalStatus.APPROVED);
        ws.setNetAmount(new BigDecimal("9999.99"));
        ws.setPayableAmount(new BigDecimal("9999.99"));
        ws.setValidationStatus(ValidationStatus.INVALID);
        ws.setErrorMessage("SOME OLD ERROR");
    }

    // ── Output / computed fields must be reset ────────────────────

    @Test
    public void initializeClaim_resetsApprovalStatusToPending() {
        service.initializeClaim(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.PENDING));
    }

    @Test
    public void initializeClaim_resetsNetAmountToZero() {
        service.initializeClaim(ws);
        assertThat(ws.getNetAmount().compareTo(BigDecimal.ZERO), is(0));
    }

    @Test
    public void initializeClaim_resetsPayableAmountToZero() {
        service.initializeClaim(ws);
        assertThat(ws.getPayableAmount().compareTo(BigDecimal.ZERO), is(0));
    }

    @Test
    public void initializeClaim_resetsValidationStatusToValid() {
        service.initializeClaim(ws);
        assertThat(ws.getValidationStatus(), is(ValidationStatus.VALID));
    }

    @Test
    public void initializeClaim_resetsErrorMessageToEmpty() {
        service.initializeClaim(ws);
        assertThat(ws.getErrorMessage(), isEmptyString());
    }

    // ── Input fields must NOT be touched (READ owns those in COBOL) ──

    @Test
    public void initializeClaim_doesNotClearClaimId() {
        service.initializeClaim(ws);
        assertThat(ws.getClaimId(), is(10000001L));
    }

    @Test
    public void initializeClaim_doesNotClearPolicyNumber() {
        service.initializeClaim(ws);
        assertThat(ws.getPolicyNumber(), is("POL-001"));
    }

    @Test
    public void initializeClaim_doesNotClearClaimAmount() {
        service.initializeClaim(ws);
        assertThat(ws.getClaimAmount(), comparesEqualTo(new BigDecimal("5000.00")));
    }

    @Test
    public void initializeClaim_doesNotClearDeductible() {
        service.initializeClaim(ws);
        assertThat(ws.getDeductible(), comparesEqualTo(new BigDecimal("500.00")));
    }

    @Test
    public void initializeClaim_doesNotClearCoverageLimit() {
        service.initializeClaim(ws);
        assertThat(ws.getCoverageLimit(), comparesEqualTo(new BigDecimal("10000.00")));
    }

    // ── 88-level helpers reflect the reset ───────────────────────

    @Test
    public void initializeClaim_isPendingReturnsTrue() {
        service.initializeClaim(ws);
        assertThat(ws.isPending(), is(true));
    }

    @Test
    public void initializeClaim_isValidClaimReturnsTrue() {
        service.initializeClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }
}
