# LibraSphere — AWS EC2 Deployment Guide

This guide walks through deploying **LibraSphere – Smart Library Management System** onto your existing **AWS EC2 Ubuntu 26.04.1 LTS (x86_64, `eu-north-1`)** server using a **local Windows Maven build + lightweight Docker runtime deployment** designed specifically for low-memory (~1 GB RAM) instances.

---

## 1. Project Deployment Architecture

Because your EC2 instance has ~1 GB RAM, compiling Java/Maven inside Docker on EC2 caused Linux Out-Of-Memory (OOM) kills on MySQL. This architecture eliminates compilation on EC2:

```text
[Local Windows Machine]
   1. mvn clean package  -->  target/libra-sphere-1.0.0.jar
   2. scp JAR to EC2     -->  ~/Library_Management_System/target/libra-sphere-1.0.0.jar
                                      |
                                      v
[AWS EC2 Ubuntu 26.04.1 LTS - eu-north-1 (1 GB RAM, 20 GB EBS)]
   Docker Compose v2 (bridge network: librasphere_net)
   +-------------------------------------------------------+
   | librasphere-mysql (mysql:8.0, mem_limit: 420m)        |
   |   - Volume: librasphere_mysql_data (/var/lib/mysql)   |
   |   - Port 3306 NOT exposed publicly                    |
   +-------------------------------------------------------+
                          ^
                          | JDBC: mysql:3306
   +-------------------------------------------------------+
   | librasphere-app (temurin:21-jre-alpine, mem_limit:480m|
   |   - Prebuilt JAR + -Xmx320m JVM heap                  |
   |   - Volume: librasphere_uploads (/app/uploads/covers) |
   |   - Port 8080 exposed for initial testing             |
   +-------------------------------------------------------+
```

---

## 2. Required AWS Configuration & 1 GB RAM Reality Check

### Resource & Memory Reality Check (~1 GB RAM Instance)
- **Container Limits Configured:**
  - `librasphere-mysql`: `mem_limit: 420m`, `--innodb-buffer-pool-size=128M`, `--max-connections=40`, `--performance-schema=OFF`
  - `librasphere-app`: `mem_limit: 480m`, `JAVA_OPTS="-Xms128m -Xmx320m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"`
- **Important Honesty Note:** On a **1 GB RAM** instance (such as `t3.micro` or `t2.micro`), Ubuntu OS + Docker daemon + MySQL 8.0 + Spring Boot JVM together leave very little headroom during startup spikes or Flyway/Hibernate initialization. **Memory limits alone do not guarantee OOM-free stability on 1 GB RAM** if there is no swap space.
- **Recommended Safeguards:**
  1. **Add a 2 GB Linux swap file on EC2** (instructions in Section 5) as an OOM safety buffer on your 20 GB EBS disk.
  2. **Recommended Instance Upgrade for Production:** Upgrade to **`t3.small` (2 GB RAM, 2 vCPU)** in `eu-north-1` if you expect regular concurrent users, large PDF/report exports, or want zero swap thrashing.

---

## 3. Local Windows Build Instructions

Run these commands in **Windows PowerShell** inside `e:\LMS`:

1. Pull or ensure your latest code is present, then build and test the JAR locally:
   ```powershell
   cd e:\LMS
   .\scripts\build-local.ps1
   ```
   *(If you want to skip unit tests during a quick rebuild: `.\scripts\build-local.ps1 -SkipTests`)*

2. Verify the JAR artifact was generated:
   ```powershell
   Get-Item .\target\libra-sphere-1.0.0.jar
   ```

---

## 4. Artifact Transfer Instructions (Windows -> EC2)

Run in **Windows PowerShell** (replace `C:\path\to\your-key.pem` and `<EC2_PUBLIC_IP>` with your actual SSH key path and EC2 IPv4/DNS):

1. Ensure the `target` folder exists on EC2:
   ```powershell
   ssh -i "C:\path\to\your-key.pem" ubuntu@<EC2_PUBLIC_IP> "mkdir -p ~/Library_Management_System/target"
   ```

2. Upload the prebuilt JAR to EC2:
   ```powershell
   scp -i "C:\path\to\your-key.pem" "e:\LMS\target\libra-sphere-1.0.0.jar" ubuntu@<EC2_PUBLIC_IP>:~/Library_Management_System/target/libra-sphere-1.0.0.jar
   ```

*(Alternatively, `.\scripts\build-local.ps1 -Ec2Host "ubuntu@<EC2_PUBLIC_IP>" -SshKey "C:\path\to\your-key.pem"` builds and uploads in one step.)*

---

## 5. EC2 Setup Instructions

Run these commands in your **EC2 SSH terminal**:

1. Connect to EC2 from Windows PowerShell:
   ```powershell
   ssh -i "C:\path\to\your-key.pem" ubuntu@<EC2_PUBLIC_IP>
   ```

2. **(EC2 terminal)** Verify Docker, Docker Compose v2, disk space, and RAM:
   ```bash
   docker --version
   docker compose version
   df -h /
   free -h
   ```

3. **(EC2 terminal)** Add a 2 GB swap file if `free -h` shows `Swap: 0B` (strongly recommended on 1 GB RAM):
   ```bash
   sudo fallocate -l 2G /swapfile
   sudo chmod 600 /swapfile
   sudo mkswap /swapfile
   sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   free -h
   ```

4. **(EC2 terminal)** Pull the latest deployment configuration files in `~/Library_Management_System`:
   ```bash
   cd ~/Library_Management_System
   git pull origin main
   chmod +x scripts/*.sh
   ```

5. **(EC2 terminal)** Verify your existing MySQL container and volume are present (do **NOT** remove them):
   ```bash
   docker ps -a
   docker volume ls
   ```

---

## 6. Environment Configuration

Run in your **EC2 SSH terminal** inside `~/Library_Management_System`:

1. Create `.env` from `.env.production.example` (only once, or inspect if `.env` already exists):
   ```bash
   cp .env.production.example .env
   chmod 600 .env
   nano .env
   ```

2. Set strong, real values in `.env`:
   - `SPRING_PROFILES_ACTIVE=prod` (disables dev seed data & demo accounts)
   - `DB_HOST=mysql` and `DB_PORT=3306`
   - `DB_NAME=librasphere`
   - `DB_USERNAME=librasphere_user`
   - `DB_PASSWORD=<YOUR_MYSQL_PASSWORD>` — **Important:** If your existing `librasphere_mysql_data` volume was already initialized earlier, set `DB_PASSWORD` and `MYSQL_ROOT_PASSWORD` to the **exact passwords already stored in that MySQL volume**!
   - `MYSQL_ROOT_PASSWORD=<YOUR_MYSQL_ROOT_PASSWORD>`
   - `APP_BOOTSTRAP_ADMIN_USERNAME=admin`
   - `APP_BOOTSTRAP_ADMIN_EMAIL=<YOUR_ADMIN_EMAIL>`
   - `APP_BOOTSTRAP_ADMIN_PASSWORD=<STRONG_ADMIN_PASSWORD>` (used only if that username doesn't already exist in `app_users`)
   - `SESSION_COOKIE_SECURE=false` for initial HTTP `:8080` testing (change to `true` only after HTTPS is enabled)

---

## 7. Docker Compose Deployment Commands

Run in your **EC2 SSH terminal** inside `~/Library_Management_System`:

```bash
./scripts/deploy-ec2.sh
```

Or run the equivalent Docker Compose v2 commands manually:
```bash
cd ~/Library_Management_System
docker compose config
docker compose up -d --build --remove-orphans
docker compose ps
```

> **CRITICAL WARNING:** Never run `docker compose down -v`. The `-v` flag deletes `librasphere_mysql_data` and destroys your MySQL database!

---

## 8. Application Verification

Run in your **EC2 SSH terminal**:

1. Run the health check script:
   ```bash
   cd ~/Library_Management_System
   ./scripts/health-check.sh
   ```

2. Inspect startup & Flyway logs:
   ```bash
   docker compose logs -f --tail=100 app
   ```
   Look for `Started LibraSphereApplication in ... seconds`.

3. Verify from your **Windows browser** (while port `8080` is temporarily open for testing):
   - Open `http://<EC2_PUBLIC_IP>:8080`
   - Sign in with your `APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD`.

---

## 9. AWS Security Group & Production Security Configuration

In the **AWS Console -> EC2 -> Security Groups -> Inbound Rules**:

| Port | Protocol | Source | Purpose |
| :--- | :--- | :--- | :--- |
| **22** | TCP | **My IP** (`x.x.x.x/32`) | SSH administration (never leave `0.0.0.0/0` open in production) |
| **8080** | TCP | **My IP** (initial testing only) | Direct Spring Boot test before putting Nginx/HTTPS in front |
| **80** | TCP | `0.0.0.0/0` | Public HTTP (redirect to HTTPS via Nginx/Caddy) |
| **443** | TCP | `0.0.0.0/0` | Public HTTPS (only once TLS certificate & reverse proxy are configured) |
| **3306** | — | **DO NOT OPEN** | MySQL is private inside Docker network `librasphere_net` |

> **HTTPS Note:** HTTPS is **not** configured automatically by Spring Boot or `docker-compose.yml`. Once you configure Nginx/Caddy with Let's Encrypt (ports 80/443), set `APP_BIND_ADDRESS=127.0.0.1` and `SESSION_COOKIE_SECURE=true` in `.env`, remove port `8080` from the EC2 Security Group, and restart with `docker compose up -d`.

---

## 10. Troubleshooting Common Errors

- **MySQL Access Denied on Startup (`Access denied for user ...`):**
  Your `librasphere_mysql_data` volume was initialized previously with a different password than `.env`. Update `.env` to match the original password, or reset the MySQL user password inside the running `librasphere-mysql` container.
- **Container Killed (`Exit Code 137` / OOM):**
  Run `dmesg -T | grep -i oom` on EC2. Ensure swap is enabled (`free -h`), verify you did **not** run `mvn` on EC2, and consider upgrading to `t3.small` (2 GB RAM).
- **Port 8080 Timeout in Browser:**
  Check `docker compose ps`, verify `./scripts/health-check.sh` passes on EC2, and verify your EC2 Security Group allows TCP `8080` from your IP.
- **`./scripts/deploy-ec2.sh: Permission denied` or `\r` error:**
  Run `chmod +x scripts/*.sh` (and `sed -i 's/\r$//' scripts/*.sh` if transferred directly from Windows without Git LF checkout).
- **Flyway Migration Checksum / Validate Error:**
  Ensure you didn't manually alter `V1__init_schema.sql` or `V2__seed_defaults.sql` after initial migration.

---

## 11. Database Backup and Restore

Run in your **EC2 SSH terminal** inside `~/Library_Management_System`:

- **Create Backup:**
  ```bash
  ./scripts/backup-database.sh
  ```
  Backups are saved to `~/Library_Management_System/backups/librasphere_YYYYMMDD_HHMMSS.sql.gz` with `chmod 600`.

- **Restore Backup:**
  ```bash
  set -a && source .env && set +a
  gunzip -c backups/librasphere_YYYYMMDD_HHMMSS.sql.gz | docker exec -i -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" librasphere-mysql mysql -u root "$DB_NAME"
  ```

---

## 12. Updating the Application After Future Code Changes

1. **On Windows PowerShell:**
   ```powershell
   cd e:\LMS
   .\scripts\build-local.ps1 -Ec2Host "ubuntu@<EC2_PUBLIC_IP>" -SshKey "C:\path\to\your-key.pem"
   ```
2. **On EC2 SSH terminal:**
   ```bash
   cd ~/Library_Management_System
   git pull origin main
   ./scripts/backup-database.sh
   ./scripts/deploy-ec2.sh
   ./scripts/health-check.sh
   ```
