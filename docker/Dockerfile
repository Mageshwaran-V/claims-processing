# ═══════════════════════════════════════════════════════════════════
# Multi-stage CI/CD Dockerfile — Claims Processing System
#
# Stages:
#   deps      Download JUnit/Hamcrest JARs (cached layer)
#   builder   Compile main sources
#   tester    Compile + run all unit tests (CI gate)
#   runtime   Minimal JRE image for production
# ═══════════════════════════════════════════════════════════════════

# ───────────────────────────────────────────────────────────────────
# Stage 1 — deps
#   Downloads test JARs once; cached as long as versions don't change.
# ───────────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jdk-alpine AS deps

WORKDIR /deps

ARG JUNIT_VERSION=4.13.2
ARG HAMCREST_VERSION=2.2
ARG MAVEN_CENTRAL=https://repo1.maven.org/maven2

RUN wget -q "${MAVEN_CENTRAL}/junit/junit/${JUNIT_VERSION}/junit-${JUNIT_VERSION}.jar" \
         -O junit.jar \
 && wget -q "${MAVEN_CENTRAL}/org/hamcrest/hamcrest/${HAMCREST_VERSION}/hamcrest-${HAMCREST_VERSION}.jar" \
         -O hamcrest.jar


# ───────────────────────────────────────────────────────────────────
# Stage 2 — builder
#   Compiles all main sources targeting Java 17.
# ───────────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app

COPY src/main/java ./src/main/java

RUN mkdir -p out \
 && find src/main/java -name "*.java" > sources.txt \
 && javac --release 17 -d out @sources.txt \
 && echo "Main sources compiled OK"


# ───────────────────────────────────────────────────────────────────
# Stage 3 — tester  (CI gate — image fails if any test fails)
#   Compiles test sources and runs every JUnit class.
#   docker build --target tester will fail the build on test failure.
# ───────────────────────────────────────────────────────────────────
FROM builder AS tester

COPY --from=deps /deps/junit.jar    lib/junit.jar
COPY --from=deps /deps/hamcrest.jar lib/hamcrest.jar
COPY src/test/java ./src/test/java

RUN find src/test/java -name "*.java" > test-sources.txt \
 && javac --release 17 \
          -cp "out:lib/junit.jar:lib/hamcrest.jar" \
          -d out-test @test-sources.txt \
 && echo "Test sources compiled OK"

ENV TEST_CLASSES="\
  com.claims.service.InitializeClaimTest \
  com.claims.service.ValidateClaimTest \
  com.claims.service.CalculatePayableTest \
  com.claims.service.DetermineStatusTest \
  com.claims.service.DisplayResultsTest \
  com.claims.service.MainParaTest"

# RUN at build time so the image itself is the test report
RUN java -cp "out:out-test:lib/junit.jar:lib/hamcrest.jar" \
         org.junit.runner.JUnitCore \
         com.claims.service.InitializeClaimTest \
         com.claims.service.ValidateClaimTest \
         com.claims.service.CalculatePayableTest \
         com.claims.service.DetermineStatusTest \
         com.claims.service.DisplayResultsTest \
         com.claims.service.MainParaTest \
  | tee /tmp/test-results.txt \
  && grep -q "^OK" /tmp/test-results.txt

# Keep results accessible via `docker cp`
RUN mkdir -p /reports && cp /tmp/test-results.txt /reports/test-results.txt

LABEL stage="tester"
LABEL description="CI test gate — all 87 unit tests must pass to build this image"


# ───────────────────────────────────────────────────────────────────
# Stage 4 — runtime  (production image)
#   JRE only — no compiler, no test JARs, no source files.
#   Copies only the compiled main classes from the builder stage.
# ───────────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine AS runtime

LABEL maintainer="claims-team"
LABEL description="Claims Processing System — production runtime"
LABEL version="1.0.0"

# Non-root user for security
RUN addgroup -S claims && adduser -S claims -G claims

WORKDIR /app

COPY --from=builder /app/out ./out

USER claims

ENTRYPOINT ["java", "-cp", "out", "com.claims.processor.ClaimProcessor"]
