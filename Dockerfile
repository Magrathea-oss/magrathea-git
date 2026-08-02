# syntax=docker/dockerfile:1
FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn --batch-mode --no-transfer-progress \
    -pl bootstrap-application -am \
    -DskipTests package

FROM eclipse-temurin:21-jre
ENV SPRING_PROFILES_INCLUDE=container
WORKDIR /opt/magrathea-git
RUN groupadd --gid 10001 magrathea-git \
    && useradd --uid 10001 --gid 10001 --home-dir /nonexistent \
        --no-create-home --shell /usr/sbin/nologin magrathea-git \
    && mkdir -p /var/lib/magrathea-git \
    && chown 10001:10001 /opt/magrathea-git /var/lib/magrathea-git \
    && chmod 0755 /opt/magrathea-git \
    && chmod 0700 /var/lib/magrathea-git
COPY --from=build --chown=10001:10001 \
    /workspace/bootstrap-application/target/bootstrap-application-*-executable.jar \
    /opt/magrathea-git/application.jar
USER 10001:10001
EXPOSE 2222 8080
VOLUME ["/var/lib/magrathea-git"]
ENTRYPOINT ["java", "-jar", "/opt/magrathea-git/application.jar"]
