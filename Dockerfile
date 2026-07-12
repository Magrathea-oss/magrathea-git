# syntax=docker/dockerfile:1
FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn --batch-mode --no-transfer-progress \
    -pl bootstrap-application -am \
    -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /opt/magrathea-git
RUN mkdir -p /var/lib/magrathea-git/metadata /var/lib/magrathea-git/repositories \
    && chown -R 10001:10001 /opt/magrathea-git /var/lib/magrathea-git
COPY --from=build --chown=10001:10001 \
    /workspace/bootstrap-application/target/bootstrap-application-*.jar \
    /opt/magrathea-git/application.jar
USER 10001:10001
EXPOSE 8080
VOLUME ["/var/lib/magrathea-git/metadata", "/var/lib/magrathea-git/repositories"]
ENTRYPOINT ["java", "-jar", "/opt/magrathea-git/application.jar"]
