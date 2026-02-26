package com.claims.service;

import com.claims.model.ApprovalStatus;
import com.claims.model.ClaimRecord;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for DETERMINE-STATUS paragraph.
 *
 * COBOL:
 *   DETERMINE-STATUS.
 *       IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
 *           MOVE 'D' TO WS-APPROVAL-STATUS
 *       ELSE
 *           IF WS-PAYABLE-AMOUNT <= ZEROS
 *               MOVE 'D' TO WS-APPROVAL-STATUS
 *           ELSE
 *               MOVE 'A' TO WS-APPROVAL-STATUS
 *           END-IF
 *       END-IF.
 */
public class DetermineStatusTest {

    private ClaimProcessorService service;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
    }

    /** Build a claim with specific computed field values already set. */
    private ClaimRecord claimWith(String amount, String limit, String payable) {
        ClaimRecord ws = new ClaimRecord(1L, "POL-TEST",
                new BigDecimal(amount),
                BigDecimal.ZERO,
                new BigDecimal(limit));
        ws.setPayableAmount(new BigDecimal(payable));
        return ws;
    }

    // ── IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT → DENIED ─────────

    @Test
    public void determineStatus_deniedWhenClaimExceedsCoverageLimit() {
        ClaimRecord ws = claimWith("15000.00", "10000.00", "9500.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    @Test
    public void determineStatus_deniedEvenIfPayableIsPositiveButClaimExceedsLimit() {
        // The outer IF (claim > limit) takes priority over payable check
        ClaimRecord ws = claimWith("10001.00", "10000.00", "9500.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    @Test
    public void determineStatus_isDeniedReturnsTrueWhenClaimExceedsLimit() {
        ClaimRecord ws = claimWith("20000.00", "10000.00", "9500.00");
        service.determineStatus(ws);
        assertThat(ws.isDenied(), is(true));
        assertThat(ws.isApproved(), is(false));
    }

    // ── IF WS-PAYABLE-AMOUNT <= ZEROS → DENIED ───────────────────

    @Test
    public void determineStatus_deniedWhenPayableAmountIsZero() {
        ClaimRecord ws = claimWith("500.00", "10000.00", "0.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    @Test
    public void determineStatus_deniedWhenPayableAmountIsNegative() {
        ClaimRecord ws = claimWith("300.00", "10000.00", "-200.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.DENIED));
    }

    // ── ELSE → APPROVED ──────────────────────────────────────────

    @Test
    public void determineStatus_approvedWhenClaimBelowLimitAndPayablePositive() {
        ClaimRecord ws = claimWith("5000.00", "10000.00", "4500.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
    }

    @Test
    public void determineStatus_isApprovedReturnsTrueOnApproval() {
        ClaimRecord ws = claimWith("5000.00", "10000.00", "4500.00");
        service.determineStatus(ws);
        assertThat(ws.isApproved(), is(true));
        assertThat(ws.isDenied(), is(false));
    }

    // ── Boundary: claim exactly equals coverage limit ─────────────

    @Test
    public void determineStatus_approvedWhenClaimEqualsLimitAndPayablePositive() {
        // claim == limit is NOT > limit, so goes to the ELSE branch
        ClaimRecord ws = claimWith("10000.00", "10000.00", "9000.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
    }

    // ── Status code character (88-level code value) ───────────────

    @Test
    public void determineStatus_approvedStatusHasCharCodeA() {
        ClaimRecord ws = claimWith("5000.00", "10000.00", "4500.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus().getCode(), is('A'));
    }

    @Test
    public void determineStatus_deniedStatusHasCharCodeD() {
        ClaimRecord ws = claimWith("15000.00", "10000.00", "9500.00");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus().getCode(), is('D'));
    }

    // ── Minimal positive payable is approved ─────────────────────

    @Test
    public void determineStatus_approvedWhenPayableIsOneСent() {
        ClaimRecord ws = claimWith("5000.00", "10000.00", "0.01");
        service.determineStatus(ws);
        assertThat(ws.getApprovalStatus(), is(ApprovalStatus.APPROVED));
    }
}
