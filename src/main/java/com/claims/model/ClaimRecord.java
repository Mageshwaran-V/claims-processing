package com.claims.model;

import java.math.BigDecimal;

/**
 * COBOL WORKING-STORAGE SECTION equivalent.
 *
 * ── Input record ────────────────────────────────────────────────
 *   01 WS-CLAIM-RECORD.
 *      05 WS-CLAIM-ID            PIC 9(8).
 *      05 WS-POLICY-NUMBER       PIC X(10).
 *      05 WS-CLAIM-AMOUNT        PIC 9(7)V99.
 *      05 WS-DEDUCTIBLE          PIC 9(5)V99.
 *      05 WS-COVERAGE-LIMIT      PIC 9(7)V99.
 *      05 WS-APPROVAL-STATUS     PIC X(1).
 *         88 APPROVED            VALUE 'A'.
 *         88 DENIED              VALUE 'D'.
 *         88 PENDING             VALUE 'P'.
 *
 * ── Computed fields ─────────────────────────────────────────────
 *   01 WS-COMPUTED-FIELDS.
 *      05 WS-NET-AMOUNT          PIC 9(7)V99.
 *      05 WS-PAYABLE-AMOUNT      PIC 9(7)V99.
 *
 * ── Validation fields ────────────────────────────────────────────
 *   01 WS-VALIDATION-FIELDS.
 *      05 WS-VALIDATION-STATUS   PIC X(1).
 *         88 VALID-CLAIM         VALUE 'V'.
 *         88 INVALID-CLAIM       VALUE 'I'.
 *      05 WS-ERROR-MESSAGE       PIC X(50).
 *
 * Type mapping:
 *   PIC 9(n)V99 → BigDecimal   (exact fixed-point arithmetic)
 *   PIC X(n)    → String
 *   PIC 9(n)    → long
 */
public class ClaimRecord {

    // ── WS-CLAIM-RECORD ──────────────────────────────────────────

    /** PIC 9(8) */
    private long claimId;

    /** PIC X(10) */
    private String policyNumber;

    /** PIC 9(7)V99 */
    private BigDecimal claimAmount;

    /** PIC 9(5)V99 */
    private BigDecimal deductible;

    /** PIC 9(7)V99 */
    private BigDecimal coverageLimit;

    /** PIC X(1) — 88-levels: A=APPROVED, D=DENIED, P=PENDING */
    private ApprovalStatus approvalStatus;

    // ── WS-COMPUTED-FIELDS ───────────────────────────────────────

    /** PIC 9(7)V99 — MIN(claimAmount, coverageLimit) */
    private BigDecimal netAmount;

    /** PIC 9(7)V99 — netAmount - deductible */
    private BigDecimal payableAmount;

    // ── WS-VALIDATION-FIELDS ─────────────────────────────────────

    /** PIC X(1) — 88-levels: V=VALID-CLAIM, I=INVALID-CLAIM */
    private ValidationStatus validationStatus;

    /** PIC X(50) */
    private String errorMessage;

    // ── Constructors ─────────────────────────────────────────────

    public ClaimRecord() {
        // COBOL: MOVE ZEROS/SPACES/PENDING defaults on program load
        this.approvalStatus   = ApprovalStatus.PENDING;
        this.validationStatus = ValidationStatus.VALID;
        this.netAmount        = BigDecimal.ZERO;
        this.payableAmount    = BigDecimal.ZERO;
        this.errorMessage     = "";
    }

    public ClaimRecord(long claimId, String policyNumber, BigDecimal claimAmount,
                       BigDecimal deductible, BigDecimal coverageLimit) {
        this();
        this.claimId       = claimId;
        this.policyNumber  = policyNumber;
        this.claimAmount   = claimAmount;
        this.deductible    = deductible;
        this.coverageLimit = coverageLimit;
    }

    // ── 88-level condition checks ─────────────────────────────────

    /** COBOL: IF APPROVED   */  public boolean isApproved()     { return approvalStatus   == ApprovalStatus.APPROVED;     }
    /** COBOL: IF DENIED     */  public boolean isDenied()       { return approvalStatus   == ApprovalStatus.DENIED;       }
    /** COBOL: IF PENDING    */  public boolean isPending()      { return approvalStatus   == ApprovalStatus.PENDING;      }
    /** COBOL: IF VALID-CLAIM*/  public boolean isValidClaim()   { return validationStatus == ValidationStatus.VALID;      }
    /** COBOL: IF INVALID-CLAIM*/public boolean isInvalidClaim() { return validationStatus == ValidationStatus.INVALID;    }

    // ── Getters & Setters ─────────────────────────────────────────

    public long getClaimId() { return claimId; }
    public void setClaimId(long claimId) { this.claimId = claimId; }

    public String getPolicyNumber() { return policyNumber; }
    public void setPolicyNumber(String policyNumber) {
        if (policyNumber != null && policyNumber.length() > 10)
            throw new IllegalArgumentException("WS-POLICY-NUMBER exceeds PIC X(10)");
        this.policyNumber = policyNumber;
    }

    public BigDecimal getClaimAmount()  { return claimAmount; }
    public void setClaimAmount(BigDecimal v)  { this.claimAmount  = v; }

    public BigDecimal getDeductible()   { return deductible; }
    public void setDeductible(BigDecimal v)   { this.deductible   = v; }

    public BigDecimal getCoverageLimit(){ return coverageLimit; }
    public void setCoverageLimit(BigDecimal v){ this.coverageLimit = v; }

    public ApprovalStatus getApprovalStatus()  { return approvalStatus; }
    public void setApprovalStatus(ApprovalStatus v){ this.approvalStatus = v; }

    public BigDecimal getNetAmount()    { return netAmount; }
    public void setNetAmount(BigDecimal v)    { this.netAmount    = v; }

    public BigDecimal getPayableAmount(){ return payableAmount; }
    public void setPayableAmount(BigDecimal v){ this.payableAmount = v; }

    public ValidationStatus getValidationStatus()  { return validationStatus; }
    public void setValidationStatus(ValidationStatus v){ this.validationStatus = v; }

    public String getErrorMessage()  { return errorMessage; }
    public void setErrorMessage(String v){ this.errorMessage = v; }
}
