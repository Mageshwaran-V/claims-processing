package com.claims.service;

import com.claims.model.ClaimRecord;
import com.claims.model.ValidationStatus;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for VALIDATE-CLAIM paragraph.
 *
 * COBOL:
 *   VALIDATE-CLAIM.
 *       MOVE 'V'    TO WS-VALIDATION-STATUS
 *       MOVE SPACES TO WS-ERROR-MESSAGE
 *
 *       IF WS-CLAIM-AMOUNT <= ZEROS        → INVALID
 *       IF WS-COVERAGE-LIMIT <= ZEROS      → INVALID
 *       IF WS-DEDUCTIBLE < ZEROS           → INVALID
 *       IF WS-DEDUCTIBLE >= WS-COVERAGE-LIMIT → INVALID
 *       (+ PIC range guards)
 */
public class ValidateClaimTest {

    private ClaimProcessorService service;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
    }

    /** Helper: build a fully valid claim record. */
    private ClaimRecord validClaim() {
        return new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
    }

    // ── Happy path ────────────────────────────────────────────────

    @Test
    public void validateClaim_setsValidWhenAllFieldsAreValid() {
        ClaimRecord ws = validClaim();
        service.validateClaim(ws);
        assertThat(ws.getValidationStatus(), is(ValidationStatus.VALID));
        assertThat(ws.getErrorMessage(), isEmptyString());
    }

    @Test
    public void validateClaim_validClaimHelperReturnsTrue() {
        ClaimRecord ws = validClaim();
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
        assertThat(ws.isInvalidClaim(), is(false));
    }

    // ── IF WS-CLAIM-AMOUNT <= ZEROS ───────────────────────────────

    @Test
    public void validateClaim_invalidWhenClaimAmountIsZero() {
        ClaimRecord ws = validClaim();
        ws.setClaimAmount(BigDecimal.ZERO);
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("CLAIM AMOUNT"));
    }

    @Test
    public void validateClaim_invalidWhenClaimAmountIsNegative() {
        ClaimRecord ws = validClaim();
        ws.setClaimAmount(new BigDecimal("-1.00"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("CLAIM AMOUNT"));
    }

    @Test
    public void validateClaim_validWhenClaimAmountIsMinimalPositive() {
        ClaimRecord ws = validClaim();
        ws.setClaimAmount(new BigDecimal("0.01"));
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }

    // ── IF WS-COVERAGE-LIMIT <= ZEROS ────────────────────────────

    @Test
    public void validateClaim_invalidWhenCoverageLimitIsZero() {
        ClaimRecord ws = validClaim();
        ws.setCoverageLimit(BigDecimal.ZERO);
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("COVERAGE LIMIT"));
    }

    @Test
    public void validateClaim_invalidWhenCoverageLimitIsNegative() {
        ClaimRecord ws = validClaim();
        ws.setCoverageLimit(new BigDecimal("-500.00"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
    }

    // ── IF WS-DEDUCTIBLE < ZEROS ──────────────────────────────────

    @Test
    public void validateClaim_invalidWhenDeductibleIsNegative() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(new BigDecimal("-0.01"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("DEDUCTIBLE CANNOT BE NEGATIVE"));
    }

    @Test
    public void validateClaim_validWhenDeductibleIsZero() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(BigDecimal.ZERO);
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }

    // ── IF WS-DEDUCTIBLE >= WS-COVERAGE-LIMIT ────────────────────

    @Test
    public void validateClaim_invalidWhenDeductibleEqualsLimit() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(new BigDecimal("10000.00"));
        ws.setCoverageLimit(new BigDecimal("10000.00"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("DEDUCTIBLE CANNOT EQUAL OR EXCEED COVERAGE LIMIT"));
    }

    @Test
    public void validateClaim_invalidWhenDeductibleExceedsLimit() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(new BigDecimal("10001.00"));
        ws.setCoverageLimit(new BigDecimal("10000.00"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("DEDUCTIBLE CANNOT EQUAL OR EXCEED COVERAGE LIMIT"));
    }

    @Test
    public void validateClaim_validWhenDeductibleIsOneBelowLimit() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(new BigDecimal("9999.99"));
        ws.setCoverageLimit(new BigDecimal("10000.00"));
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }

    // ── PIC clause range guards ────────────────────────────────────

    @Test
    public void validateClaim_invalidWhenClaimIdIsNegative() {
        ClaimRecord ws = validClaim();
        ws.setClaimId(-1L);
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
    }

    @Test
    public void validateClaim_invalidWhenClaimIdExceedsPic9_8() {
        ClaimRecord ws = validClaim();
        ws.setClaimId(100_000_000L); // > PIC 9(8) max 99,999,999
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("WS-CLAIM-ID"));
    }

    @Test
    public void validateClaim_validAtMaxClaimId() {
        ClaimRecord ws = validClaim();
        ws.setClaimId(99_999_999L);
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }

    @Test
    public void validateClaim_invalidWhenPolicyNumberIsBlank() {
        ClaimRecord ws = validClaim();
        ws.setPolicyNumber("   ");
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("WS-POLICY-NUMBER"));
    }

    @Test
    public void validateClaim_invalidWhenClaimAmountExceedsPic9_7V99() {
        ClaimRecord ws = validClaim();
        ws.setClaimAmount(new BigDecimal("10000000.00")); // > 9,999,999.99
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("WS-CLAIM-AMOUNT EXCEEDS"));
    }

    @Test
    public void validateClaim_invalidWhenDeductibleExceedsPic9_5V99() {
        ClaimRecord ws = validClaim();
        ws.setDeductible(new BigDecimal("100000.00")); // > 99,999.99
        ws.setCoverageLimit(new BigDecimal("9000000.00"));
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("WS-DEDUCTIBLE EXCEEDS"));
    }

    @Test
    public void validateClaim_invalidWhenCoverageLimitExceedsPic9_7V99() {
        ClaimRecord ws = validClaim();
        ws.setCoverageLimit(new BigDecimal("10000000.00")); // > 9,999,999.99
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));
        assertThat(ws.getErrorMessage(), containsString("WS-COVERAGE-LIMIT EXCEEDS"));
    }

    // ── Re-validation resets status ───────────────────────────────

    @Test
    public void validateClaim_resetsValidationStatusAtStartOfEachCall() {
        ClaimRecord ws = validClaim();
        // First call makes it invalid
        ws.setClaimAmount(BigDecimal.ZERO);
        service.validateClaim(ws);
        assertThat(ws.isInvalidClaim(), is(true));

        // Fix the record and re-validate — must go back to VALID
        ws.setClaimAmount(new BigDecimal("1000.00"));
        service.validateClaim(ws);
        assertThat(ws.isValidClaim(), is(true));
    }

    // ── Last failing rule sets the error message ──────────────────

    @Test
    public void validateClaim_lastRuleWinsErrorMessage() {
        ClaimRecord ws = validClaim();
        // Both claimAmount=0 AND deductible=coverageLimit fail
        ws.setClaimAmount(BigDecimal.ZERO);
        ws.setDeductible(new BigDecimal("10000.00")); // equals coverageLimit
        service.validateClaim(ws);
        // The deductible rule runs after the claimAmount rule, so it wins
        assertThat(ws.getErrorMessage(),
                containsString("DEDUCTIBLE CANNOT EQUAL OR EXCEED COVERAGE LIMIT"));
    }
}
