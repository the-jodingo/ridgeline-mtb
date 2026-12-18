# Joash Cycles: Mountain Bike Landing Page

A responsive mountain bike landing page, packaged as a Java WAR. Jenkins builds it with Maven and deploys it to a Tomcat container.

**Stack:** Java 21 · Jakarta Servlet 6.0 · Maven · Jenkins · Docker · Tomcat 10.1+

## Contents

- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Build locally](#build-locally)
- [Deploy with Jenkins](#deploy-with-jenkins)
- [Verify the deployment](#verify-the-deployment)
- [Troubleshooting](#troubleshooting)
- [Notes](#notes)
- [Finished WAR file](#finished-war-file)

## Architecture

![CI/CD architecture: GitHub to Jenkins to Tomcat](docs/images/architecture.gif)

1. You push code to the `master` branch on GitHub.
2. Jenkins checks out the code and builds `joash-cycles.war` with Maven.
3. Jenkins uploads the WAR to Tomcat's Manager API.
4. Tomcat serves the site at `/joash-cycles/`.

### Pipeline flow

The stages are defined in the [`Jenkinsfile`](Jenkinsfile):

1. **Checkout:** fetch the code from GitHub.
2. **Verify Java and Maven:** print the tool versions.
3. **Build and Test:** run `mvn -B clean verify`.
4. **Archive WAR:** save the WAR in Jenkins.
5. **Deploy to Tomcat:** upload the WAR to Tomcat. This runs only for `master`.

The workspace is cleaned after every build.

## Project structure

```text
ridgeline-mtb/
├── Jenkinsfile                  # Pipeline: build, archive, deploy
├── pom.xml                      # Maven build (WAR packaging)
├── docs/
│   └── images/                  # Architecture diagram
└── src/main/
    ├── java/com/joashcycles/
    │   └── HealthServlet.java   # GET /health
    └── webapp/
        ├── index.html
        └── assets/              # CSS and JavaScript
```

## Build locally

You need Git, JDK 21 or newer, and Maven 3.9+.

```bash
git clone https://github.com/the-jodingo/ridgeline-mtb.git
cd ridgeline-mtb
mvn clean verify
```

The WAR is created at `target/joash-cycles.war`.

## Deploy with Jenkins

### 1. Start the containers

Jenkins reaches Tomcat by its container name, so both must share a Docker network:

```bash
docker network create cicd

docker run -d --name jenkins --network cicd \
  -p 8080:8080 -v jenkins_home:/var/jenkins_home \
  jenkins/jenkins:lts-jdk21

docker run -d --name tomcat --network cicd \
  -p 8888:8080 tomcat:10.1-jdk21
```

Already have both containers? Connect them instead:

```bash
docker network create cicd
docker network connect cicd jenkins
docker network connect cicd tomcat
```

| Service | From your browser | From Jenkins |
|---|---|---|
| Jenkins | `http://localhost:8080` | n/a |
| Tomcat | `http://localhost:8888` | `http://tomcat:8080` |

### 2. Configure Tomcat Manager

1. Enable the Manager app, which the official image leaves disabled:

   ```bash
   docker exec tomcat cp -r webapps.dist/manager webapps/
   ```

2. Copy the two config files to your machine:

   ```bash
   docker cp tomcat:/usr/local/tomcat/conf/tomcat-users.xml .
   docker cp tomcat:/usr/local/tomcat/webapps/manager/META-INF/context.xml .
   ```

3. In `tomcat-users.xml`, add a deployment user inside `<tomcat-users>`:

   ```xml
   <role rolename="manager-script"/>
   <user username="jenkins-deploy" password="CHANGE_THIS_PASSWORD" roles="manager-script"/>
   ```

4. Find the Jenkins container's IP address:

   ```bash
   docker inspect -f '{{.NetworkSettings.Networks.cicd.IPAddress}}' jenkins
   ```

   In `context.xml`, add that address to the `allow` value, keeping the format already used there. Manager only accepts local connections by default.

5. Copy the files back, restart Tomcat, and delete the local copies:

   ```bash
   docker cp tomcat-users.xml tomcat:/usr/local/tomcat/conf/tomcat-users.xml
   docker cp context.xml tomcat:/usr/local/tomcat/webapps/manager/META-INF/context.xml
   docker restart tomcat
   rm tomcat-users.xml context.xml
   ```

> [!WARNING]
> Never commit the real password, and do not expose Tomcat Manager to the internet.

### 3. Configure Jenkins

1. **Plugins:** install Pipeline, Git, Credentials Binding and Workspace Cleanup.
2. **Tools** (Manage Jenkins → Tools): the names must match exactly.

   | Tool | Name |
   |---|---|
   | JDK 21 | `jdk21` |
   | Maven 3.9+ | `maven3` |

3. **Credentials:** add a **Username with password** entry with the ID `tomcat-manager`, using the Tomcat login from step 2.

### 4. Create the Pipeline job

Choose **New Item → Pipeline**, then set:

| Setting | Value |
|---|---|
| Definition | Pipeline script from SCM |
| SCM | Git |
| Repository URL | `https://github.com/the-jodingo/ridgeline-mtb.git` |
| Credentials | none (public repository) |
| Branch Specifier | `*/master` |
| Script Path | `Jenkinsfile` |

Click **Save**, then **Build Now**.

### Pipeline settings

Change these in the `environment` block of the `Jenkinsfile`:

| Variable | Default | Purpose |
|---|---|---|
| `TOMCAT_URL` | `http://tomcat:8080` | Tomcat address as seen from Jenkins |
| `APP_CONTEXT` | `/joash-cycles` | URL path of the site |
| `WAR_FILE` | `target/joash-cycles.war` | File to deploy |

## Verify the deployment

1. Look for `OK - Deployed application` in the Jenkins console output. Tomcat can report `FAIL` while the build still shows green.
2. Check the health endpoint:

   ```bash
   curl http://localhost:8888/joash-cycles/health
   # RIDGELINE is running
   ```

3. Open `http://localhost:8888/joash-cycles/`.

## Troubleshooting

| Problem | Likely cause and fix |
|---|---|
| `Tool type "jdk" does not have an install of "jdk21"` | The tool name in Jenkins does not match. See step 3. |
| `Could not resolve host: tomcat` | The containers are not on the same Docker network. See step 1. |
| `401` during deploy | The Jenkins credential does not match `tomcat-users.xml`. |
| `403` during deploy | The Jenkins IP is not allowed in `context.xml`, or the user lacks `manager-script`. The IP can change when containers are recreated. |
| `404` during deploy | The Manager app is not enabled. See step 2. |
| Deploy stage is skipped | The job is not building `master`. Check the Branch Specifier. |
| `/health` returns `404` | Check that you are running Tomcat 10.1+. Tomcat 9 is not supported. |

## Notes

- The homepage photos load from Unsplash. Replace them with licensed brand photography before production.
- Bike models and specifications are demo content. Confirm all details before launch.
- The contact links open the visitor's phone app and call **+1 405-669-0256**.

## Finished WAR file

The pipeline builds one deployable file: **`joash-cycles.war`** (8.86 KiB).

### 1. Built and archived in Jenkins

The WAR is listed under **Last Successful Artifacts**.

![Jenkins job page with joash-cycles.war, 8.86 KiB, under Last Successful Artifacts](screenshots/06-jenkins-pipeline-stage-view-with-deployment.png)

### 2. Deployed to Tomcat

Tomcat Manager shows `/joash-cycles` with **Running: true**.

![Tomcat Manager application list with /joash-cycles running](screenshots/07-tomcat-manager-app-deployed.png)

### 3. Live site

![Joash Cycles homepage served from the WAR](screenshots/08-joash-cycles-homepage-hero.png)
