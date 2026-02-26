package com.claims.service;

import com.claims.model.ApprovalStatus;
import com.claims.model.ClaimRecord;
import com.claims.model.ValidationStatus;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for DISPLAY-RESULTS paragraph.
 *
 * COBOL:
 *   DISPLAY-RESULTS.
 *       DISPLAY 'CLAIM ID      : ' WS-CLAIM-ID
 *       DISPLAY 'POLICY NUMBER : ' WS-POLICY-NUMBER
 *       DISPLAY 'CLAIM AMOUNT  : ' WS-CLAIM-AMOUNT
 *       DISPLAY 'DEDUCTIBLE    : ' WS-DEDUCTIBLE
 *       DISPLAY 'COVERAGE LIMIT: ' WS-COVERAGE-LIMIT
 *       DISPLAY 'NET AMOUNT    : ' WS-NET-AMOUNT
 *       DISPLAY 'PAYABLE AMOUNT: ' WS-PAYABLE-AMOUNT
 *       DISPLAY 'STATUS        : ' WS-APPROVAL-STATUS
 *       IF INVALID-CLAIM
 *           DISPLAY 'ERROR         : ' WS-ERROR-MESSAGE
 *       END-IF.
 *
 * Strategy: redirect System.out to a ByteArrayOutputStream and assert output content.
 */
public class DisplayResultsTest {

    private ClaimProcessorService service;
    private ByteArrayOutputStream outputCapture;
    private PrintStream originalOut;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
        outputCapture = new ByteArrayOutputStream();
        originalOut = System.out;
        System.setOut(new PrintStream(outputCapture));
    }

    @After
    public void tearDown() {
        System.setOut(originalOut);
    }

    private String output() {
        return outputCapture.toString();
    }

    private ClaimRecord approvedClaim() {
        ClaimRecord ws = new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"));
        ws.setNetAmount(new BigDecimal("5000.00"));
        ws.setPayableAmount(new BigDecimal("4500.00"));
        ws.setApprovalStatus(ApprovalStatus.APPROVED);
        ws.setValidationStatus(ValidationStatus.VALID);
        ws.setErrorMessage("");
        return ws;
    }

    private ClaimRecord invalidClaim() {
        ClaimRecord ws = new ClaimRecord(10000002L, "POL-002",
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO);
        ws.setNetAmount(BigDecimal.ZERO);
        ws.setPayableAmount(BigDecimal.ZERO);
        ws.setApprovalStatus(ApprovalStatus.DENIED);
        ws.setValidationStatus(ValidationStatus.INVALID);
        ws.setErrorMessage("CLAIM AMOUNT MUST BE GREATER THAN ZERO");
        return ws;
    }

    // ── Field presence in output ──────────────────────────────────

    @Test
    public void displayResults_outputContainsClaimId() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("10000001"));
    }

    @Test
    public void displayResults_outputContainsPolicyNumber() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("POL-001"));
    }

    @Test
    public void displayResults_outputContainsClaimAmount() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("5000.00"));
    }

    @Test
    public void displayResults_outputContainsDeductible() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("500.00"));
    }

    @Test
    public void displayResults_outputContainsCoverageLimit() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("10000.00"));
    }

    @Test
    public void displayResults_outputContainsNetAmount() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("NET AMOUNT"));
        assertThat(output(), containsString("5000.00"));
    }

    @Test
    public void displayResults_outputContainsPayableAmount() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("PAYABLE AMOUNT"));
        assertThat(output(), containsString("4500.00"));
    }

    // ── STATUS line ───────────────────────────────────────────────

    @Test
    public void displayResults_outputContainsApprovedStatus() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("APPROVED"));
    }

    @Test
    public void displayResults_outputContainsDeniedStatus() {
        service.displayResults(invalidClaim());
        assertThat(output(), containsString("DENIED"));
    }

    @Test
    public void displayResults_outputContainsStatusCharCode() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("(A)"));
    }

    // ── IF INVALID-CLAIM → show error ─────────────────────────────

    @Test
    public void displayResults_showsErrorMessageWhenInvalidClaim() {
        service.displayResults(invalidClaim());
        assertThat(output(), containsString("ERROR"));
        assertThat(output(), containsString("CLAIM AMOUNT MUST BE GREATER THAN ZERO"));
    }

    @Test
    public void displayResults_noErrorLineWhenValidClaim() {
        service.displayResults(approvedClaim());
        assertThat(output(), not(containsString("ERROR")));
    }

    // ── Separator lines present ────────────────────────────────────

    @Test
    public void displayResults_outputContainsSeparatorLines() {
        service.displayResults(approvedClaim());
        assertThat(output(), containsString("="));
    }

    // ── Output produced for both statuses ─────────────────────────

    @Test
    public void displayResults_producesOutputForApprovedClaim() {
        service.displayResults(approvedClaim());
        assertThat(output().trim(), not(isEmptyString()));
    }

    @Test
    public void displayResults_producesOutputForDeniedClaim() {
        service.displayResults(invalidClaim());
        assertThat(output().trim(), not(isEmptyString()));
    }
}
