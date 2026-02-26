package com.claims.service;

import com.claims.model.ApprovalStatus;
import com.claims.model.ClaimRecord;
import com.claims.model.ValidationStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * ════════════════════════════════════════════════════════════════
 *  COBOL PROCEDURE DIVISION — PROGRAM-ID. PROCESS-CLAIM
 * ════════════════════════════════════════════════════════════════
 *
 * PROCEDURE DIVISION.
 *
 * *----------------------------------------------------------------
 * * MAIN-PARA: Entry point — controls overall processing flow.
 * *----------------------------------------------------------------
 *     MAIN-PARA.
 *         PERFORM INITIALIZE-CLAIM
 *         PERFORM VALIDATE-CLAIM
 *         IF VALID-CLAIM
 *             PERFORM CALCULATE-PAYABLE
 *             PERFORM DETERMINE-STATUS
 *         ELSE
 *             MOVE 'D' TO WS-APPROVAL-STATUS
 *         END-IF
 *         PERFORM DISPLAY-RESULTS
 *         STOP RUN.
 *
 * *----------------------------------------------------------------
 * * INITIALIZE-CLAIM: Reset all working storage to defaults.
 * *----------------------------------------------------------------
 *     INITIALIZE-CLAIM.
 *         MOVE ZEROS  TO WS-CLAIM-ID
 *         MOVE SPACES TO WS-POLICY-NUMBER
 *         MOVE ZEROS  TO WS-CLAIM-AMOUNT
 *         MOVE ZEROS  TO WS-DEDUCTIBLE
 *         MOVE ZEROS  TO WS-COVERAGE-LIMIT
 *         MOVE 'P'    TO WS-APPROVAL-STATUS
 *         MOVE ZEROS  TO WS-NET-AMOUNT
 *         MOVE ZEROS  TO WS-PAYABLE-AMOUNT
 *         MOVE 'V'    TO WS-VALIDATION-STATUS
 *         MOVE SPACES TO WS-ERROR-MESSAGE.
 *
 * *----------------------------------------------------------------
 * * VALIDATE-CLAIM: Apply business rules; set INVALID-CLAIM on fail.
 * *----------------------------------------------------------------
 *     VALIDATE-CLAIM.
 *         MOVE 'V'    TO WS-VALIDATION-STATUS
 *         MOVE SPACES TO WS-ERROR-MESSAGE
 *
 *         IF WS-CLAIM-AMOUNT <= ZEROS
 *             MOVE 'I' TO WS-VALIDATION-STATUS
 *             MOVE 'CLAIM AMOUNT MUST BE GREATER THAN ZERO'
 *                 TO WS-ERROR-MESSAGE
 *         END-IF
 *
 *         IF WS-COVERAGE-LIMIT <= ZEROS
 *             MOVE 'I' TO WS-VALIDATION-STATUS
 *             MOVE 'COVERAGE LIMIT MUST BE GREATER THAN ZERO'
 *                 TO WS-ERROR-MESSAGE
 *         END-IF
 *
 *         IF WS-DEDUCTIBLE < ZEROS
 *             MOVE 'I' TO WS-VALIDATION-STATUS
 *             MOVE 'DEDUCTIBLE CANNOT BE NEGATIVE'
 *                 TO WS-ERROR-MESSAGE
 *         END-IF
 *
 *         IF WS-DEDUCTIBLE >= WS-COVERAGE-LIMIT
 *             MOVE 'I' TO WS-VALIDATION-STATUS
 *             MOVE 'DEDUCTIBLE CANNOT EQUAL OR EXCEED COVERAGE LIMIT'
 *                 TO WS-ERROR-MESSAGE
 *         END-IF.
 *
 * *----------------------------------------------------------------
 * * CALCULATE-PAYABLE: Compute net and payable amounts.
 * *   WS-NET-AMOUNT     = MIN(WS-CLAIM-AMOUNT, WS-COVERAGE-LIMIT)
 * *   WS-PAYABLE-AMOUNT = WS-NET-AMOUNT - WS-DEDUCTIBLE
 * *----------------------------------------------------------------
 *     CALCULATE-PAYABLE.
 *         IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
 *             MOVE WS-COVERAGE-LIMIT TO WS-NET-AMOUNT
 *         ELSE
 *             MOVE WS-CLAIM-AMOUNT   TO WS-NET-AMOUNT
 *         END-IF
 *         SUBTRACT WS-DEDUCTIBLE FROM WS-NET-AMOUNT
 *             GIVING WS-PAYABLE-AMOUNT.
 *
 * *----------------------------------------------------------------
 * * DETERMINE-STATUS: Set WS-APPROVAL-STATUS (A=APPROVED, D=DENIED).
 * *----------------------------------------------------------------
 *     DETERMINE-STATUS.
 *         IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
 *             MOVE 'D' TO WS-APPROVAL-STATUS
 *         ELSE
 *             IF WS-PAYABLE-AMOUNT <= ZEROS
 *                 MOVE 'D' TO WS-APPROVAL-STATUS
 *             ELSE
 *                 MOVE 'A' TO WS-APPROVAL-STATUS
 *             END-IF
 *         END-IF.
 *
 * *----------------------------------------------------------------
 * * DISPLAY-RESULTS: Write claim summary to SYSOUT.
 * *----------------------------------------------------------------
 *     DISPLAY-RESULTS.
 *         DISPLAY '================================================='
 *         DISPLAY 'CLAIM ID      : ' WS-CLAIM-ID
 *         DISPLAY 'POLICY NUMBER : ' WS-POLICY-NUMBER
 *         DISPLAY 'CLAIM AMOUNT  : ' WS-CLAIM-AMOUNT
 *         DISPLAY 'DEDUCTIBLE    : ' WS-DEDUCTIBLE
 *         DISPLAY 'COVERAGE LIMIT: ' WS-COVERAGE-LIMIT
 *         DISPLAY 'NET AMOUNT    : ' WS-NET-AMOUNT
 *         DISPLAY 'PAYABLE AMOUNT: ' WS-PAYABLE-AMOUNT
 *         DISPLAY 'STATUS        : ' WS-APPROVAL-STATUS
 *         IF INVALID-CLAIM
 *             DISPLAY 'ERROR         : ' WS-ERROR-MESSAGE
 *         END-IF
 *         DISPLAY '================================================='.
 *
 * ════════════════════════════════════════════════════════════════
 */
public class ClaimProcessorService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // ── PIC picture-clause upper bounds ──────────────────────────
    private static final BigDecimal MAX_97V99 = new BigDecimal("9999999.99"); // PIC 9(7)V99
    private static final BigDecimal MAX_95V99 = new BigDecimal("99999.99");   // PIC 9(5)V99

    // ═════════════════════════════════════════════════════════════
    // MAIN-PARA — PERFORM sequence + STOP RUN
    // ═════════════════════════════════════════════════════════════
    public void mainPara(ClaimRecord ws) {
        initializeClaim(ws);          // PERFORM INITIALIZE-CLAIM
        validateClaim(ws);            // PERFORM VALIDATE-CLAIM

        if (ws.isValidClaim()) {      // IF VALID-CLAIM
            calculatePayable(ws);     //   PERFORM CALCULATE-PAYABLE
            determineStatus(ws);      //   PERFORM DETERMINE-STATUS
        } else {                      // ELSE
            ws.setApprovalStatus(ApprovalStatus.DENIED); // MOVE 'D' TO WS-APPROVAL-STATUS
        }                             // END-IF

        displayResults(ws);           // PERFORM DISPLAY-RESULTS
    }                                 // STOP RUN (method returns)

    // ═════════════════════════════════════════════════════════════
    // INITIALIZE-CLAIM
    //   In COBOL batch processing the full INITIALIZE runs before the
    //   READ that loads input fields from the file.  Here the input
    //   fields (claimId … coverageLimit) arrive pre-populated from
    //   the caller, so we only reset the output / computed fields —
    //   exactly what the READ would overwrite anyway in true COBOL.
    //
    //   Fields reset:
    //     MOVE 'P'    TO WS-APPROVAL-STATUS
    //     MOVE ZEROS  TO WS-NET-AMOUNT
    //     MOVE ZEROS  TO WS-PAYABLE-AMOUNT
    //     MOVE 'V'    TO WS-VALIDATION-STATUS
    //     MOVE SPACES TO WS-ERROR-MESSAGE
    // ═════════════════════════════════════════════════════════════
    void initializeClaim(ClaimRecord ws) {
        ws.setApprovalStatus(ApprovalStatus.PENDING);         // MOVE 'P'    TO WS-APPROVAL-STATUS
        ws.setNetAmount(ZERO);                                // MOVE ZEROS  TO WS-NET-AMOUNT
        ws.setPayableAmount(ZERO);                            // MOVE ZEROS  TO WS-PAYABLE-AMOUNT
        ws.setValidationStatus(ValidationStatus.VALID);       // MOVE 'V'    TO WS-VALIDATION-STATUS
        ws.setErrorMessage("");                               // MOVE SPACES TO WS-ERROR-MESSAGE
    }

    // ═════════════════════════════════════════════════════════════
    // VALIDATE-CLAIM
    //   Checks each business rule in sequence (mirrors COBOL IF blocks).
    //   Last failing rule wins — matches COBOL sequential MOVE behaviour.
    // ═════════════════════════════════════════════════════════════
    void validateClaim(ClaimRecord ws) {
        ws.setValidationStatus(ValidationStatus.VALID);       // MOVE 'V'    TO WS-VALIDATION-STATUS
        ws.setErrorMessage("");                               // MOVE SPACES TO WS-ERROR-MESSAGE

        // PIC range guards (picture-clause overflow)
        if (ws.getClaimId() < 0 || ws.getClaimId() > 99_999_999L) {
            markInvalid(ws, "WS-CLAIM-ID OUT OF PIC 9(8) RANGE");
        }
        if (ws.getPolicyNumber() == null || ws.getPolicyNumber().isBlank()) {
            markInvalid(ws, "WS-POLICY-NUMBER IS REQUIRED (PIC X(10))");
        }
        if (ws.getClaimAmount() != null && ws.getClaimAmount().compareTo(MAX_97V99) > 0) {
            markInvalid(ws, "WS-CLAIM-AMOUNT EXCEEDS PIC 9(7)V99 MAX");
        }
        if (ws.getDeductible() != null && ws.getDeductible().compareTo(MAX_95V99) > 0) {
            markInvalid(ws, "WS-DEDUCTIBLE EXCEEDS PIC 9(5)V99 MAX");
        }
        if (ws.getCoverageLimit() != null && ws.getCoverageLimit().compareTo(MAX_97V99) > 0) {
            markInvalid(ws, "WS-COVERAGE-LIMIT EXCEEDS PIC 9(7)V99 MAX");
        }

        // IF WS-CLAIM-AMOUNT <= ZEROS
        if (ws.getClaimAmount() == null || ws.getClaimAmount().compareTo(ZERO) <= 0) {
            markInvalid(ws, "CLAIM AMOUNT MUST BE GREATER THAN ZERO");
        }

        // IF WS-COVERAGE-LIMIT <= ZEROS
        if (ws.getCoverageLimit() == null || ws.getCoverageLimit().compareTo(ZERO) <= 0) {
            markInvalid(ws, "COVERAGE LIMIT MUST BE GREATER THAN ZERO");
        }

        // IF WS-DEDUCTIBLE < ZEROS
        if (ws.getDeductible() == null || ws.getDeductible().compareTo(ZERO) < 0) {
            markInvalid(ws, "DEDUCTIBLE CANNOT BE NEGATIVE");
        }

        // IF WS-DEDUCTIBLE >= WS-COVERAGE-LIMIT
        if (ws.getDeductible() != null && ws.getCoverageLimit() != null
                && ws.getDeductible().compareTo(ws.getCoverageLimit()) >= 0) {
            markInvalid(ws, "DEDUCTIBLE CANNOT EQUAL OR EXCEED COVERAGE LIMIT");
        }
    }

    // ═════════════════════════════════════════════════════════════
    // CALCULATE-PAYABLE
    //   WS-NET-AMOUNT     = MIN(WS-CLAIM-AMOUNT, WS-COVERAGE-LIMIT)
    //   WS-PAYABLE-AMOUNT = WS-NET-AMOUNT - WS-DEDUCTIBLE
    // ═════════════════════════════════════════════════════════════
    void calculatePayable(ClaimRecord ws) {
        BigDecimal claimAmount   = scale2(ws.getClaimAmount());
        BigDecimal coverageLimit = scale2(ws.getCoverageLimit());
        BigDecimal deductible    = scale2(ws.getDeductible());

        // IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
        //     MOVE WS-COVERAGE-LIMIT TO WS-NET-AMOUNT
        // ELSE
        //     MOVE WS-CLAIM-AMOUNT   TO WS-NET-AMOUNT
        BigDecimal netAmount = claimAmount.compareTo(coverageLimit) > 0
                ? coverageLimit   // capped at coverage limit
                : claimAmount;

        ws.setNetAmount(netAmount);

        // SUBTRACT WS-DEDUCTIBLE FROM WS-NET-AMOUNT GIVING WS-PAYABLE-AMOUNT
        BigDecimal payable = netAmount.subtract(deductible).setScale(2, RoundingMode.HALF_UP);
        ws.setPayableAmount(payable);
    }

    // ═════════════════════════════════════════════════════════════
    // DETERMINE-STATUS
    //   IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT → DENIED
    //   ELSE IF WS-PAYABLE-AMOUNT <= ZEROS     → DENIED
    //   ELSE                                   → APPROVED
    // ═════════════════════════════════════════════════════════════
    void determineStatus(ClaimRecord ws) {
        // IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
        if (ws.getClaimAmount().compareTo(ws.getCoverageLimit()) > 0) {
            ws.setApprovalStatus(ApprovalStatus.DENIED);    // MOVE 'D' TO WS-APPROVAL-STATUS

        } else {
            // IF WS-PAYABLE-AMOUNT <= ZEROS
            if (ws.getPayableAmount().compareTo(ZERO) <= 0) {
                ws.setApprovalStatus(ApprovalStatus.DENIED);    // MOVE 'D' TO WS-APPROVAL-STATUS
            } else {
                ws.setApprovalStatus(ApprovalStatus.APPROVED);  // MOVE 'A' TO WS-APPROVAL-STATUS
            }
        }
    }

    // ═════════════════════════════════════════════════════════════
    // DISPLAY-RESULTS  (COBOL DISPLAY → System.out)
    // ═════════════════════════════════════════════════════════════
    void displayResults(ClaimRecord ws) {
        String sep = "=".repeat(51);
        System.out.println(sep);
        System.out.printf("CLAIM ID      : %08d%n",  ws.getClaimId());
        System.out.printf("POLICY NUMBER : %-10s%n", ws.getPolicyNumber());
        System.out.printf("CLAIM AMOUNT  : %10.2f%n",ws.getClaimAmount());
        System.out.printf("DEDUCTIBLE    : %10.2f%n",ws.getDeductible());
        System.out.printf("COVERAGE LIMIT: %10.2f%n",ws.getCoverageLimit());
        System.out.printf("NET AMOUNT    : %10.2f%n",ws.getNetAmount());
        System.out.printf("PAYABLE AMOUNT: %10.2f%n",ws.getPayableAmount());
        System.out.printf("STATUS        : %s (%c)%n",
                ws.getApprovalStatus(), ws.getApprovalStatus().getCode());

        // IF INVALID-CLAIM
        if (ws.isInvalidClaim()) {
            System.out.printf("ERROR         : %s%n", ws.getErrorMessage());
        }
        System.out.println(sep);
    }

    // ── Private helpers ───────────────────────────────────────────

    /** COBOL: MOVE 'I' TO WS-VALIDATION-STATUS + MOVE msg TO WS-ERROR-MESSAGE */
    private void markInvalid(ClaimRecord ws, String message) {
        ws.setValidationStatus(ValidationStatus.INVALID);
        ws.setErrorMessage(message);
    }

    /** Enforce V99 (2 decimal places) — COBOL implicit on PIC 9(n)V99 */
    private BigDecimal scale2(BigDecimal v) {
        return v == null ? ZERO : v.setScale(2, RoundingMode.HALF_UP);
    }
}
