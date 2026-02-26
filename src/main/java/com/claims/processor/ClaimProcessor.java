package com.claims.processor;

import com.claims.model.ClaimRecord;
import com.claims.service.ClaimProcessorService;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * Entry point — equivalent to the JCL job that invokes PROGRAM-ID. PROCESS-CLAIM.
 *
 * Each call to service.mainPara(claim) mirrors one execution of PROCESS-CLAIM
 * (INITIALIZE → VALIDATE → CALCULATE-PAYABLE → DETERMINE-STATUS → DISPLAY-RESULTS).
 */
public class ClaimProcessor {

    public static void main(String[] args) {
        ClaimProcessorService service = new ClaimProcessorService();

        List<ClaimRecord> claims = Arrays.asList(

            // Case 1: APPROVED — normal claim within limit, deductible applied
            new ClaimRecord(10000001L, "POL-001",
                new BigDecimal("5000.00"),   // claimAmount
                new BigDecimal("500.00"),    // deductible
                new BigDecimal("10000.00")), // coverageLimit → payable = 4500.00

            // Case 2: DENIED — claim amount exceeds coverage limit
            new ClaimRecord(10000002L, "POL-002",
                new BigDecimal("15000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00")),

            // Case 3: DENIED — deductible wipes out payable (300 - 500 = -200)
            new ClaimRecord(10000003L, "POL-003",
                new BigDecimal("300.00"),
                new BigDecimal("500.00"),
                new BigDecimal("10000.00")),

            // Case 4: APPROVED — claim exactly at coverage limit
            new ClaimRecord(10000004L, "POL-004",
                new BigDecimal("10000.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("10000.00")), // payable = 9000.00

            // Case 5: DENIED by VALIDATE-CLAIM — deductible >= coverageLimit
            new ClaimRecord(10000005L, "POL-005",
                new BigDecimal("8000.00"),
                new BigDecimal("5000.00"),   // deductible = coverageLimit → INVALID
                new BigDecimal("5000.00")),

            // Case 6: DENIED by VALIDATE-CLAIM — zero claim amount
            new ClaimRecord(10000006L, "POL-006",
                new BigDecimal("0.00"),
                new BigDecimal("200.00"),
                new BigDecimal("10000.00"))
        );

        System.out.println("*".repeat(51));
        System.out.println("   CLAIMS PROCESSING SYSTEM  —  PROCESS-CLAIM");
        System.out.println("*".repeat(51));

        for (ClaimRecord claim : claims) {
            service.mainPara(claim);   // PERFORM MAIN-PARA ... STOP RUN
        }

        System.out.println();
        System.out.println("  *** PROCESSING COMPLETE — " + claims.size() + " CLAIMS PROCESSED ***");
    }
}
