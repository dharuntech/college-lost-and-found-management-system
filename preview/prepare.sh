#!/usr/bin/env bash
# Linux sandbox only. Not shipped in the portable college project.
set -euo pipefail
cd "$(dirname "$0")/.."
D="$HOME/.cache/campus-b"
mkdir -p "$D"
exec 8>"$D/prepare.lock"
flock 8
fetch() {
  local name=$1 checksum=$2 url=$3
  if ! echo "$checksum  $D/$name" | sha256sum --check --status 2>/dev/null; then
    curl -fLsS --retry 3 --max-time 360 "$url" -o "$D/$name.part"
    echo "$checksum  $D/$name.part" | sha256sum --check --status
    mv "$D/$name.part" "$D/$name"
  fi
}
if [[ ! -f "$D/pinned" || ! -x "$D/jdk/bin/java" || ! -x "$D/mysql/bin/mysqld" || ! -x "$D/maven/bin/mvn" ]]; then
  fetch jdk.tar.gz 0b0ac5eab6db6abaec68c9913bcddb31321e5da411c45073d520d9c125e6f7b4 'https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_linux_hotspot_17.0.21.1_2.tar.gz' & a=$!
  fetch maven.tar.gz 7a9cdf674fc1703d6382f5f330b3d110ea1b512b51f1652846d9e4e8a588d766 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.tar.gz' & b=$!
  fetch mysql.tar.xz 1c53250c8fcf13d82dc43f2e9f7312353e6190d69a6c89a79ac79783c020206b 'https://dev.mysql.com/get/Downloads/MySQL-8.0/mysql-8.0.40-linux-glibc2.17-x86_64-minimal.tar.xz' & c=$!
  fetch libaio.deb d1476e4beab3d85f8a7d31de94c27472711ed3ef399ce70708e24b259426125b 'https://deb.debian.org/debian/pool/main/liba/libaio/libaio1_0.3.113-4_amd64.deb'
  fetch libtinfo.deb dd347f794e651039e7b4c391f86c674fed7f415b3dca6b0937beb0d470f09c1a 'https://deb.debian.org/debian/pool/main/n/ncurses/libtinfo5_6.4-4_amd64.deb'
  fetch libncurses.deb 02f4f7f52c4ce2fc4021793a931bfd85f7870554b8e4d56576d73a4ed0bdb390 'https://deb.debian.org/debian/pool/main/n/ncurses/libncurses5_6.4-4_amd64.deb'
  wait "$a"; wait "$b"; wait "$c"
  mkdir -p "$D"/{jdk,maven,mysql,libs}
  tar xzf "$D/jdk.tar.gz" --strip-components=1 -C "$D/jdk"
  tar xzf "$D/maven.tar.gz" --strip-components=1 -C "$D/maven"
  tar xJf "$D/mysql.tar.xz" --strip-components=1 -C "$D/mysql"
  for f in libaio libtinfo libncurses; do dpkg-deb -x "$D/$f.deb" "$D/libs"; done
  touch "$D/pinned"
fi
export JAVA_HOME="$D/jdk"
fingerprint=$(find backend/src/main backend/pom.xml frontend database/photos -type f -print0 | sort -z | xargs -0 sha256sum | sha256sum | cut -d' ' -f1)
if [[ ! -s "$D/app.jar" || ! -f "$D/fingerprint" || "$(cat "$D/fingerprint")" != "$fingerprint" ]]; then
  "$D/maven/bin/mvn" -B -ntp -q -f backend/pom.xml clean package -DskipTests
  cp backend/target/campus-lost-found-1.0.0.jar "$D/app.jar.part"
  mv "$D/app.jar.part" "$D/app.jar"
  echo "$fingerprint" > "$D/fingerprint"
fi

# Distribute only the portable Java project. Never archive a runtime directory or a local .env.
workspace=$(mktemp -d)
trap 'rm -rf "$workspace"' EXIT
bundle="$workspace/campus-lost-found"
mkdir -p "$bundle/backend" public/downloads
cp -R backend/pom.xml backend/src "$bundle/backend/"
cp -R frontend database docs tests .env.example README.md Dockerfile .dockerignore docker-compose.yml docker-compose.demo.yml "$bundle/"
sed '/# Managed preview/,$d' .gitignore > "$bundle/.gitignore"
(cd "$workspace" && zip -q -X -r source.zip campus-lost-found)
mv "$workspace/source.zip" public/downloads/campus-lost-found.zip
