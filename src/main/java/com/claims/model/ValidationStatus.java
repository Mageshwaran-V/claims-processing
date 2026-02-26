package com.claims.model;

/**
 * COBOL equivalent:
 *   01 WS-VALIDATION-FIELDS.
 *      05 WS-VALIDATION-STATUS PIC X(1).
 *         88 VALID-CLAIM   VALUE 'V'.
 *         88 INVALID-CLAIM VALUE 'I'.
 */
public enum ValidationStatus {
    VALID('V'),
    INVALID('I');

    private final char code;

    ValidationStatus(char code) { this.code = code; }

    public char getCode() { return code; }

    /** COBOL: IF VALID-CLAIM */
    public boolean isValid()   { return this == VALID;   }

    /** COBOL: IF INVALID-CLAIM */
    public boolean isInvalid() { return this == INVALID; }
}
