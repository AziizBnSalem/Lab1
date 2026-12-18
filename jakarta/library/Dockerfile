FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests \
    && mvn -q dependency:copy -Dartifact=org.postgresql:postgresql:42.7.7 -DoutputDirectory=/tmp/postgresql

FROM quay.io/wildfly/wildfly:42.0.0.Final-jdk21
COPY --from=build /tmp/postgresql/postgresql-42.7.7.jar /opt/jboss/wildfly/modules/org/postgresql/main/
COPY wildfly/postgresql-module.xml /opt/jboss/wildfly/modules/org/postgresql/main/module.xml
COPY wildfly/configure-datasource.cli /opt/jboss/wildfly/configure-datasource.cli
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/opt/jboss/wildfly/configure-datasource.cli \
    && rm -rf /opt/jboss/wildfly/standalone/configuration/standalone_xml_history
COPY --from=build /src/target/library.war /opt/jboss/wildfly/standalone/deployments/ROOT.war
EXPOSE 8080 9990
CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0", "-bmanagement", "0.0.0.0", "-c", "standalone-full.xml"]