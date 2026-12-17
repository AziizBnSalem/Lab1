FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

FROM quay.io/wildfly/wildfly:41.0.1.Final-jdk21
COPY --from=build /src/target/library.war /opt/jboss/wildfly/standalone/deployments/ROOT.war
EXPOSE 8080 9990
CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0", "-bmanagement", "0.0.0.0"]