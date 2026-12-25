
pipeline {
    agent any

    tools {
        jdk 'jdk21'
        maven 'maven3'
    }

    options {
        timeout(time: 20, unit: 'MINUTES')
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    parameters {
        string(name: 'TOMCAT_URL', defaultValue: '', description: 'Tomcat address, for example http://<tomcat-ip>:8080/. Empty: build only, no deployment.')
    }

    stages {

        stage('Git Clone') {
            steps {
                git 'https://github.com/the-jodingo/ridgeline-mtb.git'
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
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
            }
        }

        stage('Archive WAR') {
            steps {
                archiveArtifacts artifacts: 'target/*.war', fingerprint: true
            }
        }

        stage('Deploy to Tomcat') {
            when { expression { !!params.TOMCAT_URL } }
            steps {
                deploy adapters: [
                    // Targets Tomcat 10.1: the plugin has no tomcat10 adapter, and tomcat9 uses the Manager text API, which 10.1 keeps.
                    tomcat9(
                        alternativeDeploymentContext: '',
                        credentialsId: 'tomcat-creds',
                        path: '',
                        url: params.TOMCAT_URL
                    )
                ],
                contextPath: null,
                war: 'target/*.war'
            }
        }

        stage('Smoke Test') {
            when { expression { !!params.TOMCAT_URL } }
            steps {
                // The build must not stay green when Tomcat did not start the application.
                sh 'curl -fsS --retry 12 --retry-delay 5 --retry-all-errors "${TOMCAT_URL%/}/joash-cycles/health"'
            }
        }
    }

    post {
        success {
            echo 'JOASH CYCLES build completed successfully.'
        }

        failure {
            echo 'Build or deployment failed. Check the stage logs.'
        }

        always {
            cleanWs()
        }
    }
}
