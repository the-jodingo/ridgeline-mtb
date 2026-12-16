pipeline {
    agent any

    tools {
        jdk 'jdk21'
        maven 'maven3'
    }

    environment {
        WAR_FILE = 'target/joash-cycles.war'
        TOMCAT_URL = 'http://tomcat:8080'
        APP_CONTEXT = '/joash-cycles'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }
        stage('Verify Java and Maven') {
            steps {
                sh 'java -version'
                sh 'mvn -version'
            }
        }
        stage('Build and Test') {
            steps {
                sh 'mvn -B clean verify'
            }
        }
        stage('Archive WAR') {
            steps {
                archiveArtifacts artifacts: 'target/*.war', fingerprint: true
            }
        }
        stage('Deploy to Tomcat') {
            when {
                anyOf {
                    branch 'master'
                    // Plain (non-multibranch) Pipeline jobs only set GIT_BRANCH
                    expression { env.GIT_BRANCH == 'origin/master' }
                }
            }
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'tomcat-manager',
                    usernameVariable: 'TOMCAT_USER',
                    passwordVariable: 'TOMCAT_PASSWORD'
                )]) {
                    sh '''
                      curl --fail --show-error --silent                         --user "$TOMCAT_USER:$TOMCAT_PASSWORD"                         --upload-file "$WAR_FILE"                         "$TOMCAT_URL/manager/text/deploy?path=$APP_CONTEXT&update=true"
                    '''
                }
            }
        }
    }

    post {
        success { echo 'JOASH CYCLES build completed successfully.' }
        failure { echo 'Build or deployment failed. Check the stage logs.' }
        always { cleanWs() }
    }
}
