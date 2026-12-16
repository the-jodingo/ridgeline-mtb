# JOASH CYCLES — Mountain Bike Landing Page

A responsive, cinematic mountain-bike landing page packaged as a Java 21 Maven WAR for Apache Tomcat 10.1+.

## Stack
- Java 21
- Jakarta Servlet 6.0 (Tomcat 10.1+)
- Maven WAR packaging
- Jenkins Pipeline
- Git

The landing page is HTML, CSS and vanilla JavaScript served by Tomcat. A small Java servlet exposes `/health` for deployment checks.

## Build locally
Requirements: JDK 21, Maven 3.9+, and Apache Tomcat 10.1+ for deployment.

```bash
mvn clean verify
```

The WAR is created at `target/joash-cycles.war`.

Deploy by copying the WAR to `$CATALINA_BASE/webapps/`, then open:
- `http://localhost:8080/joash-cycles/`
- `http://localhost:8080/joash-cycles/health`

## Git setup
```bash
git init
git add .
git commit -m "Initial Joash Cycles mountain bike landing page"
git branch -M master
git remote add origin https://github.com/the-jodingo/ridgeline-mtb.git
git push -u origin master
```

## Jenkins setup
1. Configure JDK 21 in **Manage Jenkins → Tools** with the name `jdk21`.
2. Configure Maven 3.9+ with the name `maven3`.
3. Create a Pipeline job connected to this repository and load `Jenkinsfile` from SCM.
4. Add a Jenkins **Username with password** credential with ID `tomcat-manager`.
5. Set `TOMCAT_URL` in `Jenkinsfile` to your Tomcat base URL.
6. Ensure the Jenkins agent can reach Tomcat's Manager Text API.
7. Push to `master`. Jenkins runs `mvn clean verify`, archives the WAR, and deploys it to `/joash-cycles`.

## Tomcat Manager configuration
Create a dedicated deployment user in `$CATALINA_BASE/conf/tomcat-users.xml`:

```xml
<role rolename="manager-script"/>
<user username="jenkins-deploy" password="CHANGE_THIS_PASSWORD" roles="manager-script"/>
```

Store these credentials in Jenkins under ID `tomcat-manager`, never in Git. Restrict the Tomcat Manager application to trusted Jenkins agent IPs; do not expose it publicly.

## Contact
The homepage contact links use the Joash Cycles phone number **+1 405-669-0256** and open the visitor's phone app via a `tel:` link.

## Notes
- This project targets Tomcat 10.1+ (Jakarta namespace), not Tomcat 9.
- Homepage photography uses remote Unsplash image URLs. Replace them with licensed brand photography for production.
- Bike models and specifications are illustrative demo content. Confirm all product details before launch.
- Deployment context path is `/joash-cycles` and can be changed in `Jenkinsfile`.
