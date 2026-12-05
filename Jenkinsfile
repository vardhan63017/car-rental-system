/*
 * Rentaly CI pipeline (Jenkins "Pipeline as Code").
 *
 * What this pipeline does:
 *   1. Environment - checks Java and the Maven wrapper
 *   2. Build       - compiles the Spring Boot application
 *   3. Test        - runs all tests with H2 in-memory (no MySQL needed)
 *   4. Package     - builds and archives target/*.jar
 *   5. Docker      - builds a Docker image (can be skipped)
 *
 * Requirements on the Jenkins agent:
 *   - Java 17 available on PATH
 *   - Docker installed (only for the "Docker Image" stage)
 *   - Internet access on the first run so the Maven wrapper can download Maven
 *
 * How to use it:
 *   - Create a Jenkins "Pipeline" job
 *   - Choose "Pipeline script from SCM"
 *   - Point it at this Git repository
 *   - Set "Script Path" to: rental-app/Jenkinsfile
 *
 * This file assumes a Linux agent (it uses the `sh` step).
 * Uncheck the BUILD_DOCKER parameter to skip the Docker stage.
 */

pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    parameters {
        booleanParam(
            name: 'BUILD_DOCKER',
            defaultValue: true,
            description: 'Build the Docker image (requires Docker on the agent).'
        )
    }

    environment {
        IMAGE_NAME = 'rentaly'
        MAVEN_OPTS = '-Dfile.encoding=UTF-8'
    }

    stages {

        stage('Environment') {
            steps {
                sh 'java -version'
                sh 'chmod +x ./mvnw'
                sh './mvnw -v'
            }
        }

        stage('Build') {
            steps {
                sh './mvnw -B clean compile'
            }
        }

        stage('Test') {
            steps {
                sh './mvnw -B test'
            }
        }

        stage('Package') {
            steps {
                sh './mvnw -B -DskipTests package'
                archiveArtifacts artifacts: 'target/*.jar', fingerprint: true
            }
        }

        stage('Docker Image') {
            when {
                expression { return params.BUILD_DOCKER }
            }
            steps {
                script {
                    sh 'docker --version'
                    sh "docker build -t ${env.IMAGE_NAME}:${env.BUILD_NUMBER} -t ${env.IMAGE_NAME}:latest ."
                    echo "Built image ${env.IMAGE_NAME}:${env.BUILD_NUMBER} (also tagged latest)."
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
        }
        success {
            echo 'Pipeline finished successfully.'
        }
        failure {
            echo 'Pipeline failed. Check the stage logs above.'
        }
    }
}
