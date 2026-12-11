# syntax=docker/dockerfile:1
FROM maven:3.9.11-eclipse-temurin-21 AS build

# Pin Node.js 22.x LTS for graphical-web-frontend (npm ci / npm run build / npm run package:static)
ENV NODE_VERSION=22.14.0
RUN curl -fsSL "https://nodejs.org/dist/v${NODE_VERSION}/node-v${NODE_VERSION}-linux-x64.tar.gz" \
        -o /tmp/node.tar.gz \
    && echo '9d942932535988091034dc94cc5f42b6dc8784d6366df3a36c4c9ccb3996f0c2  /tmp/node.tar.gz' | sha256sum -c - \
    && mkdir -p /opt/node \
    && tar -xzf /tmp/node.tar.gz -C /opt/node --strip-components=1 \
    && ln -s /opt/node/bin/node /usr/local/bin/node \
    && ln -s /opt/node/bin/npm /usr/local/bin/npm \
    && rm -f /tmp/node.tar.gz

WORKDIR /workspace
COPY . .
RUN mvn --batch-mode --no-transfer-progress \
    -pl bootstrap-application -am \
    -DskipTests package

FROM eclipse-temurin:21-jre
ENV SPRING_PROFILES_INCLUDE=container
WORKDIR /opt/magrathea-git
RUN apt-get update && apt-get install -y --no-install-recommends git util-linux && rm -rf /var/lib/apt/lists/*
RUN groupadd --gid 10001 magrathea-git \
    && useradd --uid 10001 --gid 10001 --home-dir /nonexistent \
        --no-create-home --shell /usr/sbin/nologin magrathea-git \
    && mkdir -p /var/lib/magrathea-git \
    && chown 10001:10001 /opt/magrathea-git /var/lib/magrathea-git \
    && chmod 0755 /opt/magrathea-git \
    && chmod 0700 /var/lib/magrathea-git
RUN install -d -o 10001 -g 10001 -m 0700 /var/cache/magrathea-git
ENV XDG_CONFIG_HOME=/var/cache/magrathea-git
COPY --from=build --chown=10001:10001 \
    /workspace/bootstrap-application/target/bootstrap-application-*-executable.jar \
    /opt/magrathea-git/application.jar
USER 10001:10001
EXPOSE 2222 8080
VOLUME ["/var/lib/magrathea-git"]
ENTRYPOINT ["java", "-jar", "/opt/magrathea-git/application.jar"]
