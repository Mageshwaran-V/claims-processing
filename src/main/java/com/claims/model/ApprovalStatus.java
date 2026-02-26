package com.claims.model;

/**
 * COBOL equivalent:
 *   05 WS-APPROVAL-STATUS PIC X(1).
 *      88 APPROVED VALUE 'A'.
 *      88 DENIED   VALUE 'D'.
 *      88 PENDING  VALUE 'P'.
 */
public enum ApprovalStatus {

    APPROVED('A'),
    DENIED('D'),
    PENDING('P');

    private final char code;

    ApprovalStatus(char code) {
        this.code = code;
    }

    public char getCode() {
        return code;
    }

    public static ApprovalStatus fromCode(char code) {
        for (ApprovalStatus status : values()) {
            if (status.code == code) return status;
        }
        throw new IllegalArgumentException("Unknown approval status code: " + code);
    }
}
