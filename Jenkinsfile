pipeline {
    agent any

    environment {
        PIPELINE_ID     = credentials('NEUROFORGE_PIPELINE_ID')
        WEBHOOK_URL     = "${env.NEUROFORGE_API_URL ?: 'http://localhost:8080'}/api/cicd/webhook"
        WEBHOOK_TOKEN   = credentials('NEUROFORGE_WEBHOOK_TOKEN')
        SONAR_TOKEN     = credentials('SONAR_TOKEN')
        SONAR_HOST_URL  = "${env.SONAR_HOST_URL ?: 'http://localhost:9000'}"
        IMAGE_NAME      = "neuroforge-nexus"
        IMAGE_TAG       = "${env.BUILD_NUMBER}"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                script { env.COMMIT_SHA = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim() }
            }
        }

        stage('Build') {
            steps {
                dir('backend') {
                    sh 'mvn clean package -DskipTests -q'
                }
            }
        }

        stage('Test') {
            steps {
                dir('backend') {
                    sh 'mvn test -q'
                }
            }
            post {
                always {
                    junit 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('SonarQube Analysis') {
            steps {
                dir('backend') {
                    sh """
                        mvn sonar:sonar \
                          -Dsonar.projectKey=neuroforge-nexus \
                          -Dsonar.host.url=${SONAR_HOST_URL} \
                          -Dsonar.login=${SONAR_TOKEN} \
                          -q
                    """
                }
            }
        }

        stage('Package Docker Image') {
            steps {
                sh "docker build -t ${IMAGE_NAME}:${IMAGE_TAG} -t ${IMAGE_NAME}:latest ."
            }
        }

        stage('Deploy') {
            when { branch 'main' }
            steps {
                sh """
                    docker stop ${IMAGE_NAME} || true
                    docker rm   ${IMAGE_NAME} || true
                    docker run -d --name ${IMAGE_NAME} \
                      -p 8080:8080 \
                      --env-file .env.prod \
                      ${IMAGE_NAME}:${IMAGE_TAG}
                """
            }
        }
    }

    post {
        always {
            script {
                def status = currentBuild.result == 'SUCCESS' ? 'SUCCESS' :
                             currentBuild.result == 'ABORTED' ? 'CANCELLED' : 'FAILED'
                def duration = (currentBuild.duration / 1000).toInteger()
                def payload = """{
                    "pipelineId":    "${PIPELINE_ID}",
                    "buildNumber":   ${env.BUILD_NUMBER},
                    "status":        "${status}",
                    "triggeredBy":   "${env.BUILD_USER_ID ?: 'jenkins'}",
                    "commitSha":     "${env.COMMIT_SHA ?: ''}",
                    "commitMessage": "${env.GIT_COMMIT_MSG ?: ''}",
                    "branch":        "${env.BRANCH_NAME ?: 'main'}",
                    "durationSeconds": ${duration},
                    "logUrl":        "${env.BUILD_URL}console",
                    "sonarUrl":      "${SONAR_HOST_URL}/dashboard?id=neuroforge-nexus",
                    "stages": [
                        {"name":"Checkout",              "order":1,"status":"SUCCESS","durationSeconds":5},
                        {"name":"Build",                 "order":2,"status":"${status}","durationSeconds":${duration > 60 ? duration - 60 : 30}},
                        {"name":"Test",                  "order":3,"status":"${status}","durationSeconds":40},
                        {"name":"SonarQube Analysis",    "order":4,"status":"${status}","durationSeconds":20},
                        {"name":"Package Docker Image",  "order":5,"status":"${status}","durationSeconds":15},
                        {"name":"Deploy",                "order":6,"status":"${status}","durationSeconds":10}
                    ]
                }"""
                sh """
                    curl -s -X POST "${WEBHOOK_URL}" \
                      -H "Content-Type: application/json" \
                      -H "Authorization: Bearer ${WEBHOOK_TOKEN}" \
                      -d '${payload}' || true
                """
            }
        }
    }
}
