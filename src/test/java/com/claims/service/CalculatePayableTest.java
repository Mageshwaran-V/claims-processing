package com.claims.service;

import com.claims.model.ClaimRecord;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for CALCULATE-PAYABLE paragraph.
 *
 * COBOL:
 *   CALCULATE-PAYABLE.
 *       IF WS-CLAIM-AMOUNT > WS-COVERAGE-LIMIT
 *           MOVE WS-COVERAGE-LIMIT TO WS-NET-AMOUNT
 *       ELSE
 *           MOVE WS-CLAIM-AMOUNT   TO WS-NET-AMOUNT
 *       END-IF
 *       SUBTRACT WS-DEDUCTIBLE FROM WS-NET-AMOUNT
 *           GIVING WS-PAYABLE-AMOUNT.
 */
public class CalculatePayableTest {

    private ClaimProcessorService service;

    @Before
    public void setUp() {
        service = new ClaimProcessorService();
    }

    private ClaimRecord claim(String amount, String deductible, String limit) {
        return new ClaimRecord(1L, "POL-TEST",
                new BigDecimal(amount),
                new BigDecimal(deductible),
                new BigDecimal(limit));
    }

    // ── WS-NET-AMOUNT = WS-CLAIM-AMOUNT (claim < limit) ──────────

    @Test
    public void calculatePayable_netAmountIsClaimWhenBelowCoverageLimit() {
        ClaimRecord ws = claim("5000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getNetAmount(), comparesEqualTo(new BigDecimal("5000.00")));
    }

    @Test
    public void calculatePayable_payableIsNetMinusDeductibleWhenBelowLimit() {
        ClaimRecord ws = claim("5000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        // 5000.00 - 500.00 = 4500.00
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("4500.00")));
    }

    // ── WS-NET-AMOUNT = WS-COVERAGE-LIMIT (claim > limit) ────────

    @Test
    public void calculatePayable_netAmountIsCappedAtCoverageLimitWhenExceeds() {
        ClaimRecord ws = claim("15000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getNetAmount(), comparesEqualTo(new BigDecimal("10000.00")));
    }

    @Test
    public void calculatePayable_payableUsesCapWhenClaimExceedsLimit() {
        ClaimRecord ws = claim("15000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        // NET = 10000.00, payable = 10000.00 - 500.00 = 9500.00
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("9500.00")));
    }

    // ── Boundary: claim exactly equals limit ──────────────────────

    @Test
    public void calculatePayable_netAmountIsClaimWhenExactlyAtLimit() {
        ClaimRecord ws = claim("10000.00", "1000.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getNetAmount(), comparesEqualTo(new BigDecimal("10000.00")));
    }

    @Test
    public void calculatePayable_payableCorrectWhenClaimEqualsLimit() {
        ClaimRecord ws = claim("10000.00", "1000.00", "10000.00");
        service.calculatePayable(ws);
        // 10000.00 - 1000.00 = 9000.00
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("9000.00")));
    }

    // ── Deductible scenarios ──────────────────────────────────────

    @Test
    public void calculatePayable_payableIsNegativeWhenDeductibleExceedsClaim() {
        ClaimRecord ws = claim("300.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        // 300.00 - 500.00 = -200.00  (DETERMINE-STATUS will DENY this)
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("-200.00")));
    }

    @Test
    public void calculatePayable_payableIsZeroWhenDeductibleEqualsNet() {
        ClaimRecord ws = claim("500.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getPayableAmount().compareTo(BigDecimal.ZERO), is(0));
    }

    @Test
    public void calculatePayable_payableIsNetWhenDeductibleIsZero() {
        ClaimRecord ws = claim("7000.00", "0.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("7000.00")));
    }

    // ── PIC V99: scale enforced to 2 decimal places ───────────────

    @Test
    public void calculatePayable_resultIsScaledToTwoDecimalPlaces() {
        ClaimRecord ws = claim("1000.005", "0.00", "9999999.99");
        service.calculatePayable(ws);
        assertThat(ws.getPayableAmount().scale(), is(2));
    }

    @Test
    public void calculatePayable_subtractWithDecimalPrecision() {
        ClaimRecord ws = claim("1000.75", "100.25", "9999999.99");
        service.calculatePayable(ws);
        // 1000.75 - 100.25 = 900.50
        assertThat(ws.getPayableAmount(), comparesEqualTo(new BigDecimal("900.50")));
    }

    // ── Both output fields are always set ─────────────────────────

    @Test
    public void calculatePayable_alwaysSetsNetAmount() {
        ClaimRecord ws = claim("5000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getNetAmount(), notNullValue());
    }

    @Test
    public void calculatePayable_alwaysSetsPayableAmount() {
        ClaimRecord ws = claim("5000.00", "500.00", "10000.00");
        service.calculatePayable(ws);
        assertThat(ws.getPayableAmount(), notNullValue());
    }
}
