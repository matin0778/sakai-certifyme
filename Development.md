# Development Environment Setup

Commands to build and run a complete local Sakai + CertifyMe environment from scratch.

## Prerequisites

```bash
df -h /                          # confirm at least 20GB free disk
free -h                          # confirm at least 4GB available RAM
```

## 1. Java 11

```bash
mkdir -p ~/.local/opt
cd ~/.local/opt
curl -L -o jdk11.tar.gz https://github.com/adoptium/temurin11-binaries/releases/download/jdk-11.0.31%2B11/OpenJDK11U-jdk_x64_linux_hotspot_11.0.31_11.tar.gz
                                  # download Temurin JDK 11 - Sakai 23.x requires Java 11, not 17+
tar xzf jdk11.tar.gz             # extract to ~/.local/opt/jdk-11.0.31+11
rm jdk11.tar.gz
export JAVA_HOME=~/.local/opt/jdk-11.0.31+11
export PATH=$JAVA_HOME/bin:$PATH
java -version                    # confirm it reports 11.0.31
```

## 2. Maven

```bash
cd ~/.local/opt
curl -L -o maven.tar.gz https://dlcdn.apache.org/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.tar.gz
tar xzf maven.tar.gz             # extract to ~/.local/opt/apache-maven-3.9.9
rm maven.tar.gz
export PATH=~/.local/opt/apache-maven-3.9.9/bin:$PATH
mvn -version                     # confirm Java version line also reports 11
```

## 3. Database

```bash
docker run -d --name sakai-mysql \
  -e MYSQL_ROOT_PASSWORD=toor \
  -e MYSQL_DATABASE=sakai \
  -e MYSQL_USER=sakai \
  -e MYSQL_PASSWORD=examplepassword \
  -p 3316:3306 \
  mysql:8.4.0                    # first-time only; use `docker start sakai-mysql` if the container already exists

until docker exec sakai-mysql mysqladmin ping -uroot -ptoor --silent 2>/dev/null; do sleep 2; done
                                  # wait for MySQL to finish its own startup before Sakai tries to connect
```

## 4. Tomcat 9

```bash
cd ~/.local/opt
curl -L -o tomcat9.tar.gz https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.87/bin/apache-tomcat-9.0.87.tar.gz
                                  # use archive.apache.org, not dlcdn.apache.org (dlcdn only keeps latest releases)
tar xzf tomcat9.tar.gz           # extract to ~/.local/opt/apache-tomcat-9.0.87
rm tomcat9.tar.gz

mkdir -p ~/.local/opt/sakai-home ~/.local/opt/sakai-security
                                  # Sakai's own runtime config/security directories, referenced by setenv.sh below
```

Create `~/.local/opt/apache-tomcat-9.0.87/bin/setenv.sh` (the `cat >` wrapper is required - it's what
actually writes the file; plain `export` lines by themselves only set variables in your current
terminal and write nothing to disk):

```bash
cat > ~/.local/opt/apache-tomcat-9.0.87/bin/setenv.sh << 'EOF'
export JAVA_HOME=$HOME/.local/opt/jdk-11.0.31+11
export CATALINA_OPTS="-server -Xms1500m -Xmx1500m -Djava.awt.headless=true \
  -Dsakai.home=$HOME/.local/opt/sakai-home/ \
  -Dsakai.security=$HOME/.local/opt/sakai-security/ \
  -Duser.language=en -Duser.country=US -Duser.timezone=US/Eastern \
  -Dhttp.agent=Sakai -Dorg.apache.jasper.compiler.Parser.STRICT_QUOTE_ESCAPING=false"
EOF
                                  # NOTE: always use $HOME here, never ~ - bash does not expand ~ inside
                                  # double-quoted strings or after a -D flag's "=", so ~ silently becomes
                                  # a literal character and breaks sakai.home resolution.
chmod +x ~/.local/opt/apache-tomcat-9.0.87/bin/setenv.sh
```

Create `~/.local/opt/sakai-home/sakai.properties` (same rule - use the `cat >` wrapper, don't just
paste the properties block on its own):

```bash
cat > ~/.local/opt/sakai-home/sakai.properties << 'EOF'
vendor@org.sakaiproject.db.api.SqlService=mysql
driverClassName@javax.sql.BaseDataSource=com.mysql.cj.jdbc.Driver
hibernate.dialect=org.hibernate.dialect.MySQL5InnoDBDialect
url@javax.sql.BaseDataSource=jdbc:mysql://127.0.0.1:3316/sakai?useUnicode=true&characterEncoding=UTF-8&allowPublicKeyRetrieval=true&useSSL=false
username@javax.sql.BaseDataSource=sakai
password@javax.sql.BaseDataSource=examplepassword
validationQuery@javax.sql.BaseDataSource=select 1 from DUAL
defaultTransactionIsolationString@javax.sql.BaseDataSource=TRANSACTION_READ_COMMITTED
auto.ddl=true

serverId=localhost
serverName=localhost
EOF
```

```bash
curl -L -o ~/.local/opt/apache-tomcat-9.0.87/lib/mysql-connector-j-8.0.32.jar \
  https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.0.32/mysql-connector-j-8.0.32.jar
                                  # Sakai's build does not bundle a JDBC driver - required in Tomcat's own lib/
```

## 5. Build and deploy Sakai from source

```bash
mkdir -p ~/Projects
cd ~/Projects
git clone --branch 23.3 https://github.com/sakaiproject/sakai.git sakai-build
                                  # pin a real release tag, not master (a moving development snapshot)
cd ~/Projects/sakai-build
mvn install sakai:deploy -Dmaven.tomcat.home=$HOME/.local/opt/apache-tomcat-9.0.87 -DskipTests
                                  # -DskipTests: Sakai's own source has known-flaky timing-sensitive tests
                                  # (e.g. elasticsearch-impl) unrelated to anything being changed here
                                  # -Dmaven.tomcat.home: NEVER use ~ here, same expansion issue as setenv.sh

ls ~/.local/opt/apache-tomcat-9.0.87/webapps/ | wc -l
                                  # verify: should be ~200, not 5 - confirms the deploy step actually ran
```

## 6. Build and deploy CertifyMe

```bash
cd ~/Projects/sakai-certifyme
mvn install sakai:deploy -Dmaven.tomcat.home=$HOME/.local/opt/apache-tomcat-9.0.87
                                  # Tomcat auto-detects the new WAR and hot-redeploys it within seconds

# If you ever change code in the `api` module specifically, this deploy goal does NOT
# refresh Tomcat's shared lib/ copy (only impl + tool are auto-copied). Do this too:
cp ~/.m2/repository/org/sakaiproject/certifyme/certifyme-api/1.0.0-SNAPSHOT/certifyme-api-1.0.0-SNAPSHOT.jar \
  ~/.local/opt/apache-tomcat-9.0.87/lib/
~/.local/opt/apache-tomcat-9.0.87/bin/shutdown.sh && sleep 5 && \
  JAVA_HOME=~/.local/opt/jdk-11.0.31+11 ~/.local/opt/apache-tomcat-9.0.87/bin/startup.sh
                                  # Tomcat's own lib/ is only scanned once at JVM startup - needs a full restart
```

## 7. First boot

```bash
JAVA_HOME=~/.local/opt/jdk-11.0.31+11 ~/.local/opt/apache-tomcat-9.0.87/bin/startup.sh
tail -f ~/.local/opt/apache-tomcat-9.0.87/logs/catalina.out
                                  # first boot takes ~5-6 minutes (fresh DB schema creation + ~200 webapps)
                                  # watch for "Server startup in [ms]" with no SEVERE lines above it
                                  # Ctrl+C only stops the log tail, Tomcat keeps running

curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/portal
                                  # 200 = Sakai is alive; log in as admin/admin (change this immediately)
```

## Day-to-day restart (after everything above has run once)

```bash
export JAVA_HOME=~/.local/opt/jdk-11.0.31+11
export PATH=$JAVA_HOME/bin:~/.local/opt/apache-maven-3.9.9/bin:$PATH
                                  # only needed if you plan to rebuild something this session

docker start sakai-mysql
until docker exec sakai-mysql mysqladmin ping -uroot -ptoor --silent 2>/dev/null; do sleep 2; done

JAVA_HOME=~/.local/opt/jdk-11.0.31+11 ~/.local/opt/apache-tomcat-9.0.87/bin/startup.sh
```

## Stopping everything

```bash
~/.local/opt/apache-tomcat-9.0.87/bin/shutdown.sh
docker stop sakai-mysql          # use `docker rm -f sakai-mysql` instead to also wipe the database
```

## Known issues

- **CertifyMe Certificates tool doesn't appear in Site Info → Manage Tools**, even though it's genuinely
  deployed and registered (verifiable via `curl http://localhost:8080/direct/tool/sakai.certifyme.json`).
  Confirmed reproducible even after a full clean Tomcat restart. Workaround: insert the tool placement
  directly into `SAKAI_SITE_PAGE` + `SAKAI_SITE_TOOL`, mirroring an existing tool's row (e.g. `sakai.gradebookng`)
  for the same site.
