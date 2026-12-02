# Week 7 – Working with Linux (WSL)

Repository: https://github.com/miscu123/instakill-swe

## Environment

| | |
|---|---|
| Linux | Ubuntu 24.04.5 LTS on WSL 2 (`systemd=true`) |
| Tools | git 2.43.0, OpenJDK 21.0.13, unzip, PostgreSQL 16.15 |
| Database | `instakill` database owned by user `instakill` (password `instakill_password`) |
| Backend | cloned to `~/instakill-swe`, built with the Gradle 8.9 wrapper, run with `--spring.profiles.active=postgres` on port **8081** |
| Frontend | Vite dev server on Windows (`http://localhost:5173`), proxying `/api` and `/auth` to the WSL IP `http://172.21.53.222:8081` |

## Proof of completion

### 1. Linux terminal – successful build

`chmod +x`, `./scripts/bootstrap-gradle.sh`, `./gradlew build` → **BUILD SUCCESSFUL**, runnable jar in `build/libs`:

![Successful Gradle build in WSL](linux_build_successful.jpg)

### 1. Linux terminal – backend running

`./gradlew bootRun --args=--spring.profiles.active=postgres` → *Tomcat started on port 8081*, *Started InstakillApplication*:

![Backend running in WSL](linux_backend_running.png)

Health check from Windows:

```
http://localhost:8081/api/health        -> {"status":"UP"}
http://172.21.53.222:8081/api/health    -> {"status":"UP"}
```

### 2. Windows frontend connected to the Linux backend

Logged in as `alice` and created a post from the Windows browser. The post was stored by the WSL backend
in the WSL PostgreSQL database:

![Windows frontend connected to the WSL backend](windows_frontend_connected.jpg)

```
$ psql -h localhost -U instakill -d instakill -c "select u.username, p.content ... order by p.created_at desc limit 1;"
 username | content
----------+-----------------------------------------------------------------------------------------------------------
 alice    | Hello from Windows! This post was saved by the Instakill backend running in WSL (Ubuntu) with PostgreSQL.
```

## Commands used

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install git openjdk-21-jdk unzip postgresql postgresql-contrib -y
git --version && java -version && psql --version
sudo service postgresql status            # start it with: sudo service postgresql start
sudo -u postgres psql                     # CREATE DATABASE / CREATE USER / GRANT ... / \c / ALTER SCHEMA
psql -h localhost -U instakill -d instakill
cd ~ && git clone https://github.com/miscu123/instakill-swe.git
ls -al && cd instakill-swe
chmod +x scripts/bootstrap-gradle.sh backend/gradlew
./scripts/bootstrap-gradle.sh
cd backend && ./gradlew build && ls -lh build/libs
./gradlew bootRun --args=--spring.profiles.active=postgres
hostname -I                               # or from Windows: wsl hostname -I
```

On Windows (PowerShell), start the frontend against the WSL backend:

```powershell
$env:BACKEND_URL = "http://$((wsl hostname -I).Split()[0]):8081"
cd frontend; npm run dev
```

## Reflection

I used `apt update/upgrade/install` to install Git, Java 21, unzip and PostgreSQL, and `service postgresql
status/start` and `sudo -u postgres psql` to create the database and user. Then I used `cd`, `ls -al`, `git clone`,
`chmod +x` and `./gradlew build/bootRun` to build and run the backend, and `hostname -I` and `curl` to find the WSL
IP and test the API. The first problem was `./scripts/bootstrap-gradle.sh: Permission denied`: the repository was
committed from Windows, so the shell scripts had no Linux execute bit. I fixed it with `chmod +x`, and with
`git update-index --chmod=+x` so future clones work. The second problem was that `./gradlew build` failed in the
`bootJar` task, because the repository's wrapper had been upgraded to Gradle 9.7.1, which removed an API that the
Spring Boot 3.3 plugin still uses. Running the bootstrap script switched the wrapper to Gradle 8.9, and the build
succeeded. The `languageVersion` change from 23 to 21 was not needed, because our `build.gradle.kts` does not pin a
Java toolchain and simply uses the installed JDK 21. Our backend listens on port 8081 instead of 8080 (from an
earlier lab), so I used 8081 in the health check and in the frontend proxy. Instead of hard-coding the WSL IP in
`vite.config.js`, I made it read a `BACKEND_URL` environment variable, because the WSL IP changes every time WSL
restarts. Finally, I checked the connection end to end by creating a post from the Windows browser and finding it
with `psql` in the Linux PostgreSQL database.
