# Joash Cycles: Mountain Bike Landing Page

A responsive mountain bike landing page, packaged as a Java WAR. Jenkins builds it with Maven and deploys it to Apache Tomcat on AWS EC2.

## Contents

- [What](#what) — the project, the real-life use, and the lessons
- [How](#how) — build and run the project, step by step

---

# What

## The project

Joash Cycles is a one-page website for a mountain bike brand. The page has a hero section, a bike line-up, a brand story, a gallery and trail notes. Maven packages it as `joash-cycles.war`, which is 10.91 KiB.

The application also has one Java servlet, `HealthServlet`. It answers at `/health` with the text `RIDGELINE is running`. A deployment check or a load balancer can use this endpoint.

| Layer | Technology |
|---|---|
| Interface | HTML, CSS, JavaScript |
| Java | Jakarta Servlet 6.0, Java 21 |
| Build | Apache Maven, which makes `joash-cycles.war` |
| Runtime | Apache Tomcat on Amazon Linux 2023 |
| Automation | Jenkins 2.580.3, pipeline as code |
| Artifacts | Sonatype Nexus 3 (Docker) |
| Code quality | SonarQube Community (Docker) |

## The deployment

![CI/CD architecture: GitHub to Jenkins to Tomcat](docs/images/architecture.gif)

The work uses four EC2 instances in `us-east-1`. Each tool has its own server.

| Server | Type | Software | Port |
|---|---|---|---|
| Jenkins | t3.micro | Jenkins 2.580.3, Java 21, Git, Maven | 8080 |
| Tomcat | t3.micro | Apache Tomcat 9.0.125, Java 21 | 8080 |
| Nexus | t2.medium | Sonatype Nexus 3 in Docker | 8081 |
| SonarQube | t2.medium | SonarQube Community in Docker | 9000 |

The pipeline has five stages. The [`Jenkinsfile`](Jenkinsfile) contains them:

1. **Git Clone** — get the code from GitHub.
2. **Verify Java and Maven** — print the tool versions.
3. **Build and Test** — run `mvn -B clean verify`.
4. **Archive WAR** — keep the WAR in Jenkins, with a fingerprint.
5. **Deploy to Tomcat** — send the WAR to the Tomcat Manager API.

Jenkins cleans the workspace after each build.

## Why this is a real-life scenario

Thousands of companies run Java web applications as WAR files on Tomcat. Banks, insurance companies, logistics firms and internal business systems use this pattern every day. This project is small, but the shape is the same as a production system:

- **Each tool has its own server.** A build does not use the resources of the live application. If one server stops, you know immediately which function you lost.
- **The pipeline is code.** The `Jenkinsfile` is in the repository. Any person can read it, review it and make the pipeline again. A pipeline that exists only in the Jenkins interface disappears with the server.
- **The build makes one artifact.** The same WAR goes to the server. Nobody compiles code on the live machine.
- **The toolchain is complete.** Nexus keeps the artifacts. SonarQube examines the code. This is the usual set of tools in a company that does not use a managed service.
- **Deployment uses an API, not a manual copy.** Jenkins sends the WAR to the Tomcat Manager with a service account. No person connects to the server to release a change.

## What the problems teach you

Each step in this project has a failure that is usual in real work:

1. **A build server needs temporary space.** Jenkins failed on a `t3.micro` instance, because `/tmp` was too small for the Maven build. The correction was `mount -o remount,size=2G /tmp`, then a restart of the service. Small instances are cheap, but they have limits that only show during a build.
2. **A green build is not a successful deployment.** Tomcat can answer `FAIL` while the Jenkins build stays green. Always read the console output for `OK - Deployed application`.
3. **Tomcat Manager refuses remote connections.** The Manager application accepts only local connections by default. You must add the IP address of the Jenkins server to `context.xml`, and make a user with the `manager-script` role.
4. **The Jenkins IP address can change.** An instance that starts again can get a new private address. The deployment then fails with `403`. This is why production systems use a fixed address or a DNS name.
5. **Docker refuses a user who is not in the `docker` group.** On the Nexus server, `docker ps` gave `permission denied`. The quick correction was `sudo su -`. The correct correction is to add the user to the `docker` group.
6. **An application finds its first password inside the container.** Nexus writes `admin.password` into `/opt/sonatype/sonatype-work/nexus3/`. You must enter the container to read it.
7. **The Servlet version controls the Tomcat version.** This application uses `jakarta.servlet` 6.0, which needs Tomcat 10.1 or later. The deployment in these screenshots uses Tomcat 9.0.125. The static page operates correctly, but the `/health` servlet cannot start on Tomcat 9. See [Known gaps](#known-gaps).
8. **Secrets stay out of the repository.** The Jenkins initial password, the Tomcat Manager password and the Nexus password are in the Jenkins credentials store, not in git.

## The result

### 1. The live application

The page is served from the WAR on the Tomcat server.

![Joash Cycles home page with the headline Find Your Wild](screenshots/08-joash-cycles-homepage-hero.png)

### 2. Tomcat Manager shows the application

The Manager page lists `/joash-cycles` with **Running: true**. The message is `OK`.

![Tomcat Web Application Manager with the joash-cycles application running](screenshots/07-tomcat-manager-app-deployed.png)

### 3. The Jenkins pipeline is successful

Every stage is green, and the Deployment stage is included. Jenkins keeps `joash-cycles.war` (8.86 KiB) as the last successful artifact.

![Jenkins Stage View with all stages green, including Deployment](screenshots/06-jenkins-pipeline-stage-view-with-deployment.png)

---

# How

This section gives every command. Each step has the screenshot that shows the result.

> **Note:** Replace `<jenkins-ip>`, `<tomcat-ip>`, `<nexus-ip>` and `<sonarqube-ip>` with the addresses of your own instances. Replace `home.pem` with the name of your own key file.

## Before you start

| You need | For |
|---|---|
| An AWS account | The four EC2 instances |
| An SSH key pair (`.pem` file) | Access to the instances |
| Git | The source code |
| A browser | Jenkins, Tomcat, Nexus and SonarQube |

For a build on your own computer, you also need JDK 21 or later, and Maven 3.9 or later.

## Step 1 — Make the four servers

Start four EC2 instances. Give each instance a name, so that you can identify it later.

| Name | Type | Operating system |
|---|---|---|
| Jenkins | t3.micro | Amazon Linux 2023 |
| Tomcat | t3.micro | Amazon Linux 2023 |
| Nexus | t2.medium | Ubuntu |
| SonarQube | t2.medium | Ubuntu |

Nexus and SonarQube need more memory than Jenkins and Tomcat. A `t3.micro` instance is too small for them.

![AWS console with the four EC2 instances in the running state](screenshots/11-aws-ec2-instances-running.png)

Write down the public address of each instance. You need them in the subsequent steps.

![AWS console with the network details of the four instances](screenshots/12-aws-ec2-instances-network-details.png)

## Step 2 — Open the ports

Add these inbound rules to the security groups:

| Port | Server | Purpose |
|---|---|---|
| 22 | All | SSH |
| 8080 | Jenkins | The Jenkins interface |
| 8080 | Tomcat | The application and the Manager |
| 8081 | Nexus | The Nexus interface |
| 9000 | SonarQube | The SonarQube interface |

Limit the source to your own IP address. Do not use `0.0.0.0/0` for a real server.

The Tomcat security group must also accept port 8080 from the Jenkins server. Without this rule, the deployment stage fails.

## Step 3 — Prepare the Jenkins server

Connect to the instance and become the root user:

```bash
chmod 400 home.pem
ssh -i "home.pem" ec2-user@<jenkins-ip>
sudo su -
yum update -y
```

Install Java 21:

```bash
yum install java-21-amazon-corretto -y
readlink -f $(which java)
```

The last command shows the Java home directory. Keep this path. Jenkins needs it in step 5.

Add the Jenkins repository and install the service:

```bash
sudo wget -O /etc/yum.repos.d/jenkins.repo https://pkg.jenkins.io/rpm-stable/jenkins.repo
sudo rpm --import https://pkg.jenkins.io/rpm-stable/jenkins.io-2026.key
sudo yum upgrade -y
sudo yum install jenkins -y

sudo systemctl enable jenkins
sudo systemctl start jenkins
sudo systemctl status jenkins
```

The status must show `active (running)`.

![Terminal: Jenkins 2.580.3 is installed and the service is active and running](screenshots/01-jenkins-install-and-service-status.png)

Install Git and Maven, which the pipeline needs:

```bash
yum install git maven -y
```

### Make `/tmp` larger

A `t3.micro` instance has a small `/tmp`, and the Maven build can fill it. If a build fails because the disk is full, make `/tmp` larger:

```bash
systemctl stop jenkins
sudo mount -o remount,size=2G /tmp
systemctl start jenkins
systemctl status jenkins
```

The full command history of the Jenkins server is here:

![Terminal: the command history of the Jenkins server](screenshots/20-jenkins-commands-history.png)

## Step 4 — Unlock Jenkins

Open `http://<jenkins-ip>:8080` in a browser. Jenkins asks for the initial password. Read it on the server:

```bash
cat /var/lib/jenkins/secrets/initialAdminPassword
```

Select **Install suggested plugins**, then make the administrator account.

![Jenkins create-admin-user page in the browser](screenshots/02-jenkins-create-admin-user-browser.png)

![Jenkins administrator account details](screenshots/03-jenkins-create-admin-user.png)

## Step 5 — Add the plugins and the tools

Go to **Manage Jenkins → Plugins → Available plugins**. Install these plugins:

| Plugin | Purpose |
|---|---|
| Pipeline | Runs the `Jenkinsfile` |
| Pipeline: Stage View | Shows each stage |
| Git | Gets the code |
| Deploy to container | Sends the WAR to Tomcat |
| Credentials Binding | Keeps the passwords out of the pipeline |
| Workspace Cleanup | Supplies `cleanWs()` |

Then go to **Manage Jenkins → Tools**. The names must agree exactly with the `Jenkinsfile`:

| Tool | Name | Value |
|---|---|---|
| JDK | `jdk21` | The path from step 3 |
| Maven | `maven3` | Maven 3.9 or later |

## Step 6 — Prepare the Tomcat server

Connect to the second instance and install Java:

```bash
ssh -i "home.pem" ec2-user@<tomcat-ip>
sudo su -
yum install java-21-amazon-corretto -y
```

Download Tomcat, extract it and give the folder a short name:

```bash
wget https://dlcdn.apache.org/tomcat/tomcat-9/v9.0.125/bin/apache-tomcat-9.0.125.tar.gz
tar -xvf apache-tomcat-9.0.125.tar.gz
mv apache-tomcat-9.0.125 tomcat
rm -rf apache-tomcat-9.0.125.tar.gz
```

> If `dlcdn.apache.org` does not have this version, use `https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.125/bin/`. The mirror keeps only the current releases.

![Terminal: the Tomcat archive is extracted and the folder is renamed](screenshots/19-tomcat-commands-history.png)

## Step 7 — Give Jenkins access to Tomcat Manager

Make a user with the `manager-script` role. Add these lines to `conf/tomcat-users.xml`, inside the `<tomcat-users>` element:

```xml
<role rolename="manager-script"/>
<user username="deployer" password="CHANGE_THIS_PASSWORD" roles="manager-script"/>
```

The Manager application accepts only local connections by default. Add the IP address of the Jenkins server to the `allow` value in `webapps/manager/META-INF/context.xml`. Keep the format that is already there.

Then start the server:

```bash
cd /root/tomcat/bin
sh startup.sh
```

Open `http://<tomcat-ip>:8080`. The Tomcat home page confirms a correct installation. To stop the server, use `sh shutdown.sh`.

> **Warning:** Never put the real password in the repository. Never make Tomcat Manager available on the internet.

## Step 8 — Start Nexus

Connect to the Nexus instance and install Docker:

```bash
ssh -i "home.pem" ubuntu@<nexus-ip>
sudo apt update -y
sudo apt install -y docker.io
sudo su -
```

Start the Nexus container:

```bash
docker run -d --name nexus -p 8081:8081 sonatype/nexus3
docker ps
```

Nexus writes its first password inside the container. Enter the container and read the file:

```bash
docker exec -it <container-id> /bin/sh
cd /opt/sonatype/sonatype-work/nexus3
cat admin.password
```

![Terminal: the Nexus container operates, and the admin password file is read](screenshots/15-nexus-container-terminal.png)

![Terminal: the Nexus command history](screenshots/17-nexus-commands-history.png)

Open `http://<nexus-ip>:8081` and sign in as `admin` with that password.

![Nexus sign-in page](screenshots/13-nexus-login.png)

Nexus then asks you to make a new password and to select the access settings.

![Nexus setup wizard](screenshots/14-nexus-setup-wizard.png)

![Nexus dashboard](screenshots/16-nexus-dashboard.png)

## Step 9 — Start SonarQube

Connect to the SonarQube instance and install Docker:

```bash
ssh -i "home.pem" ubuntu@<sonarqube-ip>
sudo apt update -y
sudo apt install -y docker.io
sudo su -

systemctl start docker
systemctl enable docker
```

Start the SonarQube container:

```bash
docker run -d --name sonarqube -p 9000:9000 sonarqube:lts-community
docker ps
```

![Terminal: Docker downloads the SonarQube image and starts the container on port 9000](screenshots/18-sonarqube-commands-history.png)

Open `http://<sonarqube-ip>:9000` and sign in. The first user name and password are both `admin`. Make a project, then make a token for the analysis.

![SonarQube create-project page](screenshots/10-sonarqube-create-project.png)

> The container uses an embedded database. This is correct for an examination, but not for a real server.

## Step 10 — Add the Tomcat credentials to Jenkins

Go to **Manage Jenkins → Credentials**. Add a **Username with password** entry:

| Field | Value |
|---|---|
| ID | `tomcat-creds` |
| Username | The Tomcat user from step 7 |
| Password | The password from step 7 |

The ID must be exactly `tomcat-creds`, because the `Jenkinsfile` uses that name.

## Step 11 — Make the pipeline job

Select **New Item**, give the name `ridgeline-mtb`, then select **Pipeline**. Set these values:

| Setting | Value |
|---|---|
| Definition | Pipeline script from SCM |
| SCM | Git |
| Repository URL | `https://github.com/the-jodingo/ridgeline-mtb.git` |
| Credentials | none (the repository is public) |
| Branch Specifier | `*/master` |
| Script Path | `Jenkinsfile` |

Before the first build, open the `Jenkinsfile` and change the `url` in the deployment stage to your own Tomcat address.

## Step 12 — Run the first build

Select **Build Now**. The build makes the WAR and keeps it.

![Jenkins first build with a successful result](screenshots/04-jenkins-first-build-success.png)

The Stage View shows each stage and its duration.

![Jenkins Stage View for build 1](screenshots/05-jenkins-pipeline-stage-view-build-1.png)

## Step 13 — Deploy to Tomcat

Run the build again with the deployment stage. Every stage must be green.

![Jenkins Stage View with the Deployment stage](screenshots/06-jenkins-pipeline-stage-view-with-deployment.png)

Read the console output. Tomcat must answer with this line:

```text
OK - Deployed application at context path [/joash-cycles]
```

Tomcat can answer `FAIL` while the build stays green. Always read this line.

## Step 14 — Examine the deployment

Open `http://<tomcat-ip>:8080/manager/html`. The application list must show `/joash-cycles` with **Running: true**.

![Tomcat Web Application Manager with the joash-cycles application](screenshots/07-tomcat-manager-app-deployed.png)

Then open `http://<tomcat-ip>:8080/joash-cycles/`.

![Joash Cycles home page](screenshots/08-joash-cycles-homepage-hero.png)

![Joash Cycles page footer](screenshots/09-joash-cycles-homepage-footer.png)

## Build on your own computer

You do not need Jenkins to make the WAR.

```bash
git clone https://github.com/the-jodingo/ridgeline-mtb.git
cd ridgeline-mtb
mvn clean verify
```

Maven writes `target/joash-cycles.war`.

To run it on a local Tomcat 10.1 or later:

```bash
cp target/joash-cycles.war "$CATALINA_HOME/webapps/"
"$CATALINA_HOME/bin/startup.sh"
curl http://localhost:8080/joash-cycles/health
# RIDGELINE is running
```

The `/health` endpoint operates only on Tomcat 10.1 or later. See [Known gaps](#known-gaps).

## Pipeline settings

Change these values in the `Jenkinsfile`:

| Value | Purpose |
|---|---|
| `url` in the deploy adapter | The Tomcat address as seen from Jenkins |
| `credentialsId` | The Jenkins credential with the Tomcat login |
| `war` | The file to deploy |
| `jdk` and `maven` in `tools` | The tool names from step 5 |

## Troubleshooting

| Problem | Cause and correction |
|---|---|
| `UNPROTECTED PRIVATE KEY FILE` | The key file permissions are too open. Use `chmod 400 home.pem`. |
| `Tool type "jdk" does not have an install of "jdk21"` | The tool name in Jenkins does not agree with the `Jenkinsfile`. See step 5. |
| The build fails because the disk is full | `/tmp` is too small. See step 3. |
| `401` during the deployment | The Jenkins credential does not agree with `tomcat-users.xml`. |
| `403` during the deployment | The Jenkins IP address is not in `context.xml`, or the user does not have the `manager-script` role. The address can change when an instance starts again. |
| `404` during the deployment | The Manager application is not available at that address. |
| The build is green, but the page does not change | Tomcat answered `FAIL`. Read the console output. |
| `permission denied` from `docker ps` | The user is not in the `docker` group. Use `sudo su -`, or add the user to the group. |
| `/health` gives `404` | The server is Tomcat 9. The servlet needs Tomcat 10.1 or later. |

## Known gaps

- **The Servlet version and the Tomcat version do not agree.** `HealthServlet` uses `jakarta.servlet` 6.0, which needs Tomcat 10.1 or later. The deployment in these screenshots uses Tomcat 9.0.125, and the `Jenkinsfile` uses the `tomcat9` adapter. The static page operates, but the `/health` servlet cannot start. To correct this, use Tomcat 10.1 or later and the `tomcat10` adapter. As an alternative, change the dependency to `javax.servlet-api` 4.0.1 and the import names in `HealthServlet`.
- **The Tomcat address is written in the `Jenkinsfile`.** Put it in an `environment` block or a job parameter, so that a new server does not need a code change.
- **Nexus and SonarQube are installed, but the pipeline does not use them.** The `Jenkinsfile` has no stage that uploads to Nexus or starts a SonarQube analysis.
- **The stage names in the screenshots are not the current names.** The screenshots show `Git Checkout` and `Deployment`. The `Jenkinsfile` now uses `Git Clone` and `Deploy to Tomcat`.
- **There are no automated tests of the page.** `mvn verify` compiles the code, but no test examines the HTML or the servlet.

## Notes

- The home page photos load from Unsplash. Replace them with licensed brand photography before production.
- Bike models and specifications are demo content. Confirm all details before launch.
- The contact links open the visitor's phone application and call **+1 405-669-0256**.
