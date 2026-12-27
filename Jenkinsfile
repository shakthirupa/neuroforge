def notifyNexus(String status) {
    if (!env.NEXUS_WEBHOOK_URL || !env.NEXUS_PIPELINE_ID) {
        if (env.NEXUS_CD_ENABLED == 'true') error('Nexus webhook configuration is required for CD')
        echo 'Nexus webhook not configured; skipping.'
        return
    }
    def payload = groovy.json.JsonOutput.toJson([
        branch: env.BRANCH_NAME ?: 'main', version: env.BUILD_NUMBER,
        buildNumber: env.BUILD_NUMBER.toInteger(), status: status,
        pipelineId: env.NEXUS_PIPELINE_ID
    ])
    writeFile file: 'webhook-payload.json', text: payload
    withCredentials([string(credentialsId: 'NEUROFORGE_WEBHOOK_TOKEN', variable: 'WEBHOOK_TOKEN')]) {
        sh '''
            set +x
            curl --fail -sS -X POST "$NEXUS_WEBHOOK_URL/api/ops/integrations/jenkins" \
              -H "Content-Type: application/json" -H "X-Integration-Token: $WEBHOOK_TOKEN" \
              --data-binary @webhook-payload.json
        '''
    }
}

pipeline {
    agent any
    tools { jdk 'JDK25'; maven 'Maven3'; nodejs 'Node24' }
    environment {
        IMAGE_NAME = 'neuroforge-nexus'
        IMAGE_TAG = "${BUILD_NUMBER}"
    }
    stages {
        stage('Checkout') { steps { checkout scm } }
        stage('Build and test') {
            steps {
                dir('backend') { sh 'mvn -B verify' }
                dir('frontend') { sh 'npm ci && npm run build && npm test -- --watch=false' }
            }
        }
        stage('Quality gate') {
            when { expression { return env.SONAR_HOST_URL?.trim() } }
            steps {
                withCredentials([string(credentialsId: 'SONAR_TOKEN', variable: 'SONAR_TOKEN')]) {
                    dir('backend') {
                        sh 'mvn -B verify sonar:sonar -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" -Dsonar.qualitygate.wait=true'
                    }
                }
            }
        }
        stage('Publish image') {
            when { branch 'main' }
            steps {
                withCredentials([usernamePassword(credentialsId: 'DOCKER_REGISTRY', usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_PASSWORD')]) {
                    sh '''
                        set +x
                        echo "$REGISTRY_PASSWORD" | docker login -u "$REGISTRY_USER" --password-stdin
                        docker build -t "$REGISTRY_USER/$IMAGE_NAME:$IMAGE_TAG" .
                        docker push "$REGISTRY_USER/$IMAGE_NAME:$IMAGE_TAG"
                    '''
                }
            }
        }
        stage('Register build') {
            when { branch 'main' }
            steps { script { notifyNexus('success') } }
        }
        stage('Deploy') {
            when { allOf { branch 'main'; environment name: 'NEXUS_CD_ENABLED', value: 'true' } }
            steps {
                withCredentials([string(credentialsId: 'NEXUS_API_TOKEN', variable: 'NEXUS_TOKEN')]) {
                    sh '''
                        set +x
                        set -eu
                        test -n "$NEXUS_API_URL" && test -n "$NEXUS_PIPELINE_ID"
                        jq -n --arg version "$IMAGE_TAG" '{version:$version,releaseName:("Jenkins "+$version),critical:false}' > release.json
                        curl --fail -sS -H "Authorization: Bearer $NEXUS_TOKEN" -H "Content-Type: application/json" \
                          -d @release.json "$NEXUS_API_URL/api/cicd/pipelines/$NEXUS_PIPELINE_ID/releases" > created.json
                        id=$(jq -er '.id' created.json)
                        curl --fail -sS --max-time 420 -H "Authorization: Bearer $NEXUS_TOKEN" -H "Content-Type: application/json" \
                          -d '{"environment":"PROD"}' "$NEXUS_API_URL/api/cicd/releases/$id/deploy"
                    '''
                }
            }
        }
    }
    post {
        unsuccessful {
            script { notifyNexus('failure') }
        }
    }
}
