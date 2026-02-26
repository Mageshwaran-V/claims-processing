// ═══════════════════════════════════════════════════════════════════
// Jenkinsfile — Declarative Pipeline for Claims Processing System
// ═══════════════════════════════════════════════════════════════════

pipeline {

    agent {
        docker {
            image 'eclipse-temurin:17-jdk-alpine'
            args  '-v /var/run/docker.sock:/var/run/docker.sock'
        }
    }

    environment {
        APP_IMAGE     = 'claims-processor'
        REGISTRY      = "${env.DOCKER_REGISTRY ?: 'localhost:5000'}"
        IMAGE_TAG     = "${env.BUILD_NUMBER ?: 'latest'}"
        JUNIT_JAR     = 'lib/junit.jar'
        HAMCREST_JAR  = 'lib/hamcrest.jar'
        MAVEN_CENTRAL = 'https://repo1.maven.org/maven2'
    }

    options {
        timestamps()
        timeout(time: 15, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    stages {

        // ── 1. Checkout ──────────────────────────────────────────
        stage('Checkout') {
            steps {
                checkout scm
                echo "Branch: ${env.BRANCH_NAME ?: 'local'}"
                echo "Build : #${env.BUILD_NUMBER ?: '0'}"
                sh 'java -version'
            }
        }

        // ── 2. Dependencies ───────────────────────────────────────
        stage('Dependencies') {
            steps {
                sh '''
                    mkdir -p lib
                    wget -q "${MAVEN_CENTRAL}/junit/junit/4.13.2/junit-4.13.2.jar" \
                             -O "${JUNIT_JAR}"
                    wget -q "${MAVEN_CENTRAL}/org/hamcrest/hamcrest/2.2/hamcrest-2.2.jar" \
                             -O "${HAMCREST_JAR}"
                    echo "JARs downloaded:"
                    ls -lh lib/
                '''
            }
        }

        // ── 3. Compile ────────────────────────────────────────────
        stage('Compile') {
            steps {
                sh '''
                    mkdir -p out
                    find src/main/java -name "*.java" > sources.txt
                    javac --release 17 -d out @sources.txt
                    echo "Compiled $(find out -name '*.class' | wc -l) class files"
                '''
            }
        }

        // ── 4. Unit Tests ─────────────────────────────────────────
        stage('Unit Tests') {
            steps {
                sh '''
                    mkdir -p out-test reports
                    find src/test/java -name "*.java" > test-sources.txt
                    javac --release 17 \
                          -cp "out:${JUNIT_JAR}:${HAMCREST_JAR}" \
                          -d out-test @test-sources.txt

                    java -cp "out:out-test:${JUNIT_JAR}:${HAMCREST_JAR}" \
                         org.junit.runner.JUnitCore \
                         com.claims.service.InitializeClaimTest \
                         com.claims.service.ValidateClaimTest \
                         com.claims.service.CalculatePayableTest \
                         com.claims.service.DetermineStatusTest \
                         com.claims.service.DisplayResultsTest \
                         com.claims.service.MainParaTest \
                    | tee reports/test-results.txt

                    grep -q "^OK" reports/test-results.txt
                '''
            }
            post {
                always {
                    archiveArtifacts artifacts: 'reports/test-results.txt',
                                     allowEmptyArchive: true
                }
                failure {
                    echo 'Tests failed — blocking pipeline.'
                }
            }
        }

        // ── 5. Build CI Image ─────────────────────────────────────
        stage('Build CI Image') {
            when {
                anyOf {
                    branch 'main'
                    branch 'develop'
                    changeRequest()
                }
            }
            steps {
                sh """
                    docker build \
                        --target tester \
                        -t ${APP_IMAGE}:ci-${IMAGE_TAG} \
                        -f docker/Dockerfile .
                    docker tag ${APP_IMAGE}:ci-${IMAGE_TAG} ${APP_IMAGE}:ci-latest
                """
            }
        }

        // ── 6. Build Runtime Image ────────────────────────────────
        stage('Build Runtime Image') {
            when {
                branch 'main'
            }
            steps {
                sh """
                    docker build \
                        --target runtime \
                        -t ${APP_IMAGE}:${IMAGE_TAG} \
                        -t ${APP_IMAGE}:latest \
                        -f docker/Dockerfile .
                """
            }
        }

        // ── 7. Push to Registry ───────────────────────────────────
        stage('Push') {
            when {
                branch 'main'
            }
            steps {
                withCredentials([usernamePassword(
                        credentialsId: 'docker-registry-credentials',
                        usernameVariable: 'DOCKER_USER',
                        passwordVariable: 'DOCKER_PASS')]) {
                    sh """
                        echo "${DOCKER_PASS}" | docker login ${REGISTRY} \
                            -u "${DOCKER_USER}" --password-stdin
                        docker tag ${APP_IMAGE}:${IMAGE_TAG} \
                            ${REGISTRY}/${APP_IMAGE}:${IMAGE_TAG}
                        docker tag ${APP_IMAGE}:latest \
                            ${REGISTRY}/${APP_IMAGE}:latest
                        docker push ${REGISTRY}/${APP_IMAGE}:${IMAGE_TAG}
                        docker push ${REGISTRY}/${APP_IMAGE}:latest
                    """
                }
            }
        }

        // ── 8. Deploy ─────────────────────────────────────────────
        stage('Deploy') {
            when {
                branch 'main'
            }
            steps {
                sh """
                    docker compose -f docker-compose.yml pull app || true
                    docker compose -f docker-compose.yml up -d app
                    echo "Deployed ${APP_IMAGE}:${IMAGE_TAG}"
                """
            }
        }
    }

    // ── Post-pipeline actions ─────────────────────────────────────
    post {
        always {
            sh 'docker image prune -f --filter label=stage=tester || true'
        }
        success {
            echo "Pipeline PASSED — ${APP_IMAGE}:${IMAGE_TAG} is ready."
        }
        failure {
            echo "Pipeline FAILED — see stage logs above."
        }
    }
}
