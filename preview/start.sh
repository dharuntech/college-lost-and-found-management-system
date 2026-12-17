#!/usr/bin/env bash
# Private, process-local companion for the managed preview. Normal installs use Maven or Compose directly.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
D="$HOME/.cache/campus-b"; state="$HOME/.local/share/campus-b"
mkdir -p "$state" "$state/uploads"
exec 9>"$state/boot.lock"
flock 9
if [ ! -f "$D/app.jar" ]; then bash preview/prepare.sh; fi
export LD_LIBRARY_PATH="$D/libs/usr/lib/x86_64-linux-gnu:$D/libs/lib/x86_64-linux-gnu"
if [ ! -s "$state/key" ]; then openssl rand 48 > "$state/key"; fi
root_key=$(sha384sum "$state/key" | cut -c 1-60)
export DB_PASSWORD=$(sha256sum "$state/key" | cut -c 1-60)
client(){ MYSQL_PWD="$root_key" "$D/mysql/bin/mysql" --no-defaults --socket="$state/server.sock" -u root "$@"; }
if ! client -e 'SELECT 1' >/dev/null 2>&1; then
  server=("$D/mysql/bin/mysqld" --no-defaults --basedir="$D/mysql" --datadir="$state/mysql" --log-error="$state/mysql.log")
  if [ ! -d "$state/mysql/mysql" ]; then "${server[@]}" --initialize-insecure; fi
  "${server[@]}" --daemonize --bind-address=127.0.0.1 --port=3387 --mysqlx=0 --skip-log-bin --innodb-buffer-pool-size=64M --socket="$state/server.sock" --pid-file="$state/mysql.pid" 9>&- </dev/null >> "$state/mysql.log" 2>&1
  if ! client -e 'SELECT 1' >/dev/null 2>&1; then
    "$D/mysql/bin/mysql" --no-defaults --socket="$state/server.sock" -u root <<SQL
ALTER USER 'root'@'localhost' IDENTIFIED BY '$root_key';
SQL
  fi
fi
if [ ! -e "$state/installed" ]; then
  client < database/schema.sql
  if [ "$(client --batch --skip-column-names -e 'SELECT COUNT(*) FROM campus_lost_found.admin_users')" = 0 ]; then
    client < database/sample-data.sql
  fi
  client <<SQL
CREATE USER IF NOT EXISTS 'campus_app'@'127.0.0.1' IDENTIFIED BY '$DB_PASSWORD';
SQL
  sed "s/@'%'/@'127.0.0.1'/g" database/grants.sql | client
  if [ -z "${SEED_ADMIN_PASSWORD:-}" ]; then
    # Preserve the existing isolated demo's hashed sign-in only in this sandbox. Never included in the distribution.
    client campus_lost_found <<'SQL'
UPDATE admin_users SET password_hash='$2b$10$Ip7rObc4QMOvJjaJ1CqMUeTtXKfz/dOpASUsT4t7rFvuEKlbvYWsi' WHERE id=1 AND password_hash='!initialize';
SQL
  fi
  touch "$state/installed"
fi
health(){ curl -fsS -m 3 http://127.0.0.1:18087/api/health >/dev/null 2>&1; }
if [ -e "$state/active" ] && cmp -s "$D/fingerprint" "$state/active" && health; then exit 0; fi
if [ -s "$state/java.pid" ]; then
  pid=$(cat "$state/java.pid")
  if ps -p "$pid" -o args= | grep -qF "$D/app.jar"; then kill "$pid"; sleep 2; fi
fi
export SERVER_ADDRESS=127.0.0.1 SERVER_PORT=18087 DB_USERNAME=campus_app UPLOAD_DIR="$state/uploads"
export DB_URL='jdbc:mysql://127.0.0.1:3387/campus_lost_found?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true'
nohup "$D/jdk/bin/java" -Xms48m -Xmx520m -Dfile.encoding=UTF-8 -Djava.awt.headless=true -jar "$D/app.jar" 9>&- </dev/null > "$state/application.log" 2>&1 &
echo $! > "$state/java.pid"
for i in {1..80}; do
  if health; then cp "$D/fingerprint" "$state/active"; exit 0; fi
  sleep .4
done
echo 'Spring did not start. Check the private preview application log.' >&2
exit 1
